package com.petpulse.tracker.core.network.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import kotlin.coroutines.resume
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class AiUploadFile(
    val file: File,
    val mimeType: String,
    val fileName: String = file.name
)

@Singleton
class PetPulseApiClient @Inject constructor(
    private val sessionStore: AccountSessionStore
) {
    private val refreshMutex = Mutex()

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val aiClient: OkHttpClient by lazy {
        defaultClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkHealth(rawBaseUrl: String): ApiResult<HealthResponse> = withContext(Dispatchers.IO) {
        val baseUrl = ServerUrlNormalizer.normalize(rawBaseUrl)
            ?: return@withContext invalidUrlError()
        val request = Request.Builder()
            .url("$baseUrl/health")
            .get()
            .build()
        executeJson(defaultClient, request, HealthResponse.serializer())
    }

    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        householdName: String? = null,
        persistSession: Boolean = true
    ): ApiResult<AuthTokensResponse> = withContext(Dispatchers.IO) {
        val baseUrl = currentBaseUrlOrNull() ?: return@withContext invalidUrlError()
        val body = ApiJson.instance.encodeToString(
            RegisterRequest.serializer(),
            RegisterRequest(
                email = email.trim(),
                password = password,
                displayName = displayName.trim(),
                householdName = householdName?.trim()?.takeIf { it.isNotEmpty() }
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/v1/auth/register")
            .post(body)
            .build()
        val result = executeJson(defaultClient, request, AuthTokensResponse.serializer())
        if (result is ApiResult.Success) {
            fetchAndCacheEntitlementsKeyIfNeeded(baseUrl)
            if (persistSession) {
                sessionStore.saveAuthResponse(result.data)
            }
        }
        result
    }

    suspend fun login(
        email: String,
        password: String,
        persistSession: Boolean = true
    ): ApiResult<AuthTokensResponse> = withContext(Dispatchers.IO) {
        val baseUrl = currentBaseUrlOrNull() ?: return@withContext invalidUrlError()
        val body = ApiJson.instance.encodeToString(
            LoginRequest.serializer(),
            LoginRequest(email = email.trim(), password = password)
        ).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/v1/auth/login")
            .post(body)
            .build()
        val result = executeJson(defaultClient, request, AuthTokensResponse.serializer())
        if (result is ApiResult.Success) {
            fetchAndCacheEntitlementsKeyIfNeeded(baseUrl)
            if (persistSession) {
                sessionStore.saveAuthResponse(result.data)
            }
        }
        result
    }

    suspend fun logout(clearLocalSession: Boolean = true): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val session = sessionStore.current()
        val baseUrl = ServerUrlNormalizer.normalize(session.serverBaseUrl)
        val refresh = session.refreshToken
        val result = if (baseUrl != null && refresh.isNotBlank()) {
            val body = ApiJson.instance.encodeToString(
                LogoutRequest.serializer(),
                LogoutRequest(refreshToken = refresh)
            ).toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url("$baseUrl/v1/auth/logout")
                .post(body)
                .build()
            executeJson(defaultClient, request, StatusResponse.serializer())
        } else {
            ApiResult.Success(StatusResponse("ok"))
        }
        if (clearLocalSession) {
            sessionStore.clearAuthKeepingServerUrl()
        }
        result
    }

    suspend fun getMe(): ApiResult<UserProfileDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/me",
            serializer = UserProfileDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
        if (result is ApiResult.Success) {
            currentBaseUrlOrNull()?.let { fetchAndCacheEntitlementsKeyIfNeeded(it) }
            if (sessionStore.current().userId == result.data.id) {
                sessionStore.updateUserProfile(result.data)
            }
        }
        result
    }

    private suspend fun fetchAndCacheEntitlementsKeyIfNeeded(baseUrl: String) {
        if (com.petpulse.tracker.BuildConfig.ENTITLEMENTS_PUBLIC_KEY_SPKI.isNotBlank()) return
        val request = Request.Builder()
            .url("$baseUrl/v1/auth/entitlements-key")
            .get()
            .build()
        val res = executeJson(defaultClient, request, EntitlementsPublicKeyDto.serializer())
        if (res is ApiResult.Success && res.data.publicKeySpkiBase64.isNotBlank()) {
            sessionStore.saveEntitlementsPublicKey(res.data.publicKeySpkiBase64)
        }
    }

    suspend fun forgotPassword(email: String): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val baseUrl = currentBaseUrlOrNull() ?: return@withContext invalidUrlError()
        val body = ApiJson.instance.encodeToString(
            ForgotPasswordRequest.serializer(),
            ForgotPasswordRequest(email = email.trim())
        ).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/v1/auth/forgot-password")
            .post(body)
            .build()
        executeJson(defaultClient, request, StatusResponse.serializer())
    }

    suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String
    ): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val baseUrl = currentBaseUrlOrNull() ?: return@withContext invalidUrlError()
        val body = ApiJson.instance.encodeToString(
            ResetPasswordRequest.serializer(),
            ResetPasswordRequest(email = email.trim(), code = code.trim(), newPassword = newPassword)
        ).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url("$baseUrl/v1/auth/reset-password")
            .post(body)
            .build()
        executeJson(defaultClient, request, StatusResponse.serializer())
    }

    suspend fun updateDisplayName(displayName: String): ApiResult<UserProfileDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            UpdateProfileRequest.serializer(),
            UpdateProfileRequest(displayName = displayName.trim())
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/me",
            serializer = UserProfileDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).patch(body) }
        )
        if (result is ApiResult.Success && sessionStore.current().userId == result.data.id) {
            sessionStore.updateUserProfile(result.data)
        }
        result
    }

    suspend fun updateBirthDate(birthDateIso: String?): ApiResult<UserProfileDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            UpdateProfileRequest.serializer(),
            UpdateProfileRequest(birthDate = birthDateIso?.trim().orEmpty())
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/me",
            serializer = UserProfileDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).patch(body) }
        )
        if (result is ApiResult.Success && sessionStore.current().userId == result.data.id) {
            sessionStore.updateUserProfile(result.data)
        }
        result
    }

    suspend fun changeEmail(
        newEmail: String,
        currentPassword: String
    ): ApiResult<AuthTokensResponse> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            ChangeEmailRequest.serializer(),
            ChangeEmailRequest(newEmail = newEmail.trim(), currentPassword = currentPassword)
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/change-email",
            serializer = AuthTokensResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
        if (result is ApiResult.Success) {
            sessionStore.saveAuthResponse(result.data)
        }
        result
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): ApiResult<AuthTokensResponse> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            ChangePasswordRequest.serializer(),
            ChangePasswordRequest(currentPassword = currentPassword, newPassword = newPassword)
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/change-password",
            serializer = AuthTokensResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
        if (result is ApiResult.Success) {
            sessionStore.saveAuthResponse(result.data)
        }
        result
    }

    suspend fun logoutAll(clearLocalSession: Boolean = true): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/logout-all",
            serializer = StatusResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post("{}".toRequestBody(JSON_MEDIA_TYPE)) }
        )
        if (result is ApiResult.Success && clearLocalSession) {
            sessionStore.clearAuthKeepingServerUrl()
        }
        result
    }

    suspend fun uploadAvatar(file: File, mimeType: String): ApiResult<UserProfileDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/me/avatar",
            serializer = UserProfileDto.serializer(),
            requestBuilder = { url ->
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "file",
                        file.name,
                        file.asRequestBody(mimeType.toMediaType())
                    )
                    .build()
                Request.Builder().url(url).post(multipart)
            }
        )
        if (result is ApiResult.Success && sessionStore.current().userId == result.data.id) {
            sessionStore.updateUserProfile(result.data)
        }
        result
    }

    suspend fun downloadMyAvatar(destFile: File): ApiResult<File> = withContext(Dispatchers.IO) {
        val session = sessionStore.current()
        val baseUrl = ServerUrlNormalizer.normalize(session.serverBaseUrl)
            ?: return@withContext invalidUrlError()
        val token = session.accessToken
        if (token.isBlank()) {
            return@withContext ApiResult.Error(401, ApiErrorCodes.UNAUTHORIZED, "Требуется вход в аккаунт")
        }
        val url = "$baseUrl/v1/auth/me/avatar"
        val first = executeDownloadUrl(url, destFile, token)
        if (first is ApiResult.Error && first.httpCode == 401 && !first.isTokenRevoked) {
            return@withContext when (val refreshed = refreshAccessTokenLocked(token)) {
                is ApiResult.Success -> executeDownloadUrl(url, destFile, refreshed.data)
                is ApiResult.Error -> refreshed
            }
        }
        first
    }

    suspend fun deleteAvatar(): ApiResult<UserProfileDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/me/avatar",
            serializer = UserProfileDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).delete() }
        )
        if (result is ApiResult.Success && sessionStore.current().userId == result.data.id) {
            sessionStore.updateUserProfile(result.data)
            sessionStore.updateLocalAvatarPath(null)
        }
        result
    }

    suspend fun deleteAccount(
        password: String,
        clearLocalSession: Boolean = true
    ): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            DeleteAccountRequest.serializer(),
            DeleteAccountRequest(password = password)
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/auth/delete-account",
            serializer = StatusResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
        if (result is ApiResult.Success && clearLocalSession) {
            sessionStore.clearAuthKeepingServerUrl()
        }
        result
    }

    suspend fun getCurrentHousehold(): ApiResult<HouseholdSummaryDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/households/current",
            serializer = HouseholdSummaryDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
        if (result is ApiResult.Success) {
            sessionStore.updateHouseholdSummary(result.data)
        } else if (result is ApiResult.Error && result.isPremiumRequired) {
            sessionStore.setPremiumDenied()
        }
        result
    }

    suspend fun createInvite(): ApiResult<HouseholdInviteResponse> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/households/invite",
            serializer = HouseholdInviteResponse.serializer(),
            requestBuilder = { url ->
                Request.Builder().url(url).post("{}".toRequestBody(JSON_MEDIA_TYPE))
            }
        )
        if (result is ApiResult.Error && result.isPremiumRequired) {
            sessionStore.setPremiumDenied()
        }
        result
    }

    suspend fun joinHousehold(code: String): ApiResult<HouseholdSummaryDto> = withContext(Dispatchers.IO) {
        val payload = ApiJson.instance.encodeToString(
            HouseholdJoinRequest.serializer(),
            HouseholdJoinRequest(code = code.trim().uppercase())
        ).toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/households/join",
            serializer = HouseholdSummaryDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(payload) }
        )
        if (result is ApiResult.Success) {
            sessionStore.updateHouseholdSummary(result.data)
            sessionStore.resetSyncCursor()
        }
        result
    }

    suspend fun leaveHousehold(): ApiResult<HouseholdSummaryDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/households/leave",
            serializer = HouseholdSummaryDto.serializer(),
            requestBuilder = { url ->
                Request.Builder().url(url).post("{}".toRequestBody(JSON_MEDIA_TYPE))
            }
        )
        if (result is ApiResult.Success) {
            sessionStore.updateHouseholdSummary(result.data)
            sessionStore.resetSyncCursor()
        } else if (result is ApiResult.Error && result.isPremiumRequired) {
            sessionStore.setPremiumDenied()
        }
        result
    }

    suspend fun sync(requestPayload: SyncRequestDto): ApiResult<SyncResponseDto> = withContext(Dispatchers.IO) {
        val bodyJson = ApiJson.instance.encodeToString(SyncRequestDto.serializer(), requestPayload)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/sync",
            serializer = SyncResponseDto.serializer(),
            requestBuilder = { url ->
                Request.Builder().url(url).post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            }
        )
        if (result is ApiResult.Error && result.isPremiumRequired) {
            sessionStore.setPremiumDenied()
        }
        result
    }

    suspend fun uploadFile(file: File, mimeType: String): ApiResult<FileUploadResponseDto> =
        withContext(Dispatchers.IO) {
            val result = executeAuthorizedJson(
                client = defaultClient,
                path = "/v1/files",
                serializer = FileUploadResponseDto.serializer(),
                requestBuilder = { url ->
                    val multipart = MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart(
                            "file",
                            file.name,
                            file.asRequestBody(mimeType.toMediaType())
                        )
                        .build()
                    Request.Builder().url(url).post(multipart)
                }
            )
            if (result is ApiResult.Error && result.isPremiumRequired) {
                sessionStore.setPremiumDenied()
            }
            result
        }

    suspend fun downloadFile(fileId: String, destFile: File): ApiResult<File> =
        withContext(Dispatchers.IO) {
            val session = sessionStore.current()
            val baseUrl = ServerUrlNormalizer.normalize(session.serverBaseUrl)
                ?: return@withContext invalidUrlError()
            if (session.accessToken.isBlank()) {
                return@withContext ApiResult.Error(401, ApiErrorCodes.UNAUTHORIZED, "Требуется вход в аккаунт")
            }

            val firstAttempt = executeDownload(baseUrl, fileId, destFile, session.accessToken)
            if (firstAttempt is ApiResult.Error && firstAttempt.httpCode == 401 && !firstAttempt.isTokenRevoked) {
                return@withContext when (val refreshed = refreshAccessTokenLocked(session.accessToken)) {
                    is ApiResult.Success -> {
                        val retryAttempt = executeDownload(baseUrl, fileId, destFile, refreshed.data)
                        if (retryAttempt is ApiResult.Error && retryAttempt.isPremiumRequired) {
                            sessionStore.setPremiumDenied()
                        }
                        retryAttempt
                    }
                    is ApiResult.Error -> refreshed
                }
            }
            if (firstAttempt is ApiResult.Error && firstAttempt.isPremiumRequired) {
                sessionStore.setPremiumDenied()
            }
            firstAttempt
        }

    suspend fun analyzeDocument(
        petContextJson: String,
        files: List<AiUploadFile>
    ): ApiResult<AnalyzeDocumentResponseDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = aiClient,
            path = "/v1/ai/analyze-document",
            serializer = AnalyzeDocumentResponseDto.serializer(),
            requestBuilder = { url ->
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("petContextJson", petContextJson)
                files.forEach { upload ->
                    multipart.addFormDataPart(
                        "files",
                        upload.fileName,
                        upload.file.asRequestBody(upload.mimeType.toMediaType())
                    )
                }
                Request.Builder().url(url).post(multipart.build())
            }
        )
        when (result) {
            is ApiResult.Success -> syncQuotaAfterAiSuccess(result.data.quotaRemaining)
            is ApiResult.Error -> {
                if (result.isPremiumRequired) sessionStore.setPremiumDenied()
                if (result.isAiQuotaExceeded) sessionStore.updateAiQuotaRemaining(0)
            }
        }
        result
    }

    suspend fun generateAnamnesis(
        requestPayload: AnamnesisRequestDto
    ): ApiResult<AnamnesisResponseDto> = withContext(Dispatchers.IO) {
        val bodyJson = ApiJson.instance.encodeToString(AnamnesisRequestDto.serializer(), requestPayload)
        val result = executeAuthorizedJson(
            client = aiClient,
            path = "/v1/ai/anamnesis",
            serializer = AnamnesisResponseDto.serializer(),
            requestBuilder = { url ->
                Request.Builder().url(url).post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            }
        )
        when (result) {
            is ApiResult.Success -> syncQuotaAfterAiSuccess(result.data.quotaRemaining)
            is ApiResult.Error -> {
                if (result.isPremiumRequired) sessionStore.setPremiumDenied()
                if (result.isAiQuotaExceeded) sessionStore.updateAiQuotaRemaining(0)
            }
        }
        result
    }

    suspend fun sendAiChatMessage(
        householdContextJson: String,
        historyJson: String,
        pendingDraftsJson: String,
        messageText: String,
        audio: AiUploadFile? = null,
        files: List<AiUploadFile> = emptyList()
    ): ApiResult<AiChatResponseDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = aiClient,
            path = "/v1/ai/chat",
            serializer = AiChatResponseDto.serializer(),
            requestBuilder = { url ->
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("householdContextJson", householdContextJson)
                    .addFormDataPart("historyJson", historyJson)
                    .addFormDataPart("pendingDraftsJson", pendingDraftsJson)
                    .addFormDataPart("messageText", messageText)
                if (audio != null && audio.file.exists()) {
                    multipart.addFormDataPart(
                        "audio",
                        audio.fileName,
                        audio.file.asRequestBody(audio.mimeType.toMediaType())
                    )
                }
                files.forEach { upload ->
                    if (upload.file.exists()) {
                        multipart.addFormDataPart(
                            "files",
                            upload.fileName,
                            upload.file.asRequestBody(upload.mimeType.toMediaType())
                        )
                    }
                }
                Request.Builder().url(url).post(multipart.build())
            }
        )
        when (result) {
            is ApiResult.Success -> syncQuotaAfterAiSuccess(result.data.quotaRemaining)
            is ApiResult.Error -> {
                if (result.isPremiumRequired) sessionStore.setPremiumDenied()
                if (result.isAiQuotaExceeded) sessionStore.updateAiQuotaRemaining(0)
            }
        }
        result
    }

    suspend fun enqueueAiChatJob(
        householdContextJson: String,
        historyJson: String,
        pendingDraftsJson: String,
        messageText: String,
        threadUuid: String,
        clientMessageId: String,
        audio: AiUploadFile? = null,
        files: List<AiUploadFile> = emptyList()
    ): ApiResult<AiJobResponseDto> = withContext(Dispatchers.IO) {
        val result = executeAuthorizedJson(
            client = aiClient,
            path = "/v1/ai/chat/jobs",
            serializer = AiJobResponseDto.serializer(),
            requestBuilder = { url ->
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("householdContextJson", householdContextJson)
                    .addFormDataPart("historyJson", historyJson)
                    .addFormDataPart("pendingDraftsJson", pendingDraftsJson)
                    .addFormDataPart("messageText", messageText)
                    .addFormDataPart("threadUuid", threadUuid)
                    .addFormDataPart("clientMessageId", clientMessageId)
                if (audio != null && audio.file.exists()) {
                    multipart.addFormDataPart(
                        "audio",
                        audio.fileName,
                        audio.file.asRequestBody(audio.mimeType.toMediaType())
                    )
                }
                files.forEach { upload ->
                    if (upload.file.exists()) {
                        multipart.addFormDataPart(
                            "files",
                            upload.fileName,
                            upload.file.asRequestBody(upload.mimeType.toMediaType())
                        )
                    }
                }
                Request.Builder().url(url).post(multipart.build())
            }
        )
        when (result) {
            is ApiResult.Success -> result.data.quotaRemaining?.let { syncQuotaAfterAiSuccess(it) }
            is ApiResult.Error -> {
                if (result.isPremiumRequired) sessionStore.setPremiumDenied()
                if (result.isAiQuotaExceeded) sessionStore.updateAiQuotaRemaining(0)
            }
        }
        result
    }

    private suspend fun syncQuotaAfterAiSuccess(remaining: Int) {
        if (sessionStore.current().isPremium) {
            sessionStore.updateAiQuotaRemaining(remaining)
        } else {
            // Refresh signed entitlementsToken so Free trial remaining count stays server-authoritative
            getMe()
        }
    }

    suspend fun getAiJob(jobId: String): ApiResult<AiJobResponseDto> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/ai/jobs/$jobId",
            serializer = AiJobResponseDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun listAiJobs(since: Long = 0L): ApiResult<AiJobsListResponseDto> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/ai/jobs?since=$since",
            serializer = AiJobsListResponseDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    // --- Admin Panel ---

    suspend fun getAdminStats(): ApiResult<AdminStatsResponse> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/stats",
            serializer = AdminStatsResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun getAdminUsers(
        query: String = "",
        filter: String = "all"
    ): ApiResult<AdminUsersResponse> = withContext(Dispatchers.IO) {
        val params = buildList {
            val trimmed = query.trim()
            if (trimmed.isNotEmpty()) {
                add("q=${URLEncoder.encode(trimmed, "UTF-8")}")
            }
            if (filter.isNotBlank() && filter != "all") {
                add("filter=${URLEncoder.encode(filter, "UTF-8")}")
            }
        }
        val suffix = if (params.isEmpty()) "" else "?${params.joinToString("&")}"
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users$suffix",
            serializer = AdminUsersResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun adminGrantPremium(
        email: String,
        days: Int? = null,
        lifetime: Boolean = false,
        aiQuota: Int? = null
    ): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminGrantPremiumRequest.serializer(),
            AdminGrantPremiumRequest(
                email = email.trim(),
                days = if (lifetime) null else days,
                lifetime = lifetime,
                aiQuota = aiQuota
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/premium/grant",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminRevokePremium(email: String): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminRevokePremiumRequest.serializer(),
            AdminRevokePremiumRequest(email = email.trim())
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/premium/revoke",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminExtendPremium(
        email: String,
        days: Int,
        reason: String? = null
    ): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminExtendPremiumRequest.serializer(),
            AdminExtendPremiumRequest(
                email = email.trim(),
                days = days,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() }
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/premium/extend",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminSetUserBlocked(
        userId: String,
        blocked: Boolean,
        reason: String? = null
    ): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminBlockUserRequest.serializer(),
            AdminBlockUserRequest(
                blocked = blocked,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() }
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/block",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminSetUserPassword(
        userId: String,
        newPassword: String
    ): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminSetPasswordRequest.serializer(),
            AdminSetPasswordRequest(newPassword = newPassword)
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/password",
            serializer = StatusResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminSetUserQuota(
        userId: String,
        aiQuota: Int
    ): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminSetQuotaRequest.serializer(),
            AdminSetQuotaRequest(aiQuota = aiQuota.coerceAtLeast(0))
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/quota",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminSetUserAdmin(
        userId: String,
        isAdmin: Boolean
    ): ApiResult<AdminUserItemDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminSetAdminRequest.serializer(),
            AdminSetAdminRequest(isAdmin = isAdmin)
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/admin",
            serializer = AdminUserItemDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminRevokeUserSessions(userId: String): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        val empty = "{}".toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/sessions/revoke",
            serializer = StatusResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(empty) }
        )
    }

    suspend fun adminImpersonateUser(
        userId: String,
        persistSession: Boolean = true
    ): ApiResult<AuthTokensResponse> = withContext(Dispatchers.IO) {
        val empty = "{}".toRequestBody(JSON_MEDIA_TYPE)
        val result = executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId/impersonate",
            serializer = AuthTokensResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(empty) }
        )
        if (result is ApiResult.Success) {
            currentBaseUrlOrNull()?.let { fetchAndCacheEntitlementsKeyIfNeeded(it) }
            if (persistSession) {
                sessionStore.saveAuthResponse(result.data)
            }
        }
        result
    }

    suspend fun adminDeleteUser(userId: String): ApiResult<StatusResponse> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/users/$userId",
            serializer = StatusResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).delete() }
        )
    }

    // --- Support (User) ---

    suspend fun listMySupportTickets(): ApiResult<SupportTicketsListResponse> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/support/tickets",
            serializer = SupportTicketsListResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun createSupportTicket(
        category: String,
        subject: String,
        message: String
    ): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            CreateSupportTicketRequest.serializer(),
            CreateSupportTicketRequest(
                category = category,
                subject = subject.trim(),
                message = message.trim()
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/support/tickets",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun getMySupportTicket(ticketId: String): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/support/tickets/$ticketId",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun sendMySupportMessage(
        ticketId: String,
        bodyText: String
    ): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            SupportMessageRequest.serializer(),
            SupportMessageRequest(body = bodyText.trim())
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/support/tickets/$ticketId/messages",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun sendSupportAiChat(
        message: String,
        history: List<SupportAiHistoryItemDto>,
        appVersion: String?
    ): ApiResult<SupportAiChatResponseDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            SupportAiChatRequest.serializer(),
            SupportAiChatRequest(
                message = message.trim(),
                history = history,
                appVersion = appVersion
            )
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = aiClient,
            path = "/v1/support/ai-chat",
            serializer = SupportAiChatResponseDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun escalateSupportAiChat(
        request: SupportAiEscalateRequest
    ): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            SupportAiEscalateRequest.serializer(),
            request
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/support/ai-chat/escalate",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    // --- Support (Admin) ---

    suspend fun getAdminSupportTickets(
        statusFilter: String = "active"
    ): ApiResult<SupportTicketsListResponse> = withContext(Dispatchers.IO) {
        val suffix = if (statusFilter.isBlank() || statusFilter == "all") "" else "?status=${URLEncoder.encode(statusFilter, "UTF-8")}"
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/support/tickets$suffix",
            serializer = SupportTicketsListResponse.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun getAdminSupportTicket(ticketId: String): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/support/tickets/$ticketId",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).get() }
        )
    }

    suspend fun adminReplySupportTicket(
        ticketId: String,
        bodyText: String,
        newStatus: String? = null
    ): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminSupportReplyRequest.serializer(),
            AdminSupportReplyRequest(body = bodyText.trim(), status = newStatus)
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/support/tickets/$ticketId/reply",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    suspend fun adminSetSupportTicketStatus(
        ticketId: String,
        newStatus: String
    ): ApiResult<SupportTicketDetailDto> = withContext(Dispatchers.IO) {
        val body = ApiJson.instance.encodeToString(
            AdminSupportStatusRequest.serializer(),
            AdminSupportStatusRequest(status = newStatus)
        ).toRequestBody(JSON_MEDIA_TYPE)
        executeAuthorizedJson(
            client = defaultClient,
            path = "/v1/admin/support/tickets/$ticketId/status",
            serializer = SupportTicketDetailDto.serializer(),
            requestBuilder = { url -> Request.Builder().url(url).post(body) }
        )
    }

    private suspend fun <T> executeAuthorizedJson(
        client: OkHttpClient,
        path: String,
        serializer: KSerializer<T>,
        requestBuilder: (url: String) -> Request.Builder
    ): ApiResult<T> {
        val session = sessionStore.current()
        val baseUrl = ServerUrlNormalizer.normalize(session.serverBaseUrl)
            ?: return invalidUrlError()
        val token = session.accessToken
        if (token.isBlank()) {
            return ApiResult.Error(401, ApiErrorCodes.UNAUTHORIZED, "Требуется вход в аккаунт")
        }

        val fullUrl = "$baseUrl$path"
        val firstRequest = requestBuilder(fullUrl)
            .header("Authorization", "Bearer $token")
            .build()
        val firstResult = executeJson(client, firstRequest, serializer)
        if (firstResult is ApiResult.Error && firstResult.httpCode == 401 && !firstResult.isTokenRevoked) {
            return when (val refreshed = refreshAccessTokenLocked(token)) {
                is ApiResult.Success -> {
                    val retryRequest = requestBuilder(fullUrl)
                        .header("Authorization", "Bearer ${refreshed.data}")
                        .build()
                    executeJson(client, retryRequest, serializer)
                }
                is ApiResult.Error -> refreshed
            }
        }
        return firstResult
    }

    private suspend fun refreshAccessTokenLocked(failedAccessToken: String): ApiResult<String> =
        refreshMutex.withLock {
            val latestSession = sessionStore.current()
            // Another coroutine may have already rotated tokens while we waited on the mutex.
            if (latestSession.accessToken.isNotBlank() && latestSession.accessToken != failedAccessToken) {
                return@withLock ApiResult.Success(latestSession.accessToken)
            }
            val baseUrl = ServerUrlNormalizer.normalize(latestSession.serverBaseUrl)
                ?: return@withLock invalidUrlError()
            val refreshToken = latestSession.refreshToken
            if (refreshToken.isBlank()) {
                // If encrypted tokens exist in DataStore, a blank decrypt result indicates a transient
                // Android Keystore error — do NOT wipe valid persisted tokens.
                if (!latestSession.hasStoredTokens) {
                    sessionStore.clearTokensOnly()
                    return@withLock ApiResult.Error(
                        401,
                        ApiErrorCodes.TOKEN_REVOKED,
                        ApiErrorParser.defaultMessageForCode(ApiErrorCodes.TOKEN_REVOKED, 401)
                    )
                }
                return@withLock ApiResult.Error(
                    httpCode = null,
                    errorCode = ApiErrorCodes.NETWORK_ERROR,
                    message = "Временная ошибка чтения ключей сессии. Попробуйте ещё раз."
                )
            }

            // Persist a stable idempotencyKey for this refreshToken before sending so that if the
            // HTTP response drops or the app is killed after the server rotates, retrying succeeds.
            val idempotencyKey = sessionStore.getOrCreatePendingRefreshKey(refreshToken)
            val body = ApiJson.instance.encodeToString(
                RefreshRequest.serializer(),
                RefreshRequest(refreshToken = refreshToken, idempotencyKey = idempotencyKey)
            ).toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url("$baseUrl/v1/auth/refresh")
                .post(body)
                .build()

            when (val response = executeJson(defaultClient, request, AuthTokensResponse.serializer())) {
                is ApiResult.Success -> {
                    val afterSession = sessionStore.current()
                    // Guard against zombie login if user logged out or switched accounts while refreshing
                    if (afterSession.refreshToken != refreshToken) {
                        return@withLock ApiResult.Error(
                            401,
                            ApiErrorCodes.UNAUTHORIZED,
                            "Сессия была изменена"
                        )
                    }
                    sessionStore.saveAuthResponse(response.data)
                    ApiResult.Success(response.data.accessToken)
                }

                is ApiResult.Error -> {
                    // Only wipe tokens on explicit permanent revocation — never on transient 401/5xx/network errors
                    val afterSession = sessionStore.current()
                    if (response.isPermanentlyInvalidRefresh && afterSession.refreshToken == refreshToken) {
                        sessionStore.clearTokensOnly()
                    }
                    response
                }
            }
        }

    private suspend fun <T> executeJson(
        client: OkHttpClient,
        request: Request,
        serializer: KSerializer<T>
    ): ApiResult<T> = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled) return
                val error = if (e is SocketTimeoutException) {
                    ApiResult.Error(
                        httpCode = null,
                        errorCode = ApiErrorCodes.NETWORK_TIMEOUT,
                        message = ApiErrorParser.defaultMessageForCode(ApiErrorCodes.NETWORK_TIMEOUT, null)
                    )
                } else {
                    ApiResult.Error(
                        httpCode = null,
                        errorCode = ApiErrorCodes.NETWORK_ERROR,
                        message = e.message?.takeIf { it.isNotBlank() }
                            ?: ApiErrorParser.defaultMessageForCode(ApiErrorCodes.NETWORK_ERROR, null)
                    )
                }
                cont.resume(error)
            }

            override fun onResponse(call: Call, response: Response) {
                val outcome = try {
                    response.use { resp ->
                        val rawBody = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            ApiErrorParser.parse(resp.code, rawBody)
                        } else {
                            ApiResult.Success(ApiJson.instance.decodeFromString(serializer, rawBody))
                        }
                    }
                } catch (e: Exception) {
                    ApiResult.Error(
                        httpCode = null,
                        errorCode = ApiErrorCodes.PARSE_ERROR,
                        message = e.message?.takeIf { it.isNotBlank() } ?: "Ошибка обработки ответа сервера"
                    )
                }
                if (!cont.isCancelled) cont.resume(outcome)
            }
        })
    }

    private fun executeDownload(
        baseUrl: String,
        fileId: String,
        destFile: File,
        accessToken: String
    ): ApiResult<File> = executeDownloadUrl("$baseUrl/v1/files/$fileId", destFile, accessToken)

    private fun executeDownloadUrl(
        url: String,
        destFile: File,
        accessToken: String
    ): ApiResult<File> {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return try {
            defaultClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return ApiErrorParser.parse(response.code, response.body?.string())
                }
                val body = response.body
                    ?: return ApiResult.Error(response.code, ApiErrorCodes.PARSE_ERROR, "Пустой ответ файла")
                destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                if (destFile.exists()) destFile.delete()
                if (!tmp.renameTo(destFile)) {
                    tmp.copyTo(destFile, overwrite = true)
                    tmp.delete()
                }
                ApiResult.Success(destFile)
            }
        } catch (_: SocketTimeoutException) {
            ApiResult.Error(
                httpCode = null,
                errorCode = ApiErrorCodes.NETWORK_TIMEOUT,
                message = ApiErrorParser.defaultMessageForCode(ApiErrorCodes.NETWORK_TIMEOUT, null)
            )
        } catch (e: IOException) {
            ApiResult.Error(
                httpCode = null,
                errorCode = ApiErrorCodes.NETWORK_ERROR,
                message = e.message?.takeIf { it.isNotBlank() }
                    ?: ApiErrorParser.defaultMessageForCode(ApiErrorCodes.NETWORK_ERROR, null)
            )
        }
    }

    private suspend fun currentBaseUrlOrNull(): String? =
        ServerUrlNormalizer.normalize(sessionStore.current().serverBaseUrl)

    private fun invalidUrlError(): ApiResult.Error = ApiResult.Error(
        httpCode = null,
        errorCode = ApiErrorCodes.INVALID_BASE_URL,
        message = ApiErrorParser.defaultMessageForCode(ApiErrorCodes.INVALID_BASE_URL, null)
    )

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
