from __future__ import annotations

import json
import uuid

import aiosqlite
from fastapi import APIRouter, Depends, File, Form, UploadFile, status
from pydantic import ValidationError

from app.ai.providers import AIProvider, ChatProviderInput, DocumentAttachment, get_ai_provider
from app.ai.schemas import (
    AiChatResponse,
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
from app.db import get_db
from app.errors import AppError
from app.premium import AccessContext, require_premium
from app.routers.files import read_and_validate_upload
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/ai", tags=["ai"])

MAX_ANALYZE_FILES = 5
MAX_CHAT_CONTEXT_CHARS = 120_000
MAX_CHAT_MESSAGE_CHARS = 8_000


def _ensure_quota_and_provider(ctx: AccessContext, provider: AIProvider) -> None:
    if not provider.is_configured:
        raise AppError(
            status.HTTP_503_SERVICE_UNAVAILABLE,
            "AI_NOT_CONFIGURED",
            "ИИ-сервис не настроен на сервере (отсутствует AI_API_KEY)",
        )
    if ctx.quota_remaining <= 0:
        raise AppError(
            status.HTTP_429_TOO_MANY_REQUESTS,
            "AI_QUOTA_EXCEEDED",
            f"Месячная квота ИИ исчерпана ({ctx.quota_limit}/{ctx.quota_limit})",
        )


async def _log_ai_usage(
    db: aiosqlite.Connection,
    ctx: AccessContext,
    endpoint: str,
    pet_species: str | None,
    status_value: str,
) -> None:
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
    await db.commit()


@router.post("/analyze-document", response_model=AnalyzeDocumentResponse)
async def analyze_document(
    petContextJson: str = Form(...),
    files: list[UploadFile] = File(...),
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AnalyzeDocumentResponse:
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
    for f in files:
        data, mime_type, original_name = await read_and_validate_upload(
            f,
            settings.max_upload_bytes,
            allowed_extensions=ALLOWED_DOCUMENT_EXTENSIONS,
        )
        attachments.append(
            DocumentAttachment(filename=original_name, mime_type=mime_type, data=data)
        )

    try:
        result = await provider.analyze_document(pet_context, attachments)
    except Exception:
        await _log_ai_usage(db, ctx, "analyze_document", pet_context.species, "ERROR")
        raise

    await _log_ai_usage(db, ctx, "analyze_document", pet_context.species, "SUCCESS")
    return AnalyzeDocumentResponse(
        **result.model_dump(),
        quotaRemaining=max(0, ctx.quota_remaining - 1),
    )


@router.post("/anamnesis", response_model=AnamnesisResponse)
async def build_anamnesis(
    body: AnamnesisRequest,
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    provider: AIProvider = Depends(get_ai_provider),
) -> AnamnesisResponse:
    _ensure_quota_and_provider(ctx, provider)

    try:
        result = await provider.build_anamnesis(body)
    except Exception:
        await _log_ai_usage(db, ctx, "anamnesis", body.pet.species, "ERROR")
        raise

    await _log_ai_usage(db, ctx, "anamnesis", body.pet.species, "SUCCESS")
    return AnamnesisResponse(
        **result.model_dump(),
        quotaRemaining=max(0, ctx.quota_remaining - 1),
    )


@router.post("/chat", response_model=AiChatResponse)
async def ai_chat(
    householdContextJson: str = Form(...),
    historyJson: str = Form(default="[]"),
    pendingDraftsJson: str = Form(default="[]"),
    messageText: str = Form(default=""),
    audio: UploadFile | None = File(default=None),
    files: list[UploadFile] = File(default_factory=list),
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
    provider: AIProvider = Depends(get_ai_provider),
) -> AiChatResponse:
    _ensure_quota_and_provider(ctx, provider)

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
        except (json.JSONDecodeError, ValueError) as exc:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "INVALID_CHAT_CONTEXT",
                f"Некорректный JSON в поле {field_name}",
            ) from exc

    audio_attachment: DocumentAttachment | None = None
    if audio is not None and (audio.filename or audio.content_type):
        audio_data, audio_mime, audio_name = await read_and_validate_upload(
            audio,
            settings.max_upload_bytes,
            allowed_extensions=ALLOWED_AUDIO_EXTENSIONS,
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

    try:
        result = await provider.chat(chat_input)
    except Exception:
        await _log_ai_usage(db, ctx, "chat", "CHAT", "ERROR")
        raise

    await _log_ai_usage(db, ctx, "chat", "CHAT", "SUCCESS")
    return AiChatResponse(
        **result.model_dump(),
        quotaRemaining=max(0, ctx.quota_remaining - 1),
    )
