from __future__ import annotations

import uuid
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, status

from app.config import Settings, get_settings
from app.db import get_db
from app.errors import AppError
from app.premium import resolve_access_context
from app.schemas import (
    AuthTokensResponse,
    HouseholdMemberDto,
    HouseholdSummary,
    LoginRequest,
    LogoutRequest,
    RefreshRequest,
    RegisterRequest,
    UserProfile,
)
from app.security import (
    create_access_token,
    generate_refresh_token,
    get_current_user,
    hash_password,
    hash_token,
    verify_password,
)
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/auth", tags=["auth"])


async def build_household_summary(
    db: aiosqlite.Connection,
    household_id: str,
    current_ms: int | None = None,
) -> HouseholdSummary:
    ts = now_ms() if current_ms is None else current_ms
    async with db.execute(
        "SELECT id, name, owner_user_id FROM households WHERE id = ?",
        (household_id,),
    ) as cur:
        hh_row = await cur.fetchone()
    if hh_row is None:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "HOUSEHOLD_NOT_FOUND",
            "Домохозяйство не найдено",
        )

    async with db.execute(
        """
        SELECT id, display_name, email
        FROM users
        WHERE household_id = ?
        ORDER BY created_at ASC
        """,
        (household_id,),
    ) as cur:
        member_rows = await cur.fetchall()

    members = [
        HouseholdMemberDto(
            id=r["id"],
            displayName=r["display_name"],
            email=r["email"],
            isOwner=(r["id"] == hh_row["owner_user_id"]),
        )
        for r in member_rows
    ]

    async with db.execute(
        """
        SELECT code, expires_at
        FROM household_invites
        WHERE household_id = ?
          AND used_by_user_id IS NULL
          AND expires_at > ?
        ORDER BY expires_at DESC
        LIMIT 1
        """,
        (household_id, ts),
    ) as cur:
        invite_row = await cur.fetchone()

    return HouseholdSummary(
        id=hh_row["id"],
        name=hh_row["name"],
        ownerUserId=hh_row["owner_user_id"],
        members=members,
        activeInviteCode=invite_row["code"] if invite_row else None,
        activeInviteExpiresAt=invite_row["expires_at"] if invite_row else None,
    )


async def build_user_profile(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    *,
    include_household: bool = True,
) -> UserProfile:
    ts = now_ms()
    ctx = await resolve_access_context(db, user, current_ms=ts)
    prem = ctx.to_status_model()
    household = (
        await build_household_summary(db, user["household_id"], current_ms=ts)
        if include_household
        else None
    )
    return UserProfile(
        id=user["id"],
        email=user["email"],
        displayName=user["display_name"],
        householdId=user["household_id"],
        createdAt=user["created_at"],
        updatedAt=user["updated_at"],
        premiumStatus=prem,
        isPremium=prem.isPremium,
        premiumUntil=prem.premiumUntil,
        aiQuotaLimit=prem.aiQuotaLimit,
        aiQuotaUsedThisMonth=prem.aiQuotaUsedThisMonth,
        aiQuotaRemaining=prem.aiQuotaRemaining,
        household=household,
    )


async def _issue_token_pair(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    settings: Settings,
) -> tuple[str, str]:
    ts = now_ms()
    access = create_access_token(user["id"], user["email"], settings)
    refresh = generate_refresh_token()
    expires_at = ts + settings.refresh_token_days * 86_400_000
    await db.execute(
        """
        INSERT INTO refresh_tokens (token_hash, user_id, expires_at, revoked, created_at)
        VALUES (?, ?, ?, 0, ?)
        """,
        (hash_token(refresh), user["id"], expires_at, ts),
    )
    return access, refresh


@router.post("/register", response_model=AuthTokensResponse, status_code=status.HTTP_201_CREATED)
async def register(
    body: RegisterRequest,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    async with db.execute("SELECT 1 FROM users WHERE email = ?", (body.email,)) as cur:
        if await cur.fetchone() is not None:
            raise AppError(
                status.HTTP_409_CONFLICT,
                "EMAIL_ALREADY_EXISTS",
                "Пользователь с таким email уже зарегистрирован",
            )

    ts = now_ms()
    user_id = str(uuid.uuid4())
    household_id = str(uuid.uuid4())
    hh_name = (body.householdName or f"Семья {body.displayName}").strip()
    pw_hash = hash_password(body.password)

    await db.execute("BEGIN IMMEDIATE")
    try:
        await db.execute(
            """
            INSERT INTO households (id, name, owner_user_id, created_at)
            VALUES (?, ?, ?, ?)
            """,
            (household_id, hh_name, user_id, ts),
        )
        await db.execute(
            """
            INSERT INTO users (
                id, email, display_name, password_hash, household_id,
                is_premium, premium_until, ai_quota_limit, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, 0, NULL, ?, ?, ?)
            """,
            (
                user_id,
                body.email,
                body.displayName,
                pw_hash,
                household_id,
                settings.default_ai_monthly_quota,
                ts,
                ts,
            ),
        )
        user_row: dict[str, Any] = {
            "id": user_id,
            "email": body.email,
            "display_name": body.displayName,
            "household_id": household_id,
            "is_premium": 0,
            "premium_until": None,
            "ai_quota_limit": settings.default_ai_monthly_quota,
            "created_at": ts,
            "updated_at": ts,
        }
        access, refresh = await _issue_token_pair(db, user_row, settings)
        await db.execute("COMMIT")
    except aiosqlite.IntegrityError as exc:
        await db.execute("ROLLBACK")
        raise AppError(
            status.HTTP_409_CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Пользователь с таким email уже зарегистрирован",
        ) from exc
    except Exception:
        await db.execute("ROLLBACK")
        raise

    profile = await build_user_profile(db, user_row, include_household=True)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/login", response_model=AuthTokensResponse)
async def login(
    body: LoginRequest,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    async with db.execute(
        """
        SELECT id, email, display_name, password_hash, household_id,
               is_premium, premium_until, ai_quota_limit, created_at, updated_at
        FROM users
        WHERE email = ?
        """,
        (body.email,),
    ) as cur:
        row = await cur.fetchone()

    if row is None or not verify_password(body.password, row["password_hash"]):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Неверный email или пароль",
        )

    user_row = dict(row)
    user_row.pop("password_hash", None)

    await db.execute("BEGIN IMMEDIATE")
    try:
        access, refresh = await _issue_token_pair(db, user_row, settings)
        await db.execute("COMMIT")
    except Exception:
        await db.execute("ROLLBACK")
        raise

    profile = await build_user_profile(db, user_row, include_household=True)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/refresh", response_model=AuthTokensResponse)
async def refresh_tokens(
    body: RefreshRequest,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    token_h = hash_token(body.refreshToken)
    ts = now_ms()

    await db.execute("BEGIN IMMEDIATE")
    try:
        async with db.execute(
            """
            SELECT rt.token_hash, rt.user_id, rt.expires_at, rt.revoked,
                   u.id, u.email, u.display_name, u.household_id,
                   u.is_premium, u.premium_until, u.ai_quota_limit,
                   u.created_at, u.updated_at
            FROM refresh_tokens rt
            JOIN users u ON u.id = rt.user_id
            WHERE rt.token_hash = ?
            """,
            (token_h,),
        ) as cur:
            row = await cur.fetchone()

        if row is None:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_401_UNAUTHORIZED,
                "INVALID_REFRESH_TOKEN",
                "Refresh-токен не найден",
            )
        if int(row["revoked"]) == 1:
            await db.execute("ROLLBACK")
            raise AppError(
                status.HTTP_401_UNAUTHORIZED,
                "TOKEN_REVOKED",
                "Refresh-токен уже отозван или использован ранее",
            )
        if int(row["expires_at"]) <= ts:
            await db.execute(
                "UPDATE refresh_tokens SET revoked = 1 WHERE token_hash = ?",
                (token_h,),
            )
            await db.execute("COMMIT")
            raise AppError(
                status.HTTP_401_UNAUTHORIZED,
                "TOKEN_EXPIRED",
                "Срок действия refresh-токена истёк",
            )

        await db.execute(
            "UPDATE refresh_tokens SET revoked = 1 WHERE token_hash = ?",
            (token_h,),
        )
        user_row = {
            "id": row["id"],
            "email": row["email"],
            "display_name": row["display_name"],
            "household_id": row["household_id"],
            "is_premium": row["is_premium"],
            "premium_until": row["premium_until"],
            "ai_quota_limit": row["ai_quota_limit"],
            "created_at": row["created_at"],
            "updated_at": row["updated_at"],
        }
        access, refresh = await _issue_token_pair(db, user_row, settings)
        await db.execute("COMMIT")
    except AppError:
        raise
    except Exception:
        await db.execute("ROLLBACK")
        raise

    profile = await build_user_profile(db, user_row, include_household=True)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/logout")
async def logout(
    body: LogoutRequest,
    db: aiosqlite.Connection = Depends(get_db),
) -> dict[str, str]:
    token_h = hash_token(body.refreshToken)
    await db.execute(
        "UPDATE refresh_tokens SET revoked = 1 WHERE token_hash = ?",
        (token_h,),
    )
    await db.commit()
    return {"status": "ok"}


@router.get("/me", response_model=UserProfile)
async def get_me(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> UserProfile:
    return await build_user_profile(db, user, include_household=True)
