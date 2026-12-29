from __future__ import annotations

import base64
import json

import pytest
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from httpx import AsyncClient

from app.entitlements import canonicalize_email_for_trial
from app.premium import grant_premium_for_email
from tests.conftest import MockAIProvider, auth_headers, register_user

MINIMAL_PDF = b"%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF"
MINIMAL_M4A = b"\x00\x00\x00\x18ftypM4A \x00\x00\x00\x00M4A mp42"


def _b64url_decode(val: str) -> bytes:
    pad = "=" * ((4 - len(val) % 4) % 4)
    return base64.urlsafe_b64decode(val + pad)


def test_canonicalize_email_for_trial():
    assert canonicalize_email_for_trial("a.b.c+spam@gmail.com") == "abc@gmail.com"
    assert canonicalize_email_for_trial("A.B+1@googlemail.com") == "ab@gmail.com"
    assert canonicalize_email_for_trial("user+tag@example.com") == "user@example.com"


@pytest.mark.asyncio
async def test_signed_entitlements_token_verification(client: AsyncClient, app_instance):
    user = await register_user(client, "sig@example.com", display_name="Sig")
    token = user["user"]["premiumStatus"]["entitlementsToken"]
    assert token and "." in token

    key_resp = await client.get("/v1/auth/entitlements-key")
    assert key_resp.status_code == 200
    key_info = key_resp.json()
    assert key_info["algorithm"] == "ECDSA_P256_SHA256"

    pub_key = serialization.load_der_public_key(base64.b64decode(key_info["publicKeySpkiBase64"]))
    assert isinstance(pub_key, ec.EllipticCurvePublicKey)

    payload_b64, sig_b64 = token.split(".", 1)
    sig_der = _b64url_decode(sig_b64)
    pub_key.verify(sig_der, payload_b64.encode("ascii"), ec.ECDSA(hashes.SHA256()))

    payload = json.loads(_b64url_decode(payload_b64).decode("utf-8"))
    assert payload["tier"] == "FREE"
    assert payload["prem"] is False
    assert payload["maxMem"] == 2
    assert payload["trialLim"] == 3
    assert payload["kid"] == key_info["keyId"]

    # Tampered payload must fail signature verification
    tampered = {**payload, "prem": True, "tier": "PREMIUM"}
    tampered_b64 = base64.urlsafe_b64encode(json.dumps(tampered).encode("utf-8")).rstrip(b"=").decode("ascii")
    with pytest.raises(InvalidSignature):
        pub_key.verify(sig_der, tampered_b64.encode("ascii"), ec.ECDSA(hashes.SHA256()))


@pytest.mark.asyncio
async def test_household_max_two_members_cooldown_and_symmetric_inheritance(client: AsyncClient, app_instance):
    db = app_instance.state.db
    u1 = await register_user(client, "h1@example.com", display_name="Owner")
    u2 = await register_user(client, "h2@example.com", display_name="Partner")
    u3 = await register_user(client, "h3@example.com", display_name="Third")
    await grant_premium_for_email(db, "h1@example.com", days=30, ai_quota=10)

    h1 = auth_headers(u1["accessToken"])
    h2 = auth_headers(u2["accessToken"])
    h3 = auth_headers(u3["accessToken"])

    # Only 1 active invite at a time (second replaces first)
    inv1 = await client.post("/v1/households/invite", headers=h1)
    inv2 = await client.post("/v1/households/invite", headers=h1)
    assert inv1.status_code == 201 and inv2.status_code == 201
    code1 = inv1.json()["code"]
    code2 = inv2.json()["code"]
    if code1 != code2:
        old_join = await client.post("/v1/households/join", json={"code": code1}, headers=h2)
        assert old_join.status_code == 404

    # Second member joins -> household is now full (2/2)
    join2 = await client.post("/v1/households/join", json={"code": code2}, headers=h2)
    assert join2.status_code == 200
    assert len(join2.json()["members"]) == 2
    assert join2.json()["maxMembers"] == 2

    # Cannot create new invite while full
    inv_full = await client.post("/v1/households/invite", headers=h1)
    assert inv_full.status_code == 409
    assert inv_full.json()["code"] == "HOUSEHOLD_FULL"

    # Symmetric inheritance: revoke Owner's Premium, grant Partner's Premium -> Owner inherits!
    await db.execute("UPDATE users SET is_premium = 0, premium_until = NULL WHERE email = 'h1@example.com'")
    await db.commit()
    await grant_premium_for_email(db, "h2@example.com", days=30, ai_quota=15)

    owner_me = await client.get("/v1/auth/me", headers=h1)
    assert owner_me.status_code == 200
    assert owner_me.json()["isPremium"] is True
    assert owner_me.json()["premiumStatus"]["hasOwnPremium"] is False
    assert owner_me.json()["premiumStatus"]["inheritedFromHouseholdOwner"] is True
    assert owner_me.json()["premiumStatus"]["aiQuotaLimit"] == 15

    # Partner leaves -> triggers 30-day cooldown on BOTH household and leaving user
    leave_resp = await client.post("/v1/households/leave", headers=h2)
    assert leave_resp.status_code == 200

    await grant_premium_for_email(db, "h1@example.com", days=30, ai_quota=10)
    cooldown_inv = await client.post("/v1/households/invite", headers=h1)
    assert cooldown_inv.status_code == 409
    assert cooldown_inv.json()["code"] == "HOUSEHOLD_COOLDOWN_ACTIVE"

    # User who left cannot immediately join a third user's household either
    await grant_premium_for_email(db, "h3@example.com", days=30, ai_quota=10)
    inv3 = await client.post("/v1/households/invite", headers=h3)
    assert inv3.status_code == 201
    user_cd_join = await client.post("/v1/households/join", json={"code": inv3.json()["code"]}, headers=h2)
    assert user_cd_join.status_code == 409
    assert user_cd_join.json()["code"] == "USER_HOUSEHOLD_COOLDOWN_ACTIVE"


@pytest.mark.asyncio
async def test_free_ai_trial_media_block_and_delete_account_antiabuse(
    client: AsyncClient,
    mock_ai: MockAIProvider,
):
    u = await register_user(client, "trial.user+1@gmail.com", display_name="Trial")
    h = auth_headers(u["accessToken"])

    # Document analysis requires Premium
    doc_resp = await client.post(
        "/v1/ai/analyze-document",
        data={"petContextJson": json.dumps({"species": "CAT"})},
        files=[("files", ("rx.pdf", MINIMAL_PDF, "application/pdf"))],
        headers=h,
    )
    assert doc_resp.status_code == 403
    assert doc_resp.json()["code"] == "PREMIUM_REQUIRED"

    # Media attachments in chat require Premium
    audio_resp = await client.post(
        "/v1/ai/chat",
        data={"householdContextJson": "{}"},
        files={"audio": ("voice.m4a", MINIMAL_M4A, "audio/mp4")},
        headers=h,
    )
    assert audio_resp.status_code == 403
    assert audio_resp.json()["code"] == "PREMIUM_REQUIRED"

    # 3 text-only trial calls succeed (2 chat + 1 anamnesis)
    for i in range(2):
        r = await client.post(
            "/v1/ai/chat",
            data={"householdContextJson": "{}", "messageText": f"Привет {i}"},
            headers=h,
        )
        assert r.status_code == 200, r.text
        assert r.json()["quotaRemaining"] == 2 - i

    anam = await client.post(
        "/v1/ai/anamnesis",
        json={"pet": {"species": "CAT", "name": "Мурка"}, "periodDays": 14},
        headers=h,
    )
    assert anam.status_code == 200
    assert anam.json()["quotaRemaining"] == 0

    # 4th call blocked
    r4 = await client.post(
        "/v1/ai/chat",
        data={"householdContextJson": "{}", "messageText": "Ещё вопрос"},
        headers=h,
    )
    assert r4.status_code == 403
    assert r4.json()["code"] == "PREMIUM_REQUIRED"

    # Delete account & re-register with Gmail alias -> trial MUST stay exhausted!
    del_resp = await client.post("/v1/auth/delete-account", json={"password": "StrongPass123"}, headers=h)
    assert del_resp.status_code == 200

    u_alias = await register_user(client, "trialuser+2@googlemail.com", display_name="Alias")
    h_alias = auth_headers(u_alias["accessToken"])
    assert u_alias["user"]["premiumStatus"]["aiTrialRemaining"] == 0

    blocked_alias = await client.post(
        "/v1/ai/chat",
        data={"householdContextJson": "{}", "messageText": "Обойти триал"},
        headers=h_alias,
    )
    assert blocked_alias.status_code == 403
    assert blocked_alias.json()["code"] == "PREMIUM_REQUIRED"
    assert mock_ai.chat_calls == 2
    assert mock_ai.anamnesis_calls == 1


@pytest.mark.asyncio
async def test_support_reply_reopens_resolved_ticket(client: AsyncClient):
    from tests.conftest import admin_headers

    user = await register_user(client, "reopen@example.com", display_name="Reopen")
    u_hdr = auth_headers(user["accessToken"])
    a_hdr = admin_headers()

    created = await client.post(
        "/v1/support/tickets",
        headers=u_hdr,
        json={"category": "QUESTION", "subject": "Вопрос", "message": "Помогите"},
    )
    assert created.status_code == 201
    tid = created.json()["id"]

    resolved = await client.post(
        f"/v1/admin/support/tickets/{tid}/status",
        headers=a_hdr,
        json={"status": "RESOLVED"},
    )
    assert resolved.status_code == 200
    assert resolved.json()["status"] == "RESOLVED"

    follow_up = await client.post(
        f"/v1/support/tickets/{tid}/messages",
        headers=u_hdr,
        json={"body": "Уточнение по вопросу"},
    )
    assert follow_up.status_code == 200
    assert follow_up.json()["status"] == "OPEN"
