from __future__ import annotations

import logging
import uuid
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, status

from app.ai.providers import AIProvider, get_ai_provider
from app.db import db_transaction, get_db
from app.errors import AppError
from app.premium import is_flag_active
from app.schemas import (
    CreateSupportTicketRequest,
    SupportAiChatRequest,
    SupportAiChatResponse,
    SupportAiEscalateRequest,
    SupportMessageDto,
    SupportMessageRequest,
    SupportTicketDetailDto,
    SupportTicketsListResponse,
    SupportTicketSummaryDto,
)
from app.security import SlidingRateLimiter, get_current_user
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/support", tags=["support"])
logger = logging.getLogger(__name__)

_support_ai_limiter = SlidingRateLimiter()
_support_ticket_limiter = SlidingRateLimiter()


def _preview(text: str, limit: int = 140) -> str:
    compact = " ".join((text or "").split())
    return compact if len(compact) <= limit else compact[: limit - 1] + "…"


def _row_to_ticket_summary(row: aiosqlite.Row, ts: int) -> SupportTicketSummaryDto:
    user_email = row["user_email"] if "user_email" in row.keys() else None
    user_name = row["user_display_name"] if "user_display_name" in row.keys() else None
    is_prem = False
    if "user_is_premium" in row.keys():
        is_prem = is_flag_active(row["user_is_premium"], row["user_premium_until"], ts)
    return SupportTicketSummaryDto(
        id=row["id"],
        userId=row["user_id"],
        userEmail=user_email,
        userDisplayName=user_name,
        userIsPremium=is_prem,
        category=row["category"],
        subject=row["subject"],
        status=row["status"],
        source=row["source"],
        aiSummary=row["ai_summary"],
        aiResolutionAttempt=row["ai_resolution_attempt"],
        lastMessagePreview=row["last_message_preview"],
        createdAt=int(row["created_at"]),
        updatedAt=int(row["updated_at"]),
        resolvedAt=int(row["resolved_at"]) if row["resolved_at"] is not None else None,
    )


def _row_to_message(row: aiosqlite.Row) -> SupportMessageDto:
    return SupportMessageDto(
        id=row["id"],
        ticketId=row["ticket_id"],
        senderRole=row["sender_role"],
        senderUserId=row["sender_user_id"],
        body=row["body"],
        createdAt=int(row["created_at"]),
    )


async def fetch_ticket_detail(
    db: aiosqlite.Connection,
    ticket_id: str,
    *,
    restrict_to_user_id: str | None = None,
) -> SupportTicketDetailDto:
    params: list[Any] = [ticket_id]
    where = "t.id = ?"
    if restrict_to_user_id is not None:
        where += " AND t.user_id = ?"
        params.append(restrict_to_user_id)

    async with db.execute(
        f"""
        SELECT t.*, u.email AS user_email, u.display_name AS user_display_name,
               u.is_premium AS user_is_premium, u.premium_until AS user_premium_until
        FROM support_tickets t
        LEFT JOIN users u ON u.id = t.user_id
        WHERE {where}
        LIMIT 1
        """,
        tuple(params),
    ) as cur:
        row = await cur.fetchone()
    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "TICKET_NOT_FOUND",
            "Обращение в поддержку не найдено",
        )

    async with db.execute(
        """
        SELECT id, ticket_id, sender_role, sender_user_id, body, created_at
        FROM support_messages
        WHERE ticket_id = ?
        ORDER BY created_at ASC
        """,
        (ticket_id,),
    ) as cur:
        msg_rows = await cur.fetchall()

    summary = _row_to_ticket_summary(row, now_ms())
    return SupportTicketDetailDto(
        **summary.model_dump(),
        messages=[_row_to_message(m) for m in msg_rows],
    )


@router.get("/tickets", response_model=SupportTicketsListResponse)
async def list_my_tickets(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketsListResponse:
    ts = now_ms()
    async with db.execute(
        """
        SELECT t.*, u.email AS user_email, u.display_name AS user_display_name,
               u.is_premium AS user_is_premium, u.premium_until AS user_premium_until
        FROM support_tickets t
        LEFT JOIN users u ON u.id = t.user_id
        WHERE t.user_id = ?
        ORDER BY t.updated_at DESC
        LIMIT 100
        """,
        (user["id"],),
    ) as cur:
        rows = await cur.fetchall()
    return SupportTicketsListResponse(
        tickets=[_row_to_ticket_summary(r, ts) for r in rows]
    )


@router.post("/tickets", response_model=SupportTicketDetailDto, status_code=status.HTTP_201_CREATED)
async def create_ticket(
    body: CreateSupportTicketRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    _support_ticket_limiter.check(
        f"ticket:{user['id']}",
        10,
        window_seconds=300.0,
        error_code="SUPPORT_RATE_LIMITED",
        message="Слишком много обращений подряд. Подождите пару минут.",
    )
    ts = now_ms()
    ticket_id = str(uuid.uuid4())
    msg_id = str(uuid.uuid4())
    preview = _preview(body.message)

    async with db_transaction(db):
        await db.execute(
            """
            INSERT INTO support_tickets (
                id, user_id, household_id, category, subject, status, source,
                last_message_preview, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, 'OPEN', 'MANUAL', ?, ?, ?)
            """,
            (
                ticket_id,
                user["id"],
                user.get("household_id"),
                body.category,
                body.subject,
                preview,
                ts,
                ts,
            ),
        )
        await db.execute(
            """
            INSERT INTO support_messages (id, ticket_id, sender_role, sender_user_id, body, created_at)
            VALUES (?, ?, 'USER', ?, ?, ?)
            """,
            (msg_id, ticket_id, user["id"], body.message, ts),
        )

    return await fetch_ticket_detail(db, ticket_id, restrict_to_user_id=user["id"])


@router.get("/tickets/{ticket_id}", response_model=SupportTicketDetailDto)
async def get_my_ticket(
    ticket_id: str,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    return await fetch_ticket_detail(db, ticket_id, restrict_to_user_id=user["id"])


@router.post("/tickets/{ticket_id}/messages", response_model=SupportTicketDetailDto)
async def add_my_ticket_message(
    ticket_id: str,
    body: SupportMessageRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    await fetch_ticket_detail(db, ticket_id, restrict_to_user_id=user["id"])
    ts = now_ms()
    msg_id = str(uuid.uuid4())
    preview = _preview(body.body)

    async with db_transaction(db):
        await db.execute(
            """
            INSERT INTO support_messages (id, ticket_id, sender_role, sender_user_id, body, created_at)
            VALUES (?, ?, 'USER', ?, ?, ?)
            """,
            (msg_id, ticket_id, user["id"], body.body, ts),
        )
        await db.execute(
            """
            UPDATE support_tickets
            SET status = CASE WHEN status IN ('RESOLVED', 'CLOSED') THEN 'OPEN' ELSE status END,
                last_message_preview = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (preview, ts, ticket_id),
        )

    return await fetch_ticket_detail(db, ticket_id, restrict_to_user_id=user["id"])


@router.post("/ai-chat", response_model=SupportAiChatResponse)
async def support_ai_chat(
    body: SupportAiChatRequest,
    user: dict[str, Any] = Depends(get_current_user),
    provider: AIProvider = Depends(get_ai_provider),
) -> SupportAiChatResponse:
    """App-support AI assistant. Does NOT consume veterinary AI quota or trial."""
    _support_ai_limiter.check(
        f"support_ai:{user['id']}",
        10,
        window_seconds=60.0,
        error_code="SUPPORT_AI_RATE_LIMITED",
        message="Слишком много сообщений в чат поддержки. Подождите немного.",
    )
    if not provider.is_configured:
        return SupportAiChatResponse(
            replyText=(
                "ИИ-помощник поддержки временно недоступен на сервере. "
                "Вы можете сразу передать сообщение администратору — мы проверим ваш аккаунт "
                f"(ID: {user['id']}) и ответим в разделе «Мои заявки»."
            ),
            suggestedAction="Передать обращение администратору",
            shouldEscalate=True,
            escalationCategory="OTHER",
            escalationSubject=_preview(body.message, 80),
            escalationSummary=body.message,
            attemptedSolution="ИИ-поддержка не настроена на сервере.",
        )

    ts = now_ms()
    user_ctx = {
        "userId": str(user["id"]),
        "email": str(user.get("email") or ""),
        "displayName": str(user.get("display_name") or ""),
        "tier": "PREMIUM" if is_flag_active(user.get("is_premium", 0), user.get("premium_until"), ts) else "FREE",
        "appVersion": (body.appVersion or "unknown").strip(),
    }
    history_payload = [{"role": item.role, "text": item.text} for item in body.history]
    try:
        return await provider.support_chat(
            message=body.message,
            history=history_payload,
            user_context=user_ctx,
        )
    except AppError as exc:
        logger.warning("Support AI chat failed (%s): %s", exc.code, exc.message)
        return SupportAiChatResponse(
            replyText=(
                "Не удалось получить ответ от ИИ-помощника прямо сейчас. "
                "Попробуйте ещё раз через минуту или передайте проблему администратору — "
                "в заявку автоматически прикрепится ID вашего аккаунта."
            ),
            suggestedAction="Отправить заявку администратору",
            shouldEscalate=True,
            escalationCategory="BUG",
            escalationSubject=_preview(body.message, 80),
            escalationSummary=body.message,
            attemptedSolution=f"Автоматический ответ ИИ не сработал ({exc.code}).",
        )


@router.post("/ai-chat/escalate", response_model=SupportTicketDetailDto, status_code=status.HTTP_201_CREATED)
async def escalate_ai_support_chat(
    body: SupportAiEscalateRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    _support_ticket_limiter.check(
        f"ticket:{user['id']}",
        10,
        window_seconds=300.0,
        error_code="SUPPORT_RATE_LIMITED",
        message="Слишком много обращений подряд. Подождите пару минут.",
    )
    ts = now_ms()
    ticket_id = str(uuid.uuid4())
    ai_summary = body.summary.strip()
    if body.appVersion:
        ai_summary = f"[Версия приложения: {body.appVersion.strip()}]\n{ai_summary}"
    attempted = (body.attemptedSolution or "").strip() or None
    preview = _preview(body.summary)

    async with db_transaction(db):
        await db.execute(
            """
            INSERT INTO support_tickets (
                id, user_id, household_id, category, subject, status, source,
                ai_summary, ai_resolution_attempt, last_message_preview,
                created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, 'OPEN', 'AI_SUPPORT', ?, ?, ?, ?, ?)
            """,
            (
                ticket_id,
                user["id"],
                user.get("household_id"),
                body.category,
                body.subject.strip(),
                ai_summary,
                attempted,
                preview,
                ts,
                ts,
            ),
        )
        msg_ts = ts
        if body.transcript:
            for item in body.transcript[-20:]:
                await db.execute(
                    """
                    INSERT INTO support_messages (id, ticket_id, sender_role, sender_user_id, body, created_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    (
                        str(uuid.uuid4()),
                        ticket_id,
                        item.role,
                        user["id"] if item.role == "USER" else None,
                        item.text.strip(),
                        msg_ts,
                    ),
                )
                msg_ts += 1
        else:
            await db.execute(
                """
                INSERT INTO support_messages (id, ticket_id, sender_role, sender_user_id, body, created_at)
                VALUES (?, ?, 'USER', ?, ?, ?)
                """,
                (str(uuid.uuid4()), ticket_id, user["id"], body.summary.strip(), msg_ts),
            )

    return await fetch_ticket_detail(db, ticket_id, restrict_to_user_id=user["id"])
