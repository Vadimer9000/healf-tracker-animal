from __future__ import annotations

import asyncio
import shutil
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, Query, status

from app.config import Settings, get_settings
from app.db import db_transaction, get_db
from app.errors import AppError
from app.premium import (
    extend_premium_for_email,
    grant_premium_for_email,
    is_flag_active,
    revoke_premium_for_email,
)
from app.routers.auth import _issue_token_pair, _remove_avatar_file, build_user_profile
from app.routers.support import _preview, _row_to_ticket_summary, fetch_ticket_detail
from app.schemas import (
    AdminBlockUserRequest,
    AdminExtendPremiumRequest,
    AdminGrantPremiumRequest,
    AdminRevokePremiumRequest,
    AdminSetAdminRequest,
    AdminSetPasswordRequest,
    AdminSetQuotaRequest,
    AdminStatsResponse,
    AdminSupportReplyRequest,
    AdminSupportStatusRequest,
    AdminUserItem,
    AdminUsersResponse,
    AuthTokensResponse,
    SupportTicketDetailDto,
    SupportTicketsListResponse,
)
from app.security import hash_password_async, require_admin_access
from app.time_utils import month_key_utc, now_ms

router = APIRouter(
    prefix="/v1/admin",
    tags=["admin"],
    dependencies=[Depends(require_admin_access)],
)


async def _fetch_user_or_404(db: aiosqlite.Connection, user_id: str) -> dict[str, Any]:
    async with db.execute(
        """
        SELECT u.id, u.email, u.display_name, u.household_id, u.avatar_file_id, u.birth_date,
               u.is_premium, u.premium_until, u.ai_quota_limit,
               u.is_admin, u.is_blocked, u.blocked_reason,
               u.token_version, u.created_at, u.updated_at,
               h.name AS household_name, h.owner_user_id AS household_owner_id
        FROM users u
        LEFT JOIN households h ON h.id = u.household_id
        WHERE u.id = ?
        """,
        (user_id,),
    ) as cur:
        row = await cur.fetchone()
    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "USER_NOT_FOUND",
            "Пользователь не найден",
        )
    return dict(row)


async def _to_admin_item(db: aiosqlite.Connection, user: dict[str, Any], ts: int, mkey: str) -> AdminUserItem:
    async with db.execute(
        """
        SELECT COUNT(*) AS cnt
        FROM ai_usage_logs
        WHERE user_id = ? AND month_key = ? AND status = 'SUCCESS'
        """,
        (user["id"], mkey),
    ) as cur:
        row = await cur.fetchone()
    used = int(row["cnt"]) if row else 0

    hh_name = user.get("household_name")
    hh_owner_id = user.get("household_owner_id")
    if hh_name is None and user.get("household_id"):
        async with db.execute(
            "SELECT name, owner_user_id FROM households WHERE id = ?",
            (user["household_id"],),
        ) as cur:
            hh_row = await cur.fetchone()
        if hh_row is not None:
            hh_name = hh_row["name"]
            hh_owner_id = hh_row["owner_user_id"]

    return AdminUserItem(
        id=user["id"],
        email=user["email"],
        displayName=user["display_name"],
        householdId=user["household_id"],
        householdName=hh_name,
        isHouseholdOwner=(hh_owner_id == user["id"]) if hh_owner_id else False,
        isPremium=bool(user["is_premium"]),
        premiumUntil=user["premium_until"],
        isPremiumActive=is_flag_active(user["is_premium"], user["premium_until"], ts),
        isAdmin=bool(user.get("is_admin") or 0),
        isBlocked=bool(user.get("is_blocked") or 0),
        blockedReason=user.get("blocked_reason"),
        aiQuotaLimit=int(user["ai_quota_limit"]),
        aiQuotaUsedThisMonth=used,
        createdAt=user["created_at"],
    )


async def _revoke_all_user_sessions(db: aiosqlite.Connection, user_id: str, ts: int) -> None:
    await db.execute(
        "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE user_id = ?",
        (user_id,),
    )
    await db.execute(
        "UPDATE users SET token_version = COALESCE(token_version, 1) + 1, updated_at = ? WHERE id = ?",
        (ts, user_id),
    )


@router.get("/stats", response_model=AdminStatsResponse)
async def admin_stats(
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminStatsResponse:
    ts = now_ms()
    mkey = month_key_utc(ts)

    async with db.execute("SELECT is_premium, premium_until, is_admin, is_blocked FROM users") as cur:
        user_rows = await cur.fetchall()

    total_users = len(user_rows)
    active_premium = sum(1 for r in user_rows if is_flag_active(r["is_premium"], r["premium_until"], ts))
    blocked_users = sum(1 for r in user_rows if int(r["is_blocked"] or 0) == 1)
    admin_users = sum(1 for r in user_rows if int(r["is_admin"] or 0) == 1)

    async with db.execute("SELECT COUNT(*) AS cnt FROM households") as cur:
        total_households = int((await cur.fetchone())["cnt"])

    async with db.execute(
        "SELECT COUNT(*) AS cnt FROM ai_usage_logs WHERE month_key = ? AND status = 'SUCCESS'",
        (mkey,),
    ) as cur:
        ai_requests = int((await cur.fetchone())["cnt"])

    async with db.execute(
        "SELECT COUNT(*) AS cnt, COALESCE(SUM(size_bytes), 0) AS total_bytes FROM stored_files"
    ) as cur:
        files_row = await cur.fetchone()
        stored_files_count = int(files_row["cnt"])
        stored_files_bytes = int(files_row["total_bytes"])

    async with db.execute(
        "SELECT COUNT(*) AS cnt FROM support_tickets WHERE status IN ('OPEN', 'IN_PROGRESS')"
    ) as cur:
        open_tickets = int((await cur.fetchone())["cnt"])

    return AdminStatsResponse(
        totalUsers=total_users,
        activePremiumUsers=active_premium,
        blockedUsers=blocked_users,
        adminUsers=admin_users,
        totalHouseholds=total_households,
        aiRequestsThisMonth=ai_requests,
        storedFilesCount=stored_files_count,
        storedFilesBytes=stored_files_bytes,
        openSupportTickets=open_tickets,
    )


@router.post("/premium/grant", response_model=AdminUserItem)
async def admin_grant_premium(
    body: AdminGrantPremiumRequest,
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    updated = await grant_premium_for_email(
        db,
        body.email,
        days=body.days,
        lifetime=body.lifetime,
        ai_quota=body.aiQuota,
    )
    ts = now_ms()
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.post("/premium/revoke", response_model=AdminUserItem)
async def admin_revoke_premium(
    body: AdminRevokePremiumRequest,
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    updated = await revoke_premium_for_email(db, body.email)
    ts = now_ms()
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.post("/premium/extend", response_model=AdminUserItem)
async def admin_extend_premium(
    body: AdminExtendPremiumRequest,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    updated = await extend_premium_for_email(
        db,
        body.email,
        days=body.days,
        reason=body.reason,
        actor_user_id=actor["id"] if actor is not None else None,
    )
    ts = now_ms()
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.get("/users", response_model=AdminUsersResponse)
async def admin_list_users(
    q: str | None = Query(default=None, max_length=128),
    filter_by: str | None = Query(default=None, alias="filter", max_length=32),
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUsersResponse:
    ts = now_ms()
    mkey = month_key_utc(ts)
    async with db.execute(
        """
        SELECT u.id, u.email, u.display_name, u.household_id,
               h.name AS household_name, h.owner_user_id AS household_owner_id,
               u.is_premium, u.premium_until, u.ai_quota_limit,
               u.is_admin, u.is_blocked, u.blocked_reason,
               u.created_at,
               COALESCE((
                   SELECT COUNT(*) FROM ai_usage_logs l
                   WHERE l.user_id = u.id AND l.month_key = ? AND l.status = 'SUCCESS'
               ), 0) AS used_month
        FROM users u
        LEFT JOIN households h ON h.id = u.household_id
        ORDER BY u.created_at DESC
        """,
        (mkey,),
    ) as cur:
        rows = await cur.fetchall()

    search = (q or "").strip().lower()
    flt = (filter_by or "all").strip().lower()

    users: list[AdminUserItem] = []
    for r in rows:
        is_prem_active = is_flag_active(r["is_premium"], r["premium_until"], ts)
        is_adm = bool(r["is_admin"] or 0)
        is_blk = bool(r["is_blocked"] or 0)

        if flt == "premium" and not is_prem_active:
            continue
        if flt == "free" and is_prem_active:
            continue
        if flt == "blocked" and not is_blk:
            continue
        if flt == "admin" and not is_adm:
            continue

        if search:
            hay = f"{r['id']} {r['email']} {r['display_name']} {r['household_name'] or ''}".lower()
            if search not in hay:
                continue

        users.append(
            AdminUserItem(
                id=r["id"],
                email=r["email"],
                displayName=r["display_name"],
                householdId=r["household_id"],
                householdName=r["household_name"],
                isHouseholdOwner=(r["household_owner_id"] == r["id"]) if r["household_owner_id"] else False,
                isPremium=bool(r["is_premium"]),
                premiumUntil=r["premium_until"],
                isPremiumActive=is_prem_active,
                isAdmin=is_adm,
                isBlocked=is_blk,
                blockedReason=r["blocked_reason"],
                aiQuotaLimit=int(r["ai_quota_limit"]),
                aiQuotaUsedThisMonth=int(r["used_month"]),
                createdAt=r["created_at"],
            )
        )
    return AdminUsersResponse(users=users)


@router.post("/users/{user_id}/block", response_model=AdminUserItem)
async def admin_block_user(
    user_id: str,
    body: AdminBlockUserRequest,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    if actor is not None and actor["id"] == user_id and body.blocked:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "CANNOT_BLOCK_SELF",
            "Нельзя заблокировать собственный аккаунт администратора",
        )
    await _fetch_user_or_404(db, user_id)
    ts = now_ms()
    reason = (body.reason or "").strip() if body.blocked else None
    if reason == "":
        reason = None

    async with db_transaction(db):
        await db.execute(
            """
            UPDATE users
            SET is_blocked = ?,
                blocked_reason = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (1 if body.blocked else 0, reason, ts, user_id),
        )
        if body.blocked:
            await _revoke_all_user_sessions(db, user_id, ts)

    updated = await _fetch_user_or_404(db, user_id)
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.post("/users/{user_id}/password", response_model=dict)
async def admin_set_user_password(
    user_id: str,
    body: AdminSetPasswordRequest,
    db: aiosqlite.Connection = Depends(get_db),
) -> dict[str, str]:
    await _fetch_user_or_404(db, user_id)
    pw_hash = await hash_password_async(body.newPassword)
    ts = now_ms()
    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?",
            (pw_hash, ts, user_id),
        )
        await _revoke_all_user_sessions(db, user_id, ts)
    return {"status": "ok"}


@router.post("/users/{user_id}/quota", response_model=AdminUserItem)
async def admin_set_user_quota(
    user_id: str,
    body: AdminSetQuotaRequest,
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    await _fetch_user_or_404(db, user_id)
    ts = now_ms()
    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET ai_quota_limit = ?, updated_at = ? WHERE id = ?",
            (int(body.aiQuota), ts, user_id),
        )
    updated = await _fetch_user_or_404(db, user_id)
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.post("/users/{user_id}/admin", response_model=AdminUserItem)
async def admin_set_user_admin(
    user_id: str,
    body: AdminSetAdminRequest,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUserItem:
    if actor is not None and actor["id"] == user_id and not body.isAdmin:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "CANNOT_DEMOTE_SELF",
            "Нельзя снять права администратора с самого себя",
        )
    await _fetch_user_or_404(db, user_id)
    ts = now_ms()
    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET is_admin = ?, updated_at = ? WHERE id = ?",
            (1 if body.isAdmin else 0, ts, user_id),
        )
    updated = await _fetch_user_or_404(db, user_id)
    return await _to_admin_item(db, updated, ts, month_key_utc(ts))


@router.post("/users/{user_id}/sessions/revoke", response_model=dict)
async def admin_revoke_user_sessions(
    user_id: str,
    db: aiosqlite.Connection = Depends(get_db),
) -> dict[str, str]:
    await _fetch_user_or_404(db, user_id)
    ts = now_ms()
    async with db_transaction(db):
        await _revoke_all_user_sessions(db, user_id, ts)
    return {"status": "ok"}


@router.post("/users/{user_id}/impersonate", response_model=AuthTokensResponse)
async def admin_impersonate_user(
    user_id: str,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    target = await _fetch_user_or_404(db, user_id)
    if int(target.get("is_blocked") or 0) == 1:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "USER_BLOCKED",
            "Нельзя войти в заблокированный аккаунт. Сначала разблокируйте пользователя.",
        )
    async with db_transaction(db):
        access, refresh = await _issue_token_pair(db, target, settings)
    profile = await build_user_profile(db, target, include_household=True, settings=settings)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.delete("/users/{user_id}", response_model=dict)
async def admin_delete_user(
    user_id: str,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, str]:
    if actor is not None and actor["id"] == user_id:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "CANNOT_DELETE_SELF",
            "Нельзя удалить собственный аккаунт администратора",
        )
    target = await _fetch_user_or_404(db, user_id)
    household_id = target["household_id"]
    avatar_file_id = target.get("avatar_file_id")
    delete_household_uploads = False

    async with db_transaction(db):
        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (household_id,),
        ) as cur:
            hh_row = await cur.fetchone()

        async with db.execute(
            "SELECT id FROM users WHERE household_id = ? AND id != ? ORDER BY created_at ASC",
            (household_id, user_id),
        ) as cur:
            other_members = await cur.fetchall()

        if other_members:
            next_owner_id = other_members[0]["id"]
            if hh_row is not None and hh_row["owner_user_id"] == user_id:
                await db.execute(
                    "UPDATE households SET owner_user_id = ? WHERE id = ?",
                    (next_owner_id, household_id),
                )
            await db.execute(
                "UPDATE sync_records SET updated_by_user_id = ? WHERE updated_by_user_id = ?",
                (next_owner_id, user_id),
            )
            await db.execute(
                "UPDATE stored_files SET uploaded_by_user_id = ? WHERE uploaded_by_user_id = ?",
                (next_owner_id, user_id),
            )
            await db.execute(
                "DELETE FROM household_invites WHERE created_by_user_id = ?",
                (user_id,),
            )
            await db.execute("DELETE FROM users WHERE id = ?", (user_id,))
        else:
            await db.execute("DELETE FROM sync_records WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM stored_files WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM household_invites WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM ai_usage_logs WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM users WHERE id = ?", (user_id,))
            await db.execute("DELETE FROM households WHERE id = ?", (household_id,))
            delete_household_uploads = True

    await asyncio.to_thread(_remove_avatar_file, settings, avatar_file_id)
    if delete_household_uploads:
        hh_dir = (settings.uploads_path / household_id).resolve()
        if hh_dir.is_relative_to(settings.uploads_path.resolve()) and hh_dir.is_dir():
            await asyncio.to_thread(shutil.rmtree, hh_dir, ignore_errors=True)

    return {"status": "ok"}


@router.get("/support/tickets", response_model=SupportTicketsListResponse)
async def admin_list_support_tickets(
    ticket_status: str | None = Query(default=None, alias="status", max_length=32),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketsListResponse:
    ts = now_ms()
    flt = (ticket_status or "all").strip().upper()
    params: list[Any] = []
    where = ""
    if flt == "ACTIVE":
        where = "WHERE t.status IN ('OPEN', 'IN_PROGRESS')"
    elif flt in ("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"):
        where = "WHERE t.status = ?"
        params.append(flt)

    async with db.execute(
        f"""
        SELECT t.*, u.email AS user_email, u.display_name AS user_display_name,
               u.is_premium AS user_is_premium, u.premium_until AS user_premium_until
        FROM support_tickets t
        LEFT JOIN users u ON u.id = t.user_id
        {where}
        ORDER BY
            CASE t.status
                WHEN 'OPEN' THEN 0
                WHEN 'IN_PROGRESS' THEN 1
                WHEN 'RESOLVED' THEN 2
                ELSE 3
            END,
            t.updated_at DESC
        LIMIT 200
        """,
        tuple(params),
    ) as cur:
        rows = await cur.fetchall()

    return SupportTicketsListResponse(
        tickets=[_row_to_ticket_summary(r, ts) for r in rows]
    )


@router.get("/support/tickets/{ticket_id}", response_model=SupportTicketDetailDto)
async def admin_get_support_ticket(
    ticket_id: str,
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    return await fetch_ticket_detail(db, ticket_id)


@router.post("/support/tickets/{ticket_id}/reply", response_model=SupportTicketDetailDto)
async def admin_reply_support_ticket(
    ticket_id: str,
    body: AdminSupportReplyRequest,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    import uuid as _uuid

    existing = await fetch_ticket_detail(db, ticket_id)
    ts = now_ms()
    new_status = body.status or ("IN_PROGRESS" if existing.status == "OPEN" else existing.status)
    resolved_at = ts if new_status in ("RESOLVED", "CLOSED") else None
    resolved_by = actor["id"] if (actor is not None and resolved_at is not None) else None
    preview = _preview(body.body)

    async with db_transaction(db):
        await db.execute(
            """
            INSERT INTO support_messages (id, ticket_id, sender_role, sender_user_id, body, created_at)
            VALUES (?, ?, 'ADMIN', ?, ?, ?)
            """,
            (str(_uuid.uuid4()), ticket_id, actor["id"] if actor is not None else None, body.body, ts),
        )
        await db.execute(
            """
            UPDATE support_tickets
            SET status = ?,
                last_message_preview = ?,
                updated_at = ?,
                resolved_at = COALESCE(?, resolved_at),
                resolved_by_user_id = COALESCE(?, resolved_by_user_id)
            WHERE id = ?
            """,
            (new_status, preview, ts, resolved_at, resolved_by, ticket_id),
        )

    return await fetch_ticket_detail(db, ticket_id)


@router.post("/support/tickets/{ticket_id}/status", response_model=SupportTicketDetailDto)
async def admin_set_support_ticket_status(
    ticket_id: str,
    body: AdminSupportStatusRequest,
    actor: dict[str, Any] | None = Depends(require_admin_access),
    db: aiosqlite.Connection = Depends(get_db),
) -> SupportTicketDetailDto:
    await fetch_ticket_detail(db, ticket_id)
    ts = now_ms()
    resolved_at = ts if body.status in ("RESOLVED", "CLOSED") else None
    resolved_by = actor["id"] if (actor is not None and resolved_at is not None) else None

    async with db_transaction(db):
        await db.execute(
            """
            UPDATE support_tickets
            SET status = ?,
                updated_at = ?,
                resolved_at = ?,
                resolved_by_user_id = ?
            WHERE id = ?
            """,
            (body.status, ts, resolved_at, resolved_by, ticket_id),
        )

    return await fetch_ticket_detail(db, ticket_id)
