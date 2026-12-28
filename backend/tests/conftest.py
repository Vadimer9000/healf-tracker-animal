from __future__ import annotations

from pathlib import Path
from typing import AsyncIterator

import pytest
import pytest_asyncio
from httpx import ASGITransport, AsyncClient

from app.ai.providers import AIProvider, ChatProviderInput, DocumentAttachment, get_ai_provider
from app.ai.schemas import (
    AiChatResult,
    AiChatVerificationReport,
    AnamnesisRequest,
    AnamnesisResult,
    AnalyzeDocumentResult,
    LabParameterItem,
    PetContext,
    ProposedChatAction,
    ProposedMedicationDraft,
    SpeciesRiskItem,
)
from app.config import Settings, get_settings
from app.db import init_schema, open_db
from app.errors import AppError
from app.main import create_app
from app.schemas import SupportAiChatResponse


class MockAIProvider(AIProvider):
    def __init__(self, *, configured: bool = True, should_fail: bool = False) -> None:
        self._configured = configured
        self._should_fail = should_fail
        self.analyze_calls = 0
        self.anamnesis_calls = 0
        self.chat_calls = 0

    @property
    def is_configured(self) -> bool:
        return self._configured

    async def analyze_document(
        self,
        pet_context: PetContext,
        attachments: list[DocumentAttachment],
    ) -> AnalyzeDocumentResult:
        self.analyze_calls += 1
        if self._should_fail:
            raise AppError(502, "AI_PROVIDER_ERROR", "Simulated provider outage")
        return AnalyzeDocumentResult(
            documentType="PRESCRIPTION",
            summary=f"Разобрано документов: {len(attachments)} для вида {pet_context.species}.",
            diagnosis="Респираторная инфекция",
            labParameters=[
                LabParameterItem(
                    name="WBC",
                    value="18.2",
                    unit="10^9/L",
                    referenceRange="5.5-15.0",
                    status="HIGH",
                    comment="Лейкоцитоз",
                )
            ],
            proposedMedications=[
                ProposedMedicationDraft(
                    medicationName="Энрофлоксацин",
                    dosageValue=0.05,
                    dosageUnitName="ML",
                    dosageDisplay="0.05 мл",
                    route="ORAL",
                    pattern="DAILY_FIXED_TIMES",
                    timesOfDayMinutes=[540, 1260],
                    durationDays=10,
                    priority="CRITICAL",
                    instructions="2 раза в день после еды",
                ),
                ProposedMedicationDraft(
                    medicationName="Глазные капли",
                    dosageValue=1.0,
                    dosageUnitName="DROP",
                    dosageDisplay="1 капля",
                    route="DROPS_EYES_EARS",
                    pattern="INTERVAL_HOURS",
                    intervalHours=8,
                    durationDays=5,
                    priority="REGULAR",
                ),
            ],
            speciesRisks=[
                SpeciesRiskItem(
                    severity="WARNING",
                    title="Проверка микродозировки",
                    detail="Для мелких животных критична точность расчёта по весу.",
                )
            ],
            watchFor48h=["Отказ от еды", "Хрипы и одышка"],
            questionsForVet=[
                "Нужна ли коррекция дозы при изменении веса?",
                "Чем поддержать ЖКТ во время курса?",
                "Когда контрольный осмотр?",
            ],
        )

    async def build_anamnesis(self, request: AnamnesisRequest) -> AnamnesisResult:
        self.anamnesis_calls += 1
        if self._should_fail:
            raise AppError(502, "AI_PROVIDER_ERROR", "Simulated provider outage")
        return AnamnesisResult(
            clinicalSummary=f"Сводка за {request.periodDays} дн. для {request.pet.name or 'питомца'}.",
            keyTrends=["Снижение веса на 4.2%"],
            redFlags=["Повышенная ЧДД во сне"],
            questionsForVet=["Требуется ли рентген?", "Нужна ли смена терапии?"],
        )

    async def chat(self, payload: ChatProviderInput) -> AiChatResult:
        self.chat_calls += 1
        if self._should_fail:
            raise AppError(502, "AI_PROVIDER_ERROR", "Simulated provider outage")
        transcript = "Рекс весит 18.5 килограмм" if payload.audio is not None else None
        return AiChatResult(
            threadTitle="Вес Рекса",
            replyText="Нашла запись веса для Рекса. Подтвердите добавление.",
            transcript=transcript,
            proposedActions=[
                ProposedChatAction(
                    actionId="act_1",
                    operation="CREATE",
                    entityType="weightRecords",
                    targetPetUuid="pet-1",
                    targetPetName="Рекс",
                    petResolutionConfidence="HIGH",
                    title="Вес: 18.5 кг",
                    summary="Добавить замер веса 18500 г для Рекса",
                    data={"weightGrams": 18500.0, "note": "из чата"},
                    attachUploadedIndices=[0] if payload.files else [],
                )
            ],
            questions=["Это сегодняшний замер?"],
            verification=AiChatVerificationReport(
                status="PASSED",
                summary="Орфография и логика проверены — расхождений не найдено.",
                checkedSources=[
                    src
                    for src, present in (
                        ("TEXT", bool(payload.message_text.strip())),
                        ("AUDIO", payload.audio is not None),
                        ("IMAGE", any(f.mime_type.startswith("image/") for f in payload.files)),
                        ("PDF", any(f.mime_type == "application/pdf" for f in payload.files)),
                    )
                    if present
                ],
            ),
        )

    async def support_chat(
        self,
        *,
        message: str,
        history: list[dict[str, str]],
        user_context: dict[str, str],
    ) -> SupportAiChatResponse:
        if self._should_fail:
            raise AppError(502, "AI_PROVIDER_ERROR", "Simulated provider outage")
        escalate = any(w in message.lower() for w in ("ошиб", "баг", "оплат", "не купи"))
        return SupportAiChatResponse(
            replyText="Попробуйте синхронизировать данные вручную или передать заявку администратору.",
            suggestedAction="Проверить раздел Аккаунт и облако",
            shouldEscalate=escalate,
            escalationCategory="BUG" if escalate else "QUESTION",
            escalationSubject=message[:80] if escalate else None,
            escalationSummary=f"Пользователь сообщил: {message}" if escalate else None,
            attemptedSolution="Предложена ручная синхронизация." if escalate else None,
        )


@pytest.fixture
def test_settings(tmp_path: Path) -> Settings:
    return Settings(
        jwt_secret="test-jwt-secret-key-for-unit-tests-only",
        environment="test",
        admin_token="test-admin-secret-token",
        database_path=str(tmp_path / "test_petpulse.db"),
        uploads_dir=str(tmp_path / "uploads"),
        access_token_minutes=60,
        refresh_token_days=30,
        ai_provider="gemini",
        ai_api_key="fake-key-for-mock",
        default_ai_monthly_quota=5,
        max_upload_mb=1,
        auth_rate_limit_per_minute=300,
    )


@pytest.fixture
def mock_ai() -> MockAIProvider:
    return MockAIProvider()


@pytest_asyncio.fixture
async def app_instance(test_settings: Settings, mock_ai: MockAIProvider):
    app = create_app()
    test_settings.uploads_path.mkdir(parents=True, exist_ok=True)
    db = await open_db(test_settings.db_path)
    await init_schema(db)
    app.state.db = db
    app.dependency_overrides[get_settings] = lambda: test_settings
    app.dependency_overrides[get_ai_provider] = lambda: mock_ai
    try:
        yield app
    finally:
        await db.close()


@pytest_asyncio.fixture
async def client(app_instance) -> AsyncIterator[AsyncClient]:
    transport = ASGITransport(app=app_instance)
    async with AsyncClient(transport=transport, base_url="http://testserver") as ac:
        yield ac


async def register_user(
    client: AsyncClient,
    email: str,
    password: str = "StrongPass123",
    display_name: str = "User",
) -> dict:
    resp = await client.post(
        "/v1/auth/register",
        json={"email": email, "password": password, "displayName": display_name},
    )
    assert resp.status_code == 201, resp.text
    return resp.json()


def auth_headers(access_token: str) -> dict[str, str]:
    return {"Authorization": f"Bearer {access_token}"}


def admin_headers(token: str = "test-admin-secret-token") -> dict[str, str]:
    return {"X-Admin-Token": token}
