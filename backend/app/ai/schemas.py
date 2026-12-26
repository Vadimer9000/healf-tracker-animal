from __future__ import annotations

from typing import Any, Literal

from pydantic import BaseModel, Field, field_validator

DEFAULT_DISCLAIMER = (
    "Ответ сформирован ИИ исключительно в справочных целях и не заменяет очный осмотр, "
    "диагностику и назначения ветеринарного врача. Любые изменения дозировок или схемы лечения "
    "обязательно согласуйте со специалистом."
)

ChatActionOperation = Literal["CREATE", "UPDATE", "DELETE"]
VerificationStatus = Literal["PASSED", "CORRECTED", "NEEDS_ATTENTION", "SKIPPED"]
VerificationSource = Literal["TEXT", "AUDIO", "IMAGE", "PDF"]
VerificationIssueCategory = Literal[
    "SPELLING",
    "LOGIC",
    "SOURCE_MISMATCH",
    "SAFETY",
    "MISSING_DATA",
]
ChatEntityType = Literal[
    "pets",
    "weightRecords",
    "temperatureRecords",
    "breathingRecords",
    "symptomLogs",
    "treatmentEpisodes",
    "medicationSchedules",
    "preventativeRecords",
    "foodProfiles",
    "foodTransitions",
    "taskActionLogs",
    "vetClinics",
    "vetDoctors",
    "vetVisits",
    "customMetrics",
    "customMetricRecords",
]
PetResolutionConfidence = Literal["HIGH", "LOW", "AMBIGUOUS", "NEW_PET"]

DocumentType = Literal[
    "LAB_RESULTS",
    "PRESCRIPTION",
    "CLINIC_SUMMARY",
    "ULTRASOUND_XRAY",
    "OTHER",
]
LabParameterStatus = Literal["NORMAL", "LOW", "HIGH", "CRITICAL", "UNKNOWN"]
# Exact enum names from Android MicroDosageLogic.kt (singular DROP and GRAM!)
DosageUnitName = Literal["ML", "TABLET", "DROP", "GRAM"]
# Exact enum names from Android CareModels.kt
MedicationRouteName = Literal[
    "ORAL",
    "INJECTION",
    "DROPS_EYES_EARS",
    "TOPICAL",
    "INHALATION",
    "OTHER",
]
SchedulePatternName = Literal[
    "DAILY_FIXED_TIMES",
    "INTERVAL_HOURS",
    "EVERY_N_DAYS",
]
ReminderPriorityName = Literal["CRITICAL", "REGULAR", "ADVANCE"]
RiskSeverity = Literal["INFO", "WARNING", "CRITICAL"]


class PetContext(BaseModel):
    name: str | None = Field(default=None, max_length=100)
    species: str = Field(default="CUSTOM", max_length=40)
    customSpeciesName: str | None = Field(default=None, max_length=80)
    breed: str | None = Field(default=None, max_length=100)
    sex: str | None = Field(default=None, max_length=20)
    isNeutered: bool | None = None
    ageText: str | None = Field(default=None, max_length=80)
    weightGrams: float | None = Field(default=None, gt=0)
    allergies: str | None = Field(default=None, max_length=1000)
    chronicConditions: str | None = Field(default=None, max_length=1000)
    currentMedications: list[str] = Field(default_factory=list, max_length=50)
    notes: str | None = Field(default=None, max_length=2000)


class LabParameterItem(BaseModel):
    name: str
    value: str
    unit: str | None = None
    referenceRange: str | None = None
    status: LabParameterStatus = "UNKNOWN"
    comment: str | None = None


class ProposedMedicationDraft(BaseModel):
    medicationName: str = Field(..., min_length=1, max_length=200)
    dosageValue: float = Field(..., gt=0)
    dosageUnitName: DosageUnitName
    dosageDisplay: str = Field(..., min_length=1, max_length=80)
    route: MedicationRouteName = "ORAL"
    pattern: SchedulePatternName = "DAILY_FIXED_TIMES"
    timesOfDayMinutes: list[int] = Field(default_factory=list)
    intervalHours: int | None = Field(default=None, ge=1, le=168)
    intervalDays: int | None = Field(default=None, ge=1, le=365)
    durationDays: int | None = Field(default=None, ge=1, le=365)
    priority: ReminderPriorityName = "REGULAR"
    instructions: str | None = None

    @field_validator("timesOfDayMinutes")
    @classmethod
    def validate_minutes(cls, values: list[int]) -> list[int]:
        for v in values:
            if v < 0 or v > 1439:
                raise ValueError("timesOfDayMinutes must be in 0..1439")
        return values


class SpeciesRiskItem(BaseModel):
    severity: RiskSeverity = "WARNING"
    title: str
    detail: str


class AnalyzeDocumentResult(BaseModel):
    documentType: DocumentType = "OTHER"
    summary: str
    diagnosis: str | None = None
    labParameters: list[LabParameterItem] = Field(default_factory=list)
    proposedMedications: list[ProposedMedicationDraft] = Field(default_factory=list)
    speciesRisks: list[SpeciesRiskItem] = Field(default_factory=list)
    watchFor48h: list[str] = Field(default_factory=list)
    questionsForVet: list[str] = Field(default_factory=list)
    disclaimer: str = DEFAULT_DISCLAIMER

    @field_validator("disclaimer")
    @classmethod
    def ensure_disclaimer(cls, v: str) -> str:
        text = (v or "").strip()
        return text if text else DEFAULT_DISCLAIMER


class AnalyzeDocumentResponse(AnalyzeDocumentResult):
    quotaRemaining: int = Field(..., ge=0)


class AnamnesisRequest(BaseModel):
    pet: PetContext
    periodDays: int = Field(default=30, ge=1, le=730)
    weightSummary: str | None = Field(default=None, max_length=2000)
    temperatureSummary: str | None = Field(default=None, max_length=2000)
    breathingSummary: str | None = Field(default=None, max_length=2000)
    symptoms: list[str] = Field(default_factory=list, max_length=100)
    medications: list[str] = Field(default_factory=list, max_length=100)
    foodSummary: str | None = Field(default=None, max_length=2000)
    recentVisits: list[str] = Field(default_factory=list, max_length=50)
    ownerQuestion: str | None = Field(default=None, max_length=1000)


class AnamnesisResult(BaseModel):
    clinicalSummary: str
    keyTrends: list[str] = Field(default_factory=list)
    redFlags: list[str] = Field(default_factory=list)
    questionsForVet: list[str] = Field(default_factory=list)
    disclaimer: str = DEFAULT_DISCLAIMER

    @field_validator("disclaimer")
    @classmethod
    def ensure_disclaimer(cls, v: str) -> str:
        text = (v or "").strip()
        return text if text else DEFAULT_DISCLAIMER


class AnamnesisResponse(AnamnesisResult):
    quotaRemaining: int = Field(..., ge=0)


class ChatActionWarning(BaseModel):
    severity: RiskSeverity = "WARNING"
    title: str
    detail: str


class ChatVerificationCorrection(BaseModel):
    actionId: str | None = None
    field: str = Field(..., min_length=1, max_length=100)
    before: str = Field(default="", max_length=500)
    after: str = Field(default="", max_length=500)
    reason: str = Field(default="", max_length=500)


class ChatVerificationIssue(BaseModel):
    actionId: str | None = None
    severity: RiskSeverity = "WARNING"
    category: VerificationIssueCategory = "LOGIC"
    message: str = Field(..., min_length=1, max_length=500)


class AiChatVerificationReport(BaseModel):
    status: VerificationStatus = "PASSED"
    summary: str = Field(default="", max_length=1000)
    checkedSources: list[VerificationSource] = Field(default_factory=list)
    corrections: list[ChatVerificationCorrection] = Field(default_factory=list)
    issues: list[ChatVerificationIssue] = Field(default_factory=list)


class ProposedChatAction(BaseModel):
    actionId: str = Field(..., min_length=1, max_length=64)
    operation: ChatActionOperation = "CREATE"
    entityType: ChatEntityType
    targetPetUuid: str | None = None
    targetPetName: str | None = None
    petResolutionConfidence: PetResolutionConfidence = "HIGH"
    targetRecordUuid: str | None = None
    title: str = Field(..., min_length=1, max_length=200)
    summary: str = Field(default="", max_length=2000)
    data: dict[str, Any] = Field(default_factory=dict)
    attachUploadedIndices: list[int] = Field(default_factory=list)
    warnings: list[ChatActionWarning] = Field(default_factory=list)
    missingFields: list[str] = Field(default_factory=list)


class AiChatResult(BaseModel):
    threadTitle: str | None = None
    replyText: str
    transcript: str | None = None
    proposedActions: list[ProposedChatAction] = Field(default_factory=list)
    warnings: list[ChatActionWarning] = Field(default_factory=list)
    questions: list[str] = Field(default_factory=list)
    verification: AiChatVerificationReport | None = None
    disclaimer: str = DEFAULT_DISCLAIMER

    @field_validator("disclaimer")
    @classmethod
    def ensure_chat_disclaimer(cls, v: str) -> str:
        text = (v or "").strip()
        return text if text else DEFAULT_DISCLAIMER


class AiChatVerificationOutput(BaseModel):
    verification: AiChatVerificationReport
    replyText: str | None = None
    proposedActions: list[ProposedChatAction] = Field(default_factory=list)
    warnings: list[ChatActionWarning] = Field(default_factory=list)
    questions: list[str] = Field(default_factory=list)


class AiChatResponse(AiChatResult):
    quotaRemaining: int = Field(..., ge=0)


AiJobStatus = Literal["QUEUED", "RUNNING", "DONE", "ERROR"]


class AiJobResponse(BaseModel):
    jobId: str
    threadUuid: str | None = None
    clientMessageId: str | None = None
    kind: str = "chat"
    status: AiJobStatus
    result: AiChatResponse | None = None
    errorCode: str | None = None
    errorMessage: str | None = None
    quotaRemaining: int | None = None
    createdAt: int
    updatedAt: int


class AiJobsListResponse(BaseModel):
    jobs: list[AiJobResponse]
    serverTime: int
