from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Literal

import aiosqlite
from fastapi import Depends, status

from app.config import Settings, get_settings
from app.db import db_transaction, get_db
from app.entitlements import hash_trial_email, sign_entitlements_token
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
    max_household_members: int = 2
    ai_trial_limit: int = 3
    ai_trial_used: int = 0
    ai_trial_remaining: int = 3
    household_cooldown_until: int | None = None
    entitlements_token: str | None = None

    @property
    def can_use_ai_trial(self) -> bool:
        return (not self.is_premium_active) and self.ai_trial_remaining > 0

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
            tier="PREMIUM" if self.is_premium_active else "FREE",
            syncEnabled=self.is_premium_active,
            filesEnabled=self.is_premium_active,
            familyEnabled=self.is_premium_active,
            maxHouseholdMembers=self.max_household_members,
            aiTrialLimit=self.ai_trial_limit,
            aiTrialUsed=self.ai_trial_used,
            aiTrialRemaining=self.ai_trial_remaining,
            aiMediaEnabled=self.is_premium_active,
            householdCooldownUntil=self.household_cooldown_until,
            entitlementsToken=self.entitlements_token,
        )


def _compute_cooldown_until(last_removed_at: int | None, cooldown_days: int, current_ms: int) -> int | None:
    if not last_removed_at or cooldown_days <= 0:
        return None
    until = int(last_removed_at) + cooldown_days * 86_400_000
    return until if until > current_ms else None


async def _get_trial_used(
    db: aiosqlite.Connection,
    email: str,
    settings: Settings,
) -> int:
    email_hash = hash_trial_email(email, settings)
    async with db.execute(
        "SELECT used_count FROM ai_trial_ledger WHERE email_hash = ?",
        (email_hash,),
    ) as cur:
        row = await cur.fetchone()
    return int(row["used_count"]) if row else 0


async def resolve_access_context(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    current_ms: int | None = None,
    settings: Settings | None = None,
    *,
    include_signed_token: bool = False,
) -> AccessContext:
    cfg = get_settings() if settings is None else settings
    ts = now_ms() if current_ms is None else current_ms
    pending_cutoff = ts - 15 * 60 * 1000
    mkey = month_key_utc(ts)

    own_active = is_flag_active(user["is_premium"], user["premium_until"], ts)
    inherited = False
    sponsor_row: dict[str, Any] | None = None
    hh_cooldown_until: int | None = None

    async with db.execute(
        "SELECT owner_user_id, last_member_removed_at FROM households WHERE id = ?",
        (user["household_id"],),
    ) as cur:
        hh_row = await cur.fetchone()
    if hh_row is not None:
        hh_cooldown_until = _compute_cooldown_until(
            hh_row["last_member_removed_at"],
            cfg.household_member_cooldown_days,
            ts,
        )

    # Symmetric family inheritance (max 2 members): if the user doesn't have personal Premium,
    # inherit from ANY household member with active Premium (prioritizing the owner).
    if not own_active:
        async with db.execute(
            """
            SELECT u.id, u.is_premium, u.premium_until, u.ai_quota_limit,
                   CASE WHEN h.owner_user_id = u.id THEN 0 ELSE 1 END AS priority
            FROM households h
            JOIN users u ON u.household_id = h.id
            WHERE h.id = ? AND u.id != ?
            ORDER BY priority ASC, u.created_at ASC
            """,
            (user["household_id"], user["id"]),
        ) as cur:
            candidates = await cur.fetchall()
        for row in candidates:
            if is_flag_active(row["is_premium"], row["premium_until"], ts):
                sponsor_row = dict(row)
                inherited = True
                break

    effective_active = own_active or inherited

    if own_active:
        quota_scope: Literal["USER", "HOUSEHOLD"] = "USER"
        quota_limit = max(0, int(user["ai_quota_limit"]))
        effective_until = user["premium_until"]
        # Count payer's own usage PLUS usage by non-premium household members inheriting
        # this payer's Premium so a 2-person family shares one quota pool instead of doubling it.
        async with db.execute(
            """
            SELECT COUNT(*) AS cnt
            FROM ai_usage_logs l
            LEFT JOIN users u ON u.id = l.user_id
            WHERE l.month_key = ?
              AND l.endpoint NOT LIKE '%_trial'
              AND (l.status = 'SUCCESS' OR (l.status = 'PENDING' AND l.created_at > ?))
              AND (
                l.user_id = ?
                OR (
                  l.household_id = ?
                  AND (
                    u.id IS NULL
                    OR u.is_premium = 0
                    OR (u.premium_until IS NOT NULL AND u.premium_until <= ?)
                  )
                )
              )
            """,
            (mkey, pending_cutoff, user["id"], user["household_id"], ts),
        ) as cur:
            row = await cur.fetchone()
            quota_used = int(row["cnt"]) if row else 0
    elif inherited and sponsor_row is not None:
        # Non-premium partner shares the paying partner's monthly AI quota pool.
        quota_scope = "HOUSEHOLD"
        quota_limit = max(0, int(sponsor_row["ai_quota_limit"]))
        effective_until = sponsor_row["premium_until"]
        async with db.execute(
            """
            SELECT COUNT(*) AS cnt
            FROM ai_usage_logs l
            LEFT JOIN users u ON u.id = l.user_id
            WHERE l.household_id = ? AND l.month_key = ?
              AND l.endpoint NOT LIKE '%_trial'
              AND (l.status = 'SUCCESS' OR (l.status = 'PENDING' AND l.created_at > ?))
              AND (
                l.user_id = ?
                OR u.id IS NULL
                OR u.is_premium = 0
                OR (u.premium_until IS NOT NULL AND u.premium_until <= ?)
              )
            """,
            (user["household_id"], mkey, pending_cutoff, sponsor_row["id"], ts),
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
              AND endpoint NOT LIKE '%_trial'
              AND (status = 'SUCCESS' OR (status = 'PENDING' AND created_at > ?))
            """,
            (user["id"], mkey, pending_cutoff),
        ) as cur:
            row = await cur.fetchone()
            quota_used = int(row["cnt"]) if row else 0

    quota_remaining = max(0, quota_limit - quota_used)

    trial_limit = max(0, int(cfg.free_ai_trial_limit))
    trial_used = await _get_trial_used(db, user["email"], cfg)
    trial_remaining = max(0, trial_limit - trial_used)

    entitlements_token: str | None = None
    if include_signed_token:
        ttl_ms = max(1, int(cfg.entitlements_token_ttl_hours)) * 3_600_000
        entitlements_token = sign_entitlements_token(
            {
                "uid": user["id"],
                "hh": user["household_id"],
                "tier": "PREMIUM" if effective_active else "FREE",
                "prem": effective_active,
                "own": own_active,
                "inh": inherited,
                "until": effective_until,
                "sync": effective_active,
                "files": effective_active,
                "family": effective_active,
                "aiMedia": effective_active,
                "trialLim": trial_limit,
                "trialRem": trial_remaining,
                "maxMem": cfg.max_household_members,
                "iat": ts,
                "exp": ts + ttl_ms,
            },
            cfg,
        )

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
        max_household_members=cfg.max_household_members,
        ai_trial_limit=trial_limit,
        ai_trial_used=trial_used,
        ai_trial_remaining=trial_remaining,
        household_cooldown_until=hh_cooldown_until,
        entitlements_token=entitlements_token,
    )


async def require_premium(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AccessContext:
    ctx = await resolve_access_context(db, user, settings=settings)
    if not ctx.is_premium_active:
        raise AppError(
            status.HTTP_403_FORBIDDEN,
            "PREMIUM_REQUIRED",
            "Функция доступна в Premium-подписке",
        )
    return ctx


async def require_ai_access(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AccessContext:
    """Allows active Premium users (full quota + media) or Free users with remaining text-only trial."""
    return await resolve_access_context(db, user, settings=settings)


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
               token_version, last_household_left_at, created_at, updated_at
        FROM users WHERE id = ?
        """,
        (row["id"],),
    ) as cur:
        updated = await cur.fetchone()
    return dict(updated)


async def extend_premium_for_email(
    db: aiosqlite.Connection,
    email: str,
    *,
    days: int,
    reason: str | None = None,
    actor_user_id: str | None = None,
) -> dict[str, Any]:
    import uuid as _uuid

    normalized = email.strip().lower()
    if days <= 0:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_DAYS",
            "Количество дней должно быть положительным",
        )
    async with db.execute(
        "SELECT id, email, is_premium, premium_until FROM users WHERE email = ?",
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
    prev_until = row["premium_until"]
    is_prem_flag = bool(row["is_premium"])
    # Preserve lifetime premium (is_premium=1 and premium_until is NULL)
    if is_prem_flag and prev_until is None:
        new_until: int | None = None
    else:
        base_ms = prev_until if (is_prem_flag and prev_until is not None and prev_until > ts) else ts
        new_until = base_ms + days * 86_400_000

    cleaned_reason = (reason or "").strip() or None
    async with db_transaction(db):
        await db.execute(
            """
            UPDATE users
            SET is_premium = 1,
                premium_until = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (new_until, ts, row["id"]),
        )
        await db.execute(
            """
            INSERT INTO premium_adjustments (
                id, user_id, actor_user_id, days_added, reason,
                previous_until, new_until, created_at
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                str(_uuid.uuid4()),
                row["id"],
                actor_user_id,
                int(days),
                cleaned_reason,
                prev_until,
                new_until,
                ts,
            ),
        )

    async with db.execute(
        """
        SELECT id, email, display_name, household_id, avatar_file_id, birth_date,
               is_premium, premium_until, ai_quota_limit,
               is_admin, is_blocked, blocked_reason,
               token_version, last_household_left_at, created_at, updated_at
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
               token_version, last_household_left_at, created_at, updated_at
        FROM users WHERE id = ?
        """,
        (row["id"],),
    ) as cur:
        updated = await cur.fetchone()
    return dict(updated)
