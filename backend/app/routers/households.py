from __future__ import annotations

import uuid
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, status

from app.config import INVITE_TTL_MS
from app.db import get_db
from app.errors import AppError
from app.premium import AccessContext, require_premium
from app.routers.auth import build_household_summary
from app.schemas import HouseholdInviteResponse, HouseholdJoinRequest, HouseholdSummary
from app.security import generate_invite_code, get_current_user
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/households", tags=["households"])


@router.get("/current", response_model=HouseholdSummary)
async def get_current_household(
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
) -> HouseholdSummary:
    return await build_household_summary(db, ctx.user["household_id"])


@router.post("/invite", response_model=HouseholdInviteResponse, status_code=status.HTTP_201_CREATED)
async def create_invite(
    ctx: AccessContext = Depends(require_premium),
    db: aiosqlite.Connection = Depends(get_db),
) -> HouseholdInviteResponse:
    ts = now_ms()
    expires_at = ts + INVITE_TTL_MS
    household_id = ctx.user["household_id"]
    user_id = ctx.user["id"]

    for _ in range(10):
        code = generate_invite_code()
        try:
            await db.execute(
                """
                INSERT INTO household_invites (
                    code, household_id, created_by_user_id, expires_at, used_by_user_id, used_at
                )
                VALUES (?, ?, ?, ?, NULL, NULL)
                """,
                (code, household_id, user_id, expires_at),
            )
            await db.commit()
            return HouseholdInviteResponse(
                code=code,
                householdId=household_id,
                expiresAt=expires_at,
            )
        except aiosqlite.IntegrityError:
            continue

    raise AppError(
        status.HTTP_500_INTERNAL_SERVER_ERROR,
        "INVITE_GENERATION_FAILED",
        "Не удалось сгенерировать уникальный код приглашения",
    )


@router.post("/join", response_model=HouseholdSummary)
async def join_household(
    body: HouseholdJoinRequest,
    user: dict = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> HouseholdSummary:
    """Join a household using a 6-character invite code.

    Note: A user without personal Premium CAN join a Premium household via a valid invite
    so family members can immediately collaborate once invited by a Premium owner.
    """
    ts = now_ms()
    code = body.code

    await db.execute("BEGIN IMMEDIATE")
    try:
        async with db.execute(
            """
            SELECT i.code, i.household_id, i.expires_at, i.used_by_user_id,
                   h.owner_user_id,
                   owner.is_premium AS owner_is_premium,
                   owner.premium_until AS owner_premium_until
            FROM household_invites i
            JOIN households h ON h.id = i.household_id
            JOIN users owner ON owner.id = h.owner_user_id
            WHERE i.code = ?
            """,
            (code,),
        ) as cur:
            invite = await cur.fetchone()

        if invite is None:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_404_NOT_FOUND,
                "INVITE_NOT_FOUND",
                "Код приглашения не найден",
            )
        if invite["used_by_user_id"] is not None:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_409_CONFLICT,
                "INVITE_ALREADY_USED",
                "Код приглашения уже был использован",
            )
        if int(invite["expires_at"]) <= ts:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_410_GONE,
                "INVITE_EXPIRED",
                "Срок действия кода приглашения истёк",
            )

        target_hh_id = invite["household_id"]
        owner_active = bool(invite["owner_is_premium"]) and (
            invite["owner_premium_until"] is None or int(invite["owner_premium_until"]) > ts
        )
        user_own_active = bool(user["is_premium"]) and (
            user["premium_until"] is None or int(user["premium_until"]) > ts
        )
        if not (owner_active or user_own_active):
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_403_FORBIDDEN,
                "PREMIUM_REQUIRED",
                "Функция доступна в Premium-подписке",
            )

        if target_hh_id == user["household_id"]:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "ALREADY_IN_HOUSEHOLD",
                "Вы уже состоите в этом домохозяйстве",
            )

        # Prevent owner from abandoning another non-empty household
        current_hh_id = user["household_id"]
        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (current_hh_id,),
        ) as cur:
            cur_hh = await cur.fetchone()
        if cur_hh is not None and cur_hh["owner_user_id"] == user["id"]:
            async with db.execute(
                "SELECT COUNT(*) AS cnt FROM users WHERE household_id = ?",
                (current_hh_id,),
            ) as cur:
                cnt_row = await cur.fetchone()
            if cnt_row is not None and int(cnt_row["cnt"]) > 1:
                await db.execute("ROLLBACK")
                raise AppError(
                    status.HTTP_400_BAD_REQUEST,
                    "OWNER_CANNOT_LEAVE",
                    "Нельзя покинуть домохозяйство с другими участниками",
                )

        await db.execute(
            "UPDATE users SET household_id = ?, updated_at = ? WHERE id = ?",
            (target_hh_id, ts, user["id"]),
        )
        await db.execute(
            "UPDATE household_invites SET used_by_user_id = ?, used_at = ? WHERE code = ?",
            (user["id"], ts, code),
        )
        await db.execute("COMMIT")
    except AppError:
        raise
    except Exception:
        await db.execute("ROLLBACK")
        raise

    return await build_household_summary(db, target_hh_id, current_ms=ts)


@router.post("/leave", response_model=HouseholdSummary)
async def leave_household(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> HouseholdSummary:
    current_hh_id = user["household_id"]
    ts = now_ms()

    await db.execute("BEGIN IMMEDIATE")
    try:
        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (current_hh_id,),
        ) as cur:
            cur_hh = await cur.fetchone()

        if cur_hh is None:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_404_NOT_FOUND,
                "HOUSEHOLD_NOT_FOUND",
                "Домохозяйство не найдено",
            )

        async with db.execute(
            "SELECT COUNT(*) AS cnt FROM users WHERE household_id = ?",
            (current_hh_id,),
        ) as cur:
            cnt_row = await cur.fetchone()
        member_count = int(cnt_row["cnt"]) if cnt_row else 1

        if cur_hh["owner_user_id"] == user["id"] and member_count > 1:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "OWNER_CANNOT_LEAVE",
                "Владелец не может покинуть домохозяйство, пока в нём есть другие участники",
            )
        if member_count <= 1:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "ALREADY_PERSONAL_HOUSEHOLD",
                "Вы уже находитесь в личном домохозяйстве",
            )

        new_hh_id = str(uuid.uuid4())
        new_hh_name = f"Семья {user['display_name']}"
        await db.execute(
            """
            INSERT INTO households (id, name, owner_user_id, created_at)
            VALUES (?, ?, ?, ?)
            """,
            (new_hh_id, new_hh_name, user["id"], ts),
        )
        await db.execute(
            "UPDATE users SET household_id = ?, updated_at = ? WHERE id = ?",
            (new_hh_id, ts, user["id"]),
        )
        await db.execute("COMMIT")
    except AppError:
        raise
    except Exception:
        await db.execute("ROLLBACK")
        raise

    return await build_household_summary(db, new_hh_id, current_ms=ts)
