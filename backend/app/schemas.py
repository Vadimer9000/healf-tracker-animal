from __future__ import annotations

from datetime import date
from typing import Any, Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator


class ErrorResponse(BaseModel):
    code: str
    message: str


class HealthResponse(BaseModel):
    status: Literal["ok"] = "ok"
    db: Literal["ok"] = "ok"
    serverTime: int


# ---------- Auth & Profile ----------

class RegisterRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)
    password: str = Field(..., min_length=8, max_length=128)
    displayName: str = Field(..., min_length=1, max_length=80)
    householdName: str | None = Field(default=None, max_length=100)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        email = v.strip().lower()
        if "@" not in email or "." not in email.split("@", 1)[-1]:
            raise ValueError("Некорректный формат email")
        return email

    @field_validator("displayName")
    @classmethod
    def strip_name(cls, v: str) -> str:
        name = v.strip()
        if not name:
            raise ValueError("Имя не может быть пустым")
        return name


class LoginRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)
    password: str = Field(..., min_length=1, max_length=128)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()


class RefreshRequest(BaseModel):
    refreshToken: str = Field(..., min_length=16, max_length=256)
    idempotencyKey: str | None = Field(default=None, min_length=8, max_length=128)


class LogoutRequest(BaseModel):
    refreshToken: str = Field(..., min_length=16, max_length=256)


class ForgotPasswordRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        email = v.strip().lower()
        if "@" not in email or "." not in email.split("@", 1)[-1]:
            raise ValueError("Некорректный формат email")
        return email


class ResetPasswordRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)
    code: str = Field(..., min_length=6, max_length=6)
    newPassword: str = Field(..., min_length=8, max_length=128)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()

    @field_validator("code")
    @classmethod
    def validate_code(cls, v: str) -> str:
        cleaned = v.strip()
        if len(cleaned) != 6 or not cleaned.isdigit():
            raise ValueError("Код должен состоять из 6 цифр")
        return cleaned


class UpdateProfileRequest(BaseModel):
    displayName: str | None = Field(default=None, min_length=1, max_length=80)
    birthDate: str | None = Field(default=None, max_length=16)

    @field_validator("displayName")
    @classmethod
    def strip_name(cls, v: str | None) -> str | None:
        if v is None:
            return None
        name = v.strip()
        if not name:
            raise ValueError("Имя не может быть пустым")
        return name

    @field_validator("birthDate")
    @classmethod
    def validate_birth_date(cls, v: str | None) -> str | None:
        if v is None:
            return None
        cleaned = v.strip()
        if not cleaned:
            return ""
        try:
            parsed = date.fromisoformat(cleaned)
        except ValueError as exc:
            raise ValueError("Дата рождения должна быть в формате ГГГГ-ММ-ДД") from exc
        if parsed.year < 1900 or parsed > date.today():
            raise ValueError("Укажите корректную дату рождения")
        return parsed.isoformat()


class ChangeEmailRequest(BaseModel):
    newEmail: str = Field(..., min_length=5, max_length=254)
    currentPassword: str = Field(..., min_length=1, max_length=128)

    @field_validator("newEmail")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        email = v.strip().lower()
        if "@" not in email or "." not in email.split("@", 1)[-1]:
            raise ValueError("Некорректный формат email")
        return email


class ChangePasswordRequest(BaseModel):
    currentPassword: str = Field(..., min_length=1, max_length=128)
    newPassword: str = Field(..., min_length=8, max_length=128)


class DeleteAccountRequest(BaseModel):
    password: str = Field(..., min_length=1, max_length=128)


class EntitlementsPublicKeyResponse(BaseModel):
    algorithm: str
    keyId: str
    publicKeySpkiBase64: str


class PremiumStatus(BaseModel):
    isPremium: bool
    hasOwnPremium: bool
    inheritedFromHouseholdOwner: bool
    premiumUntil: int | None
    aiQuotaLimit: int
    aiQuotaUsedThisMonth: int
    aiQuotaRemaining: int
    quotaScope: Literal["USER", "HOUSEHOLD"]
    tier: Literal["FREE", "PREMIUM"] = "FREE"
    syncEnabled: bool = False
    filesEnabled: bool = False
    familyEnabled: bool = False
    maxHouseholdMembers: int = 2
    aiTrialLimit: int = 3
    aiTrialUsed: int = 0
    aiTrialRemaining: int = 3
    aiMediaEnabled: bool = False
    householdCooldownUntil: int | None = None
    entitlementsToken: str | None = None


class HouseholdMemberDto(BaseModel):
    id: str
    displayName: str
    email: str
    isOwner: bool


class HouseholdSummary(BaseModel):
    id: str
    name: str
    ownerUserId: str
    members: list[HouseholdMemberDto]
    activeInviteCode: str | None = None
    activeInviteExpiresAt: int | None = None
    maxMembers: int = 2
    cooldownUntil: int | None = None


class UserProfile(BaseModel):
    id: str
    email: str
    displayName: str
    householdId: str
    avatarFileId: str | None = None
    birthDate: str | None = None
    createdAt: int
    updatedAt: int
    premiumStatus: PremiumStatus
    isPremium: bool
    premiumUntil: int | None
    aiQuotaLimit: int
    aiQuotaUsedThisMonth: int
    aiQuotaRemaining: int
    isAdmin: bool = False
    isBlocked: bool = False
    blockedReason: str | None = None
    household: HouseholdSummary | None = None


class AuthTokensResponse(BaseModel):
    accessToken: str
    refreshToken: str
    tokenType: Literal["bearer"] = "bearer"
    expiresInSeconds: int
    user: UserProfile


# ---------- Admin ----------

class AdminGrantPremiumRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)
    days: int | None = Field(default=None, ge=1, le=3650)
    lifetime: bool = False
    aiQuota: int | None = Field(default=None, ge=0, le=100000)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()


class AdminRevokePremiumRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()


class AdminExtendPremiumRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=254)
    days: int = Field(..., ge=1, le=3650)
    reason: str | None = Field(default=None, max_length=300)

    @field_validator("email")
    @classmethod
    def normalize_email(cls, v: str) -> str:
        return v.strip().lower()


class AdminUserItem(BaseModel):
    id: str
    email: str
    displayName: str
    householdId: str
    householdName: str | None = None
    isHouseholdOwner: bool = False
    isPremium: bool
    premiumUntil: int | None
    isPremiumActive: bool
    isAdmin: bool = False
    isBlocked: bool = False
    blockedReason: str | None = None
    aiQuotaLimit: int
    aiQuotaUsedThisMonth: int
    createdAt: int


class AdminUsersResponse(BaseModel):
    users: list[AdminUserItem]


class AdminStatsResponse(BaseModel):
    totalUsers: int
    activePremiumUsers: int
    blockedUsers: int
    adminUsers: int
    totalHouseholds: int
    aiRequestsThisMonth: int
    storedFilesCount: int
    storedFilesBytes: int
    openSupportTickets: int = 0


class AdminBlockUserRequest(BaseModel):
    blocked: bool
    reason: str | None = Field(default=None, max_length=300)


class AdminSetPasswordRequest(BaseModel):
    newPassword: str = Field(..., min_length=8, max_length=128)


class AdminSetQuotaRequest(BaseModel):
    aiQuota: int = Field(..., ge=0, le=100000)


class AdminSetAdminRequest(BaseModel):
    isAdmin: bool


# ---------- Households ----------

class HouseholdInviteResponse(BaseModel):
    code: str
    householdId: str
    expiresAt: int


class HouseholdJoinRequest(BaseModel):
    code: str = Field(..., min_length=6, max_length=12)

    @field_validator("code")
    @classmethod
    def normalize_code(cls, v: str) -> str:
        return v.strip().upper()


# ---------- Delta-Sync ----------

class SyncChangeItem(BaseModel):
    model_config = ConfigDict(extra="forbid")

    entityType: str
    uuid: str = Field(..., min_length=1, max_length=128)
    updatedAt: int = Field(..., ge=0)
    isDeleted: bool = False
    payload: dict[str, Any]
    serverModifiedAt: int | None = None


class SyncRequest(BaseModel):
    sinceServerTs: int = Field(default=0, ge=0)
    afterEntityType: str | None = Field(default=None, max_length=64)
    afterUuid: str | None = Field(default=None, max_length=128)
    changes: list[SyncChangeItem] = Field(default_factory=list, max_length=2000)
    limit: int = Field(default=500, ge=1, le=2000)


class SyncResponse(BaseModel):
    serverTime: int
    acceptedUuids: list[str]
    acceptedKeys: list[str] = Field(default_factory=list)
    changes: list[SyncChangeItem]
    hasMore: bool = False
    lastEntityType: str | None = None
    lastUuid: str | None = None


# ---------- Files ----------

class FileUploadResponse(BaseModel):
    fileId: str
    sha256: str
    mimeType: str
    sizeBytes: int
    originalName: str
    deduplicated: bool
    createdAt: int


# ---------- Support ----------

SupportTicketCategory = Literal["BUG", "BILLING", "QUESTION", "FEATURE", "OTHER"]
SupportTicketStatus = Literal["OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"]
SupportTicketSource = Literal["MANUAL", "AI_SUPPORT"]
SupportSenderRole = Literal["USER", "AI", "ADMIN"]


class CreateSupportTicketRequest(BaseModel):
    category: SupportTicketCategory = "QUESTION"
    subject: str = Field(..., min_length=2, max_length=160)
    message: str = Field(..., min_length=2, max_length=4000)

    @field_validator("subject", "message")
    @classmethod
    def strip_text(cls, v: str) -> str:
        cleaned = v.strip()
        if not cleaned:
            raise ValueError("Поле не может быть пустым")
        return cleaned


class SupportMessageRequest(BaseModel):
    body: str = Field(..., min_length=1, max_length=4000)

    @field_validator("body")
    @classmethod
    def strip_body(cls, v: str) -> str:
        cleaned = v.strip()
        if not cleaned:
            raise ValueError("Сообщение не может быть пустым")
        return cleaned


class SupportMessageDto(BaseModel):
    id: str
    ticketId: str
    senderRole: SupportSenderRole
    senderUserId: str | None = None
    body: str
    createdAt: int


class SupportTicketSummaryDto(BaseModel):
    id: str
    userId: str
    userEmail: str | None = None
    userDisplayName: str | None = None
    userIsPremium: bool = False
    category: SupportTicketCategory
    subject: str
    status: SupportTicketStatus
    source: SupportTicketSource
    aiSummary: str | None = None
    aiResolutionAttempt: str | None = None
    lastMessagePreview: str | None = None
    createdAt: int
    updatedAt: int
    resolvedAt: int | None = None


class SupportTicketDetailDto(SupportTicketSummaryDto):
    messages: list[SupportMessageDto] = Field(default_factory=list)


class SupportTicketsListResponse(BaseModel):
    tickets: list[SupportTicketSummaryDto]


class SupportAiHistoryItem(BaseModel):
    role: Literal["USER", "AI"]
    text: str = Field(..., min_length=1, max_length=2000)


class SupportAiChatRequest(BaseModel):
    message: str = Field(..., min_length=1, max_length=2000)
    history: list[SupportAiHistoryItem] = Field(default_factory=list, max_length=20)
    appVersion: str | None = Field(default=None, max_length=64)

    @field_validator("message")
    @classmethod
    def strip_message(cls, v: str) -> str:
        cleaned = v.strip()
        if not cleaned:
            raise ValueError("Введите сообщение")
        return cleaned


class SupportAiChatResponse(BaseModel):
    replyText: str
    suggestedAction: str | None = None
    shouldEscalate: bool = False
    escalationCategory: SupportTicketCategory = "QUESTION"
    escalationSubject: str | None = None
    escalationSummary: str | None = None
    attemptedSolution: str | None = None


class SupportAiEscalateRequest(BaseModel):
    category: SupportTicketCategory = "BUG"
    subject: str = Field(..., min_length=2, max_length=160)
    summary: str = Field(..., min_length=2, max_length=4000)
    attemptedSolution: str | None = Field(default=None, max_length=2000)
    appVersion: str | None = Field(default=None, max_length=64)
    transcript: list[SupportAiHistoryItem] = Field(default_factory=list, max_length=30)


class AdminSupportReplyRequest(BaseModel):
    body: str = Field(..., min_length=1, max_length=4000)
    status: SupportTicketStatus | None = None

    @field_validator("body")
    @classmethod
    def strip_body(cls, v: str) -> str:
        cleaned = v.strip()
        if not cleaned:
            raise ValueError("Ответ не может быть пустым")
        return cleaned


class AdminSupportStatusRequest(BaseModel):
    status: SupportTicketStatus
