from __future__ import annotations

import hashlib
import hmac
import secrets
from datetime import datetime, timedelta, timezone
from typing import Any

import aiosqlite
import jwt
from fastapi import Depends, Header, status

from app.config import INVITE_CODE_ALPHABET, INVITE_CODE_LENGTH, Settings, get_settings
from app.db import get_db
from app.errors import AppError

SCRYPT_N = 2**14
SCRYPT_R = 8
SCRYPT_P = 1
SCRYPT_DKLEN = 32
SALT_BYTES = 16


def hash_password(password: str) -> str:
    salt = secrets.token_bytes(SALT_BYTES)
    digest = hashlib.scrypt(
        password.encode("utf-8"),
        salt=salt,
        n=SCRYPT_N,
        r=SCRYPT_R,
        p=SCRYPT_P,
        dklen=SCRYPT_DKLEN,
    )
    return f"scrypt${SCRYPT_N}${SCRYPT_R}${SCRYPT_P}${salt.hex()}${digest.hex()}"


def verify_password(password: str, stored_hash: str) -> bool:
    try:
        parts = stored_hash.split("$")
        if len(parts) != 6 or parts[0] != "scrypt":
            return False
        n = int(parts[1])
        r = int(parts[2])
        p = int(parts[3])
        salt = bytes.fromhex(parts[4])
        expected = bytes.fromhex(parts[5])
        actual = hashlib.scrypt(
            password.encode("utf-8"),
            salt=salt,
            n=n,
            r=r,
            p=p,
            dklen=len(expected),
        )
        return hmac.compare_digest(actual, expected)
    except (ValueError, TypeError):
        return False


def hash_token(raw_token: str) -> str:
    return hashlib.sha256(raw_token.encode("utf-8")).hexdigest()


def generate_refresh_token() -> str:
    return secrets.token_urlsafe(32)


def generate_invite_code() -> str:
    return "".join(secrets.choice(INVITE_CODE_ALPHABET) for _ in range(INVITE_CODE_LENGTH))


def create_access_token(user_id: str, email: str, settings: Settings) -> str:
    now = datetime.now(timezone.utc)
    exp = now + timedelta(minutes=settings.access_token_minutes)
    payload: dict[str, Any] = {
        "sub": user_id,
        "email": email,
        "type": "access",
        "iat": int(now.timestamp()),
        "exp": int(exp.timestamp()),
    }
    return jwt.encode(payload, settings.jwt_secret, algorithm="HS256")


def decode_access_token(token: str, settings: Settings) -> dict[str, Any]:
    try:
        payload = jwt.decode(token, settings.jwt_secret, algorithms=["HS256"])
    except jwt.ExpiredSignatureError as exc:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "TOKEN_EXPIRED",
            "Срок действия токена истёк",
        ) from exc
    except jwt.PyJWTError as exc:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_TOKEN",
            "Недействительный токен авторизации",
        ) from exc

    if payload.get("type") != "access" or not payload.get("sub"):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_TOKEN",
            "Недействительный тип токена",
        )
    return payload


async def get_current_user(
    authorization: str | None = Header(default=None),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, Any]:
    if not authorization or not authorization.lower().startswith("bearer "):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "UNAUTHORIZED",
            "Требуется заголовок Authorization: Bearer <token>",
        )
    token = authorization[7:].strip()
    if not token:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "UNAUTHORIZED",
            "Пустой токен авторизации",
        )

    payload = decode_access_token(token, settings)
    user_id = str(payload["sub"])
    async with db.execute(
        """
        SELECT id, email, display_name, household_id, avatar_file_id, birth_date,
               is_premium, premium_until, ai_quota_limit,
               created_at, updated_at
        FROM users
        WHERE id = ?
        """,
        (user_id,),
    ) as cur:
        row = await cur.fetchone()

    if row is None:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "USER_NOT_FOUND",
            "Пользователь не найден",
        )
    return dict(row)


def verify_admin_token(
    x_admin_token: str | None = Header(default=None, alias="X-Admin-Token"),
    settings: Settings = Depends(get_settings),
) -> None:
    if not settings.admin_token:
        raise AppError(
            status.HTTP_503_SERVICE_UNAVAILABLE,
            "ADMIN_DISABLED",
            "Административный API отключён (не задан ADMIN_TOKEN)",
        )
    if not x_admin_token or not hmac.compare_digest(x_admin_token, settings.admin_token):
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "INVALID_ADMIN_TOKEN",
            "Неверный административный токен",
        )
