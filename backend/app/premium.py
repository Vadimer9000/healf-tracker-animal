from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Literal

import aiosqlite
from fastapi import Depends, status

from app.db import db_transaction, get_db
from app.errors import AppError
from app.schemas import PremiumStatus
from app.security import get_current_user
from app.time_utils import month_key_utc, now_ms


def is_flag_active(is_premium: int | bool, premium_until: int | None, current_ms: int) -> bool:
    if not bool(is_premium):
        return False
    if premium_until is None:
        return True
    return premium_until > current_ms


@dataclass(frozen=True)
class AccessContext:
    user: dict[str, Any]
    is_premium_active: bool
    has_own_premium: bool
    inherited_from_owner: bool
    effective_premium_until: int | None
    quota_limit: int
    quota_used: int
    quota_remaining: int
    quota_scope: Literal["USER", "HOUSEHOLD"]
    month_key: str

    def to_status_model(self) -> PremiumStatus:
        return PremiumStatus(
            isPremium=self.is_premium_active,
            hasOwnPremium=self.has_own_premium,
            inheritedFromHouseholdOwner=self.inherited_from_owner,
            premiumUntil=self.effective_premium_until,
            aiQuotaLimit=self.quota_limit,
            aiQuotaUsedThisMonth=self.quota_used,
            aiQuotaRemaining=self.quota_remaining,
            quotaScope=self.quota_scope,
        )


async def resolve_access_context(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    current_ms: int | None = None,
) -> AccessContext:
    ts = now_ms() if current_ms is None else current_ms
    pending_cutoff = ts - 15 * 60 * 1000
    mkey = month_key_utc(ts)

    own_active = is_flag_active(user["is_premium"], user["premium_until"], ts)
    inherited = False
    owner_row: dict[str, Any] | None = None

    if not own_active:
        async with db.execute(
            """
            SELECT u.id, u.is_premium, u.premium_until, u.ai_quota_limit
            FROM households h
            JOIN users u ON u.id = h.owner_user_id
            WHERE h.id = ?
            """,
            (user["household_id"],),
        ) as cur:
            row = await cur.fetchone()
            if row is not None:
                owner_row = dict(row)
                if is_flag_active(owner_row["is_premium"], owner_row["premium_until"], ts):
                    inherited = True

    effective_active = own_active or inherited

    if own_active:
        quota_scope: Literal["USER", "HOUSEHOLD"] = "USER"
        quota_limit = max(0, int(user["ai_quota_limit"]))
        effective_until = user["premium_until"]
        # Count owner's own usage PLUS usage by household members inheriting owner's Premium
        # so family members and owner cannot double-spend the same quota pool.
        async with db.execute(
            """
            SELECT COUNT(*) AS cnt
            FROM ai_usage_logs l
            LEFT JOIN users u ON u.id = l.user_id
            WHERE l.month_key = ?
              AND (l.status = 'SUCCESS' OR (l.status = 'PENDING' AND l.created_at > ?))
              AND (
                l.user_id = ?
                OR (
                  l.household_id = ?
                  AND EXISTS (
                    SELECT 1 FROM households h WHERE h.id = ? AND h.owner_user_id = ?
                  )
                  AND (
                    u.id IS NULL
                    OR u.is_premium = 0
                    OR (u.premium_until IS NOT NULL AND u.premium_until <= ?)
                  )
                )
              )
            """,
            (mkey, pending_cutoff, user["id"], user["household_id"], user["household_id"], user["id"], ts),
        ) as cur:
            row = await cur.fetchone()
            quota_used = int(row["cnt"]) if row else 0
    elif inherited and owner_row is not None:
        # Family members without personal Premium share the owner's monthly AI quota
        # to prevent multiplying free quotas by inviting extra accounts.
        quota_scope = "HOUSEHOLD"
        quota_limit = max(0, int(owner_row["ai_quota_limit"]))
        effective_until = owner_row["premium_until"]
        async with db.execute(
            """
            SELECT COUNT(*) AS cnt
            FROM ai_usage_logs l
            LEFT JOIN users u ON u.id = l.user_id
            WHERE l.household_id = ? AND l.month_key = ?
              AND (l.status = 'SUCCESS' OR (l.status = 'PENDING' AND l.created_at > ?))
              AND (
                l.user_id = ?
                OR u.id IS NULL
                OR u.is_premium = 0
                OR (u.premium_until IS NOT NULL AND u.premium_until <= ?)
              )
            """,
            (user["household_id"], mkey, pending_cutoff, owner_row["id"], ts),
        ) as cur:
            row = await cur.fetchone()
            quota_used = int(row["cnt"]) if row else 0
    else:
        quota_scope = "USER"
        quota_limit = max(0, int(user["ai_quota_limit"]))
        effective_until = user["premium_until"]
        async with db.execute(
            """
            SELECT COUNT(*) AS cnt
            FROM ai_usage_logs
            WHERE user_id = ? AND month_key = ?
              AND (status = 'SUCCESS' OR (status = 'PENDING' AND created_at > ?))
            """,
            (user["id"], mkey, pending_cutoff),
        ) as cur:
            row = await cur.fetchone()
            quota_used = int(row["cnt"]) if row else 0

    quota_remaining = max(0, quota_limit - quota_used)

    return AccessContext(
        user=user,
        is_premium_active=effective_active,
        has_own_premium=own_active,
        inherited_from_owner=inherited,
        effective_premium_until=effective_until,
        quota_limit=quota_limit,
        quota_used=quota_used,
        quota_remaining=quota_remaining,
        quota_scope=quota_scope,
        month_key=mkey,
    )


async def require_premium(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> AccessContext:
    ctx = await resolve_access_context(db, user)
    if not ctx.is_premium_active:
        raise AppError(
            status.HTTP_403_FORBIDDEN,
            "PREMIUM_REQUIRED",
            "Функция доступна в Premium-подписке",
        )
    return ctx


async def grant_premium_for_email(
    db: aiosqlite.Connection,
    email: str,
    *,
    days: int | None = None,
    lifetime: bool = False,
    ai_quota: int | None = None,
) -> dict[str, Any]:
    normalized = email.strip().lower()
    async with db.execute(
        "SELECT id, email, ai_quota_limit, premium_until, is_premium FROM users WHERE email = ?",
        (normalized,),
    ) as cur:
        row = await cur.fetchone()
    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "USER_NOT_FOUND",
            f"Пользователь {normalized} не найден",
        )

    ts = now_ms()
    if lifetime:
        premium_until: int | None = None
    elif days is not None:
        if days <= 0:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "INVALID_DAYS",
                "Количество дней должно быть положительным",
            )
        premium_until = ts + days * 86_400_000
    else:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_GRANT_ARGS",
            "Укажите days или lifetime=true",
        )

    new_quota = int(row["ai_quota_limit"]) if ai_quota is None else max(0, int(ai_quota))

    async with db_transaction(db):
        await db.execute(
            """
            UPDATE users
            SET is_premium = 1,
                premium_until = ?,
                ai_quota_limit = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (premium_until, new_quota, ts, row["id"]),
        )

    async with db.execute(
        """
        SELECT id, email, display_name, household_id, avatar_file_id, birth_date,
               is_premium, premium_until, ai_quota_limit,
               is_admin, is_blocked, blocked_reason,
               token_version, created_at, updated_at
        FROM users WHERE id = ?
        """,
        (row["id"],),
    ) as cur:
        updated = await cur.fetchone()
    return dict(updated)


async def revoke_premium_for_email(db: aiosqlite.Connection, email: str) -> dict[str, Any]:
    normalized = email.strip().lower()
    async with db.execute("SELECT id FROM users WHERE email = ?", (normalized,)) as cur:
        row = await cur.fetchone()
    if row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "USER_NOT_FOUND",
            f"Пользователь {normalized} не найден",
        )

    ts = now_ms()
    async with db_transaction(db):
        await db.execute(
            """
            UPDATE users
            SET is_premium = 0,
                premium_until = NULL,
                updated_at = ?
            WHERE id = ?
            """,
            (ts, row["id"]),
        )

    async with db.execute(
        """
        SELECT id, email, display_name, household_id, avatar_file_id, birth_date,
               is_premium, premium_until, ai_quota_limit,
               is_admin, is_blocked, blocked_reason,
               token_version, created_at, updated_at
        FROM users WHERE id = ?
        """,
        (row["id"],),
    ) as cur:
        updated = await cur.fetchone()
    return dict(updated)
