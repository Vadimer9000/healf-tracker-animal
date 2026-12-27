from __future__ import annotations

import pytest


async def _register(client, email: str, password: str = "Password123!", name: str = "User"):
    resp = await client.post(
        "/v1/auth/register",
        json={"email": email, "password": password, "displayName": name},
    )
    assert resp.status_code == 201, resp.text
    return resp.json()


@pytest.mark.asyncio
async def test_admin_email_auto_promoted_and_non_admin_forbidden(client):
    admin = await _register(client, "v181101@gmail.com", name="Admin")
    assert admin["user"]["isAdmin"] is True

    regular = await _register(client, "regular@example.com", name="Regular")
    assert regular["user"]["isAdmin"] is False

    # Regular user cannot access admin endpoints
    r_forbid = await client.get(
        "/v1/admin/users",
        headers={"Authorization": f"Bearer {regular['accessToken']}"},
    )
    assert r_forbid.status_code == 403
    assert r_forbid.json()["code"] == "ADMIN_REQUIRED"

    # Admin user can access stats and users
    r_stats = await client.get(
        "/v1/admin/stats",
        headers={"Authorization": f"Bearer {admin['accessToken']}"},
    )
    assert r_stats.status_code == 200
    stats = r_stats.json()
    assert stats["totalUsers"] == 2
    assert stats["adminUsers"] == 1


@pytest.mark.asyncio
async def test_admin_full_user_lifecycle(client):
    admin = await _register(client, "v181101@gmail.com", name="Admin")
    admin_hdr = {"Authorization": f"Bearer {admin['accessToken']}"}

    user = await _register(client, "petlover@example.com", name="Alice")
    user_id = user["user"]["id"]

    # 1. Grant and revoke Premium
    r_grant = await client.post(
        "/v1/admin/premium/grant",
        headers=admin_hdr,
        json={"email": "petlover@example.com", "days": 30, "aiQuota": 120},
    )
    assert r_grant.status_code == 200
    assert r_grant.json()["isPremiumActive"] is True
    assert r_grant.json()["aiQuotaLimit"] == 120

    r_revoke = await client.post(
        "/v1/admin/premium/revoke",
        headers=admin_hdr,
        json={"email": "petlover@example.com"},
    )
    assert r_revoke.status_code == 200
    assert r_revoke.json()["isPremiumActive"] is False

    # 2. Change AI quota
    r_quota = await client.post(
        f"/v1/admin/users/{user_id}/quota",
        headers=admin_hdr,
        json={"aiQuota": 77},
    )
    assert r_quota.status_code == 200
    assert r_quota.json()["aiQuotaLimit"] == 77

    # 3. Search and filter users
    r_search = await client.get("/v1/admin/users?q=alice", headers=admin_hdr)
    assert r_search.status_code == 200
    assert len(r_search.json()["users"]) == 1
    assert r_search.json()["users"][0]["email"] == "petlover@example.com"

    # 4. Self-block / self-demote / self-delete guards
    assert (
        await client.post(
            f"/v1/admin/users/{admin['user']['id']}/block",
            headers=admin_hdr,
            json={"blocked": True, "reason": "oops"},
        )
    ).status_code == 400
    assert (
        await client.post(
            f"/v1/admin/users/{admin['user']['id']}/admin",
            headers=admin_hdr,
            json={"isAdmin": False},
        )
    ).status_code == 400
    assert (
        await client.delete(
            f"/v1/admin/users/{admin['user']['id']}",
            headers=admin_hdr,
        )
    ).status_code == 400

    # 5. Impersonate user
    r_imp = await client.post(
        f"/v1/admin/users/{user_id}/impersonate",
        headers=admin_hdr,
    )
    assert r_imp.status_code == 200
    imp_data = r_imp.json()
    assert imp_data["user"]["email"] == "petlover@example.com"
    r_me = await client.get(
        "/v1/auth/me",
        headers={"Authorization": f"Bearer {imp_data['accessToken']}"},
    )
    assert r_me.status_code == 200
    assert r_me.json()["id"] == user_id

    # 6. Block user -> invalidates session & prevents login, refresh, impersonate
    r_block = await client.post(
        f"/v1/admin/users/{user_id}/block",
        headers=admin_hdr,
        json={"blocked": True, "reason": "Спам"},
    )
    assert r_block.status_code == 200
    assert r_block.json()["isBlocked"] is True
    assert r_block.json()["blockedReason"] == "Спам"

    assert (
        await client.get(
            "/v1/auth/me",
            headers={"Authorization": f"Bearer {imp_data['accessToken']}"},
        )
    ).status_code == 403

    r_login_blocked = await client.post(
        "/v1/auth/login",
        json={"email": "petlover@example.com", "password": "Password123!"},
    )
    assert r_login_blocked.status_code == 403
    assert r_login_blocked.json()["code"] == "USER_BLOCKED"

    assert (
        await client.post(
            "/v1/admin/users/{}/impersonate".format(user_id),
            headers=admin_hdr,
        )
    ).status_code == 400

    # 7. Unblock & change password
    r_unblock = await client.post(
        f"/v1/admin/users/{user_id}/block",
        headers=admin_hdr,
        json={"blocked": False},
    )
    assert r_unblock.status_code == 200
    assert r_unblock.json()["isBlocked"] is False

    r_pw = await client.post(
        f"/v1/admin/users/{user_id}/password",
        headers=admin_hdr,
        json={"newPassword": "NewStrongPassword9!"},
    )
    assert r_pw.status_code == 200

    assert (
        await client.post(
            "/v1/auth/login",
            json={"email": "petlover@example.com", "password": "Password123!"},
        )
    ).status_code == 401

    r_login_new = await client.post(
        "/v1/auth/login",
        json={"email": "petlover@example.com", "password": "NewStrongPassword9!"},
    )
    assert r_login_new.status_code == 200

    # 8. Grant & revoke admin role
    r_adm_on = await client.post(
        f"/v1/admin/users/{user_id}/admin",
        headers=admin_hdr,
        json={"isAdmin": True},
    )
    assert r_adm_on.status_code == 200
    assert r_adm_on.json()["isAdmin"] is True

    r_adm_off = await client.post(
        f"/v1/admin/users/{user_id}/admin",
        headers=admin_hdr,
        json={"isAdmin": False},
    )
    assert r_adm_off.status_code == 200
    assert r_adm_off.json()["isAdmin"] is False

    # 9. Revoke all sessions
    r_rev_sess = await client.post(
        f"/v1/admin/users/{user_id}/sessions/revoke",
        headers=admin_hdr,
    )
    assert r_rev_sess.status_code == 200
    assert (
        await client.get(
            "/v1/auth/me",
            headers={"Authorization": f"Bearer {r_login_new.json()['accessToken']}"},
        )
    ).status_code == 401

    # 10. Delete user
    r_del = await client.delete(
        f"/v1/admin/users/{user_id}",
        headers=admin_hdr,
    )
    assert r_del.status_code == 200
    assert len((await client.get("/v1/admin/users", headers=admin_hdr)).json()["users"]) == 1
