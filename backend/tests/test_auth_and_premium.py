from __future__ import annotations

import pytest
from httpx import AsyncClient

from app.config import Settings, get_settings
from app.premium import grant_premium_for_email, revoke_premium_for_email
from app.time_utils import now_ms
from tests.conftest import admin_headers, auth_headers, register_user


@pytest.mark.asyncio
async def test_health_endpoint(client: AsyncClient):
    resp = await client.get("/health")
    assert resp.status_code == 200
    data = resp.json()
    assert data["status"] == "ok"
    assert data["db"] == "ok"
    assert isinstance(data["serverTime"], int)


@pytest.mark.asyncio
async def test_register_login_me_and_refresh_rotation(client: AsyncClient):
    reg = await register_user(client, "Alice@Example.com", display_name="Алиса")
    assert reg["user"]["email"] == "alice@example.com"
    assert reg["user"]["isPremium"] is False

    # Duplicate register fails
    dup = await client.post(
        "/v1/auth/register",
        json={"email": "alice@example.com", "password": "StrongPass123", "displayName": "Dup"},
    )
    assert dup.status_code == 409
    assert dup.json()["code"] == "EMAIL_ALREADY_EXISTS"

    # Bad password
    bad_login = await client.post(
        "/v1/auth/login",
        json={"email": "alice@example.com", "password": "wrong"},
    )
    assert bad_login.status_code == 401
    assert bad_login.json()["code"] == "INVALID_CREDENTIALS"

    # Good login
    login = await client.post(
        "/v1/auth/login",
        json={"email": "alice@example.com", "password": "StrongPass123"},
    )
    assert login.status_code == 200
    old_refresh = login.json()["refreshToken"]
    access = login.json()["accessToken"]

    # /me
    me = await client.get("/v1/auth/me", headers=auth_headers(access))
    assert me.status_code == 200
    assert me.json()["displayName"] == "Алиса"
    assert me.json()["aiQuotaRemaining"] == 5

    # Refresh rotates token
    refreshed = await client.post("/v1/auth/refresh", json={"refreshToken": old_refresh})
    assert refreshed.status_code == 200
    new_refresh = refreshed.json()["refreshToken"]
    assert new_refresh != old_refresh

    # Reusing old refresh token MUST fail with TOKEN_REVOKED
    reused = await client.post("/v1/auth/refresh", json={"refreshToken": old_refresh})
    assert reused.status_code == 401
    assert reused.json()["code"] == "TOKEN_REVOKED"

    # Logout revokes current refresh token
    out = await client.post("/v1/auth/logout", json={"refreshToken": new_refresh})
    assert out.status_code == 200
    after_logout = await client.post("/v1/auth/refresh", json={"refreshToken": new_refresh})
    assert after_logout.status_code == 401
    assert after_logout.json()["code"] == "TOKEN_REVOKED"


@pytest.mark.asyncio
async def test_premium_gate_admin_api_cli_and_expiration(client: AsyncClient, app_instance):
    reg = await register_user(client, "bob@example.com", display_name="Боб")
    headers = auth_headers(reg["accessToken"])

    # Blocked before premium
    sync_blocked = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=headers)
    assert sync_blocked.status_code == 403
    assert sync_blocked.json()["code"] == "PREMIUM_REQUIRED"

    hh_blocked = await client.get("/v1/households/current", headers=headers)
    assert hh_blocked.status_code == 403
    assert hh_blocked.json()["code"] == "PREMIUM_REQUIRED"

    # Admin auth check
    bad_admin = await client.get("/v1/admin/users", headers=admin_headers("wrong"))
    assert bad_admin.status_code == 401
    assert bad_admin.json()["code"] == "INVALID_ADMIN_TOKEN"

    # Grant via Admin API
    grant = await client.post(
        "/v1/admin/premium/grant",
        json={"email": "bob@example.com", "days": 30, "aiQuota": 12},
        headers=admin_headers(),
    )
    assert grant.status_code == 200
    assert grant.json()["isPremiumActive"] is True
    assert grant.json()["aiQuotaLimit"] == 12

    # Now sync is allowed
    sync_ok = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=headers)
    assert sync_ok.status_code == 200

    # List users via Admin API
    users_resp = await client.get("/v1/admin/users", headers=admin_headers())
    assert users_resp.status_code == 200
    assert len(users_resp.json()["users"]) == 1

    # Revoke via Admin API
    revoke = await client.post(
        "/v1/admin/premium/revoke",
        json={"email": "bob@example.com"},
        headers=admin_headers(),
    )
    assert revoke.status_code == 200
    assert revoke.json()["isPremiumActive"] is False

    sync_revoked = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=headers)
    assert sync_revoked.status_code == 403

    # CLI helper grant lifetime + revoke
    db = app_instance.state.db
    await grant_premium_for_email(db, "bob@example.com", lifetime=True, ai_quota=25)
    me_life = await client.get("/v1/auth/me", headers=headers)
    assert me_life.json()["isPremium"] is True
    assert me_life.json()["premiumUntil"] is None
    assert me_life.json()["aiQuotaLimit"] == 25

    # Expired premium_until blocks access
    await db.execute(
        "UPDATE users SET premium_until = ? WHERE email = ?",
        (now_ms() - 60_000, "bob@example.com"),
    )
    await db.commit()
    expired_sync = await client.post("/v1/sync", json={"sinceServerTs": 0, "changes": []}, headers=headers)
    assert expired_sync.status_code == 403
    assert expired_sync.json()["code"] == "PREMIUM_REQUIRED"

    await revoke_premium_for_email(db, "bob@example.com")
    me_after = await client.get("/v1/auth/me", headers=headers)
    assert me_after.json()["isPremium"] is False


@pytest.mark.asyncio
async def test_admin_disabled_when_token_empty(client: AsyncClient, app_instance, tmp_path):
    no_admin_settings = Settings(
        jwt_secret="test-secret",
        admin_token="",
        database_path=str(tmp_path / "x.db"),
        uploads_dir=str(tmp_path / "u"),
    )
    app_instance.dependency_overrides[get_settings] = lambda: no_admin_settings
    resp = await client.get("/v1/admin/users", headers=admin_headers("anything"))
    assert resp.status_code == 503
    assert resp.json()["code"] == "ADMIN_DISABLED"
