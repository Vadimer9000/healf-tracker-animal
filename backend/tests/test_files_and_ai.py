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
MINIMAL_M4A = b"\x00\x00\x00\x18ftypM4A \x00\x00\x00\x00M4A mp42"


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


@pytest.mark.asyncio
async def test_gemini_provider_fallback_on_transient_errors(monkeypatch):
    import httpx
    from app.ai.providers import GeminiProvider
    from app.config import Settings
    from app.errors import AppError

    settings = Settings(
        ai_provider="gemini",
        ai_api_key="dummy-test-key",
        ai_model="gemini-primary",
        ai_fallback_models="gemini-primary, gemini-fb-1, gemini-fb-2, gemini-fb-1",
    )
    assert settings.parsed_ai_fallback_models == ["gemini-fb-1", "gemini-fb-2"]
    provider = GeminiProvider(settings)

    # 1. 503 -> 429 -> 200 succeeds on gemini-fb-2
    called_urls: list[str] = []

    class FakeClientSequence:
        def __init__(self, responses):
            self._responses = list(responses)

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, json=None, headers=None):
            called_urls.append(url)
            item = self._responses.pop(0)
            if isinstance(item, Exception):
                raise item
            return item

    ok_resp = httpx.Response(
        200,
        json={"candidates": [{"content": {"parts": [{"text": '{"ok": true}'}]}}]},
    )
    seq_client = FakeClientSequence([
        httpx.Response(503),
        httpx.Response(429),
        ok_resp,
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: seq_client)
    out = await provider._generate_json("sys", [{"text": "hi"}])
    assert out == '{"ok": true}'
    assert len(called_urls) == 3
    assert "gemini-primary" in called_urls[0]
    assert "gemini-fb-1" in called_urls[1]
    assert "gemini-fb-2" in called_urls[2]

    # 2. ReadTimeout -> ConnectTimeout -> 200 falls back cleanly
    called_urls.clear()
    timeout_client = FakeClientSequence([
        httpx.ReadTimeout("read timeout"),
        httpx.ConnectTimeout("connect timeout"),
        ok_resp,
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: timeout_client)
    out2 = await provider._generate_json("sys", [{"text": "hi"}])
    assert out2 == '{"ok": true}'
    assert len(called_urls) == 3

    # 3. All models return 503 -> raises 503 AI_PROVIDER_OVERLOADED
    called_urls.clear()
    overload_client = FakeClientSequence([
        httpx.Response(503),
        httpx.Response(503),
        httpx.Response(503),
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: overload_client)
    with pytest.raises(AppError) as exc_info:
        await provider._generate_json("sys", [{"text": "hi"}])
    assert exc_info.value.status_code == 503
    assert exc_info.value.code == "AI_PROVIDER_OVERLOADED"
    assert len(called_urls) == 3

    # 4. Non-transient 400 fails immediately without fallback
    called_urls.clear()
    bad_req_client = FakeClientSequence([
        httpx.Response(400),
        ok_resp,
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: bad_req_client)
    with pytest.raises(AppError) as exc_400:
        await provider._generate_json("sys", [{"text": "hi"}])
    assert exc_400.value.status_code == 502
    assert len(called_urls) == 1


@pytest.mark.asyncio
async def test_ai_chat_audio_text_files_and_quota(
    client: AsyncClient,
    app_instance,
    mock_ai: MockAIProvider,
):
    u = await register_user(client, "chat@example.com", display_name="Chat User")
    await grant_premium_for_email(app_instance.state.db, "chat@example.com", days=30, ai_quota=3)
    headers = auth_headers(u["accessToken"])

    # Audio upload via /v1/files is supported
    up_audio = await client.post(
        "/v1/files",
        files={"file": ("voice.m4a", MINIMAL_M4A, "audio/mp4")},
        headers=headers,
    )
    assert up_audio.status_code == 201, up_audio.text

    ctx_json = json.dumps({"pets": [{"uuid": "pet-1", "name": "Рекс", "species": "DOG"}]})

    # Empty input rejected
    empty_resp = await client.post(
        "/v1/ai/chat",
        data={"householdContextJson": ctx_json, "messageText": "   "},
        headers=headers,
    )
    assert empty_resp.status_code == 400
    assert empty_resp.json()["code"] == "EMPTY_CHAT_INPUT"

    # Voice + photo chat succeeds and consumes 1 quota
    chat_resp = await client.post(
        "/v1/ai/chat",
        data={
            "householdContextJson": ctx_json,
            "historyJson": "[]",
            "pendingDraftsJson": "[]",
            "messageText": "",
        },
        files=[
            ("audio", ("voice.m4a", MINIMAL_M4A, "audio/mp4")),
            ("files", ("scale.jpg", MINIMAL_JPEG, "image/jpeg")),
        ],
        headers=headers,
    )
    assert chat_resp.status_code == 200, chat_resp.text
    body = chat_resp.json()
    assert body["transcript"] == "Рекс весит 18.5 килограмм"
    assert body["proposedActions"][0]["entityType"] == "weightRecords"
    assert body["proposedActions"][0]["attachUploadedIndices"] == [0]
    assert body["verification"]["status"] == "PASSED"
    assert set(body["verification"]["checkedSources"]) == {"AUDIO", "IMAGE"}
    assert body["quotaRemaining"] == 2
    assert mock_ai.chat_calls == 1

    # Invalid audio magic rejected
    bad_audio = await client.post(
        "/v1/ai/chat",
        data={"householdContextJson": ctx_json},
        files=[("audio", ("fake.m4a", b"not-audio", "audio/mp4"))],
        headers=headers,
    )
    assert bad_audio.status_code == 400
    assert bad_audio.json()["code"] == "INVALID_FILE_SIGNATURE"


@pytest.mark.asyncio
async def test_gemini_media_resolution_thought_filter_and_repair(monkeypatch):
    import httpx
    from app.ai.providers import DocumentAttachment, GeminiProvider
    from app.ai.schemas import AnalyzeDocumentResult, PetContext
    from app.config import Settings

    settings = Settings(
        ai_provider="gemini",
        ai_api_key="dummy-test-key",
        ai_model="gemini-2.5-flash",
        ai_fallback_models="gemini-fb-1",
    )
    provider = GeminiProvider(settings)

    captured_bodies: list[dict] = []

    class FakeClient:
        def __init__(self, responses):
            self._responses = list(responses)

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, json=None, headers=None):
            import copy
            captured_bodies.append(copy.deepcopy(json))
            return self._responses.pop(0)

    # 1. Strips mediaResolution automatically if model returns HTTP 400 complaining about it,
    #    and ignores internal "thought": True parts when concatenating text.
    client_seq = FakeClient([
        httpx.Response(400, json={"error": {"message": "Unknown name mediaResolution"}}),
        httpx.Response(
            200,
            json={
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {"text": "internal reasoning", "thought": True},
                                {"text": '{"documentType":"LAB_RESULTS","summary":"ok","labParameters":[],"proposedMedications":[],"speciesRisks":[],"watchFor48h":[],"questionsForVet":[]}'},
                            ]
                        }
                    }
                ]
            },
        ),
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: client_seq)
    result = await provider.analyze_document(
        PetContext(name="Буся", species="RAT"),
        [DocumentAttachment(filename="lab.jpg", mime_type="image/jpeg", data=MINIMAL_JPEG)],
    )
    assert result.documentType == "LAB_RESULTS"
    assert result.summary == "ok"
    assert len(captured_bodies) == 2
    assert captured_bodies[0]["generationConfig"]["mediaResolution"] == "MEDIA_RESOLUTION_HIGH"
    assert "mediaResolution" not in captured_bodies[1]["generationConfig"]

    # 2. One-shot self-repair pass when first response fails schema validation
    captured_bodies.clear()
    repair_seq = FakeClient([
        httpx.Response(
            200,
            json={
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {"text": '{"documentType":"INVALID_TYPE","summary":"bad"}'}
                            ]
                        }
                    }
                ]
            },
        ),
        httpx.Response(
            200,
            json={
                "candidates": [
                    {
                        "content": {
                            "parts": [
                                {"text": '{"documentType":"PRESCRIPTION","summary":"fixed","labParameters":[],"proposedMedications":[],"speciesRisks":[],"watchFor48h":[],"questionsForVet":[]}'}
                            ]
                        }
                    }
                ]
            },
        ),
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: repair_seq)
    repaired = await provider._generate_and_parse(
        "sys",
        [{"text": "analyze"}],
        AnalyzeDocumentResult,
        temperature=0.1,
    )
    assert repaired.documentType == "PRESCRIPTION"
    assert repaired.summary == "fixed"
    assert len(captured_bodies) == 2
    assert captured_bodies[1]["generationConfig"]["temperature"] == 0.0


@pytest.mark.asyncio
async def test_openai_compat_uses_high_image_detail(monkeypatch):
    import httpx
    from app.ai.providers import DocumentAttachment, OpenAICompatibleProvider
    from app.ai.schemas import PetContext
    from app.config import Settings

    settings = Settings(
        ai_provider="openai_compatible",
        ai_api_key="dummy-key",
        ai_model="gpt-4o-mini",
    )
    provider = OpenAICompatibleProvider(settings)
    captured: list[dict] = []

    class FakeClient:
        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, json=None, headers=None):
            captured.append(json)
            return httpx.Response(
                200,
                json={
                    "choices": [
                        {
                            "message": {
                                "content": '{"documentType":"PRESCRIPTION","summary":"ok"}'
                            }
                        }
                    ]
                },
            )

    monkeypatch.setattr(provider, "_make_client", lambda: FakeClient())
    res = await provider.analyze_document(
        PetContext(name="Мурзик", species="CAT"),
        [DocumentAttachment(filename="rx.jpg", mime_type="image/jpeg", data=MINIMAL_JPEG)],
    )
    assert res.documentType == "PRESCRIPTION"
    image_blocks = [
        part for part in captured[0]["messages"][1]["content"] if part.get("type") == "image_url"
    ]
    assert len(image_blocks) == 1
    assert image_blocks[0]["image_url"]["detail"] == "high"
    assert captured[0]["temperature"] == 0.1


@pytest.mark.asyncio
async def test_gemini_chat_runs_post_proposal_verification_pass(monkeypatch):
    import copy
    import httpx
    from app.ai.providers import ChatProviderInput, DocumentAttachment, GeminiProvider
    from app.config import Settings

    settings = Settings(
        ai_provider="gemini",
        ai_api_key="dummy-test-key",
        ai_model="gemini-2.5-flash",
    )
    provider = GeminiProvider(settings)
    captured_bodies: list[dict] = []

    class FakeClient:
        def __init__(self, responses):
            self._responses = list(responses)

        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, json=None, headers=None):
            captured_bodies.append(copy.deepcopy(json))
            return self._responses.pop(0)

    draft_json = json.dumps({
        "threadTitle": "Вес Рекса",
        "replyText": "Запишу вес 420 г.",
        "transcript": None,
        "proposedActions": [
            {
                "actionId": "act_1",
                "operation": "CREATE",
                "entityType": "weightRecords",
                "targetPetUuid": "pet-1",
                "targetPetName": "Рекс",
                "petResolutionConfidence": "HIGH",
                "title": "Вес: 420 г",
                "summary": "Добавить вес Рексу",
                "data": {"weightGrams": 420.0},
            }
        ],
        "warnings": [],
        "questions": [],
    }, ensure_ascii=False)

    verify_json = json.dumps({
        "verification": {
            "status": "PASSED",  # intentionally wrong: should be upgraded to CORRECTED
            "summary": "",
            "checkedSources": ["TEXT"],
            "corrections": [
                {
                    "actionId": "act_1",
                    "field": "weightGrams",
                    "before": "420",
                    "after": "4200",
                    "reason": "В тексте 4.2 кг — перевод в граммы",
                }
            ],
            "issues": [],
        },
        "replyText": "Запишу вес 4.2 кг (исправил ошибку единиц).",
        "proposedActions": [
            {
                "actionId": "act_1",
                "operation": "CREATE",
                "entityType": "weightRecords",
                "targetPetUuid": "pet-1",
                "targetPetName": "Рекс",
                "petResolutionConfidence": "HIGH",
                "title": "Вес: 4.2 кг",
                "summary": "Добавить вес 4200 г Рексу",
                "data": {"weightGrams": 4200.0},
            }
        ],
        "warnings": [],
        "questions": [],
    }, ensure_ascii=False)

    # 1. With proposedActions + photo + PDF: runs 2nd pass with temp=0.0, high res, and all media
    client_1 = FakeClient([
        httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": draft_json}]}}]}),
        httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": verify_json}]}}]}),
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: client_1)
    payload = ChatProviderInput(
        household_context_json='{"pets":[{"uuid":"pet-1","name":"Рекс","species":"DOG"}]}',
        history_json="[]",
        pending_drafts_json="[]",
        message_text="Рекс весит 4.2 кг",
        audio=None,
        files=[
            DocumentAttachment(filename="scale.jpg", mime_type="image/jpeg", data=MINIMAL_JPEG),
            DocumentAttachment(filename="visit.pdf", mime_type="application/pdf", data=MINIMAL_PDF),
        ],
    )
    res = await provider.chat(payload)
    assert len(captured_bodies) == 2
    assert captured_bodies[1]["generationConfig"]["temperature"] == 0.0
    assert captured_bodies[1]["generationConfig"]["mediaResolution"] == "MEDIA_RESOLUTION_HIGH"
    verify_parts = captured_bodies[1]["contents"][0]["parts"]
    assert sum(1 for p in verify_parts if "inline_data" in p) == 2
    assert res.proposedActions[0].data["weightGrams"] == 4200.0
    assert res.replyText == "Запишу вес 4.2 кг (исправил ошибку единиц)."
    assert res.verification is not None
    assert res.verification.status == "CORRECTED"
    assert set(res.verification.checkedSources) == {"TEXT", "IMAGE", "PDF"}
    assert len(res.verification.corrections) == 1

    # 2. Pure Q&A without proposedActions: skips 2nd pass
    captured_bodies.clear()
    qa_json = json.dumps({
        "replyText": "Сегодня синулокс уже давали в 09:00.",
        "proposedActions": [],
    }, ensure_ascii=False)
    monkeypatch.setattr(
        provider,
        "_make_client",
        lambda: FakeClient([
            httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": qa_json}]}}]}),
        ]),
    )
    qa_res = await provider.chat(
        ChatProviderInput(
            household_context_json="{}",
            history_json="[]",
            pending_drafts_json="[]",
            message_text="Дали ли сегодня синулокс?",
            audio=None,
            files=[],
        )
    )
    assert len(captured_bodies) == 1
    assert qa_res.verification is None

    # 3. Verification pass failure degrades gracefully to SKIPPED without losing draft
    captured_bodies.clear()
    client_3 = FakeClient([
        httpx.Response(200, json={"candidates": [{"content": {"parts": [{"text": draft_json}]}}]}),
        httpx.Response(503),
        httpx.Response(503),
        httpx.Response(503),
        httpx.Response(503),
    ])
    monkeypatch.setattr(provider, "_make_client", lambda: client_3)
    skip_res = await provider.chat(payload)
    assert len(skip_res.proposedActions) == 1
    assert skip_res.verification is not None
    assert skip_res.verification.status == "SKIPPED"
    assert set(skip_res.verification.checkedSources) == {"TEXT", "IMAGE", "PDF"}


def test_merge_verified_chat_result_guards():
    from app.ai.providers import _merge_verified_chat_result
    from app.ai.schemas import (
        AiChatResult,
        AiChatVerificationOutput,
        AiChatVerificationReport,
        ChatVerificationIssue,
        ProposedChatAction,
    )

    draft = AiChatResult(
        replyText="Черновик",
        proposedActions=[
            ProposedChatAction(
                actionId="act_1",
                operation="CREATE",
                entityType="weightRecords",
                title="Вес: 4.2 кг",
                data={"weightGrams": 4200.0},
            )
        ],
    )
    verified_rejected = AiChatVerificationOutput(
        verification=AiChatVerificationReport(
            status="PASSED",
            issues=[
                ChatVerificationIssue(
                    actionId="act_1",
                    severity="WARNING",
                    category="SAFETY",
                    message="Проверьте дозировку с врачом",
                )
            ],
        ),
        proposedActions=[],  # verifier intentionally removed bad action
    )
    merged_rejected = _merge_verified_chat_result(draft, verified_rejected, ["TEXT", "IMAGE"])
    assert merged_rejected.proposedActions == []
    assert merged_rejected.verification is not None
    assert merged_rejected.verification.status == "NEEDS_ATTENTION"
    assert merged_rejected.verification.checkedSources == ["TEXT", "IMAGE"]

    verified_skipped = AiChatVerificationOutput(
        verification=AiChatVerificationReport(status="SKIPPED"),
        proposedActions=[],
    )
    merged_skipped = _merge_verified_chat_result(draft, verified_skipped, ["TEXT", "IMAGE"])
    assert len(merged_skipped.proposedActions) == 1


@pytest.mark.asyncio
async def test_ai_chat_jobs_async_idempotency_and_quota(
    client: AsyncClient,
    app_instance,
    mock_ai: MockAIProvider,
):
    import asyncio

    u = await register_user(client, "jobs@example.com", display_name="Jobs User")
    await grant_premium_for_email(app_instance.state.db, "jobs@example.com", days=30, ai_quota=2)
    headers = auth_headers(u["accessToken"])

    ctx_json = json.dumps({"pets": [{"uuid": "pet-1", "name": "Рекс", "species": "DOG"}]})
    form = {
        "householdContextJson": ctx_json,
        "historyJson": "[]",
        "pendingDraftsJson": "[]",
        "messageText": "Рекс весит 18.5 кг",
        "threadUuid": "thread-1",
        "clientMessageId": "msg-idem-1",
    }

    r1 = await client.post("/v1/ai/chat/jobs", data=form, headers=headers)
    assert r1.status_code == 202, r1.text
    job1 = r1.json()
    assert job1["status"] in ("QUEUED", "RUNNING", "DONE")

    # Duplicate clientMessageId returns same job without double-charging
    r2 = await client.post("/v1/ai/chat/jobs", data=form, headers=headers)
    assert r2.status_code == 202
    assert r2.json()["jobId"] == job1["jobId"]

    # Wait briefly for background task to complete
    final_job = job1
    for _ in range(30):
        poll = await client.get(f"/v1/ai/jobs/{job1['jobId']}", headers=headers)
        assert poll.status_code == 200
        final_job = poll.json()
        if final_job["status"] in ("DONE", "ERROR"):
            break
        await asyncio.sleep(0.05)

    assert final_job["status"] == "DONE"
    assert final_job["result"]["proposedActions"][0]["entityType"] == "weightRecords"
    assert final_job["quotaRemaining"] == 1
    assert mock_ai.chat_calls == 1

    listing = await client.get("/v1/ai/jobs?since=0", headers=headers)
    assert listing.status_code == 200
    assert any(j["jobId"] == job1["jobId"] for j in listing.json()["jobs"])


@pytest.mark.asyncio
async def test_openai_compat_chat_runs_verification_pass(monkeypatch):
    import httpx
    from app.ai.providers import ChatProviderInput, DocumentAttachment, OpenAICompatibleProvider
    from app.config import Settings

    settings = Settings(
        ai_provider="openai_compatible",
        ai_api_key="dummy-key",
        ai_model="gpt-4o-mini",
    )
    provider = OpenAICompatibleProvider(settings)
    captured: list[dict] = []
    responses = [
        json.dumps({
            "replyText": "Добавлю вес",
            "proposedActions": [{
                "actionId": "act_1",
                "operation": "CREATE",
                "entityType": "weightRecords",
                "title": "Вес: 4.2 кг",
                "data": {"weightGrams": 4200.0},
            }],
        }, ensure_ascii=False),
        json.dumps({
            "verification": {
                "status": "PASSED",
                "summary": "Всё корректно.",
                "checkedSources": ["TEXT", "IMAGE"],
                "corrections": [],
                "issues": [],
            },
            "proposedActions": [{
                "actionId": "act_1",
                "operation": "CREATE",
                "entityType": "weightRecords",
                "title": "Вес: 4.2 кг",
                "data": {"weightGrams": 4200.0},
            }],
        }, ensure_ascii=False),
    ]

    class FakeClient:
        async def __aenter__(self):
            return self

        async def __aexit__(self, *args):
            return None

        async def post(self, url, json=None, headers=None):
            captured.append(json)
            return httpx.Response(
                200,
                json={"choices": [{"message": {"content": responses.pop(0)}}]},
            )

    monkeypatch.setattr(provider, "_make_client", lambda: FakeClient())
    res = await provider.chat(
        ChatProviderInput(
            household_context_json="{}",
            history_json="[]",
            pending_drafts_json="[]",
            message_text="4.2 кг",
            audio=None,
            files=[DocumentAttachment(filename="w.jpg", mime_type="image/jpeg", data=MINIMAL_JPEG)],
        )
    )
    assert len(captured) == 2
    assert captured[1]["temperature"] == 0.0
    assert res.verification is not None
    assert res.verification.status == "PASSED"
    image_blocks = [
        part for part in captured[1]["messages"][1]["content"] if part.get("type") == "image_url"
    ]
    assert len(image_blocks) == 1
    assert image_blocks[0]["image_url"]["detail"] == "high"
