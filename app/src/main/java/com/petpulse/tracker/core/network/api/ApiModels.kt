package com.petpulse.tracker.core.network.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Pure Kotlin API models, error parser and URL normalizer (zero Android dependencies).
 */
object ApiJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(
        val httpCode: Int?,
        val errorCode: String,
        val message: String
    ) : ApiResult<Nothing> {
        val isPremiumRequired: Boolean
            get() = errorCode == ApiErrorCodes.PREMIUM_REQUIRED || httpCode == 403 && errorCode == ApiErrorCodes.PREMIUM_REQUIRED

        val isAiQuotaExceeded: Boolean
            get() = errorCode == ApiErrorCodes.AI_QUOTA_EXCEEDED

        val isAiNotConfigured: Boolean
            get() = errorCode == ApiErrorCodes.AI_NOT_CONFIGURED

        val isTokenRevoked: Boolean
            get() = errorCode == ApiErrorCodes.TOKEN_REVOKED

        val isPermanentlyInvalidRefresh: Boolean
            get() = errorCode == ApiErrorCodes.TOKEN_REVOKED ||
                errorCode == ApiErrorCodes.INVALID_REFRESH_TOKEN ||
                errorCode == ApiErrorCodes.USER_NOT_FOUND ||
                errorCode == ApiErrorCodes.USER_BLOCKED ||
                (httpCode == 401 && errorCode == ApiErrorCodes.TOKEN_EXPIRED)

        val isUnauthorized: Boolean
            get() = httpCode == 401

        val isNetworkError: Boolean
            get() = httpCode == null
    }
}

object ApiErrorCodes {
    const val PREMIUM_REQUIRED = "PREMIUM_REQUIRED"
    const val AI_QUOTA_EXCEEDED = "AI_QUOTA_EXCEEDED"
    const val AI_NOT_CONFIGURED = "AI_NOT_CONFIGURED"
    const val AI_PROVIDER_OVERLOADED = "AI_PROVIDER_OVERLOADED"
    const val AI_TIMEOUT = "AI_TIMEOUT"
    const val AI_PROVIDER_ERROR = "AI_PROVIDER_ERROR"
    const val TOKEN_REVOKED = "TOKEN_REVOKED"
    const val INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN"
    const val USER_NOT_FOUND = "USER_NOT_FOUND"
    const val USER_BLOCKED = "USER_BLOCKED"
    const val ADMIN_REQUIRED = "ADMIN_REQUIRED"
    const val UNAUTHORIZED = "UNAUTHORIZED"
    const val INVALID_TOKEN = "INVALID_TOKEN"
    const val TOKEN_EXPIRED = "TOKEN_EXPIRED"
    const val INVALID_CREDENTIALS = "INVALID_CREDENTIALS"
    const val EMAIL_ALREADY_EXISTS = "EMAIL_ALREADY_EXISTS"
    const val SAME_EMAIL = "SAME_EMAIL"
    const val SAME_PASSWORD = "SAME_PASSWORD"
    const val SMTP_NOT_CONFIGURED = "SMTP_NOT_CONFIGURED"
    const val INVALID_RESET_CODE = "INVALID_RESET_CODE"
    const val TOO_MANY_ATTEMPTS = "TOO_MANY_ATTEMPTS"
    const val EMAIL_SEND_FAILED = "EMAIL_SEND_FAILED"
    const val HOUSEHOLD_FULL = "HOUSEHOLD_FULL"
    const val HOUSEHOLD_COOLDOWN_ACTIVE = "HOUSEHOLD_COOLDOWN_ACTIVE"
    const val USER_HOUSEHOLD_COOLDOWN_ACTIVE = "USER_HOUSEHOLD_COOLDOWN_ACTIVE"
    const val TRIAL_IP_LIMIT_EXCEEDED = "TRIAL_IP_LIMIT_EXCEEDED"
    const val INVITE_ALREADY_USED = "INVITE_ALREADY_USED"
    const val INVITE_EXPIRED = "INVITE_EXPIRED"
    const val INVITE_NOT_FOUND = "INVITE_NOT_FOUND"
    const val OWNER_CANNOT_LEAVE = "OWNER_CANNOT_LEAVE"
    const val FILE_NOT_FOUND = "FILE_NOT_FOUND"
    const val FILE_TOO_LARGE = "FILE_TOO_LARGE"
    const val NETWORK_TIMEOUT = "NETWORK_TIMEOUT"
    const val NETWORK_ERROR = "NETWORK_ERROR"
    const val INVALID_BASE_URL = "INVALID_BASE_URL"
    const val PARSE_ERROR = "PARSE_ERROR"
    const val HTTP_ERROR = "HTTP_ERROR"
}

@Serializable
data class ApiErrorBody(
    val code: String? = null,
    val message: String? = null
)

object ApiErrorParser {
    fun parse(httpCode: Int, rawBody: String?): ApiResult.Error {
        val parsed = rawBody?.takeIf { it.isNotBlank() }?.let { body ->
            runCatching { ApiJson.instance.decodeFromString(ApiErrorBody.serializer(), body) }.getOrNull()
        }
        val code = parsed?.code?.takeIf { it.isNotBlank() } ?: defaultCodeForHttp(httpCode)
        val message = parsed?.message?.takeIf { it.isNotBlank() } ?: defaultMessageForCode(code, httpCode)
        return ApiResult.Error(httpCode = httpCode, errorCode = code, message = message)
    }

    private fun defaultCodeForHttp(httpCode: Int): String = when (httpCode) {
        401 -> ApiErrorCodes.UNAUTHORIZED
        403 -> ApiErrorCodes.PREMIUM_REQUIRED
        413 -> ApiErrorCodes.FILE_TOO_LARGE
        429 -> ApiErrorCodes.AI_QUOTA_EXCEEDED
        503 -> ApiErrorCodes.AI_PROVIDER_OVERLOADED
        504 -> ApiErrorCodes.AI_TIMEOUT
        else -> ApiErrorCodes.HTTP_ERROR
    }

    fun defaultMessageForCode(code: String, httpCode: Int?): String = when (code) {
        ApiErrorCodes.PREMIUM_REQUIRED -> "Функция доступна в Premium-подписке"
        ApiErrorCodes.AI_QUOTA_EXCEEDED -> "Месячная квота ИИ-запросов исчерпана"
        ApiErrorCodes.AI_NOT_CONFIGURED -> "ИИ-сервис пока не настроен на сервере"
        ApiErrorCodes.AI_PROVIDER_OVERLOADED -> "ИИ-сервис временно перегружен. Попробуйте ещё раз через минуту."
        ApiErrorCodes.AI_TIMEOUT -> "ИИ-сервис не успел ответить. Попробуйте ещё раз."
        ApiErrorCodes.AI_PROVIDER_ERROR -> "Ошибка обращения к ИИ-сервису. Попробуйте позже."
        ApiErrorCodes.TOKEN_REVOKED -> "Сессия истекла. Войдите снова."
        ApiErrorCodes.INVALID_REFRESH_TOKEN -> "Сессия не найдена. Войдите снова."
        ApiErrorCodes.USER_NOT_FOUND -> "Пользователь не найден. Войдите снова."
        ApiErrorCodes.USER_BLOCKED -> "Аккаунт заблокирован администратором"
        ApiErrorCodes.ADMIN_REQUIRED -> "Доступно только администратору"
        ApiErrorCodes.INVALID_CREDENTIALS -> "Неверный email или пароль"
        ApiErrorCodes.EMAIL_ALREADY_EXISTS -> "Аккаунт с таким email уже существует"
        ApiErrorCodes.SAME_EMAIL -> "Новый email совпадает с текущим"
        ApiErrorCodes.SAME_PASSWORD -> "Новый пароль должен отличаться от текущего"
        ApiErrorCodes.SMTP_NOT_CONFIGURED -> "Отправка писем не настроена на сервере"
        ApiErrorCodes.INVALID_RESET_CODE -> "Код недействителен или срок его действия истёк"
        ApiErrorCodes.TOO_MANY_ATTEMPTS -> "Превышено количество попыток. Запросите новый код"
        ApiErrorCodes.EMAIL_SEND_FAILED -> "Не удалось отправить письмо. Попробуйте позже"
        ApiErrorCodes.HOUSEHOLD_FULL -> "В семье может быть не более 2 участников"
        ApiErrorCodes.HOUSEHOLD_COOLDOWN_ACTIVE -> "Заменить второго участника семьи можно через 30 дней"
        ApiErrorCodes.USER_HOUSEHOLD_COOLDOWN_ACTIVE -> "Вступить в новую семью можно через 30 дней после выхода"
        ApiErrorCodes.TRIAL_IP_LIMIT_EXCEEDED -> "Достигнут лимит пробных ИИ-запросов с этого IP"
        ApiErrorCodes.INVITE_EXPIRED -> "Срок действия кода истёк (24 ч)"
        ApiErrorCodes.INVITE_ALREADY_USED -> "Этот код приглашения уже использован"
        ApiErrorCodes.OWNER_CANNOT_LEAVE -> "Владелец не может покинуть семью с другими участниками"
        ApiErrorCodes.NETWORK_TIMEOUT -> "Превышено время ожидания ответа сервера"
        ApiErrorCodes.INVALID_BASE_URL -> "Укажите корректный адрес сервера (http:// или https://)"
        ApiErrorCodes.NETWORK_ERROR -> "Нет связи с сервером"
        else -> if (httpCode != null) "Ошибка сервера (HTTP $httpCode)" else "Ошибка сети"
    }
}

object ServerUrlNormalizer {
    /**
     * Normalizes a server base URL by trimming whitespace, removing trailing slashes,
     * and validating http:// or https:// scheme with a non-empty host.
     */
    fun normalize(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null
        }
        val withoutTrailingSlashes = trimmed.trimEnd('/')
        val schemeEnd = withoutTrailingSlashes.indexOf("://")
        if (schemeEnd < 0) return null
        val remainder = withoutTrailingSlashes.substring(schemeEnd + 3)
        if (remainder.isBlank() || remainder.contains(' ')) return null
        val hostPart = remainder.substringBefore('/').substringBefore('?').substringBefore('#')
        if (hostPart.isBlank()) return null
        return withoutTrailingSlashes
    }
}

// --- Health ---

@Serializable
data class HealthResponse(
    val status: String,
    val db: String,
    val serverTime: Long
)

@Serializable
data class StatusResponse(
    val status: String
)

// --- Auth & User ---

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String,
    val householdName: String? = null
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RefreshRequest(
    val refreshToken: String,
    val idempotencyKey: String? = null
)

@Serializable
data class LogoutRequest(
    val refreshToken: String
)

@Serializable
data class ForgotPasswordRequest(
    val email: String
)

@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val birthDate: String? = null
)

@Serializable
data class ChangeEmailRequest(
    val newEmail: String,
    val currentPassword: String
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class DeleteAccountRequest(
    val password: String
)

@Serializable
data class EntitlementsPublicKeyDto(
    val algorithm: String = "",
    val keyId: String = "",
    val publicKeySpkiBase64: String = ""
)

@Serializable
data class PremiumStatusDto(
    val isPremium: Boolean = false,
    val hasOwnPremium: Boolean = false,
    val inheritedFromHouseholdOwner: Boolean = false,
    val premiumUntil: Long? = null,
    val aiQuotaLimit: Int = 0,
    val aiQuotaUsedThisMonth: Int = 0,
    val aiQuotaRemaining: Int = 0,
    val quotaScope: String = "USER",
    val tier: String = "FREE",
    val syncEnabled: Boolean = false,
    val filesEnabled: Boolean = false,
    val familyEnabled: Boolean = false,
    val maxHouseholdMembers: Int = 2,
    val aiTrialLimit: Int = 3,
    val aiTrialUsed: Int = 0,
    val aiTrialRemaining: Int = 0,
    val aiMediaEnabled: Boolean = false,
    val householdCooldownUntil: Long? = null,
    val entitlementsToken: String? = null
)

@Serializable
data class HouseholdMemberDto(
    val id: String,
    val displayName: String,
    val email: String,
    val isOwner: Boolean = false
)

@Serializable
data class HouseholdSummaryDto(
    val id: String,
    val name: String,
    val ownerUserId: String,
    val members: List<HouseholdMemberDto> = emptyList(),
    val activeInviteCode: String? = null,
    val activeInviteExpiresAt: Long? = null,
    val maxMembers: Int = 2,
    val cooldownUntil: Long? = null
)

@Serializable
data class UserProfileDto(
    val id: String,
    val email: String,
    val displayName: String,
    val householdId: String,
    val avatarFileId: String? = null,
    val birthDate: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isPremium: Boolean = false,
    val premiumUntil: Long? = null,
    val aiQuotaLimit: Int = 0,
    val aiQuotaUsedThisMonth: Int = 0,
    val aiQuotaRemaining: Int = 0,
    val isAdmin: Boolean = false,
    val isBlocked: Boolean = false,
    val blockedReason: String? = null,
    val premiumStatus: PremiumStatusDto? = null,
    val household: HouseholdSummaryDto? = null
)

@Serializable
data class AuthTokensResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "bearer",
    val expiresInSeconds: Long = 3600L,
    val user: UserProfileDto
)

// --- Admin ---

@Serializable
data class AdminStatsResponse(
    val totalUsers: Int = 0,
    val activePremiumUsers: Int = 0,
    val blockedUsers: Int = 0,
    val adminUsers: Int = 0,
    val totalHouseholds: Int = 0,
    val aiRequestsThisMonth: Int = 0,
    val storedFilesCount: Int = 0,
    val storedFilesBytes: Long = 0L,
    val openSupportTickets: Int = 0
)

@Serializable
data class AdminUserItemDto(
    val id: String,
    val email: String,
    val displayName: String,
    val householdId: String,
    val householdName: String? = null,
    val isHouseholdOwner: Boolean = false,
    val isPremium: Boolean = false,
    val premiumUntil: Long? = null,
    val isPremiumActive: Boolean = false,
    val isAdmin: Boolean = false,
    val isBlocked: Boolean = false,
    val blockedReason: String? = null,
    val aiQuotaLimit: Int = 0,
    val aiQuotaUsedThisMonth: Int = 0,
    val createdAt: Long = 0L
)

@Serializable
data class AdminUsersResponse(
    val users: List<AdminUserItemDto> = emptyList()
)

@Serializable
data class AdminGrantPremiumRequest(
    val email: String,
    val days: Int? = null,
    val lifetime: Boolean = false,
    val aiQuota: Int? = null
)

@Serializable
data class AdminRevokePremiumRequest(
    val email: String
)

@Serializable
data class AdminExtendPremiumRequest(
    val email: String,
    val days: Int,
    val reason: String? = null
)

@Serializable
data class AdminBlockUserRequest(
    val blocked: Boolean,
    val reason: String? = null
)

@Serializable
data class AdminSetPasswordRequest(
    val newPassword: String
)

@Serializable
data class AdminSetQuotaRequest(
    val aiQuota: Int
)

@Serializable
data class AdminSetAdminRequest(
    val isAdmin: Boolean
)

// --- Households ---

@Serializable
data class HouseholdInviteResponse(
    val code: String,
    val householdId: String,
    val expiresAt: Long
)

@Serializable
data class HouseholdJoinRequest(
    val code: String
)

// --- Delta-Sync ---

@Serializable
data class SyncChangeItemDto(
    val entityType: String,
    val uuid: String,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val payload: JsonObject,
    val serverModifiedAt: Long? = null
)

@Serializable
data class SyncRequestDto(
    val sinceServerTs: Long = 0L,
    val afterEntityType: String? = null,
    val afterUuid: String? = null,
    val changes: List<SyncChangeItemDto> = emptyList()
)

@Serializable
data class SyncResponseDto(
    val serverTime: Long,
    val acceptedUuids: List<String> = emptyList(),
    val acceptedKeys: List<String> = emptyList(),
    val changes: List<SyncChangeItemDto> = emptyList(),
    val hasMore: Boolean = false,
    val lastEntityType: String? = null,
    val lastUuid: String? = null
)

// --- Files ---

@Serializable
data class FileUploadResponseDto(
    val fileId: String,
    val sha256: String,
    val mimeType: String,
    val sizeBytes: Long,
    val originalName: String,
    val deduplicated: Boolean = false,
    val createdAt: Long = 0L
)

// --- AI ---

@Serializable
data class PetContextDto(
    val name: String? = null,
    val species: String = "CUSTOM",
    val customSpeciesName: String? = null,
    val breed: String? = null,
    val sex: String? = null,
    val isNeutered: Boolean? = null,
    val ageText: String? = null,
    val weightGrams: Float? = null,
    val allergies: String? = null,
    val chronicConditions: String? = null,
    val currentMedications: List<String> = emptyList(),
    val notes: String? = null
)

@Serializable
data class LabParameterDto(
    val name: String,
    val value: String,
    val unit: String? = null,
    val referenceRange: String? = null,
    val status: String = "UNKNOWN",
    val comment: String? = null
)

@Serializable
data class ProposedMedicationDraftDto(
    val medicationName: String,
    val dosageValue: Float,
    val dosageUnitName: String,
    val dosageDisplay: String,
    val route: String = "ORAL",
    val pattern: String = "DAILY_FIXED_TIMES",
    val timesOfDayMinutes: List<Int> = emptyList(),
    val intervalHours: Int? = null,
    val intervalDays: Int? = null,
    val durationDays: Int? = null,
    val priority: String = "REGULAR",
    val instructions: String? = null
)

@Serializable
data class SpeciesRiskDto(
    val severity: String = "WARNING",
    val title: String,
    val detail: String
)

@Serializable
data class AnalyzeDocumentResponseDto(
    val documentType: String = "OTHER",
    val summary: String = "",
    val diagnosis: String? = null,
    val labParameters: List<LabParameterDto> = emptyList(),
    val proposedMedications: List<ProposedMedicationDraftDto> = emptyList(),
    val speciesRisks: List<SpeciesRiskDto> = emptyList(),
    val watchFor48h: List<String> = emptyList(),
    val questionsForVet: List<String> = emptyList(),
    val disclaimer: String = "",
    val quotaRemaining: Int = 0
)

@Serializable
data class AnamnesisRequestDto(
    val pet: PetContextDto,
    val periodDays: Int = 30,
    val weightSummary: String? = null,
    val temperatureSummary: String? = null,
    val breathingSummary: String? = null,
    val symptoms: List<String> = emptyList(),
    val medications: List<String> = emptyList(),
    val foodSummary: String? = null,
    val recentVisits: List<String> = emptyList(),
    val ownerQuestion: String? = null
)

@Serializable
data class AnamnesisResponseDto(
    val clinicalSummary: String = "",
    val keyTrends: List<String> = emptyList(),
    val redFlags: List<String> = emptyList(),
    val questionsForVet: List<String> = emptyList(),
    val disclaimer: String = "",
    val quotaRemaining: Int = 0
)

// --- AI Chat ---

@Serializable
data class ChatActionWarningDto(
    val severity: String = "WARNING",
    val title: String = "",
    val detail: String = ""
)

@Serializable
data class ProposedChatActionDto(
    val actionId: String = "",
    val operation: String = "CREATE",
    val entityType: String = "",
    val targetPetUuid: String? = null,
    val targetPetName: String? = null,
    val petResolutionConfidence: String = "HIGH",
    val targetRecordUuid: String? = null,
    val title: String = "",
    val summary: String = "",
    val data: JsonObject = JsonObject(emptyMap()),
    val attachUploadedIndices: List<Int> = emptyList(),
    val warnings: List<ChatActionWarningDto> = emptyList(),
    val missingFields: List<String> = emptyList()
)

@Serializable
data class ChatVerificationCorrectionDto(
    val actionId: String? = null,
    val field: String = "",
    val before: String = "",
    val after: String = "",
    val reason: String = ""
)

@Serializable
data class ChatVerificationIssueDto(
    val actionId: String? = null,
    val severity: String = "WARNING",
    val category: String = "LOGIC",
    val message: String = ""
)

@Serializable
data class AiChatVerificationDto(
    val status: String = "PASSED",
    val summary: String = "",
    val checkedSources: List<String> = emptyList(),
    val corrections: List<ChatVerificationCorrectionDto> = emptyList(),
    val issues: List<ChatVerificationIssueDto> = emptyList()
)

@Serializable
data class AiChatResponseDto(
    val threadTitle: String? = null,
    val replyText: String = "",
    val transcript: String? = null,
    val proposedActions: List<ProposedChatActionDto> = emptyList(),
    val warnings: List<ChatActionWarningDto> = emptyList(),
    val questions: List<String> = emptyList(),
    val verification: AiChatVerificationDto? = null,
    val disclaimer: String = "",
    val quotaRemaining: Int = 0
)

@Serializable
data class AiJobResponseDto(
    val jobId: String,
    val threadUuid: String? = null,
    val clientMessageId: String? = null,
    val kind: String = "chat",
    val status: String = "QUEUED",
    val result: AiChatResponseDto? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val quotaRemaining: Int? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
data class AiJobsListResponseDto(
    val jobs: List<AiJobResponseDto> = emptyList(),
    val serverTime: Long = 0L
)

// --- Support ---

@Serializable
data class CreateSupportTicketRequest(
    val category: String = "QUESTION",
    val subject: String,
    val message: String
)

@Serializable
data class SupportMessageRequest(
    val body: String
)

@Serializable
data class SupportMessageDto(
    val id: String,
    val ticketId: String,
    val senderRole: String = "USER",
    val senderUserId: String? = null,
    val body: String = "",
    val createdAt: Long = 0L
)

@Serializable
data class SupportTicketSummaryDto(
    val id: String,
    val userId: String,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val userIsPremium: Boolean = false,
    val category: String = "QUESTION",
    val subject: String = "",
    val status: String = "OPEN",
    val source: String = "MANUAL",
    val aiSummary: String? = null,
    val aiResolutionAttempt: String? = null,
    val lastMessagePreview: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val resolvedAt: Long? = null
)

@Serializable
data class SupportTicketDetailDto(
    val id: String,
    val userId: String,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val userIsPremium: Boolean = false,
    val category: String = "QUESTION",
    val subject: String = "",
    val status: String = "OPEN",
    val source: String = "MANUAL",
    val aiSummary: String? = null,
    val aiResolutionAttempt: String? = null,
    val lastMessagePreview: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val resolvedAt: Long? = null,
    val messages: List<SupportMessageDto> = emptyList()
)

@Serializable
data class SupportTicketsListResponse(
    val tickets: List<SupportTicketSummaryDto> = emptyList()
)

@Serializable
data class SupportAiHistoryItemDto(
    val role: String,
    val text: String
)

@Serializable
data class SupportAiChatRequest(
    val message: String,
    val history: List<SupportAiHistoryItemDto> = emptyList(),
    val appVersion: String? = null
)

@Serializable
data class SupportAiChatResponseDto(
    val replyText: String = "",
    val suggestedAction: String? = null,
    val shouldEscalate: Boolean = false,
    val escalationCategory: String = "QUESTION",
    val escalationSubject: String? = null,
    val escalationSummary: String? = null,
    val attemptedSolution: String? = null
)

@Serializable
data class SupportAiEscalateRequest(
    val category: String = "BUG",
    val subject: String,
    val summary: String,
    val attemptedSolution: String? = null,
    val appVersion: String? = null,
    val transcript: List<SupportAiHistoryItemDto> = emptyList()
)

@Serializable
data class AdminSupportReplyRequest(
    val body: String,
    val status: String? = null
)

@Serializable
data class AdminSupportStatusRequest(
    val status: String
)
