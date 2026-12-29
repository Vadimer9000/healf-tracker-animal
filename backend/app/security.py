from __future__ import annotations

import asyncio
import hashlib
import hmac
import ipaddress
import secrets
import time
from collections import deque
from datetime import datetime, timedelta, timezone
from typing import Any

import aiosqlite
import jwt
from fastapi import Depends, Header, Request, status

from app.config import INVITE_CODE_ALPHABET, INVITE_CODE_LENGTH, Settings, get_settings
from app.db import get_db
from app.errors import AppError

SCRYPT_N = 2**14
SCRYPT_R = 8
SCRYPT_P = 1
SCRYPT_DKLEN = 32
SALT_BYTES = 16


class SlidingRateLimiter:
    """Bounded in-memory sliding-window rate limiter with automatic stale key pruning."""

    def __init__(self, *, max_keys: int = 4096) -> None:
        self._windows: dict[str, deque[float]] = {}
        self._max_keys = max_keys
        self._last_prune = 0.0

    def check(self, key: str, limit: int, window_seconds: float = 60.0, *, error_code: str = "RATE_LIMITED", message: str = "Слишком много запросов. Подождите немного и попробуйте снова.") -> None:
        now_mono = time.monotonic()
        cutoff = now_mono - window_seconds
        if now_mono - self._last_prune >= window_seconds or len(self._windows) >= self._max_keys:
            stale = [k for k, dq in self._windows.items() if not dq or dq[-1] < cutoff]
            for k in stale:
                self._windows.pop(k, None)
            self._last_prune = now_mono
            if len(self._windows) >= self._max_keys:
                # Drop oldest keys to guarantee bounded memory
                overflow = len(self._windows) - self._max_keys + 1
                for k in list(self._windows.keys())[:overflow]:
                    self._windows.pop(k, None)

        dq = self._windows.get(key)
        if dq is None:
            dq = deque()
            self._windows[key] = dq
        while dq and dq[0] < cutoff:
            dq.popleft()
        if len(dq) >= limit:
            raise AppError(status.HTTP_429_TOO_MANY_REQUESTS, error_code, message)
        dq.append(now_mono)


_TRUSTED_PROXY_NETWORKS = (
    ipaddress.ip_network("127.0.0.0/8"),
    ipaddress.ip_network("10.0.0.0/8"),
    ipaddress.ip_network("172.16.0.0/12"),
    ipaddress.ip_network("192.168.0.0/16"),
    ipaddress.ip_network("::1/128"),
    ipaddress.ip_network("fc00::/7"),
)


def get_client_ip(request: Request) -> str:
    """Resolve client IP behind local/private reverse proxies (e.g. Caddy -> Docker bridge)
    without trusting spoofed forwarding headers from direct public connections.
    """
    peer_host = (request.client.host if request.client else "").strip()
    is_trusted_proxy = False
    if peer_host:
        try:
            addr = ipaddress.ip_address(peer_host)
            is_trusted_proxy = any(addr in net for net in _TRUSTED_PROXY_NETWORKS)
        except ValueError:
            is_trusted_proxy = False

    if is_trusted_proxy:
        real_ip = (request.headers.get("x-real-ip") or "").strip()
        if real_ip:
            return real_ip[:64]
        xff = (request.headers.get("x-forwarded-for") or "").strip()
        if xff:
            parts = [p.strip() for p in xff.split(",") if p.strip()]
            if parts:
                return parts[-1][:64]

    return (peer_host or "unknown")[:64]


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


async def hash_password_async(password: str) -> str:
    return await asyncio.to_thread(hash_password, password)


async def verify_password_async(password: str, stored_hash: str) -> bool:
    return await asyncio.to_thread(verify_password, password, stored_hash)


def hash_token(raw_token: str) -> str:
    return hashlib.sha256(raw_token.encode("utf-8")).hexdigest()


def generate_refresh_token() -> str:
    return secrets.token_urlsafe(32)


def generate_invite_code() -> str:
    return "".join(secrets.choice(INVITE_CODE_ALPHABET) for _ in range(INVITE_CODE_LENGTH))


def create_access_token(
    user_id: str,
    email: str,
    settings: Settings,
    *,
    token_version: int = 1,
) -> str:
    now = datetime.now(timezone.utc)
    exp = now + timedelta(minutes=settings.access_token_minutes)
    payload: dict[str, Any] = {
        "sub": user_id,
        "email": email,
        "type": "access",
        "tv": int(token_version),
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
               is_admin, is_blocked, blocked_reason,
               token_version, last_household_left_at, created_at, updated_at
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
    if int(row["is_blocked"] or 0) == 1:
        reason = (row["blocked_reason"] or "").strip()
        msg = f"Аккаунт заблокирован: {reason}" if reason else "Аккаунт заблокирован администратором"
        raise AppError(
            status.HTTP_403_FORBIDDEN,
            "USER_BLOCKED",
            msg,
        )
    token_tv = payload.get("tv")
    row_tv = int(row["token_version"]) if row["token_version"] is not None else 1
    if token_tv is not None and int(token_tv) != row_tv:
        raise AppError(
            status.HTTP_401_UNAUTHORIZED,
            "TOKEN_REVOKED",
            "Сессия отозвана. Войдите снова или обновите токен.",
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


async def require_admin_access(
    x_admin_token: str | None = Header(default=None, alias="X-Admin-Token"),
    authorization: str | None = Header(default=None),
    db: aiosqlite.Connection = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> dict[str, Any] | None:
    """Allows either a valid X-Admin-Token (returns None) or an authenticated
    non-blocked admin user via Bearer JWT (returns user dict).
    """
    if x_admin_token is not None:
        if not settings.admin_token:
            raise AppError(
                status.HTTP_503_SERVICE_UNAVAILABLE,
                "ADMIN_DISABLED",
                "Административный API отключён (не задан ADMIN_TOKEN)",
            )
        if not hmac.compare_digest(x_admin_token, settings.admin_token):
            raise AppError(
                status.HTTP_401_UNAUTHORIZED,
                "INVALID_ADMIN_TOKEN",
                "Неверный административный токен",
            )
        return None

    if authorization:
        user = await get_current_user(authorization=authorization, db=db, settings=settings)
        if int(user.get("is_admin") or 0) != 1:
            raise AppError(
                status.HTTP_403_FORBIDDEN,
                "ADMIN_REQUIRED",
                "Доступно только администратору",
            )
        return user

    raise AppError(
        status.HTTP_401_UNAUTHORIZED,
        "UNAUTHORIZED",
        "Требуется авторизация администратора",
    )
