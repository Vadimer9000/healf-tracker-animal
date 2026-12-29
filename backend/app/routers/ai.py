from __future__ import annotations

import asyncio
import json
import logging
import time
import uuid

import aiosqlite
from fastapi import APIRouter, Depends, File, Form, Query, Request, UploadFile, status
from pydantic import ValidationError

from app.ai.providers import AIProvider, ChatProviderInput, DocumentAttachment, get_ai_provider
from app.ai.schemas import (
    AiChatResponse,
    AiChatResult,
    AiJobResponse,
    AiJobsListResponse,
    AnamnesisRequest,
    AnamnesisResponse,
    AnalyzeDocumentResponse,
    PetContext,
)
from app.config import (
    ALLOWED_AUDIO_EXTENSIONS,
    ALLOWED_DOCUMENT_EXTENSIONS,
    Settings,
    get_settings,
)
from app.db import db_transaction, get_db
from app.entitlements import hash_trial_email, hash_trial_ip
from app.errors import AppError
from app.premium import AccessContext, require_ai_access, require_premium, resolve_access_context
from app.routers.files import read_and_validate_upload
from app.security import SlidingRateLimiter, get_client_ip
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/ai", tags=["ai"])
logger = logging.getLogger(__name__)

MAX_ANALYZE_FILES = 5
MAX_CHAT_CONTEXT_CHARS = 120_000
MAX_CHAT_MESSAGE_CHARS = 8_000
STALE_ACTIVE_JOB_MS = 15 * 60 * 1000
TRIAL_IP_WINDOW_MS = 30 * 86_400_000

# Bounded sliding-window rate limiter & memory guard for 256 MB ARM64 container
_ai_limiter = SlidingRateLimiter()
_heavy_ai_semaphore = asyncio.Semaphore(2)


def _check_rate_limit(user_id: str, limit_per_minute: int) -> None:
    _ai_limiter.check(
        f"ai:{user_id}",
        limit_per_minute,
        error_code="AI_RATE_LIMITED",
        message="Слишком много запросов к ИИ. Подождите немного и попробуйте снова.",
    )


def _client_ip(request: Request) -> str:
    return get_client_ip(request)


def _ensure_quota_and_provider(ctx: AccessContext, provider: AIProvider, *, is_trial: bool = False) -> None:
    if not provider.is_configured:
        raise AppError(
            status.HTTP_503_SERVICE_UNAVAILABLE,
            "AI_NOT_CONFIGURED",
            "ИИ-сервис не настроен на сервере (отсутствует AI_API_KEY)",
        )
    if is_trial:
        if ctx.ai_trial_remaining <= 0:
            raise AppError(
                status.HTTP_403_FORBIDDEN,
                "PREMIUM_REQUIRED",
                f"Бесплатные пробные запросы к ИИ закончились ({ctx.ai_trial_limit}/{ctx.ai_trial_limit}). Оформите Premium для продолжения.",
            )
    elif ctx.quota_remaining <= 0:
        raise AppError(
            status.HTTP_429_TOO_MANY_REQUESTS,
            "AI_QUOTA_EXCEEDED",
            f"Месячная квота ИИ исчерпана ({ctx.quota_limit}/{ctx.quota_limit})",
        )


def _reject_media_for_free(audio: UploadFile | None, files: list[UploadFile]) -> None:
    has_audio = audio is not None and bool(audio.filename or audio.content_type)
    has_files = any(bool(f.filename or f.content_type) for f in files)
    if has_audio or has_files:
        raise AppError(
            status.HTTP_403_FORBIDDEN,
            "PREMIUM_REQUIRED",
            "Голосовые сообщения, фото и PDF доступны только в Premium-подписке.",
        )


async def _reserve_trial_in_tx(
    db: aiosqlite.Connection,
    ctx: AccessContext,
    client_ip: str,
    settings: Settings,
    ts: int,
) -> tuple[str, str]:
    """Must be called inside db_transaction(db). Reserves 1 trial request & logs IP usage."""
    email_hash = hash_trial_email(ctx.user["email"], settings)
    ip_hash = hash_trial_ip(client_ip, settings)
    trial_limit = max(0, int(settings.free_ai_trial_limit))
    ip_limit = max(0, int(settings.free_ai_trial_per_ip_limit))

    async with db.execute(
        "SELECT used_count FROM ai_trial_ledger WHERE email_hash = ?",
        (email_hash,),
    ) as cur:
        row = await cur.fetchone()
    used_count = int(row["used_count"]) if row else 0
    if used_count >= trial_limit:
        raise AppError(
            status.HTTP_403_FORBIDDEN,
            "PREMIUM_REQUIRED",
            f"Бесплатные пробные запросы к ИИ закончились ({trial_limit}/{trial_limit}). Оформите Premium для продолжения.",
        )

    window_start = ts - TRIAL_IP_WINDOW_MS
    async with db.execute(
        "SELECT COUNT(*) AS cnt FROM ai_trial_ip_usage WHERE ip_hash = ? AND created_at > ?",
        (ip_hash, window_start),
    ) as cur:
        ip_cnt = int((await cur.fetchone())["cnt"])
    if ip_limit > 0 and ip_cnt >= ip_limit:
        raise AppError(
            status.HTTP_429_TOO_MANY_REQUESTS,
            "TRIAL_IP_LIMIT_EXCEEDED",
            "Достигнут лимит бесплатных пробных запросов с этого IP. Оформите Premium для продолжения.",
        )

    ip_usage_id = str(uuid.uuid4())
    await db.execute(
        """
        INSERT INTO ai_trial_ledger (email_hash, used_count, last_used_at, last_ip_hash)
        VALUES (?, 1, ?, ?)
        ON CONFLICT(email_hash) DO UPDATE SET
            used_count = used_count + 1,
            last_used_at = excluded.last_used_at,
            last_ip_hash = excluded.last_ip_hash
        """,
        (email_hash, ts, ip_hash),
    )
    await db.execute(
        "INSERT INTO ai_trial_ip_usage (id, ip_hash, created_at) VALUES (?, ?, ?)",
        (ip_usage_id, ip_hash, ts),
    )
    return email_hash, ip_usage_id


async def _refund_trial(
    db: aiosqlite.Connection,
    email_hash: str,
    ip_usage_id: str,
) -> None:
    async with db_transaction(db):
        await db.execute(
            "UPDATE ai_trial_ledger SET used_count = MAX(0, used_count - 1) WHERE email_hash = ?",
            (email_hash,),
        )
        await db.execute("DELETE FROM ai_trial_ip_usage WHERE id = ?", (ip_usage_id,))


def _extract_active_pet_species(household_context: dict) -> str:
    active_uuid = household_context.get("activePetUuid")
    pets = household_context.get("pets")
    if isinstance(pets, list):
        if isinstance(active_uuid, str) and active_uuid:
            for p in pets:
                if isinstance(p, dict) and p.get("uuid") == active_uuid:
                    sp = p.get("species")
                    if isinstance(sp, str) and sp.strip():
                        return sp.strip()[:40]
        if pets and isinstance(pets[0], dict):
            sp = pets[0].get("species")
            if isinstance(sp, str) and sp.strip():
                return sp.strip()[:40]
    return "CHAT"


def _sanitize_proposed_actions(
    result: AiChatResult,
    household_context: dict,
    file_count: int,
) -> AiChatResult:
    if not result.proposedActions:
        return result

    known_pet_uuids: set[str] = set()
    pets = household_context.get("pets")
    if isinstance(pets, list):
        for p in pets:
            if isinstance(p, dict) and isinstance(p.get("uuid"), str):
                known_pet_uuids.add(p["uuid"])

    known_records_by_type: dict[str, set[str]] = {}
    recent_records = household_context.get("recentRecords")
    if isinstance(recent_records, dict):
        for etype, items in recent_records.items():
            if isinstance(items, list):
                ids = {
                    item["uuid"]
                    for item in items
                    if isinstance(item, dict) and isinstance(item.get("uuid"), str) and item["uuid"]
                }
                if ids:
                    known_records_by_type[str(etype)] = ids
    if known_pet_uuids:
        known_records_by_type.setdefault("pets", set()).update(known_pet_uuids)

    seen_ids: set[str] = set()
    sanitized = []
    for idx, action in enumerate(result.proposedActions):
        aid = (action.actionId or f"act_{idx + 1}").strip()
        if aid in seen_ids:
            suffix = 2
            while f"{aid}_{suffix}" in seen_ids:
                suffix += 1
            aid = f"{aid}_{suffix}"
        seen_ids.add(aid)

        valid_indices = [
            i for i in action.attachUploadedIndices if isinstance(i, int) and 0 <= i < file_count
        ]

        target_pet = action.targetPetUuid
        confidence = action.petResolutionConfidence
        if (
            target_pet
            and action.entityType != "pets"
            and known_pet_uuids
            and target_pet not in known_pet_uuids
        ):
            target_pet = None
            confidence = "AMBIGUOUS"

        target_record = action.targetRecordUuid
        warnings = list(action.warnings)
        if action.operation in ("UPDATE", "DELETE") and target_record:
            known_for_type = known_records_by_type.get(action.entityType)
            if known_for_type is not None and target_record not in known_for_type:
                target_record = None
                from app.ai.schemas import ChatActionWarning
                warnings.append(
                    ChatActionWarning(
                        severity="WARNING",
                        title="Запись не найдена в контексте",
                        detail="ИИ указал идентификатор записи, отсутствующий в текущих данных. Проверьте выбор вручную.",
                    )
                )

        sanitized.append(
            action.model_copy(
                update={
                    "actionId": aid,
                    "attachUploadedIndices": valid_indices,
                    "targetPetUuid": target_pet,
                    "targetRecordUuid": target_record,
                    "petResolutionConfidence": confidence,
                    "warnings": warnings,
                }
            )
        )

    return result.model_copy(update={"proposedActions": sanitized})


async def _reserve_usage_log(
    db: aiosqlite.Connection,
    ctx: AccessContext,
    endpoint: str,
    pet_species: str | None,
) -> str:
    """Atomically check monthly quota (including PENDING/RUNNING jobs) and insert a PENDING reservation."""
    log_id = str(uuid.uuid4())
    ts = now_ms()
    async with db_transaction(db):
        fresh = await resolve_access_context(db, ctx.user, current_ms=ts)
        stale_cutoff = ts - STALE_ACTIVE_JOB_MS
        if fresh.quota_scope == "HOUSEHOLD":
            async with db.execute(
                """
                SELECT COUNT(*) AS cnt FROM ai_jobs
                WHERE household_id = ? AND status IN ('QUEUED', 'RUNNING') AND updated_at > ?
                """,
                (ctx.user["household_id"], stale_cutoff),
            ) as cur:
                active_jobs = int((await cur.fetchone())["cnt"])
        else:
            async with db.execute(
                """
                SELECT COUNT(*) AS cnt FROM ai_jobs
                WHERE user_id = ? AND status IN ('QUEUED', 'RUNNING') AND updated_at > ?
                """,
                (ctx.user["id"], stale_cutoff),
            ) as cur:
                active_jobs = int((await cur.fetchone())["cnt"])

        if fresh.quota_used + active_jobs >= fresh.quota_limit:
            raise AppError(
                status.HTTP_429_TOO_MANY_REQUESTS,
                "AI_QUOTA_EXCEEDED",
                f"Месячная квота ИИ исчерпана ({fresh.quota_limit}/{fresh.quota_limit})",
            )

        await db.execute(
            """
            INSERT INTO ai_usage_logs (
                id, user_id, household_id, endpoint, month_key, pet_species, status, created_at
            )
            VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?)
            """,
            (
                log_id,
                ctx.user["id"],
                ctx.user["household_id"],
                endpoint,
                fresh.month_key,
                (pet_species or "")[:40] or None,
                ts,
            ),
        )
    return log_id


async def _finalize_usage_log(
    db: aiosqlite.Connection,
    log_id: str,
    status_value: str,
) -> None:
    async with db_transaction(db):
        await db.execute(
            "UPDATE ai_usage_logs SET status = ? WHERE id = ?",
            (status_value, log_id),
        )


async def _log_ai_usage(
    db: aiosqlite.Connection,
    ctx: AccessContext,
    endpoint: str,
    pet_species: str | None,
    status_value: str,
) -> None:
    async with db_transaction(db):
        await db.execute(
            """
            INSERT INTO ai_usage_logs (
                id, user_id, household_id, endpoint, month_key, pet_species, status, created_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                str(uuid.uuid4()),
                ctx.user["id"],
                ctx.user["household_id"],
                endpoint,
                ctx.month_key,
                (pet_species or "")[:40] or None,
                status_value,
                now_ms(),
            ),
        )


async def _parse_and_validate_chat_input(
    householdContextJson: str,
    historyJson: str,
    pendingDraftsJson: str,
    messageText: str,
    audio: UploadFile | None,
    files: list[UploadFile],
    settings: Settings,
) -> tuple[ChatProviderInput, dict]:
    trimmed_text = (messageText or "").strip()
    if len(trimmed_text) > MAX_CHAT_MESSAGE_CHARS:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "MESSAGE_TOO_LONG",
            f"Сообщение превышает лимит ({MAX_CHAT_MESSAGE_CHARS} символов)",
        )
    if not trimmed_text and audio is None and not files:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "EMPTY_CHAT_INPUT",
            "Отправьте текст, голосовое сообщение или прикрепите файл",
        )
    if len(files) > MAX_ANALYZE_FILES:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_FILE_COUNT",
            f"Можно прикрепить не более {MAX_ANALYZE_FILES} фото/PDF",
        )

    parsed_household: dict = {}
    for field_name, raw_json, expected_type in (
        ("householdContextJson", householdContextJson, dict),
        ("historyJson", historyJson, list),
        ("pendingDraftsJson", pendingDraftsJson, list),
    ):
        if len(raw_json) > MAX_CHAT_CONTEXT_CHARS:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "CONTEXT_TOO_LARGE",
                f"Поле {field_name} превышает допустимый размер",
            )
        try:
            parsed = json.loads(raw_json)
            if not isinstance(parsed, expected_type):
                raise ValueError(f"{field_name} invalid type")
            if field_name == "householdContextJson":
                parsed_household = parsed
        except (json.JSONDecodeError, ValueError) as exc:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "INVALID_CHAT_CONTEXT",
                f"Некорректный JSON в поле {field_name}",
            ) from exc

    total_upload_bytes = 0
    max_total_bytes = settings.max_total_ai_upload_bytes

    audio_attachment: DocumentAttachment | None = None
    if audio is not None and (audio.filename or audio.content_type):
        audio_data, audio_mime, audio_name = await read_and_validate_upload(
            audio,
            settings.max_upload_bytes,
            allowed_extensions=ALLOWED_AUDIO_EXTENSIONS,
        )
        total_upload_bytes += len(audio_data)
        if total_upload_bytes > max_total_bytes:
            raise AppError(
                status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                "TOTAL_UPLOAD_TOO_LARGE",
                f"Суммарный размер вложений превышает {settings.max_total_ai_upload_mb} МБ",
            )
        audio_attachment = DocumentAttachment(
            filename=audio_name,
            mime_type=audio_mime,
            data=audio_data,
        )

    file_attachments: list[DocumentAttachment] = []
    for f in files:
        if not (f.filename or f.content_type):
            continue
        data, mime_type, original_name = await read_and_validate_upload(
            f,
            settings.max_upload_bytes,
            allowed_extensions=ALLOWED_DOCUMENT_EXTENSIONS,
        )
        total_upload_bytes += len(data)
        if total_upload_bytes > max_total_bytes:
            raise AppError(
                status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                "TOTAL_UPLOAD_TOO_LARGE",
                f"Суммарный размер вложений превышает {settings.max_total_ai_upload_mb} МБ",
            )
        file_attachments.append(
            DocumentAttachment(filename=original_name, mime_type=mime_type, data=data)
        )

    if not trimmed_text and audio_attachment is None and not file_attachments:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "EMPTY_CHAT_INPUT",
            "Отправьте текст, голосовое сообщение или прикрепите файл",
        )

    chat_input = ChatProviderInput(
        household_context_json=householdContextJson,
        history_json=historyJson,
        pending_drafts_json=pendingDraftsJson,
        message_text=trimmed_text,
        audio=audio_attachment,
        files=file_attachments,
    )
    return chat_input, parsed_household


def _row_to_job_response(row: aiosqlite.Row) -> AiJobResponse:
    result_obj: AiChatResponse | None = None
    raw_res = row["result_json"]
    if raw_res:
        try:
            result_obj = AiChatResponse.model_validate_json(raw_res)
        except Exception:
            logger.warning("Failed to parse stored ai_jobs.result_json for job %s", row["id"])
    return AiJobResponse(
        jobId=row["id"],
        threadUuid=row["thread_uuid"],
        clientMessageId=row["client_message_id"],
        kind=row["kind"],
        status=row["status"],
        result=result_obj,
        errorCode=row["error_code"],
        errorMessage=row["error_message"],
        quotaRemaining=row["quota_remaining"],
        createdAt=int(row["created_at"]),
        updatedAt=int(row["updated_at"]),
    )


async def _run_chat_job_background(
    db: aiosqlite.Connection,
    job_id: str,
    ctx: AccessContext,
    provider: AIProvider,
    chat_input: ChatProviderInput,
    parsed_household: dict,
    settings: Settings,
    trial_reservation: tuple[str, str] | None = None,
) -> None:
    species = _extract_active_pet_species(parsed_household)
    try:
        async with db_transaction(db):
            await db.execute(
                "UPDATE ai_jobs SET status = 'RUNNING', updated_at = ? WHERE id = ?",
                (now_ms(), job_id),
            )

        async with _heavy_ai_semaphore:
            raw_result = await provider.chat(chat_input)
        sanitized = _sanitize_proposed_actions(raw_result, parsed_household, len(chat_input.files))
        endpoint_name = "chat_trial" if trial_reservation is not None else "chat"
        await _log_ai_usage(db, ctx, endpoint_name, species, "SUCCESS")
        fresh_ctx = await resolve_access_context(db, ctx.user, settings=settings)
        quota_rem = fresh_ctx.ai_trial_remaining if trial_reservation is not None else fresh_ctx.quota_remaining
        response_payload = AiChatResponse(**sanitized.model_dump(), quotaRemaining=quota_rem)

        async with db_transaction(db):
            await db.execute(
                """
                UPDATE ai_jobs
                SET status = 'DONE',
                    result_json = ?,
                    quota_remaining = ?,
                    error_code = NULL,
                    error_message = NULL,
                    updated_at = ?
                WHERE id = ?
                """,
                (response_payload.model_dump_json(), quota_rem, now_ms(), job_id),
            )
    except AppError as exc:
        logger.warning("AI chat job %s failed (%s): %s", job_id, exc.code, exc.message)
        endpoint_name = "chat_trial" if trial_reservation is not None else "chat"
        await _log_ai_usage(db, ctx, endpoint_name, species, "ERROR")
        if trial_reservation is not None:
            await _refund_trial(db, trial_reservation[0], trial_reservation[1])
        async with db_transaction(db):
            await db.execute(
                """
                UPDATE ai_jobs
                SET status = 'ERROR',
                    error_code = ?,
                    error_message = ?,
                    updated_at = ?
                WHERE id = ?
                """,
                (exc.code, exc.message, now_ms(), job_id),
            )
    except asyncio.CancelledError:
        logger.info("AI chat job %s cancelled on shutdown", job_id)
        if trial_reservation is not None:
            await _refund_trial(db, trial_reservation[0], trial_reservation[1])
        raise
    except Exception as exc:
        logger.exception("AI chat job %s crashed: %s", job_id, exc)
        endpoint_name = "chat_trial" if trial_reservation is not None else "chat"
        await _log_ai_usage(db, ctx, endpoint_name, species, "ERROR")
        if trial_reservation is not None:
            await _refund_trial(db, trial_reservation[0], trial_reservation[1])
        async with db_transaction(db):
            await db.execute(
                """
                UPDATE ai_jobs
                SET status = 'ERROR',
                    error_code = 'AI_INTERNAL_ERROR',
                    error_message = 'Внутренняя ошибка при обработке запроса ИИ',
                    updated_at = ?
                WHERE id = ?
                """,
                (now_ms(), job_id),
            )


@router.post("/analyze-document", response_model=AnalyzeDocumentResponse)
async def analyze_document(
    petContextJson: str = Form(...),
    files: list[UploadFile] = File(...),
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AnalyzeDocumentResponse:
    _check_rate_limit(ctx.user["id"], settings.ai_rate_limit_per_minute)
    _ensure_quota_and_provider(ctx, provider)

    if len(files) < 1 or len(files) > MAX_ANALYZE_FILES:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_FILE_COUNT",
            f"Прикрепите от 1 до {MAX_ANALYZE_FILES} файлов",
        )

    try:
        raw_ctx = json.loads(petContextJson)
        if not isinstance(raw_ctx, dict):
            raise ValueError("petContextJson must be a JSON object")
        pet_context = PetContext.model_validate(raw_ctx)
    except (json.JSONDecodeError, ValueError, ValidationError) as exc:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_PET_CONTEXT",
            "Некорректный формат petContextJson",
        ) from exc

    attachments: list[DocumentAttachment] = []
    total_bytes = 0
    for f in files:
        data, mime_type, original_name = await read_and_validate_upload(
            f,
            settings.max_upload_bytes,
            allowed_extensions=ALLOWED_DOCUMENT_EXTENSIONS,
        )
        total_bytes += len(data)
        if total_bytes > settings.max_total_ai_upload_bytes:
            raise AppError(
                status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                "TOTAL_UPLOAD_TOO_LARGE",
                f"Суммарный размер вложений превышает {settings.max_total_ai_upload_mb} МБ",
            )
        attachments.append(
            DocumentAttachment(filename=original_name, mime_type=mime_type, data=data)
        )

    log_id = await _reserve_usage_log(db, ctx, "analyze_document", pet_context.species)
    try:
        async with _heavy_ai_semaphore:
            result = await provider.analyze_document(pet_context, attachments)
    except Exception:
        await _finalize_usage_log(db, log_id, "ERROR")
        raise

    await _finalize_usage_log(db, log_id, "SUCCESS")
    fresh_ctx = await resolve_access_context(db, ctx.user)
    return AnalyzeDocumentResponse(
        **result.model_dump(),
        quotaRemaining=fresh_ctx.quota_remaining,
    )


@router.post("/anamnesis", response_model=AnamnesisResponse)
async def build_anamnesis(
    body: AnamnesisRequest,
    request: Request,
    ctx: AccessContext = Depends(require_ai_access),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AnamnesisResponse:
    _check_rate_limit(ctx.user["id"], settings.ai_rate_limit_per_minute)
    is_trial = not ctx.is_premium_active
    _ensure_quota_and_provider(ctx, provider, is_trial=is_trial)

    trial_reservation: tuple[str, str] | None = None
    if is_trial:
        ts = now_ms()
        async with db_transaction(db):
            trial_reservation = await _reserve_trial_in_tx(db, ctx, _client_ip(request), settings, ts)
            log_id = str(uuid.uuid4())
            await db.execute(
                """
                INSERT INTO ai_usage_logs (
                    id, user_id, household_id, endpoint, month_key, pet_species, status, created_at
                )
                VALUES (?, ?, ?, 'anamnesis_trial', ?, ?, 'PENDING', ?)
                """,
                (log_id, ctx.user["id"], ctx.user["household_id"], ctx.month_key, (body.pet.species or "")[:40] or None, ts),
            )
    else:
        log_id = await _reserve_usage_log(db, ctx, "anamnesis", body.pet.species)

    try:
        result = await provider.build_anamnesis(body)
    except Exception:
        await _finalize_usage_log(db, log_id, "ERROR")
        if trial_reservation is not None:
            await _refund_trial(db, trial_reservation[0], trial_reservation[1])
        raise

    await _finalize_usage_log(db, log_id, "SUCCESS")
    fresh_ctx = await resolve_access_context(db, ctx.user, settings=settings)
    return AnamnesisResponse(
        **result.model_dump(),
        quotaRemaining=fresh_ctx.ai_trial_remaining if is_trial else fresh_ctx.quota_remaining,
    )


@router.post("/chat", response_model=AiChatResponse)
async def ai_chat(
    request: Request,
    householdContextJson: str = Form(...),
    historyJson: str = Form(default="[]"),
    pendingDraftsJson: str = Form(default="[]"),
    messageText: str = Form(default=""),
    audio: UploadFile | None = File(default=None),
    files: list[UploadFile] = File(default_factory=list),
    ctx: AccessContext = Depends(require_ai_access),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AiChatResponse:
    _check_rate_limit(ctx.user["id"], settings.ai_rate_limit_per_minute)
    is_trial = not ctx.is_premium_active
    _ensure_quota_and_provider(ctx, provider, is_trial=is_trial)
    if is_trial:
        _reject_media_for_free(audio, files)

    chat_input, parsed_household = await _parse_and_validate_chat_input(
        householdContextJson=householdContextJson,
        historyJson=historyJson,
        pendingDraftsJson=pendingDraftsJson,
        messageText=messageText,
        audio=audio,
        files=files,
        settings=settings,
    )
    species = _extract_active_pet_species(parsed_household)

    trial_reservation: tuple[str, str] | None = None
    if is_trial:
        ts = now_ms()
        async with db_transaction(db):
            trial_reservation = await _reserve_trial_in_tx(db, ctx, _client_ip(request), settings, ts)
            log_id = str(uuid.uuid4())
            await db.execute(
                """
                INSERT INTO ai_usage_logs (
                    id, user_id, household_id, endpoint, month_key, pet_species, status, created_at
                )
                VALUES (?, ?, ?, 'chat_trial', ?, ?, 'PENDING', ?)
                """,
                (log_id, ctx.user["id"], ctx.user["household_id"], ctx.month_key, (species or "")[:40] or None, ts),
            )
    else:
        log_id = await _reserve_usage_log(db, ctx, "chat", species)

    try:
        async with _heavy_ai_semaphore:
            raw_result = await provider.chat(chat_input)
        result = _sanitize_proposed_actions(raw_result, parsed_household, len(chat_input.files))
    except Exception:
        await _finalize_usage_log(db, log_id, "ERROR")
        if trial_reservation is not None:
            await _refund_trial(db, trial_reservation[0], trial_reservation[1])
        raise

    await _finalize_usage_log(db, log_id, "SUCCESS")
    fresh_ctx = await resolve_access_context(db, ctx.user, settings=settings)
    return AiChatResponse(
        **result.model_dump(),
        quotaRemaining=fresh_ctx.ai_trial_remaining if is_trial else fresh_ctx.quota_remaining,
    )


@router.post("/chat/jobs", response_model=AiJobResponse, status_code=status.HTTP_202_ACCEPTED)
async def enqueue_ai_chat_job(
    request: Request,
    householdContextJson: str = Form(...),
    historyJson: str = Form(default="[]"),
    pendingDraftsJson: str = Form(default="[]"),
    messageText: str = Form(default=""),
    threadUuid: str | None = Form(default=None),
    clientMessageId: str | None = Form(default=None),
    audio: UploadFile | None = File(default=None),
    files: list[UploadFile] = File(default_factory=list),
    ctx: AccessContext = Depends(require_ai_access),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AiJobResponse:
    _check_rate_limit(ctx.user["id"], settings.ai_rate_limit_per_minute)
    is_trial = not ctx.is_premium_active
    _ensure_quota_and_provider(ctx, provider, is_trial=is_trial)
    if is_trial:
        _reject_media_for_free(audio, files)

    clean_client_msg_id = (clientMessageId or "").strip()[:128] or None
    clean_thread_uuid = (threadUuid or "").strip()[:128] or None
    household_id = ctx.user["household_id"]
    user_id = ctx.user["id"]

    # Idempotency check BEFORE reading/uploading files or reserving quota
    if clean_client_msg_id is not None:
        async with db.execute(
            """
            SELECT * FROM ai_jobs
            WHERE user_id = ? AND client_message_id = ?
            LIMIT 1
            """,
            (user_id, clean_client_msg_id),
        ) as cur:
            existing_job = await cur.fetchone()
        if existing_job is not None:
            return _row_to_job_response(existing_job)

    chat_input, parsed_household = await _parse_and_validate_chat_input(
        householdContextJson=householdContextJson,
        historyJson=historyJson,
        pendingDraftsJson=pendingDraftsJson,
        messageText=messageText,
        audio=audio,
        files=files,
        settings=settings,
    )

    # Atomic quota / trial reservation accounting for in-flight QUEUED/RUNNING jobs
    ts = now_ms()
    job_id = str(uuid.uuid4())
    trial_reservation: tuple[str, str] | None = None
    quota_rem_after = 0
    try:
        async with db_transaction(db):
            fresh_ctx = await resolve_access_context(db, ctx.user, current_ms=ts, settings=settings)
            if is_trial:
                trial_reservation = await _reserve_trial_in_tx(db, fresh_ctx, _client_ip(request), settings, ts)
                quota_rem_after = max(0, fresh_ctx.ai_trial_remaining - 1)
            else:
                stale_cutoff = ts - STALE_ACTIVE_JOB_MS
                if fresh_ctx.quota_scope == "HOUSEHOLD":
                    async with db.execute(
                        """
                        SELECT COUNT(*) AS cnt FROM ai_jobs
                        WHERE household_id = ? AND status IN ('QUEUED', 'RUNNING') AND updated_at > ?
                        """,
                        (household_id, stale_cutoff),
                    ) as cur:
                        active_row = await cur.fetchone()
                else:
                    async with db.execute(
                        """
                        SELECT COUNT(*) AS cnt FROM ai_jobs
                        WHERE user_id = ? AND status IN ('QUEUED', 'RUNNING') AND updated_at > ?
                        """,
                        (user_id, stale_cutoff),
                    ) as cur:
                        active_row = await cur.fetchone()
                active_cnt = int(active_row["cnt"]) if active_row else 0
                if fresh_ctx.quota_used + active_cnt >= fresh_ctx.quota_limit:
                    raise AppError(
                        status.HTTP_429_TOO_MANY_REQUESTS,
                        "AI_QUOTA_EXCEEDED",
                        f"Месячная квота ИИ исчерпана ({fresh_ctx.quota_limit}/{fresh_ctx.quota_limit})",
                    )
                quota_rem_after = max(0, fresh_ctx.quota_remaining - active_cnt - 1)

            await db.execute(
                """
                INSERT INTO ai_jobs (
                    id, household_id, user_id, thread_uuid, client_message_id,
                    kind, status, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'chat', 'QUEUED', ?, ?)
                """,
                (job_id, household_id, user_id, clean_thread_uuid, clean_client_msg_id, ts, ts),
            )
    except aiosqlite.IntegrityError:
        # db_transaction already rolled back any _reserve_trial_in_tx writes on IntegrityError;
        # do NOT call _refund_trial here or concurrent duplicates would decrement real usage.
        if clean_client_msg_id is not None:
            async with db.execute(
                "SELECT * FROM ai_jobs WHERE user_id = ? AND client_message_id = ? LIMIT 1",
                (user_id, clean_client_msg_id),
            ) as cur:
                existing_job = await cur.fetchone()
            if existing_job is not None:
                return _row_to_job_response(existing_job)
        raise

    task = asyncio.create_task(
        _run_chat_job_background(
            db=db,
            job_id=job_id,
            ctx=ctx,
            provider=provider,
            chat_input=chat_input,
            parsed_household=parsed_household,
            settings=settings,
            trial_reservation=trial_reservation,
        )
    )
    tasks_set: set[asyncio.Task] = getattr(request.app.state, "ai_job_tasks", set())
    tasks_set.add(task)
    task.add_done_callback(tasks_set.discard)

    return AiJobResponse(
        jobId=job_id,
        threadUuid=clean_thread_uuid,
        clientMessageId=clean_client_msg_id,
        kind="chat",
        status="QUEUED",
        quotaRemaining=quota_rem_after,
        createdAt=ts,
        updatedAt=ts,
    )


@router.get("/jobs/{job_id}", response_model=AiJobResponse)
async def get_ai_job(
    job_id: str,
    ctx: AccessContext = Depends(require_ai_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> AiJobResponse:
    async with db.execute(
        """
        SELECT * FROM ai_jobs
        WHERE id = ? AND household_id = ?
        LIMIT 1
        """,
        (job_id, ctx.user["household_id"]),
    ) as cur:
        row = await cur.fetchone()
    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "AI_JOB_NOT_FOUND",
            "Задача ИИ не найдена",
        )
    return _row_to_job_response(row)


@router.get("/jobs", response_model=AiJobsListResponse)
async def list_ai_jobs(
    since: int = Query(default=0, ge=0),
    limit: int = Query(default=50, ge=1, le=200),
    ctx: AccessContext = Depends(require_ai_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> AiJobsListResponse:
    async with db.execute(
        """
        SELECT * FROM ai_jobs
        WHERE household_id = ? AND updated_at > ?
        ORDER BY updated_at ASC
        LIMIT ?
        """,
        (ctx.user["household_id"], since, limit),
    ) as cur:
        rows = await cur.fetchall()
    return AiJobsListResponse(
        jobs=[_row_to_job_response(r) for r in rows],
        serverTime=now_ms(),
    )
