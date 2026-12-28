from __future__ import annotations

import base64
import json
import logging
import re
import time
from abc import ABC, abstractmethod
from dataclasses import dataclass
from typing import Any, TypeVar

import httpx
from fastapi import status
from pydantic import BaseModel, ValidationError

from app.ai.prompts import (
    AI_CHAT_SYSTEM_PROMPT,
    AI_CHAT_VERIFY_SYSTEM_PROMPT,
    ANALYZE_DOCUMENT_SYSTEM_PROMPT,
    ANAMNESIS_SYSTEM_PROMPT,
    SUPPORT_CHAT_SYSTEM_PROMPT,
    build_analyze_user_text,
    build_anamnesis_user_text,
    build_chat_user_text,
    build_chat_verify_user_text,
    build_support_chat_user_text,
)
from app.ai.schemas import (
    AiChatResult,
    AiChatVerificationOutput,
    AiChatVerificationReport,
    AnamnesisRequest,
    AnamnesisResult,
    AnalyzeDocumentResult,
    PetContext,
    VerificationSource,
)
from app.config import Settings, get_settings
from app.errors import AppError

from app.schemas import SupportAiChatResponse

T = TypeVar("T", bound=BaseModel)

logger = logging.getLogger(__name__)

_CODE_FENCE_RE = re.compile(r"^\s*```(?:json)?\s*([\s\S]*?)\s*```\s*$", re.IGNORECASE)
_TRANSIENT_HTTP_STATUSES = frozenset({404, 429, 500, 502, 503, 504})
_SAFETY_FINISH_REASONS = frozenset({"SAFETY", "RECITATION", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII"})
_REPAIRABLE_ERROR_CODES = frozenset({"AI_INVALID_RESPONSE", "AI_SCHEMA_MISMATCH"})

# Task-specific temperatures: lower for OCR & structured actions to cut hallucinations
TEMP_DOCUMENT_OCR = 0.1
TEMP_CHAT = 0.15
TEMP_VERIFY = 0.0
TEMP_ANAMNESIS = 0.2
TEMP_SUPPORT = 0.25


@dataclass(frozen=True)
class DocumentAttachment:
    filename: str
    mime_type: str
    data: bytes


@dataclass(frozen=True)
class ChatProviderInput:
    household_context_json: str
    history_json: str
    pending_drafts_json: str
    message_text: str
    audio: DocumentAttachment | None
    files: list[DocumentAttachment]


def _normalize_inline_mime(mime_type: str) -> str:
    lower = (mime_type or "").split(";", 1)[0].strip().lower()
    if lower in ("audio/m4a", "audio/x-m4a"):
        return "audio/mp4"
    if lower == "audio/x-wav":
        return "audio/wav"
    return lower


def _has_visual_parts(attachments: list[DocumentAttachment]) -> bool:
    return any(
        _normalize_inline_mime(a.mime_type).startswith("image/")
        or _normalize_inline_mime(a.mime_type) == "application/pdf"
        for a in attachments
    )


def _detect_checked_sources(payload: ChatProviderInput) -> list[VerificationSource]:
    sources: list[VerificationSource] = []
    if (payload.message_text or "").strip():
        sources.append("TEXT")
    if payload.audio is not None:
        sources.append("AUDIO")
    if any(_normalize_inline_mime(f.mime_type).startswith("image/") for f in payload.files):
        sources.append("IMAGE")
    if any(_normalize_inline_mime(f.mime_type) == "application/pdf" for f in payload.files):
        sources.append("PDF")
    return sources


def _draft_snapshot_json(draft: AiChatResult) -> str:
    snapshot = {
        "replyText": draft.replyText,
        "proposedActions": [a.model_dump() for a in draft.proposedActions],
        "warnings": [w.model_dump() for w in draft.warnings],
        "questions": draft.questions,
    }
    return json.dumps(snapshot, ensure_ascii=False, indent=2)


def _merge_verified_chat_result(
    draft: AiChatResult,
    verified: AiChatVerificationOutput,
    actual_sources: list[VerificationSource],
) -> AiChatResult:
    report = verified.verification
    has_blocking_issue = any(i.severity in ("WARNING", "CRITICAL") for i in report.issues)
    merged_sources: list[VerificationSource] = list(actual_sources)
    for src in report.checkedSources:
        if src not in merged_sources:
            merged_sources.append(src)

    resolved_status = report.status
    if has_blocking_issue:
        resolved_status = "NEEDS_ATTENTION"
    elif report.corrections and resolved_status == "PASSED":
        resolved_status = "CORRECTED"

    summary = (report.summary or "").strip()
    if not summary:
        if resolved_status == "CORRECTED":
            summary = f"Проверено и исправлено неточностей: {len(report.corrections)}."
        elif resolved_status == "NEEDS_ATTENTION":
            summary = "Есть пункты, требующие вашей проверки перед сохранением."
        else:
            summary = "Орфография и логика проверены — расхождений не найдено."

    # Trust verifier output when it ran cleanly (even if it intentionally cleared hallucinated actions).
    # Only fall back to draft actions when verification was explicitly skipped.
    verifier_skipped = report.status == "SKIPPED"
    merged_actions = draft.proposedActions if (verifier_skipped and not verified.proposedActions) else verified.proposedActions
    merged_warnings = draft.warnings if (verifier_skipped and not verified.warnings) else verified.warnings
    merged_questions = draft.questions if (verifier_skipped and not verified.questions) else verified.questions
    merged_reply = (
        verified.replyText.strip()
        if isinstance(verified.replyText, str) and verified.replyText.strip()
        else draft.replyText
    )

    return draft.model_copy(
        update={
            "replyText": merged_reply,
            "proposedActions": merged_actions,
            "warnings": merged_warnings,
            "questions": merged_questions,
            "verification": AiChatVerificationReport(
                status=resolved_status,
                summary=summary,
                checkedSources=merged_sources,
                corrections=report.corrections,
                issues=report.issues,
            ),
        }
    )


def _skipped_verification_result(
    draft: AiChatResult,
    actual_sources: list[VerificationSource],
) -> AiChatResult:
    return draft.model_copy(
        update={
            "verification": AiChatVerificationReport(
                status="SKIPPED",
                summary="Автопроверка временно не выполнилась — сверьте поля перед сохранением.",
                checkedSources=actual_sources,
            )
        }
    )


def _is_media_resolution_error(resp: httpx.Response) -> bool:
    if resp.status_code != 400:
        return False
    text = (resp.text or "").lower()
    return "mediaresolution" in text or "media_resolution" in text


def extract_json_object(raw_text: str) -> dict[str, Any]:
    text = (raw_text or "").strip()
    if not text:
        raise AppError(
            status.HTTP_502_BAD_GATEWAY,
            "AI_INVALID_RESPONSE",
            "ИИ-провайдер вернул пустой ответ",
        )

    candidates: list[str] = [text]
    fence_match = _CODE_FENCE_RE.search(text)
    if fence_match:
        candidates.insert(0, fence_match.group(1).strip())

    first_brace = text.find("{")
    last_brace = text.rfind("}")
    if first_brace != -1 and last_brace > first_brace:
        candidates.append(text[first_brace : last_brace + 1])

    for candidate in candidates:
        try:
            parsed = json.loads(candidate)
            if isinstance(parsed, dict):
                return parsed
        except json.JSONDecodeError:
            continue

    raise AppError(
        status.HTTP_502_BAD_GATEWAY,
        "AI_INVALID_RESPONSE",
        "Не удалось разобрать JSON-ответ ИИ-провайдера",
    )


def _parse_model(raw_text: str, model_cls: type[T]) -> T:
    data = extract_json_object(raw_text)
    try:
        return model_cls.model_validate(data)
    except ValidationError as exc:
        raise AppError(
            status.HTTP_502_BAD_GATEWAY,
            "AI_SCHEMA_MISMATCH",
            f"Ответ ИИ не соответствует ожидаемой схеме: {exc.errors()[0].get('loc', ())}",
        ) from exc


def _build_repair_prompt(raw_text: str, error_message: str) -> str:
    clipped = (raw_text or "")[:16_000]
    return (
        "Твой предыдущий ответ не прошёл строгую проверку JSON-схемы.\n"
        f"Ошибка: {error_message}\n\n"
        "Исправь ТОЛЬКО структуру JSON, имена ключей и enum-значения, НЕ теряя факты, "
        "цифры, расшифровку и клинические детали. Верни СТРОГО валидный JSON без markdown.\n\n"
        f"Исходный ответ:\n{clipped}"
    )


class AIProvider(ABC):
    @property
    @abstractmethod
    def is_configured(self) -> bool:
        ...

    @abstractmethod
    async def analyze_document(
        self,
        pet_context: PetContext,
        attachments: list[DocumentAttachment],
    ) -> AnalyzeDocumentResult:
        ...

    @abstractmethod
    async def build_anamnesis(self, request: AnamnesisRequest) -> AnamnesisResult:
        ...

    @abstractmethod
    async def chat(self, payload: ChatProviderInput) -> AiChatResult:
        ...

    @abstractmethod
    async def support_chat(
        self,
        *,
        message: str,
        history: list[dict[str, str]],
        user_context: dict[str, str],
    ) -> SupportAiChatResponse:
        ...


class _BaseHttpAIProvider(AIProvider):
    def __init__(self, settings: Settings) -> None:
        self._settings = settings
        self._timeout_override: float | None = None

    @property
    def is_configured(self) -> bool:
        return bool(self._settings.ai_api_key.strip())

    def _make_client(self) -> httpx.AsyncClient:
        proxy = self._settings.ai_proxy_url.strip() or None
        effective_timeout = float(
            self._timeout_override if self._timeout_override is not None else self._settings.ai_timeout_seconds
        )
        timeout = httpx.Timeout(max(3.0, effective_timeout))
        kwargs: dict[str, Any] = {"timeout": timeout}
        if proxy:
            kwargs["proxy"] = proxy
        return httpx.AsyncClient(**kwargs)

    def _ensure_configured(self) -> None:
        if not self.is_configured:
            raise AppError(
                status.HTTP_503_SERVICE_UNAVAILABLE,
                "AI_NOT_CONFIGURED",
                "ИИ-сервис не настроен на сервере (отсутствует AI_API_KEY)",
            )


class GeminiProvider(_BaseHttpAIProvider):
    DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com"

    def _candidate_models(self) -> list[str]:
        primary = self._settings.ai_model.strip() or "gemini-2.5-flash"
        candidates = [primary]
        for fallback in self._settings.parsed_ai_fallback_models:
            if fallback not in candidates:
                candidates.append(fallback)
        return candidates

    def _endpoint_url(self, model: str) -> str:
        base = (self._settings.ai_base_url.strip() or self.DEFAULT_BASE_URL).rstrip("/")
        return f"{base}/v1beta/models/{model}:generateContent"

    async def _generate_json(
        self,
        system_prompt: str,
        parts: list[dict[str, Any]],
        *,
        temperature: float = 0.2,
        high_media_resolution: bool = False,
        deadline_mono: float | None = None,
    ) -> str:
        self._ensure_configured()
        generation_config: dict[str, Any] = {
            "responseMimeType": "application/json",
            "temperature": temperature,
        }
        if high_media_resolution:
            generation_config["mediaResolution"] = "MEDIA_RESOLUTION_HIGH"

        body = {
            "system_instruction": {"parts": [{"text": system_prompt}]},
            "contents": [{"role": "user", "parts": parts}],
            "generationConfig": generation_config,
        }
        headers = {
            "Content-Type": "application/json",
            "x-goog-api-key": self._settings.ai_api_key.strip(),
        }
        models = self._candidate_models()
        resp: httpx.Response | None = None

        for idx, model in enumerate(models):
            if deadline_mono is not None:
                remaining = deadline_mono - time.monotonic()
                if remaining <= 2.0:
                    raise AppError(
                        status.HTTP_504_GATEWAY_TIMEOUT,
                        "AI_TIMEOUT",
                        "Превышен общий лимит времени ожидания ответа от ИИ-провайдера",
                    )
                per_call_timeout = min(float(self._settings.ai_timeout_seconds), remaining)
            else:
                per_call_timeout = float(self._settings.ai_timeout_seconds)

            has_next = idx < len(models) - 1
            model_gen_config = dict(generation_config)
            model_body = {
                **body,
                "generationConfig": model_gen_config,
            }
            self._timeout_override = per_call_timeout
            try:
                async with self._make_client() as client:
                    try:
                        resp = await client.post(self._endpoint_url(model), json=model_body, headers=headers)
                        # Graceful retry without mediaResolution if an older/lite model rejects the field
                        if "mediaResolution" in model_gen_config and _is_media_resolution_error(resp):
                            logger.warning(
                                "Gemini model %s rejected mediaResolution; retrying without it",
                                model,
                            )
                            model_gen_config.pop("mediaResolution", None)
                            resp = await client.post(self._endpoint_url(model), json=model_body, headers=headers)
                    except (httpx.ReadTimeout, httpx.ConnectTimeout) as exc:
                        logger.warning(
                            "Gemini model %s timed out (%s); fallback=%s",
                            model,
                            exc.__class__.__name__,
                            has_next,
                        )
                        if has_next:
                            continue
                        raise AppError(
                            status.HTTP_504_GATEWAY_TIMEOUT,
                            "AI_TIMEOUT",
                            "Превышено время ожидания ответа от ИИ-провайдера",
                        ) from exc
                    except httpx.TimeoutException as exc:
                        raise AppError(
                            status.HTTP_504_GATEWAY_TIMEOUT,
                            "AI_TIMEOUT",
                            "Превышено время ожидания ответа от ИИ-провайдера",
                        ) from exc
                    except httpx.HTTPError as exc:
                        raise AppError(
                            status.HTTP_502_BAD_GATEWAY,
                            "AI_PROVIDER_ERROR",
                            f"Ошибка сетевого запроса к Gemini: {exc.__class__.__name__}",
                        ) from exc
            finally:
                self._timeout_override = None

            if resp.status_code in _TRANSIENT_HTTP_STATUSES:
                logger.warning(
                    "Gemini model %s returned HTTP %s; fallback=%s",
                    model,
                    resp.status_code,
                    has_next,
                )
                if has_next:
                    continue
                if resp.status_code in (429, 503):
                    raise AppError(
                        status.HTTP_503_SERVICE_UNAVAILABLE,
                        "AI_PROVIDER_OVERLOADED",
                        "ИИ-сервис временно перегружен. Попробуйте ещё раз через минуту.",
                    )
                raise AppError(
                    status.HTTP_502_BAD_GATEWAY,
                    "AI_PROVIDER_ERROR",
                    f"Gemini вернул ошибку HTTP {resp.status_code}",
                )

            if resp.status_code >= 400:
                logger.warning(
                    "Gemini model %s returned HTTP %s: %s",
                    model,
                    resp.status_code,
                    (resp.text or "")[:300],
                )
                raise AppError(
                    status.HTTP_502_BAD_GATEWAY,
                    "AI_PROVIDER_ERROR",
                    f"Gemini вернул ошибку HTTP {resp.status_code}",
                )
            break

        if resp is None:
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "AI_PROVIDER_ERROR",
                "Не удалось получить ответ от Gemini",
            )

        payload = resp.json()
        try:
            prompt_fb = payload.get("promptFeedback") or {}
            if prompt_fb.get("blockReason"):
                raise AppError(
                    status.HTTP_400_BAD_REQUEST,
                    "AI_SAFETY_BLOCKED",
                    "Запрос отклонён фильтром безопасности ИИ-провайдера. Попробуйте переформулировать сообщение.",
                )
            candidate = payload["candidates"][0]
            finish_reason = str(candidate.get("finishReason") or "")
            if finish_reason in _SAFETY_FINISH_REASONS:
                raise AppError(
                    status.HTTP_400_BAD_REQUEST,
                    "AI_SAFETY_BLOCKED",
                    "Ответ заблокирован фильтром безопасности ИИ-провайдера. Переформулируйте запрос или уточните контекст.",
                )
            if finish_reason == "MAX_TOKENS":
                logger.warning("Gemini response truncated with finishReason=MAX_TOKENS")
            text_parts = candidate["content"]["parts"]
            # Skip internal reasoning parts emitted by Gemini 2.5 thinking models
            return "".join(
                str(p.get("text", ""))
                for p in text_parts
                if isinstance(p, dict) and not p.get("thought")
            )
        except AppError:
            raise
        except (KeyError, IndexError, TypeError) as exc:
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "AI_INVALID_RESPONSE",
                "Неожиданный формат ответа Gemini",
            ) from exc

    async def _generate_and_parse(
        self,
        system_prompt: str,
        parts: list[dict[str, Any]],
        model_cls: type[T],
        *,
        temperature: float,
        high_media_resolution: bool = False,
        deadline_mono: float | None = None,
    ) -> T:
        raw = await self._generate_json(
            system_prompt,
            parts,
            temperature=temperature,
            high_media_resolution=high_media_resolution,
            deadline_mono=deadline_mono,
        )
        try:
            return _parse_model(raw, model_cls)
        except AppError as exc:
            if exc.code not in _REPAIRABLE_ERROR_CODES:
                raise
            logger.warning("Gemini output failed validation (%s); attempting 1-shot repair", exc.code)
            repaired_raw = await self._generate_json(
                system_prompt,
                [{"text": _build_repair_prompt(raw, exc.message)}],
                temperature=0.0,
                high_media_resolution=False,
                deadline_mono=deadline_mono,
            )
            return _parse_model(repaired_raw, model_cls)

    async def analyze_document(
        self,
        pet_context: PetContext,
        attachments: list[DocumentAttachment],
    ) -> AnalyzeDocumentResult:
        parts: list[dict[str, Any]] = [{"text": build_analyze_user_text(pet_context)}]
        for att in attachments:
            parts.append(
                {
                    "inline_data": {
                        "mime_type": _normalize_inline_mime(att.mime_type),
                        "data": base64.b64encode(att.data).decode("ascii"),
                    }
                }
            )
        return await self._generate_and_parse(
            ANALYZE_DOCUMENT_SYSTEM_PROMPT,
            parts,
            AnalyzeDocumentResult,
            temperature=TEMP_DOCUMENT_OCR,
            high_media_resolution=_has_visual_parts(attachments),
        )

    async def build_anamnesis(self, request: AnamnesisRequest) -> AnamnesisResult:
        parts = [{"text": build_anamnesis_user_text(request)}]
        return await self._generate_and_parse(
            ANAMNESIS_SYSTEM_PROMPT,
            parts,
            AnamnesisResult,
            temperature=TEMP_ANAMNESIS,
            high_media_resolution=False,
        )

    async def chat(self, payload: ChatProviderInput) -> AiChatResult:
        user_text = build_chat_user_text(
            household_context_json=payload.household_context_json,
            history_json=payload.history_json,
            pending_drafts_json=payload.pending_drafts_json,
            message_text=payload.message_text,
            uploaded_files_summary=[f"{f.filename} ({f.mime_type})" for f in payload.files],
            has_audio=payload.audio is not None,
        )
        media_parts: list[dict[str, Any]] = []
        if payload.audio is not None:
            media_parts.append(
                {
                    "inline_data": {
                        "mime_type": _normalize_inline_mime(payload.audio.mime_type),
                        "data": base64.b64encode(payload.audio.data).decode("ascii"),
                    }
                }
            )
        for att in payload.files:
            media_parts.append(
                {
                    "inline_data": {
                        "mime_type": _normalize_inline_mime(att.mime_type),
                        "data": base64.b64encode(att.data).decode("ascii"),
                    }
                }
            )
        deadline = time.monotonic() + float(self._settings.ai_total_budget_seconds)
        high_res = _has_visual_parts(payload.files)
        draft = await self._generate_and_parse(
            AI_CHAT_SYSTEM_PROMPT,
            [{"text": user_text}, *media_parts],
            AiChatResult,
            temperature=TEMP_CHAT,
            high_media_resolution=high_res,
            deadline_mono=deadline,
        )
        if not draft.proposedActions:
            return draft

        sources = _detect_checked_sources(payload)
        verify_text = build_chat_verify_user_text(
            household_context_json=payload.household_context_json,
            history_json=payload.history_json,
            pending_drafts_json=payload.pending_drafts_json,
            message_text=payload.message_text,
            transcript=draft.transcript,
            uploaded_files_summary=[f"{f.filename} ({f.mime_type})" for f in payload.files],
            has_audio=payload.audio is not None,
            draft_result_json=_draft_snapshot_json(draft),
        )
        try:
            verified = await self._generate_and_parse(
                AI_CHAT_VERIFY_SYSTEM_PROMPT,
                [{"text": verify_text}, *media_parts],
                AiChatVerificationOutput,
                temperature=TEMP_VERIFY,
                high_media_resolution=high_res,
                deadline_mono=deadline,
            )
            return _merge_verified_chat_result(draft, verified, sources)
        except Exception as exc:
            logger.warning("Gemini chat verification pass failed (%s); returning draft", exc)
            return _skipped_verification_result(draft, sources)

    async def support_chat(
        self,
        *,
        message: str,
        history: list[dict[str, str]],
        user_context: dict[str, str],
    ) -> SupportAiChatResponse:
        prompt_text = build_support_chat_user_text(
            message=message,
            history=history,
            user_context=user_context,
        )
        return await self._generate_and_parse(
            SUPPORT_CHAT_SYSTEM_PROMPT,
            [{"text": prompt_text}],
            SupportAiChatResponse,
            temperature=TEMP_SUPPORT,
            high_media_resolution=False,
        )


class OpenAICompatibleProvider(_BaseHttpAIProvider):
    DEFAULT_BASE_URL = "https://api.openai.com/v1"

    def _endpoint_url(self) -> str:
        base = (self._settings.ai_base_url.strip() or self.DEFAULT_BASE_URL).rstrip("/")
        return f"{base}/chat/completions"

    async def _generate_json(
        self,
        system_prompt: str,
        user_content: Any,
        *,
        temperature: float = 0.2,
    ) -> str:
        self._ensure_configured()
        body = {
            "model": self._settings.ai_model.strip() or "gpt-4o-mini",
            "temperature": temperature,
            "response_format": {"type": "json_object"},
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_content},
            ],
        }
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {self._settings.ai_api_key.strip()}",
        }
        try:
            async with self._make_client() as client:
                resp = await client.post(self._endpoint_url(), json=body, headers=headers)
        except httpx.TimeoutException as exc:
            raise AppError(
                status.HTTP_504_GATEWAY_TIMEOUT,
                "AI_TIMEOUT",
                "Превышено время ожидания ответа от ИИ-провайдера",
            ) from exc
        except httpx.HTTPError as exc:
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "AI_PROVIDER_ERROR",
                f"Ошибка сетевого запроса к AI-провайдеру: {exc.__class__.__name__}",
            ) from exc

        if resp.status_code in _TRANSIENT_HTTP_STATUSES:
            logger.warning("OpenAI-compat provider returned HTTP %s", resp.status_code)
            raise AppError(
                status.HTTP_503_SERVICE_UNAVAILABLE,
                "AI_PROVIDER_OVERLOADED",
                "ИИ-сервис временно перегружен. Попробуйте ещё раз через минуту.",
            )

        if resp.status_code >= 400:
            logger.warning(
                "OpenAI-compat provider returned HTTP %s: %s",
                resp.status_code,
                (resp.text or "")[:300],
            )
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "AI_PROVIDER_ERROR",
                f"AI-провайдер вернул ошибку HTTP {resp.status_code}",
            )

        payload = resp.json()
        try:
            return str(payload["choices"][0]["message"]["content"])
        except (KeyError, IndexError, TypeError) as exc:
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "AI_INVALID_RESPONSE",
                "Неожиданный формат ответа OpenAI-совместимого провайдера",
            ) from exc

    async def _generate_and_parse(
        self,
        system_prompt: str,
        user_content: Any,
        model_cls: type[T],
        *,
        temperature: float,
    ) -> T:
        raw = await self._generate_json(system_prompt, user_content, temperature=temperature)
        try:
            return _parse_model(raw, model_cls)
        except AppError as exc:
            if exc.code not in _REPAIRABLE_ERROR_CODES:
                raise
            logger.warning("OpenAI-compat output failed validation (%s); attempting 1-shot repair", exc.code)
            repaired_raw = await self._generate_json(
                system_prompt,
                _build_repair_prompt(raw, exc.message),
                temperature=0.0,
            )
            return _parse_model(repaired_raw, model_cls)

    async def analyze_document(
        self,
        pet_context: PetContext,
        attachments: list[DocumentAttachment],
    ) -> AnalyzeDocumentResult:
        content: list[dict[str, Any]] = [
            {"type": "text", "text": build_analyze_user_text(pet_context)}
        ]
        for att in attachments:
            b64 = base64.b64encode(att.data).decode("ascii")
            data_url = f"data:{att.mime_type};base64,{b64}"
            if att.mime_type == "application/pdf":
                content.append(
                    {
                        "type": "file",
                        "file": {"filename": att.filename, "file_data": data_url},
                    }
                )
            else:
                content.append(
                    {
                        "type": "image_url",
                        "image_url": {"url": data_url, "detail": "high"},
                    }
                )
        return await self._generate_and_parse(
            ANALYZE_DOCUMENT_SYSTEM_PROMPT,
            content,
            AnalyzeDocumentResult,
            temperature=TEMP_DOCUMENT_OCR,
        )

    async def build_anamnesis(self, request: AnamnesisRequest) -> AnamnesisResult:
        return await self._generate_and_parse(
            ANAMNESIS_SYSTEM_PROMPT,
            build_anamnesis_user_text(request),
            AnamnesisResult,
            temperature=TEMP_ANAMNESIS,
        )

    async def chat(self, payload: ChatProviderInput) -> AiChatResult:
        user_text = build_chat_user_text(
            household_context_json=payload.household_context_json,
            history_json=payload.history_json,
            pending_drafts_json=payload.pending_drafts_json,
            message_text=payload.message_text,
            uploaded_files_summary=[f"{f.filename} ({f.mime_type})" for f in payload.files],
            has_audio=payload.audio is not None,
        )
        media_blocks: list[dict[str, Any]] = []
        if payload.audio is not None:
            fmt = _normalize_inline_mime(payload.audio.mime_type).split("/")[-1]
            if fmt == "mpeg":
                fmt = "mp3"
            if fmt not in ("wav", "mp3"):
                raise AppError(
                    status.HTTP_400_BAD_REQUEST,
                    "UNSUPPORTED_AUDIO_FORMAT",
                    f"Выбранный ИИ-провайдер не поддерживает аудиоформат {fmt}. Поддерживаются WAV и MP3.",
                )
            media_blocks.append(
                {
                    "type": "input_audio",
                    "input_audio": {
                        "data": base64.b64encode(payload.audio.data).decode("ascii"),
                        "format": fmt,
                    },
                }
            )
        for att in payload.files:
            b64 = base64.b64encode(att.data).decode("ascii")
            data_url = f"data:{att.mime_type};base64,{b64}"
            if att.mime_type == "application/pdf":
                media_blocks.append(
                    {
                        "type": "file",
                        "file": {"filename": att.filename, "file_data": data_url},
                    }
                )
            else:
                media_blocks.append(
                    {
                        "type": "image_url",
                        "image_url": {"url": data_url, "detail": "high"},
                    }
                )
        draft = await self._generate_and_parse(
            AI_CHAT_SYSTEM_PROMPT,
            [{"type": "text", "text": user_text}, *media_blocks],
            AiChatResult,
            temperature=TEMP_CHAT,
        )
        if not draft.proposedActions:
            return draft

        sources = _detect_checked_sources(payload)
        verify_text = build_chat_verify_user_text(
            household_context_json=payload.household_context_json,
            history_json=payload.history_json,
            pending_drafts_json=payload.pending_drafts_json,
            message_text=payload.message_text,
            transcript=draft.transcript,
            uploaded_files_summary=[f"{f.filename} ({f.mime_type})" for f in payload.files],
            has_audio=payload.audio is not None,
            draft_result_json=_draft_snapshot_json(draft),
        )
        try:
            verified = await self._generate_and_parse(
                AI_CHAT_VERIFY_SYSTEM_PROMPT,
                [{"type": "text", "text": verify_text}, *media_blocks],
                AiChatVerificationOutput,
                temperature=TEMP_VERIFY,
            )
            return _merge_verified_chat_result(draft, verified, sources)
        except Exception as exc:
            logger.warning("OpenAI-compat chat verification pass failed (%s); returning draft", exc)
            return _skipped_verification_result(draft, sources)

    async def support_chat(
        self,
        *,
        message: str,
        history: list[dict[str, str]],
        user_context: dict[str, str],
    ) -> SupportAiChatResponse:
        prompt_text = build_support_chat_user_text(
            message=message,
            history=history,
            user_context=user_context,
        )
        return await self._generate_and_parse(
            SUPPORT_CHAT_SYSTEM_PROMPT,
            prompt_text,
            SupportAiChatResponse,
            temperature=TEMP_SUPPORT,
        )


def build_ai_provider(settings: Settings) -> AIProvider:
    if settings.ai_provider == "openai_compatible":
        return OpenAICompatibleProvider(settings)
    return GeminiProvider(settings)


def get_ai_provider() -> AIProvider:
    return build_ai_provider(get_settings())
