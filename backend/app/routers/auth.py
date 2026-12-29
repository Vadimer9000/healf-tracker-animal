from __future__ import annotations

import asyncio
import hashlib
import hmac
import secrets
import shutil
import uuid
from pathlib import Path
from typing import Any

import aiosqlite
from fastapi import APIRouter, Depends, File, Request, Response, UploadFile, status
from fastapi.responses import FileResponse

from app.config import Settings, get_settings
from app.db import db_transaction, get_db
from app.email_service import send_password_reset_email
from app.entitlements import get_public_key_info
from app.errors import AppError
from app.premium import resolve_access_context
from app.schemas import (
    AuthTokensResponse,
    ChangeEmailRequest,
    ChangePasswordRequest,
    DeleteAccountRequest,
    EntitlementsPublicKeyResponse,
    ForgotPasswordRequest,
    HouseholdMemberDto,
    HouseholdSummary,
    LoginRequest,
    LogoutRequest,
    RefreshRequest,
    RegisterRequest,
    ResetPasswordRequest,
    UpdateProfileRequest,
    UserProfile,
)
from app.security import (
    SlidingRateLimiter,
    create_access_token,
    generate_refresh_token,
    get_client_ip,
    get_current_user,
    hash_password_async,
    hash_token,
    verify_password_async,
)
from app.time_utils import now_ms

router = APIRouter(prefix="/v1/auth", tags=["auth"])
_auth_limiter = SlidingRateLimiter()


def _client_key(request: Request, suffix: str = "") -> str:
    ip = get_client_ip(request)
    return f"{ip}:{suffix}" if suffix else ip

AVATAR_MIME_EXTENSIONS: dict[str, str] = {
    "image/jpeg": ".jpg",
    "image/png": ".png",
    "image/webp": ".webp",
}
AVATAR_MAX_BYTES = 5 * 1024 * 1024
AVATAR_SUBDIR = "avatars"


def _avatars_root(settings: Settings) -> Path:
    root = (settings.uploads_path / AVATAR_SUBDIR).resolve()
    root.mkdir(parents=True, exist_ok=True)
    return root


def _detect_image_magic(data: bytes, mime_type: str) -> bool:
    if mime_type == "image/jpeg":
        return data.startswith(b"\xff\xd8\xff")
    if mime_type == "image/png":
        return data.startswith(b"\x89PNG\r\n\x1a\n")
    if mime_type == "image/webp":
        return len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP"
    return False


def _remove_avatar_file(settings: Settings, avatar_file_id: str | None) -> None:
    if not avatar_file_id:
        return
    # avatar_file_id is strictly "<uuid>.<ext>" basename
    safe_name = Path(avatar_file_id).name
    if not safe_name or safe_name != avatar_file_id:
        return
    root = _avatars_root(settings)
    candidate = (root / safe_name).resolve()
    if candidate.is_relative_to(root) and candidate.is_file():
        candidate.unlink(missing_ok=True)


def _generate_reset_code() -> str:
    return f"{secrets.randbelow(1_000_000):06d}"


async def build_household_summary(
    db: aiosqlite.Connection,
    household_id: str,
    current_ms: int | None = None,
    settings: Settings | None = None,
) -> HouseholdSummary:
    cfg = get_settings() if settings is None else settings
    ts = now_ms() if current_ms is None else current_ms
    async with db.execute(
        "SELECT id, name, owner_user_id, last_member_removed_at FROM households WHERE id = ?",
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

    last_removed = hh_row["last_member_removed_at"]
    cooldown_until: int | None = None
    if last_removed and cfg.household_member_cooldown_days > 0:
        candidate = int(last_removed) + cfg.household_member_cooldown_days * 86_400_000
        if candidate > ts:
            cooldown_until = candidate

    return HouseholdSummary(
        id=hh_row["id"],
        name=hh_row["name"],
        ownerUserId=hh_row["owner_user_id"],
        members=members,
        activeInviteCode=invite_row["code"] if invite_row else None,
        activeInviteExpiresAt=invite_row["expires_at"] if invite_row else None,
        maxMembers=cfg.max_household_members,
        cooldownUntil=cooldown_until,
    )


async def build_user_profile(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    *,
    include_household: bool = True,
    settings: Settings | None = None,
) -> UserProfile:
    cfg = get_settings() if settings is None else settings
    ts = now_ms()
    ctx = await resolve_access_context(
        db,
        user,
        current_ms=ts,
        settings=cfg,
        include_signed_token=True,
    )
    prem = ctx.to_status_model()
    household = (
        await build_household_summary(db, user["household_id"], current_ms=ts, settings=cfg)
        if include_household
        else None
    )
    return UserProfile(
        id=user["id"],
        email=user["email"],
        displayName=user["display_name"],
        householdId=user["household_id"],
        avatarFileId=user.get("avatar_file_id"),
        birthDate=user.get("birth_date"),
        createdAt=user["created_at"],
        updatedAt=user["updated_at"],
        premiumStatus=prem,
        isPremium=prem.isPremium,
        premiumUntil=prem.premiumUntil,
        aiQuotaLimit=prem.aiQuotaLimit,
        aiQuotaUsedThisMonth=prem.aiQuotaUsedThisMonth,
        aiQuotaRemaining=prem.aiQuotaRemaining,
        isAdmin=bool(user.get("is_admin") or 0),
        isBlocked=bool(user.get("is_blocked") or 0),
        blockedReason=user.get("blocked_reason"),
        household=household,
    )


async def _issue_token_pair(
    db: aiosqlite.Connection,
    user: dict[str, Any],
    settings: Settings,
) -> tuple[str, str]:
    ts = now_ms()
    tv = int(user.get("token_version") or 1)
    access = create_access_token(user["id"], user["email"], settings, token_version=tv)
    refresh = generate_refresh_token()
    # refresh_token_days == 0 means non-expiring; default 36500 days (~100 years)
    if settings.refresh_token_days <= 0:
        expires_at = ts + 36500 * 86_400_000
    else:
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
    request: Request,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    _auth_limiter.check(_client_key(request, "register"), settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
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
    pw_hash = await hash_password_async(body.password)

    is_admin_int = 1 if body.email.lower() in settings.parsed_admin_emails else 0

    try:
        async with db_transaction(db):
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
                    is_premium, premium_until, ai_quota_limit,
                    is_admin, is_blocked, blocked_reason,
                    token_version, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 0, NULL, ?, ?, 0, NULL, 1, ?, ?)
                """,
                (
                    user_id,
                    body.email,
                    body.displayName,
                    pw_hash,
                    household_id,
                    settings.default_ai_monthly_quota,
                    is_admin_int,
                    ts,
                    ts,
                ),
            )
            user_row: dict[str, Any] = {
                "id": user_id,
                "email": body.email,
                "display_name": body.displayName,
                "household_id": household_id,
                "avatar_file_id": None,
                "birth_date": None,
                "is_premium": 0,
                "premium_until": None,
                "ai_quota_limit": settings.default_ai_monthly_quota,
                "is_admin": is_admin_int,
                "is_blocked": 0,
                "blocked_reason": None,
                "token_version": 1,
                "created_at": ts,
                "updated_at": ts,
            }
            access, refresh = await _issue_token_pair(db, user_row, settings)
    except aiosqlite.IntegrityError as exc:
        raise AppError(
            status.HTTP_409_CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Пользователь с таким email уже зарегистрирован",
        ) from exc

    profile = await build_user_profile(db, user_row, include_household=True, settings=settings)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/login", response_model=AuthTokensResponse)
async def login(
    body: LoginRequest,
    request: Request,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    _auth_limiter.check(_client_key(request, f"login:{body.email}"), settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    async with db.execute(
        """
        SELECT id, email, display_name, password_hash, household_id, avatar_file_id, birth_date,
               is_premium, premium_until, ai_quota_limit,
               is_admin, is_blocked, blocked_reason,
               token_version, created_at, updated_at
        FROM users
        WHERE email = ?
        """,
        (body.email,),
    ) as cur:
        row = await cur.fetchone()

    if row is None or not await verify_password_async(body.password, row["password_hash"]):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Неверный email или пароль",
        )

    user_row = dict(row)
    user_row.pop("password_hash", None)

    if int(user_row.get("is_blocked") or 0) == 1:
        reason = (user_row.get("blocked_reason") or "").strip()
        msg = f"Аккаунт заблокирован: {reason}" if reason else "Аккаунт заблокирован администратором"
        raise AppError(status.HTTP_403_FORBIDDEN, "USER_BLOCKED", msg)

    promote_admin = (
        user_row["email"].lower() in settings.parsed_admin_emails
        and int(user_row.get("is_admin") or 0) != 1
    )
    async with db_transaction(db):
        if promote_admin:
            await db.execute("UPDATE users SET is_admin = 1 WHERE id = ?", (user_row["id"],))
            user_row["is_admin"] = 1
        access, refresh = await _issue_token_pair(db, user_row, settings)

    profile = await build_user_profile(db, user_row, include_household=True, settings=settings)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


REFRESH_IDEMPOTENCY_GRACE_MS = 24 * 60 * 60 * 1000


@router.post("/refresh", response_model=AuthTokensResponse)
async def refresh_tokens(
    body: RefreshRequest,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    token_h = hash_token(body.refreshToken)
    idem_h = hash_token(body.idempotencyKey) if body.idempotencyKey else None
    ts = now_ms()
    expired_error = False
    revoked_error = False
    blocked_msg: str | None = None
    user_row: dict[str, Any] | None = None
    access = ""
    refresh = ""

    async with db_transaction(db):
        async with db.execute(
            """
            SELECT rt.token_hash, rt.user_id, rt.expires_at, rt.revoked,
                   rt.rotation_key_hash, rt.replaced_by_hash, rt.rotated_at,
                   u.id, u.email, u.display_name, u.household_id, u.avatar_file_id, u.birth_date,
                   u.is_premium, u.premium_until, u.ai_quota_limit,
                   u.is_admin, u.is_blocked, u.blocked_reason,
                   u.token_version, u.created_at, u.updated_at
            FROM refresh_tokens rt
            JOIN users u ON u.id = rt.user_id
            WHERE rt.token_hash = ?
            """,
            (token_h,),
        ) as cur:
            row = await cur.fetchone()

        if row is None:
            raise AppError(
                status.HTTP_401_UNAUTHORIZED,
                "INVALID_REFRESH_TOKEN",
                "Refresh-токен не найден",
            )

        def _row_to_user_dict(r: aiosqlite.Row) -> dict[str, Any]:
            return {
                "id": r["id"],
                "email": r["email"],
                "display_name": r["display_name"],
                "household_id": r["household_id"],
                "avatar_file_id": r["avatar_file_id"],
                "birth_date": r["birth_date"],
                "is_premium": r["is_premium"],
                "premium_until": r["premium_until"],
                "ai_quota_limit": r["ai_quota_limit"],
                "is_admin": r["is_admin"] if r["is_admin"] is not None else 0,
                "is_blocked": r["is_blocked"] if r["is_blocked"] is not None else 0,
                "blocked_reason": r["blocked_reason"],
                "token_version": r["token_version"] if r["token_version"] is not None else 1,
                "created_at": r["created_at"],
                "updated_at": r["updated_at"],
            }

        if int(row["is_blocked"] or 0) == 1:
            await db.execute(
                "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE token_hash = ?",
                (token_h,),
            )
            reason = (row["blocked_reason"] or "").strip()
            blocked_msg = f"Аккаунт заблокирован: {reason}" if reason else "Аккаунт заблокирован администратором"
        elif int(row["expires_at"]) <= ts:
            await db.execute(
                "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE token_hash = ?",
                (token_h,),
            )
            expired_error = True
        elif int(row["revoked"]) == 1:
            # Allow idempotent recovery ONLY when the caller replays the exact same idempotencyKey
            # from a dropped/timed-out rotation response and the unreceived replacement token has
            # not been used or explicitly revoked yet.
            can_recover = False
            stored_key_h = row["rotation_key_hash"]
            replaced_h = row["replaced_by_hash"]
            rotated_at = row["rotated_at"]
            if (
                idem_h
                and stored_key_h
                and replaced_h
                and rotated_at is not None
                and hmac.compare_digest(idem_h, stored_key_h)
                and (ts - int(rotated_at)) <= REFRESH_IDEMPOTENCY_GRACE_MS
            ):
                async with db.execute(
                    "SELECT revoked, expires_at FROM refresh_tokens WHERE token_hash = ?",
                    (replaced_h,),
                ) as cur:
                    repl_row = await cur.fetchone()
                if repl_row is not None and int(repl_row["revoked"]) == 0 and int(repl_row["expires_at"]) > ts:
                    can_recover = True

            if not can_recover:
                revoked_error = True
            else:
                await db.execute(
                    "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE token_hash = ?",
                    (replaced_h,),
                )
                user_row = _row_to_user_dict(row)
                access, refresh = await _issue_token_pair(db, user_row, settings)
                await db.execute(
                    """
                    UPDATE refresh_tokens
                    SET replaced_by_hash = ?, rotated_at = ?
                    WHERE token_hash = ?
                    """,
                    (hash_token(refresh), ts, token_h),
                )
        else:
            user_row = _row_to_user_dict(row)
            access, refresh = await _issue_token_pair(db, user_row, settings)
            await db.execute(
                """
                UPDATE refresh_tokens
                SET revoked = 1,
                    rotation_key_hash = ?,
                    replaced_by_hash = ?,
                    rotated_at = ?
                WHERE token_hash = ?
                """,
                (idem_h, hash_token(refresh) if idem_h else None, ts, token_h),
            )

    if blocked_msg is not None:
        raise AppError(status.HTTP_403_FORBIDDEN, "USER_BLOCKED", blocked_msg)
    if expired_error:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "TOKEN_EXPIRED",
            "Срок действия refresh-токена истёк",
        )
    if revoked_error or user_row is None:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "TOKEN_REVOKED",
            "Refresh-токен уже отозван или использован ранее",
        )

    profile = await build_user_profile(db, user_row, include_household=True, settings=settings)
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
    async with db_transaction(db):
        await db.execute(
            """
            UPDATE refresh_tokens
            SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL
            WHERE token_hash = ? OR replaced_by_hash = ?
            """,
            (token_h, token_h),
        )
    return {"status": "ok"}


@router.get("/entitlements-key", response_model=EntitlementsPublicKeyResponse)
async def get_entitlements_public_key(
    settings: Settings = Depends(get_settings),
) -> EntitlementsPublicKeyResponse:
    return EntitlementsPublicKeyResponse(**get_public_key_info(settings))


@router.get("/me", response_model=UserProfile)
async def get_me(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> UserProfile:
    return await build_user_profile(db, user, include_household=True, settings=settings)


@router.patch("/me", response_model=UserProfile)
async def update_me(
    body: UpdateProfileRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> UserProfile:
    ts = now_ms()
    new_display_name = body.displayName if "displayName" in body.model_fields_set and body.displayName is not None else user["display_name"]
    existing_birth_date = user.get("birth_date")
    if "birthDate" in body.model_fields_set:
        requested = None if not body.birthDate else body.birthDate
        if existing_birth_date and requested != existing_birth_date:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "BIRTH_DATE_ALREADY_SET",
                "Дату рождения можно указать только один раз",
            )
        new_birth_date = existing_birth_date or requested
    else:
        new_birth_date = existing_birth_date

    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET display_name = ?, birth_date = ?, updated_at = ? WHERE id = ?",
            (new_display_name, new_birth_date, ts, user["id"]),
        )
    updated_user = dict(user)
    updated_user["display_name"] = new_display_name
    updated_user["birth_date"] = new_birth_date
    updated_user["updated_at"] = ts
    return await build_user_profile(db, updated_user, include_household=True, settings=settings)


@router.post("/change-email", response_model=AuthTokensResponse)
async def change_email(
    body: ChangeEmailRequest,
    request: Request,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    _auth_limiter.check(f"ch_email:{user['id']}", settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    async with db.execute(
        "SELECT password_hash, token_version FROM users WHERE id = ?",
        (user["id"],),
    ) as cur:
        row = await cur.fetchone()
    if row is None or not await verify_password_async(body.currentPassword, row["password_hash"]):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Неверный текущий пароль",
        )
    if body.newEmail == user["email"]:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "SAME_EMAIL",
            "Новый email совпадает с текущим",
        )
    async with db.execute(
        "SELECT 1 FROM users WHERE email = ? AND id != ?",
        (body.newEmail, user["id"]),
    ) as cur:
        if await cur.fetchone() is not None:
            raise AppError(
                status.HTTP_409_CONFLICT,
                "EMAIL_ALREADY_EXISTS",
                "Этот email уже занят другим аккаунтом",
            )

    ts = now_ms()
    next_tv = int(row["token_version"] or 1) + 1
    updated_user = dict(user)
    updated_user["email"] = body.newEmail
    updated_user["updated_at"] = ts
    updated_user["token_version"] = next_tv

    try:
        async with db_transaction(db):
            await db.execute(
                "UPDATE users SET email = ?, token_version = ?, updated_at = ? WHERE id = ?",
                (body.newEmail, next_tv, ts, user["id"]),
            )
            # Rotate refresh tokens and bump token_version so old access JWTs are revoked too
            await db.execute(
                "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE user_id = ?",
                (user["id"],),
            )
            access, refresh = await _issue_token_pair(db, updated_user, settings)
    except aiosqlite.IntegrityError as exc:
        raise AppError(
            status.HTTP_409_CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "Этот email уже занят другим аккаунтом",
        ) from exc

    profile = await build_user_profile(db, updated_user, include_household=True, settings=settings)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/change-password", response_model=AuthTokensResponse)
async def change_password(
    body: ChangePasswordRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> AuthTokensResponse:
    _auth_limiter.check(f"ch_pw:{user['id']}", settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    async with db.execute(
        "SELECT password_hash, token_version FROM users WHERE id = ?",
        (user["id"],),
    ) as cur:
        row = await cur.fetchone()
    if row is None or not await verify_password_async(body.currentPassword, row["password_hash"]):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Неверный текущий пароль",
        )
    if body.currentPassword == body.newPassword:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "SAME_PASSWORD",
            "Новый пароль должен отличаться от текущего",
        )

    ts = now_ms()
    new_hash = await hash_password_async(body.newPassword)
    next_tv = int(row["token_version"] or 1) + 1
    updated_user = dict(user)
    updated_user["updated_at"] = ts
    updated_user["token_version"] = next_tv

    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET password_hash = ?, token_version = ?, updated_at = ? WHERE id = ?",
            (new_hash, next_tv, ts, user["id"]),
        )
        # Revoke all existing sessions (access + refresh) and issue a fresh pair for this device
        await db.execute(
            "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE user_id = ?",
            (user["id"],),
        )
        access, refresh = await _issue_token_pair(db, updated_user, settings)

    profile = await build_user_profile(db, updated_user, include_household=True, settings=settings)
    return AuthTokensResponse(
        accessToken=access,
        refreshToken=refresh,
        expiresInSeconds=settings.access_token_minutes * 60,
        user=profile,
    )


@router.post("/logout-all")
async def logout_all(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
) -> dict[str, str]:
    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET token_version = token_version + 1, updated_at = ? WHERE id = ?",
            (now_ms(), user["id"]),
        )
        await db.execute(
            "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE user_id = ?",
            (user["id"],),
        )
    return {"status": "ok"}


@router.post("/forgot-password")
async def forgot_password(
    body: ForgotPasswordRequest,
    request: Request,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, str]:
    _auth_limiter.check(_client_key(request, "forgot"), settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    if not settings.smtp_configured:
        raise AppError(
            status.HTTP_503_SERVICE_UNAVAILABLE,
            "SMTP_NOT_CONFIGURED",
            "Отправка писем не настроена на сервере. Обратитесь к администратору.",
        )

    code_id: str | None = None
    code: str | None = None
    ts = now_ms()
    async with db_transaction(db):
        async with db.execute(
            "SELECT id, email FROM users WHERE email = ?",
            (body.email,),
        ) as cur:
            user_row = await cur.fetchone()

        if user_row is not None:
            # Rate-limit atomically inside transaction: max 1 email per 60s per email
            async with db.execute(
                """
                SELECT created_at FROM password_reset_codes
                WHERE email = ?
                ORDER BY created_at DESC
                LIMIT 1
                """,
                (body.email,),
            ) as cur:
                last_row = await cur.fetchone()
            if last_row is None or (ts - int(last_row["created_at"])) >= 60_000:
                code = _generate_reset_code()
                expires_at = ts + settings.password_reset_ttl_minutes * 60_000
                code_id = str(uuid.uuid4())
                await db.execute(
                    "UPDATE password_reset_codes SET used_at = ? WHERE user_id = ? AND used_at IS NULL",
                    (ts, user_row["id"]),
                )
                await db.execute(
                    """
                    INSERT INTO password_reset_codes (
                        id, user_id, email, code_hash, expires_at, attempts, used_at, created_at
                    )
                    VALUES (?, ?, ?, ?, ?, 0, NULL, ?)
                    """,
                    (code_id, user_row["id"], body.email, hash_token(code), expires_at, ts),
                )

    if code is not None and code_id is not None:
        try:
            await send_password_reset_email(settings, body.email, code)
        except Exception as exc:
            async with db_transaction(db):
                await db.execute(
                    "UPDATE password_reset_codes SET used_at = ? WHERE id = ?",
                    (now_ms(), code_id),
                )
            raise AppError(
                status.HTTP_502_BAD_GATEWAY,
                "EMAIL_SEND_FAILED",
                "Не удалось отправить письмо с кодом. Попробуйте позже.",
            ) from exc

    # Generic response to prevent email enumeration
    return {"status": "ok"}


@router.post("/reset-password")
async def reset_password(
    body: ResetPasswordRequest,
    request: Request,
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, str]:
    _auth_limiter.check(_client_key(request, f"reset:{body.email}"), settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    ts = now_ms()
    submitted_hash = hash_token(body.code)
    new_hash = await hash_password_async(body.newPassword)
    wrong_code = False

    async with db_transaction(db):
        async with db.execute(
            """
            SELECT id, user_id, code_hash, expires_at, attempts, used_at
            FROM password_reset_codes
            WHERE email = ? AND used_at IS NULL
            ORDER BY created_at DESC
            LIMIT 1
            """,
            (body.email,),
        ) as cur:
            row = await cur.fetchone()

        if row is None or int(row["expires_at"]) <= ts:
            raise AppError(
                status.HTTP_400_BAD_REQUEST,
                "INVALID_RESET_CODE",
                "Код недействителен или срок его действия истёк",
            )
        if int(row["attempts"]) >= settings.password_reset_max_attempts:
            raise AppError(
                status.HTTP_429_TOO_MANY_REQUESTS,
                "TOO_MANY_ATTEMPTS",
                "Превышено количество попыток. Запросите новый код.",
            )

        if not hmac.compare_digest(submitted_hash, row["code_hash"]):
            await db.execute(
                "UPDATE password_reset_codes SET attempts = attempts + 1 WHERE id = ?",
                (row["id"],),
            )
            wrong_code = True
        else:
            await db.execute(
                "UPDATE users SET password_hash = ?, token_version = token_version + 1, updated_at = ? WHERE id = ?",
                (new_hash, ts, row["user_id"]),
            )
            await db.execute(
                "UPDATE password_reset_codes SET used_at = ? WHERE id = ?",
                (ts, row["id"]),
            )
            await db.execute(
                "UPDATE refresh_tokens SET revoked = 1, rotation_key_hash = NULL, replaced_by_hash = NULL WHERE user_id = ?",
                (row["user_id"],),
            )

    if wrong_code:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_RESET_CODE",
            "Неверный код подтверждения",
        )

    return {"status": "ok"}


@router.post("/me/avatar", response_model=UserProfile)
async def upload_my_avatar(
    file: UploadFile = File(...),
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> UserProfile:
    mime_type = (file.content_type or "").split(";", 1)[0].strip().lower()
    if mime_type not in AVATAR_MIME_EXTENSIONS:
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "UNSUPPORTED_MEDIA_TYPE",
            "Разрешены изображения JPEG, PNG или WebP",
        )

    chunks: list[bytes] = []
    total = 0
    while True:
        chunk = await file.read(64 * 1024)
        if not chunk:
            break
        total += len(chunk)
        if total > AVATAR_MAX_BYTES:
            raise AppError(
                status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                "FILE_TOO_LARGE",
                "Размер аватара не должен превышать 5 МБ",
            )
        chunks.append(chunk)
    data = b"".join(chunks)
    if not data or not _detect_image_magic(data, mime_type):
        raise AppError(
            status.HTTP_400_BAD_REQUEST,
            "INVALID_FILE_SIGNATURE",
            "Содержимое файла не соответствует изображению",
        )

    ext = AVATAR_MIME_EXTENSIONS[mime_type]
    avatar_name = f"{user['id']}_{uuid.uuid4().hex[:12]}{ext}"
    root = _avatars_root(settings)
    target = (root / avatar_name).resolve()
    await asyncio.to_thread(target.write_bytes, data)

    old_avatar = user.get("avatar_file_id")
    ts = now_ms()
    try:
        async with db_transaction(db):
            await db.execute(
                "UPDATE users SET avatar_file_id = ?, updated_at = ? WHERE id = ?",
                (avatar_name, ts, user["id"]),
            )
    except Exception:
        await asyncio.to_thread(lambda: target.unlink(missing_ok=True))
        raise

    if old_avatar and old_avatar != avatar_name:
        await asyncio.to_thread(_remove_avatar_file, settings, old_avatar)

    updated_user = dict(user)
    updated_user["avatar_file_id"] = avatar_name
    updated_user["updated_at"] = ts
    return await build_user_profile(db, updated_user, include_household=True, settings=settings)


def _serve_avatar_file(settings: Settings, avatar_file_id: str | None) -> Response:
    if not avatar_file_id:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "AVATAR_NOT_FOUND",
            "Аватар не установлен",
        )
    safe_name = Path(avatar_file_id).name
    if not safe_name or safe_name != avatar_file_id:
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "AVATAR_NOT_FOUND",
            "Аватар не найден",
        )
    root = _avatars_root(settings)
    candidate = (root / safe_name).resolve()
    if not candidate.is_relative_to(root) or not candidate.is_file():
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "AVATAR_NOT_FOUND",
            "Файл аватара не найден",
        )
    ext = candidate.suffix.lower()
    mime = {
        ".jpg": "image/jpeg",
        ".jpeg": "image/jpeg",
        ".png": "image/png",
        ".webp": "image/webp",
    }.get(ext, "application/octet-stream")
    return FileResponse(
        path=str(candidate),
        media_type=mime,
        headers={
            "Cache-Control": "private, max-age=86400",
            "X-Content-Type-Options": "nosniff",
        },
    )


@router.get("/me/avatar")
async def get_my_avatar(
    user: dict[str, Any] = Depends(get_current_user),
    settings: Settings = Depends(get_settings),
) -> Response:
    return _serve_avatar_file(settings, user.get("avatar_file_id"))


@router.get("/avatar/{user_id}")
async def get_user_avatar(
    user_id: str,
    current_user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> Response:
    async with db.execute(
        "SELECT household_id, avatar_file_id FROM users WHERE id = ?",
        (user_id,),
    ) as cur:
        row = await cur.fetchone()
    if row is None or (user_id != current_user["id"] and row["household_id"] != current_user["household_id"]):
        raise AppError(
            status.HTTP_404_NOT_FOUND,
            "AVATAR_NOT_FOUND",
            "Аватар не найден",
        )
    return _serve_avatar_file(settings, row["avatar_file_id"])


@router.delete("/me/avatar", response_model=UserProfile)
async def delete_my_avatar(
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> UserProfile:
    old_avatar = user.get("avatar_file_id")
    ts = now_ms()
    async with db_transaction(db):
        await db.execute(
            "UPDATE users SET avatar_file_id = NULL, updated_at = ? WHERE id = ?",
            (ts, user["id"]),
        )
    await asyncio.to_thread(_remove_avatar_file, settings, old_avatar)
    updated_user = dict(user)
    updated_user["avatar_file_id"] = None
    updated_user["updated_at"] = ts
    return await build_user_profile(db, updated_user, include_household=True, settings=settings)


@router.post("/delete-account")
async def delete_account(
    body: DeleteAccountRequest,
    user: dict[str, Any] = Depends(get_current_user),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, str]:
    _auth_limiter.check(f"del_acc:{user['id']}", settings.auth_rate_limit_per_minute, error_code="AUTH_RATE_LIMITED")
    async with db.execute(
        "SELECT password_hash, household_id, avatar_file_id FROM users WHERE id = ?",
        (user["id"],),
    ) as cur:
        row = await cur.fetchone()
    if row is None or not await verify_password_async(body.password, row["password_hash"]):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Неверный пароль",
        )

    household_id = row["household_id"]
    avatar_file_id = row["avatar_file_id"]
    delete_household_uploads = False
    ts = now_ms()

    async with db_transaction(db):
        async with db.execute(
            "SELECT owner_user_id FROM households WHERE id = ?",
            (household_id,),
        ) as cur:
            hh_row = await cur.fetchone()

        async with db.execute(
            "SELECT id FROM users WHERE household_id = ? AND id != ? ORDER BY created_at ASC",
            (household_id, user["id"]),
        ) as cur:
            other_members = await cur.fetchall()

        if other_members:
            next_owner_id = other_members[0]["id"]
            if hh_row is not None and hh_row["owner_user_id"] == user["id"]:
                await db.execute(
                    "UPDATE households SET owner_user_id = ? WHERE id = ?",
                    (next_owner_id, household_id),
                )
            # Reassign audit foreign keys so deleting user succeeds cleanly
            await db.execute(
                "UPDATE sync_records SET updated_by_user_id = ? WHERE updated_by_user_id = ?",
                (next_owner_id, user["id"]),
            )
            await db.execute(
                "UPDATE stored_files SET uploaded_by_user_id = ? WHERE uploaded_by_user_id = ?",
                (next_owner_id, user["id"]),
            )
            await db.execute(
                "DELETE FROM household_invites WHERE created_by_user_id = ?",
                (user["id"],),
            )
            # Trigger household replacement cooldown so deleting the 2nd account
            # cannot bypass the partner rotation anti-abuse window.
            await db.execute(
                "UPDATE households SET last_member_removed_at = ? WHERE id = ?",
                (ts, household_id),
            )
            await db.execute("DELETE FROM users WHERE id = ?", (user["id"],))
        else:
            # Sole member: remove household data cleanly
            await db.execute("DELETE FROM sync_records WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM stored_files WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM household_invites WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM ai_usage_logs WHERE household_id = ?", (household_id,))
            await db.execute("DELETE FROM users WHERE id = ?", (user["id"],))
            await db.execute("DELETE FROM households WHERE id = ?", (household_id,))
            delete_household_uploads = True

    await asyncio.to_thread(_remove_avatar_file, settings, avatar_file_id)
    if delete_household_uploads:
        hh_dir = (settings.uploads_path / household_id).resolve()
        if hh_dir.is_relative_to(settings.uploads_path.resolve()) and hh_dir.is_dir():
            await asyncio.to_thread(shutil.rmtree, hh_dir, ignore_errors=True)

    return {"status": "ok"}
