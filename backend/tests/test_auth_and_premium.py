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


@pytest.mark.asyncio
async def test_account_settings_and_avatar(client: AsyncClient):
    reg = await register_user(client, "kate@example.com", display_name="Катя")
    headers = auth_headers(reg["accessToken"])
    old_refresh = reg["refreshToken"]

    # Update display name
    upd = await client.patch("/v1/auth/me", json={"displayName": "Екатерина"}, headers=headers)
    assert upd.status_code == 200
    assert upd.json()["displayName"] == "Екатерина"

    # Change email (wrong password fails)
    bad_email = await client.post(
        "/v1/auth/change-email",
        json={"newEmail": "kate.new@example.com", "currentPassword": "wrong"},
        headers=headers,
    )
    assert bad_email.status_code == 401

    ok_email = await client.post(
        "/v1/auth/change-email",
        json={"newEmail": "kate.new@example.com", "currentPassword": "StrongPass123"},
        headers=headers,
    )
    assert ok_email.status_code == 200
    assert ok_email.json()["user"]["email"] == "kate.new@example.com"
    headers = auth_headers(ok_email.json()["accessToken"])

    # Old refresh revoked after email change
    reused = await client.post("/v1/auth/refresh", json={"refreshToken": old_refresh})
    assert reused.status_code == 401

    # Change password
    ok_pw = await client.post(
        "/v1/auth/change-password",
        json={"currentPassword": "StrongPass123", "newPassword": "NewStrongPassword9"},
        headers=headers,
    )
    assert ok_pw.status_code == 200
    headers = auth_headers(ok_pw.json()["accessToken"])
    new_refresh = ok_pw.json()["refreshToken"]

    # Upload valid minimal PNG avatar
    tiny_png = (
        b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01"
        b"\x08\x06\x00\x00\x00\x1f\x15c\x41\x00\x00\x00\nIDATx\x9cc\x00\x01"
        b"\x00\x00\x05\x00\x01\r\n-\xb4\x00\x00\x00\x00IEND\xaeB`\x82"
    )
    av_up = await client.post(
        "/v1/auth/me/avatar",
        files={"file": ("avatar.png", tiny_png, "image/png")},
        headers=headers,
    )
    assert av_up.status_code == 201 or av_up.status_code == 200
    assert av_up.json()["avatarFileId"] is not None

    av_get = await client.get("/v1/auth/me/avatar", headers=headers)
    assert av_get.status_code == 200
    assert av_get.content == tiny_png

    av_del = await client.delete("/v1/auth/me/avatar", headers=headers)
    assert av_del.status_code == 200
    assert av_del.json()["avatarFileId"] is None

    # Logout all revokes BOTH refresh token AND existing access JWT via token_version
    lo_all = await client.post("/v1/auth/logout-all", headers=headers)
    assert lo_all.status_code == 200
    after_lo = await client.post("/v1/auth/refresh", json={"refreshToken": new_refresh})
    assert after_lo.status_code == 401
    revoked_me = await client.get("/v1/auth/me", headers=headers)
    assert revoked_me.status_code == 401
    assert revoked_me.json()["code"] == "TOKEN_REVOKED"

    # Re-login with new password and delete account
    login = await client.post(
        "/v1/auth/login",
        json={"email": "kate.new@example.com", "password": "NewStrongPassword9"},
    )
    assert login.status_code == 200
    del_headers = auth_headers(login.json()["accessToken"])

    bad_del = await client.post("/v1/auth/delete-account", json={"password": "wrong"}, headers=del_headers)
    assert bad_del.status_code == 401

    ok_del = await client.post(
        "/v1/auth/delete-account",
        json={"password": "NewStrongPassword9"},
        headers=del_headers,
    )
    assert ok_del.status_code == 200

    gone = await client.post(
        "/v1/auth/login",
        json={"email": "kate.new@example.com", "password": "NewStrongPassword9"},
    )
    assert gone.status_code == 401


@pytest.mark.asyncio
async def test_password_recovery_flow(client: AsyncClient, app_instance, tmp_path, monkeypatch):
    # Without SMTP -> 503
    reg = await register_user(client, "recover@example.com", display_name="Иван")
    old_refresh = reg["refreshToken"]
    no_smtp = await client.post("/v1/auth/forgot-password", json={"email": "recover@example.com"})
    assert no_smtp.status_code == 503
    assert no_smtp.json()["code"] == "SMTP_NOT_CONFIGURED"

    # Enable SMTP settings & capture sent code
    smtp_settings = Settings(
        jwt_secret="test-secret",
        admin_token="test-admin",
        database_path=str(tmp_path / "r.db"),
        uploads_dir=str(tmp_path / "ru"),
        smtp_host="smtp.example.com",
        smtp_from_email="noreply@example.com",
    )
    app_instance.dependency_overrides[get_settings] = lambda: smtp_settings

    sent: dict[str, str] = {}

    async def fake_send(_settings, to_email: str, code: str) -> None:
        sent["email"] = to_email
        sent["code"] = code

    monkeypatch.setattr("app.routers.auth.send_password_reset_email", fake_send)

    req = await client.post("/v1/auth/forgot-password", json={"email": "recover@example.com"})
    assert req.status_code == 200
    assert sent["email"] == "recover@example.com"
    assert len(sent["code"]) == 6

    # Wrong code fails
    wrong_code = "111111" if sent["code"] != "111111" else "222222"
    bad = await client.post(
        "/v1/auth/reset-password",
        json={"email": "recover@example.com", "code": wrong_code, "newPassword": "BrandNewPassword1"},
    )
    assert bad.status_code == 400
    assert bad.json()["code"] == "INVALID_RESET_CODE"

    # Valid code resets password and revokes old refresh token
    ok = await client.post(
        "/v1/auth/reset-password",
        json={"email": "recover@example.com", "code": sent["code"], "newPassword": "BrandNewPassword1"},
    )
    assert ok.status_code == 200

    reused = await client.post("/v1/auth/refresh", json={"refreshToken": old_refresh})
    assert reused.status_code == 401

    login_new = await client.post(
        "/v1/auth/login",
        json={"email": "recover@example.com", "password": "BrandNewPassword1"},
    )
    assert login_new.status_code == 200


@pytest.mark.asyncio
async def test_update_profile_birth_date(client: AsyncClient):
    reg = await register_user(client, "bday@example.com", display_name="Иван")
    headers = auth_headers(reg["accessToken"])
    assert reg["user"]["birthDate"] is None

    bad = await client.patch("/v1/auth/me", json={"birthDate": "26-12-1995"}, headers=headers)
    assert bad.status_code == 422

    saved = await client.patch("/v1/auth/me", json={"birthDate": "1995-12-26"}, headers=headers)
    assert saved.status_code == 200
    assert saved.json()["birthDate"] == "1995-12-26"
    assert saved.json()["displayName"] == "Иван"

    # Updating only displayName must preserve birthDate
    renamed = await client.patch("/v1/auth/me", json={"displayName": "Иван П."}, headers=headers)
    assert renamed.status_code == 200
    assert renamed.json()["displayName"] == "Иван П."
    assert renamed.json()["birthDate"] == "1995-12-26"

    # Once set, changing or clearing birthDate is rejected
    changed = await client.patch("/v1/auth/me", json={"birthDate": "1990-01-01"}, headers=headers)
    assert changed.status_code == 400
    assert changed.json()["code"] == "BIRTH_DATE_ALREADY_SET"

    cleared = await client.patch("/v1/auth/me", json={"birthDate": ""}, headers=headers)
    assert cleared.status_code == 400
    assert cleared.json()["code"] == "BIRTH_DATE_ALREADY_SET"

    # Re-sending the exact same birthDate is idempotent
    same = await client.patch("/v1/auth/me", json={"birthDate": "1995-12-26"}, headers=headers)
    assert same.status_code == 200
    assert same.json()["birthDate"] == "1995-12-26"
