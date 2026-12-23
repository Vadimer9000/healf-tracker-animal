from __future__ import annotations

import aiosqlite
from fastapi import APIRouter, Depends

from app.db import get_db
from app.premium import grant_premium_for_email, is_flag_active, revoke_premium_for_email
from app.schemas import (
    AdminGrantPremiumRequest,
    AdminRevokePremiumRequest,
    AdminUserItem,
    AdminUsersResponse,
)
from app.security import verify_admin_token
from app.time_utils import month_key_utc, now_ms

router = APIRouter(
    prefix="/v1/admin",
    tags=["admin"],
    dependencies=[Depends(verify_admin_token)],
)


async def _to_admin_item(db: aiosqlite.Connection, user: dict, ts: int, mkey: str) -> AdminUserItem:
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
    return AdminUserItem(
        id=user["id"],
        email=user["email"],
        displayName=user["display_name"],
        householdId=user["household_id"],
        isPremium=bool(user["is_premium"]),
        premiumUntil=user["premium_until"],
        isPremiumActive=is_flag_active(user["is_premium"], user["premium_until"], ts),
        aiQuotaLimit=int(user["ai_quota_limit"]),
        aiQuotaUsedThisMonth=used,
        createdAt=user["created_at"],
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


@router.get("/users", response_model=AdminUsersResponse)
async def admin_list_users(
    db: aiosqlite.Connection = Depends(get_db),
) -> AdminUsersResponse:
    ts = now_ms()
    mkey = month_key_utc(ts)
    async with db.execute(
        """
        SELECT u.id, u.email, u.display_name, u.household_id,
               u.is_premium, u.premium_until, u.ai_quota_limit, u.created_at,
               COALESCE((
                   SELECT COUNT(*) FROM ai_usage_logs l
                   WHERE l.user_id = u.id AND l.month_key = ? AND l.status = 'SUCCESS'
               ), 0) AS used_month
        FROM users u
        ORDER BY u.created_at ASC
        """,
        (mkey,),
    ) as cur:
        rows = await cur.fetchall()

    users = [
        AdminUserItem(
            id=r["id"],
            email=r["email"],
            displayName=r["display_name"],
            householdId=r["household_id"],
            isPremium=bool(r["is_premium"]),
            premiumUntil=r["premium_until"],
            isPremiumActive=is_flag_active(r["is_premium"], r["premium_until"], ts),
            aiQuotaLimit=int(r["ai_quota_limit"]),
            aiQuotaUsedThisMonth=int(r["used_month"]),
            createdAt=r["created_at"],
        )
        for r in rows
    ]
    return AdminUsersResponse(users=users)
