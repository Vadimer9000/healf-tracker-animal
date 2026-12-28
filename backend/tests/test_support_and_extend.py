from __future__ import annotations

import pytest

from tests.conftest import admin_headers, auth_headers, register_user


@pytest.mark.asyncio
async def test_admin_extend_premium_adds_days_and_preserves_lifetime(client):
    user = await register_user(client, "extend@example.com", display_name="Ext User")
    u_hdr = auth_headers(user["accessToken"])
    a_hdr = admin_headers()

    # Grant 10 days
    r1 = await client.post(
        "/v1/admin/premium/grant",
        headers=a_hdr,
        json={"email": "extend@example.com", "days": 10},
    )
    assert r1.status_code == 200, r1.text
    until_10 = r1.json()["premiumUntil"]
    assert until_10 is not None

    # Extend by 5 days -> should be ~5 days after until_10
    r2 = await client.post(
        "/v1/admin/premium/extend",
        headers=a_hdr,
        json={"email": "extend@example.com", "days": 5, "reason": "System glitch"},
    )
    assert r2.status_code == 200, r2.text
    until_15 = r2.json()["premiumUntil"]
    assert until_15 == until_10 + 5 * 86_400_000

    # Search by exact user ID
    r_search = await client.get(f"/v1/admin/users?q={user['user']['id']}", headers=a_hdr)
    assert r_search.status_code == 200
    assert len(r_search.json()["users"]) == 1
    assert r_search.json()["users"][0]["id"] == user["user"]["id"]

    # Lifetime stays lifetime after extend
    r_life = await client.post(
        "/v1/admin/premium/grant",
        headers=a_hdr,
        json={"email": "extend@example.com", "lifetime": True},
    )
    assert r_life.status_code == 200
    assert r_life.json()["premiumUntil"] is None

    r_ext_life = await client.post(
        "/v1/admin/premium/extend",
        headers=a_hdr,
        json={"email": "extend@example.com", "days": 7, "reason": "Bonus"},
    )
    assert r_ext_life.status_code == 200
    assert r_ext_life.json()["premiumUntil"] is None

    me = await client.get("/v1/auth/me", headers=u_hdr)
    assert me.status_code == 200
    assert me.json()["isPremium"] is True


@pytest.mark.asyncio
async def test_support_tickets_ai_chat_and_admin_workflow(client):
    user = await register_user(client, "help@example.com", display_name="Help User")
    u_hdr = auth_headers(user["accessToken"])
    a_hdr = admin_headers()

    # 1. Free user can use AI support chat without consuming vet quota
    r_ai = await client.post(
        "/v1/support/ai-chat",
        headers=u_hdr,
        json={"message": "Произошла ошибка синхронизации", "history": [], "appVersion": "0.1.0-b1"},
    )
    assert r_ai.status_code == 200, r_ai.text
    ai_data = r_ai.json()
    assert ai_data["shouldEscalate"] is True
    assert ai_data["escalationCategory"] == "BUG"

    # 2. Escalate to admin ticket
    r_esc = await client.post(
        "/v1/support/ai-chat/escalate",
        headers=u_hdr,
        json={
            "category": "BUG",
            "subject": "Ошибка синхронизации",
            "summary": "Не обновляются данные на втором телефоне",
            "attemptedSolution": "Предложена ручная синхронизация.",
            "appVersion": "0.1.0-b1",
            "transcript": [
                {"role": "USER", "text": "Произошла ошибка синхронизации"},
                {"role": "AI", "text": ai_data["replyText"]},
            ],
        },
    )
    assert r_esc.status_code == 201, r_esc.text
    ticket_id = r_esc.json()["id"]
    assert r_esc.json()["source"] == "AI_SUPPORT"
    assert len(r_esc.json()["messages"]) == 2

    # 3. Admin stats reflect open ticket
    stats = await client.get("/v1/admin/stats", headers=a_hdr)
    assert stats.status_code == 200
    assert stats.json()["openSupportTickets"] == 1

    # 4. Admin lists, replies and resolves
    r_list = await client.get("/v1/admin/support/tickets?status=active", headers=a_hdr)
    assert r_list.status_code == 200
    assert len(r_list.json()["tickets"]) == 1

    r_reply = await client.post(
        f"/v1/admin/support/tickets/{ticket_id}/reply",
        headers=a_hdr,
        json={"body": "Исправили и начислили 3 дня Premium.", "status": "RESOLVED"},
    )
    assert r_reply.status_code == 200, r_reply.text
    assert r_reply.json()["status"] == "RESOLVED"
    assert len(r_reply.json()["messages"]) == 3

    # 5. User sees admin reply
    mine = await client.get(f"/v1/support/tickets/{ticket_id}", headers=u_hdr)
    assert mine.status_code == 200
    assert mine.json()["messages"][-1]["senderRole"] == "ADMIN"
