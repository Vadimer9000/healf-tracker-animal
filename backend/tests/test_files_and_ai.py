from __future__ import annotations

import json

import pytest
from pydantic import ValidationError
from httpx import AsyncClient

from app.ai.providers import extract_json_object, get_ai_provider
from app.ai.schemas import ProposedMedicationDraft
from app.premium import grant_premium_for_email
from tests.conftest import MockAIProvider, auth_headers, register_user

MINIMAL_JPEG = b"\xff\xd8\xff\xe0\x00\x10JFIF\x00\x01\x01\x00\x00\x01\x00\x01\x00\x00\xff\xd9"
MINIMAL_PDF = b"%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF"


def test_extract_json_object_strips_markdown_fences():
    raw = "```json\n{\"summary\": \"ok\", \"documentType\": \"OTHER\"}\n```"
    parsed = extract_json_object(raw)
    assert parsed == {"summary": "ok", "documentType": "OTHER"}


def test_dosage_unit_matches_android_exact_enum():
    for valid_unit in ("ML", "TABLET", "DROP", "GRAM"):
        draft = ProposedMedicationDraft(
            medicationName="Test",
            dosageValue=0.5,
            dosageUnitName=valid_unit,
            dosageDisplay="0.5",
        )
        assert draft.dosageUnitName == valid_unit

    for invalid_unit in ("DROPS", "GRAMS"):
        with pytest.raises(ValidationError):
            ProposedMedicationDraft(
                medicationName="Test",
                dosageValue=1.0,
                dosageUnitName=invalid_unit,
                dosageDisplay="1",
            )


@pytest.mark.asyncio
async def test_files_upload_dedup_download_and_isolation(client: AsyncClient, app_instance):
    u1 = await register_user(client, "f1@example.com", display_name="User1")
    u2 = await register_user(client, "f2@example.com", display_name="User2")
    await grant_premium_for_email(app_instance.state.db, "f1@example.com", days=30)
    await grant_premium_for_email(app_instance.state.db, "f2@example.com", days=30)
    h1 = auth_headers(u1["accessToken"])
    h2 = auth_headers(u2["accessToken"])

    # Reject wrong MIME
    bad_mime = await client.post(
        "/v1/files",
        files={"file": ("evil.txt", b"hello", "text/plain")},
        headers=h1,
    )
    assert bad_mime.status_code == 400
    assert bad_mime.json()["code"] == "UNSUPPORTED_MEDIA_TYPE"

    # Reject spoofed magic bytes
    bad_magic = await client.post(
        "/v1/files",
        files={"file": ("fake.jpg", b"not-a-jpeg", "image/jpeg")},
        headers=h1,
    )
    assert bad_magic.status_code == 400
    assert bad_magic.json()["code"] == "INVALID_FILE_SIGNATURE"

    # First upload
    up1 = await client.post(
        "/v1/files",
        files={"file": ("lab.jpg", MINIMAL_JPEG, "image/jpeg")},
        headers=h1,
    )
    assert up1.status_code == 201
    meta1 = up1.json()
    assert meta1["deduplicated"] is False

    # Second upload of identical bytes in same household deduplicates
    up2 = await client.post(
        "/v1/files",
        files={"file": ("lab_copy.jpg", MINIMAL_JPEG, "image/jpeg")},
        headers=h1,
    )
    assert up2.status_code == 201
    assert up2.json()["fileId"] == meta1["fileId"]
    assert up2.json()["deduplicated"] is True

    # Download with ETag
    dl = await client.get(f"/v1/files/{meta1['fileId']}", headers=h1)
    assert dl.status_code == 200
    assert dl.content == MINIMAL_JPEG
    assert dl.headers["content-type"] == "image/jpeg"
    etag = dl.headers["etag"]

    dl_304 = await client.get(
        f"/v1/files/{meta1['fileId']}",
        headers={**h1, "If-None-Match": etag},
    )
    assert dl_304.status_code == 304

    # Another household cannot download it
    forbidden_dl = await client.get(f"/v1/files/{meta1['fileId']}", headers=h2)
    assert forbidden_dl.status_code == 404
    assert forbidden_dl.json()["code"] == "FILE_NOT_FOUND"


@pytest.mark.asyncio
async def test_ai_analyze_anamnesis_quota_and_errors(
    client: AsyncClient,
    app_instance,
    mock_ai: MockAIProvider,
):
    u = await register_user(client, "ai@example.com", display_name="AI User")
    await grant_premium_for_email(app_instance.state.db, "ai@example.com", days=30, ai_quota=2)
    headers = auth_headers(u["accessToken"])

    pet_ctx = {
        "name": "Буся",
        "species": "RAT",
        "weightGrams": 410,
        "currentMedications": ["Юнидокс"],
    }

    # Analyze document (uses 1 of 2 quota)
    resp = await client.post(
        "/v1/ai/analyze-document",
        data={"petContextJson": json.dumps(pet_ctx)},
        files=[("files", ("rx.pdf", MINIMAL_PDF, "application/pdf"))],
        headers=headers,
    )
    assert resp.status_code == 200, resp.text
    data = resp.json()
    assert data["documentType"] == "PRESCRIPTION"
    assert len(data["proposedMedications"]) == 2
    assert data["proposedMedications"][0]["dosageUnitName"] == "ML"
    assert data["proposedMedications"][1]["dosageUnitName"] == "DROP"
    assert len(data["speciesRisks"]) == 1
    assert data["disclaimer"]
    assert data["quotaRemaining"] == 1
    assert mock_ai.analyze_calls == 1

    # Anamnesis (uses 2 of 2 quota)
    anam = await client.post(
        "/v1/ai/anamnesis",
        json={
            "pet": pet_ctx,
            "periodDays": 14,
            "weightSummary": "430 -> 410 г",
            "symptoms": ["Порфирин"],
        },
        headers=headers,
    )
    assert anam.status_code == 200
    assert anam.json()["quotaRemaining"] == 0
    assert anam.json()["clinicalSummary"]
    assert anam.json()["disclaimer"]

    # Third call hits 429 AI_QUOTA_EXCEEDED
    blocked = await client.post(
        "/v1/ai/anamnesis",
        json={"pet": pet_ctx, "periodDays": 7},
        headers=headers,
    )
    assert blocked.status_code == 429
    assert blocked.json()["code"] == "AI_QUOTA_EXCEEDED"

    # Unconfigured provider returns 503 AI_NOT_CONFIGURED
    app_instance.dependency_overrides[get_ai_provider] = lambda: MockAIProvider(configured=False)
    unconf = await client.post(
        "/v1/ai/anamnesis",
        json={"pet": pet_ctx, "periodDays": 7},
        headers=headers,
    )
    assert unconf.status_code == 503
    assert unconf.json()["code"] == "AI_NOT_CONFIGURED"

    # Provider error does not consume quota
    await grant_premium_for_email(app_instance.state.db, "ai@example.com", days=30, ai_quota=5)
    app_instance.dependency_overrides[get_ai_provider] = lambda: MockAIProvider(should_fail=True)
    err_resp = await client.post(
        "/v1/ai/anamnesis",
        json={"pet": pet_ctx, "periodDays": 7},
        headers=headers,
    )
    assert err_resp.status_code == 502
    assert err_resp.json()["code"] == "AI_PROVIDER_ERROR"
    me = await client.get("/v1/auth/me", headers=headers)
    assert me.json()["aiQuotaUsedThisMonth"] == 2
    assert me.json()["aiQuotaRemaining"] == 3
