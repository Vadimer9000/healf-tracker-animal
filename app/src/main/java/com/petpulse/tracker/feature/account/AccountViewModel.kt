package com.petpulse.tracker.feature.account

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.petpulse.tracker.core.database.AccountDataVault
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetPulseDatabase
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.network.api.AuthTokensResponse
import com.petpulse.tracker.core.sync.AutoSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.petpulse.tracker.core.network.api.AccountSession
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.HouseholdInviteResponse
import com.petpulse.tracker.core.network.api.HouseholdSummaryDto
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.ServerUrlNormalizer
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.core.sync.BackgroundSyncWorker
import com.petpulse.tracker.core.sync.SyncEngine
import com.petpulse.tracker.core.sync.SyncOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HealthCheckStatus {
    data object Idle : HealthCheckStatus
    data object Checking : HealthCheckStatus
    data class Ok(val serverTime: Long) : HealthCheckStatus
    data class Error(val message: String) : HealthCheckStatus
}

@Immutable
data class AccountUiState(
    val isSessionLoaded: Boolean = false,
    val session: AccountSession = AccountSession(),
    val pendingUploadCount: Int = 0,
    val healthStatus: HealthCheckStatus = HealthCheckStatus.Idle,
    val isAuthBusy: Boolean = false,
    val isRefreshingProfile: Boolean = false,
    val isSyncing: Boolean = false,
    val isInitialSyncRunning: Boolean = false,
    val initialSyncError: String? = null,
    val isHouseholdBusy: Boolean = false,
    val household: HouseholdSummaryDto? = null,
    val activeInvite: HouseholdInviteResponse? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: AccountSessionStore,
    private val apiClient: PetPulseApiClient,
    private val syncEngine: SyncEngine,
    private val syncAndAiDao: SyncAndAiDao,
    private val photoStorage: PetPhotoStorage,
    private val preferencesRepository: UserPreferencesRepository,
    private val database: PetPulseDatabase,
    private val rescheduler: ReminderRescheduler,
    private val accountDataVault: AccountDataVault,
    private val autoSyncScheduler: AutoSyncScheduler
) : ViewModel() {

    init {
        viewModelScope.launch {
            val current = sessionStore.current()
            if (current.isAuthenticated && current.userId.isNotBlank()) {
                accountDataVault.ensureActiveOwnerMarked(current.userId)
            }
        }
    }

    private val healthStatus = MutableStateFlow<HealthCheckStatus>(HealthCheckStatus.Idle)
    private val isAuthBusy = MutableStateFlow(false)
    private val isRefreshingProfile = MutableStateFlow(false)
    private val isSyncing = MutableStateFlow(false)
    private val isHouseholdBusy = MutableStateFlow(false)
    private val household = MutableStateFlow<HouseholdSummaryDto?>(null)
    private val activeInvite = MutableStateFlow<HouseholdInviteResponse?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val infoMessage = MutableStateFlow<String?>(null)

    private data class BusyFlags(
        val auth: Boolean,
        val refresh: Boolean,
        val sync: Boolean,
        val household: Boolean,
        val initialSync: Boolean
    )

    private data class Messages(
        val error: String?,
        val info: String?,
        val initialSyncError: String?
    )

    private val busyFlags = combine(
        isAuthBusy,
        isRefreshingProfile,
        isSyncing,
        isHouseholdBusy,
        autoSyncScheduler.isInitialSyncRunning
    ) { auth, refresh, sync, hh, initSync -> BusyFlags(auth, refresh, sync, hh, initSync) }

    private val messages = combine(errorMessage, infoMessage, autoSyncScheduler.initialSyncError) { err, info, initErr ->
        Messages(err, info, initErr)
    }

    val uiState: StateFlow<AccountUiState> = combine(
        sessionStore.session,
        syncAndAiDao.observePendingUploadCount(),
        healthStatus,
        busyFlags,
        combine(household, activeInvite, messages) { hh, inv, msg -> Triple(hh, inv, msg) }
    ) { session, pendingCount, health, busy, hhBundle ->
        AccountUiState(
            isSessionLoaded = true,
            session = session,
            pendingUploadCount = pendingCount,
            healthStatus = health,
            isAuthBusy = busy.auth,
            isRefreshingProfile = busy.refresh,
            isSyncing = busy.sync,
            isInitialSyncRunning = busy.initialSync,
            initialSyncError = hhBundle.third.initialSyncError,
            isHouseholdBusy = busy.household,
            household = hhBundle.first,
            activeInvite = hhBundle.second,
            errorMessage = hhBundle.third.error,
            infoMessage = hhBundle.third.info
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountUiState()
    )

    fun clearMessages() {
        errorMessage.value = null
        infoMessage.value = null
    }

    fun checkHealth(rawUrl: String) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            healthStatus.value = HealthCheckStatus.Error("Укажите URL с http:// или https://")
            return
        }
        viewModelScope.launch {
            healthStatus.value = HealthCheckStatus.Checking
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.checkHealth(normalized)) {
                is ApiResult.Success -> {
                    healthStatus.value = HealthCheckStatus.Ok(res.data.serverTime)
                }
                is ApiResult.Error -> {
                    healthStatus.value = HealthCheckStatus.Error(res.message)
                }
            }
        }
    }

    fun login(
        rawUrl: String,
        email: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            errorMessage.value = "Укажите корректный адрес сервера (http:// или https://)"
            return
        }
        if (email.isBlank() || password.isBlank()) {
            errorMessage.value = "Введите email и пароль"
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.login(email, password, persistSession = false)) {
                is ApiResult.Success -> {
                    val prev = sessionStore.current()
                    val restored = accountDataVault.switchToUser(
                        previousUserId = prev.userId,
                        previousLastSyncServerTs = prev.lastSyncServerTs,
                        previousLastSyncLocalAt = prev.lastSyncLocalAt,
                        targetUserId = res.data.user.id
                    )
                    sessionStore.saveAuthResponse(
                        response = res.data,
                        overrideLastSyncServerTs = restored.lastSyncServerTs,
                        overrideLastSyncLocalAt = restored.lastSyncLocalAt
                    )
                    household.value = res.data.user.household
                    activeInvite.value = res.data.user.household?.let { hh ->
                        if (!hh.activeInviteCode.isNullOrBlank() && hh.activeInviteExpiresAt != null) {
                            HouseholdInviteResponse(
                                code = hh.activeInviteCode,
                                householdId = hh.id,
                                expiresAt = hh.activeInviteExpiresAt
                            )
                        } else {
                            null
                        }
                    }
                    val isPrem = res.data.user.premiumStatus?.isPremium ?: res.data.user.isPremium
                    rescheduler.rescheduleAll()
                    syncAvatarIfNeeded(res.data.user.avatarFileId)
                    // Run initial cloud sync in the background with a visible status banner
                    autoSyncScheduler.onAccountSwitched(
                        isPremium = isPrem,
                        forceFullPull = !restored.restoredFromSnapshot
                    )
                    infoMessage.value = if (restored.restoredFromSnapshot) {
                        "Вход выполнен · данные восстановлены"
                    } else {
                        "Вход выполнен"
                    }
                    onSuccess()
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                }
            }
            isAuthBusy.value = false
        }
    }

    fun register(
        rawUrl: String,
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String,
        onSuccess: () -> Unit = {}
    ) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            errorMessage.value = "Укажите корректный адрес сервера (http:// или https://)"
            return
        }
        if (displayName.isBlank() || email.isBlank() || password.length < 8) {
            errorMessage.value = "Заполните имя, email и пароль (минимум 8 символов)"
            return
        }
        if (password != confirmPassword) {
            errorMessage.value = "Пароли не совпадают"
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.register(email = email, password = password, displayName = displayName, persistSession = false)) {
                is ApiResult.Success -> {
                    val prev = sessionStore.current()
                    val restored = accountDataVault.switchToUser(
                        previousUserId = prev.userId,
                        previousLastSyncServerTs = prev.lastSyncServerTs,
                        previousLastSyncLocalAt = prev.lastSyncLocalAt,
                        targetUserId = res.data.user.id
                    )
                    sessionStore.saveAuthResponse(
                        response = res.data,
                        overrideLastSyncServerTs = restored.lastSyncServerTs,
                        overrideLastSyncLocalAt = restored.lastSyncLocalAt
                    )
                    household.value = res.data.user.household
                    activeInvite.value = null
                    val isPrem = res.data.user.premiumStatus?.isPremium ?: res.data.user.isPremium
                    rescheduler.rescheduleAll()
                    autoSyncScheduler.onAccountSwitched(isPremium = isPrem, forceFullPull = false)
                    infoMessage.value = "Аккаунт создан"
                    onSuccess()
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                }
            }
            isAuthBusy.value = false
        }
    }

    fun forgotPassword(
        rawUrl: String,
        email: String,
        onCodeSent: () -> Unit = {}
    ) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            errorMessage.value = "Укажите корректный адрес сервера (http:// или https://)"
            return
        }
        if (email.isBlank() || !email.contains("@")) {
            errorMessage.value = "Введите корректный email"
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.forgotPassword(email)) {
                is ApiResult.Success -> {
                    infoMessage.value = "Если аккаунт существует, 6-значный код отправлен на $email"
                    onCodeSent()
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                }
            }
            isAuthBusy.value = false
        }
    }

    fun resetPassword(
        rawUrl: String,
        email: String,
        code: String,
        newPassword: String,
        confirmPassword: String,
        onSuccess: () -> Unit = {}
    ) {
        val normalized = ServerUrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            errorMessage.value = "Укажите корректный адрес сервера (http:// или https://)"
            return
        }
        val cleanCode = code.trim()
        if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
            errorMessage.value = "Введите 6-значный код из письма"
            return
        }
        if (newPassword.length < 8) {
            errorMessage.value = "Новый пароль должен содержать минимум 8 символов"
            return
        }
        if (newPassword != confirmPassword) {
            errorMessage.value = "Пароли не совпадают"
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.resetPassword(email, cleanCode, newPassword)) {
                is ApiResult.Success -> {
                    infoMessage.value = "Пароль обновлён. Теперь можно войти."
                    onSuccess()
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                }
            }
            isAuthBusy.value = false
        }
    }

    fun updateDisplayName(newName: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            errorMessage.value = "Имя не может быть пустым"
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            when (val res = apiClient.updateDisplayName(trimmed)) {
                is ApiResult.Success -> {
                    household.value = res.data.household
                    infoMessage.value = "Имя обновлено"
                    onDone(true, "Имя обновлено")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    fun updateBirthDate(birthDateIso: String?, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val cleaned = birthDateIso?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            val currentSession = sessionStore.current()
            if (!currentSession.birthDate.isNullOrBlank()) {
                val msg = "Дату рождения можно указать только один раз"
                errorMessage.value = msg
                onDone(false, msg)
                return@launch
            }
            if (cleaned == null) {
                onDone(false, "Укажите дату рождения")
                return@launch
            }
            isAuthBusy.value = true
            clearMessages()
            val msg = "Дата рождения сохранена"
            if (currentSession.isAuthenticated) {
                when (val res = apiClient.updateBirthDate(cleaned)) {
                    is ApiResult.Success -> {
                        household.value = res.data.household
                        infoMessage.value = msg
                        onDone(true, msg)
                    }
                    is ApiResult.Error -> {
                        if (res.errorCode == "BIRTH_DATE_ALREADY_SET") {
                            errorMessage.value = res.message
                            onDone(false, res.message)
                        } else {
                            // Older backend or temporary offline state: store once locally
                            sessionStore.setBirthDate(cleaned)
                            infoMessage.value = "$msg (локально; сервер обновится позже)"
                            onDone(true, "$msg (локально)")
                        }
                    }
                }
            } else {
                sessionStore.setBirthDate(cleaned)
                infoMessage.value = msg
                onDone(true, msg)
            }
            isAuthBusy.value = false
        }
    }

    fun changeEmail(
        newEmail: String,
        currentPassword: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (newEmail.isBlank() || !newEmail.contains("@")) {
            val msg = "Введите корректный новый email"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        if (currentPassword.isBlank()) {
            val msg = "Введите текущий пароль для подтверждения"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            when (val res = apiClient.changeEmail(newEmail, currentPassword)) {
                is ApiResult.Success -> {
                    household.value = res.data.user.household
                    infoMessage.value = "Email обновлён"
                    onDone(true, "Email обновлён")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (currentPassword.isBlank()) {
            val msg = "Введите текущий пароль"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        if (newPassword.length < 8) {
            val msg = "Новый пароль должен содержать минимум 8 символов"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        if (newPassword != confirmPassword) {
            val msg = "Новые пароли не совпадают"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            when (val res = apiClient.changePassword(currentPassword, newPassword)) {
                is ApiResult.Success -> {
                    infoMessage.value = "Пароль изменён. Другие сессии завершены."
                    onDone(true, "Пароль изменён")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    private suspend fun retainOnlyUserPetsLocally(currentUserId: String) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val db = database.openHelper.writableDatabase
                db.execSQL("DELETE FROM pets WHERE ownerUserId IS NULL OR ownerUserId != ?", arrayOf(currentUserId))
                val petScopedTables = listOf(
                    "weight_records",
                    "temperature_records",
                    "breathing_records",
                    "symptom_logs",
                    "treatment_episodes",
                    "medication_schedules",
                    "preventative_records",
                    "food_profiles",
                    "food_transitions",
                    "task_action_logs",
                    "vet_visits",
                    "custom_metrics",
                    "custom_metric_records"
                )
                petScopedTables.forEach { table ->
                    db.execSQL("DELETE FROM `$table` WHERE petUuid NOT IN (SELECT uuid FROM pets)")
                }
                db.execSQL(
                    "DELETE FROM ai_chat_threads WHERE createdByUserId IS NOT NULL AND createdByUserId != ?",
                    arrayOf(currentUserId)
                )
                db.execSQL("DELETE FROM ai_chat_messages WHERE threadUuid NOT IN (SELECT uuid FROM ai_chat_threads)")
                db.execSQL(
                    "DELETE FROM ai_change_logs WHERE petUuid IS NOT NULL AND petUuid NOT IN (SELECT uuid FROM pets)"
                )
            }
            preferencesRepository.setLastSelectedPetUuid(null)
        }
        rescheduler.rescheduleAll()
    }

    private suspend fun syncPendingBirthDateIfNeeded(serverBirthDate: String?) {
        val localBirthDate = sessionStore.current().birthDate
        if (serverBirthDate.isNullOrBlank() && !localBirthDate.isNullOrBlank()) {
            apiClient.updateBirthDate(localBirthDate)
        }
    }

    fun switchToImpersonatedSession(tokens: AuthTokensResponse, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val prev = sessionStore.current()
            // Preserve the admin's original session so they can return with one tap.
            sessionStore.saveAdminReturnBackupIfNotImpersonating()
            val restored = accountDataVault.switchToUser(
                previousUserId = prev.userId,
                previousLastSyncServerTs = prev.lastSyncServerTs,
                previousLastSyncLocalAt = prev.lastSyncLocalAt,
                targetUserId = tokens.user.id
            )
            sessionStore.saveAuthResponse(
                response = tokens,
                overrideLastSyncServerTs = restored.lastSyncServerTs,
                overrideLastSyncLocalAt = restored.lastSyncLocalAt
            )
            household.value = tokens.user.household
            activeInvite.value = tokens.user.household?.let { hh ->
                if (!hh.activeInviteCode.isNullOrBlank() && hh.activeInviteExpiresAt != null) {
                    HouseholdInviteResponse(hh.activeInviteCode, hh.id, hh.activeInviteExpiresAt)
                } else {
                    null
                }
            }
            val isPrem = tokens.user.premiumStatus?.isPremium ?: tokens.user.isPremium
            rescheduler.rescheduleAll()
            syncAvatarIfNeeded(tokens.user.avatarFileId)
            autoSyncScheduler.onAccountSwitched(
                isPremium = isPrem,
                forceFullPull = !restored.restoredFromSnapshot
            )
            isAuthBusy.value = false
            onDone()
        }
    }

    fun returnToAdminAccount(onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val backup = sessionStore.peekAdminReturnBackup()
            if (backup == null) {
                isAuthBusy.value = false
                onDone(false, "Сессия администратора не найдена")
                return@launch
            }
            val current = sessionStore.current()
            val restored = accountDataVault.switchToUser(
                previousUserId = current.userId,
                previousLastSyncServerTs = current.lastSyncServerTs,
                previousLastSyncLocalAt = current.lastSyncLocalAt,
                targetUserId = backup.userId
            )
            sessionStore.restoreAdminReturnBackup(
                overrideLastSyncServerTs = restored.lastSyncServerTs,
                overrideLastSyncLocalAt = restored.lastSyncLocalAt
            )
            household.value = null
            activeInvite.value = null
            rescheduler.rescheduleAll()
            syncAvatarIfNeeded(backup.avatarFileId)
            autoSyncScheduler.onAccountSwitched(
                isPremium = backup.isPremium,
                forceFullPull = !restored.restoredFromSnapshot
            )
            // Refresh admin profile silently so permissions/quota are up to date
            refreshProfile { }
            isAuthBusy.value = false
            onDone(true, "Вы вернулись в аккаунт ${backup.email}")
        }
    }

    fun logoutAll(onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val prev = sessionStore.current()
            if (prev.canUseCloudFeatures) {
                runCatching { syncEngine.syncNow() }
            }
            when (val res = apiClient.logoutAll(clearLocalSession = false)) {
                is ApiResult.Success -> {
                    BackgroundSyncWorker.cancelPeriodicSync(context)
                    // Park current user's data instead of deleting it.
                    accountDataVault.parkCurrentUser(
                        ownerUserId = prev.userId,
                        lastSyncServerTs = prev.lastSyncServerTs,
                        lastSyncLocalAt = prev.lastSyncLocalAt
                    )
                    sessionStore.clearAuthKeepingServerUrl()
                    rescheduler.rescheduleAll()
                    household.value = null
                    activeInvite.value = null
                    infoMessage.value = "Выход выполнен на всех устройствах"
                    onDone(true, "Выход выполнен на всех устройствах")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    fun uploadAvatar(uri: Uri, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val savedResult = photoStorage.savePetPhotoResult(uri, "account_avatar")
            val compressedPath = savedResult.getOrNull()
            if (compressedPath == null) {
                val msg = savedResult.exceptionOrNull()?.message ?: "Не удалось обработать изображение"
                errorMessage.value = msg
                isAuthBusy.value = false
                onDone(false, msg)
                return@launch
            }
            val tempFile = File(compressedPath)
            when (val res = apiClient.uploadAvatar(tempFile, "image/jpeg")) {
                is ApiResult.Success -> {
                    val dest = accountAvatarFile(res.data.avatarFileId)
                    withContext(Dispatchers.IO) {
                        deleteLocalAvatarFilesSync()
                        dest.parentFile?.mkdirs()
                        tempFile.copyTo(dest, overwrite = true)
                    }
                    photoStorage.deletePetPhoto(compressedPath)
                    sessionStore.updateLocalAvatarPath(dest.absolutePath)
                    infoMessage.value = "Аватар обновлён"
                    onDone(true, "Аватар обновлён")
                }
                is ApiResult.Error -> {
                    photoStorage.deletePetPhoto(compressedPath)
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    fun deleteAvatar(onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            when (val res = apiClient.deleteAvatar()) {
                is ApiResult.Success -> {
                    deleteLocalAvatarFile()
                    infoMessage.value = "Аватар удалён"
                    onDone(true, "Аватар удалён")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    fun deleteAccount(password: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        if (password.isBlank()) {
            val msg = "Введите пароль для подтверждения удаления"
            errorMessage.value = msg
            onDone(false, msg)
            return
        }
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val targetUserId = sessionStore.current().userId
            when (val res = apiClient.deleteAccount(password, clearLocalSession = false)) {
                is ApiResult.Success -> {
                    BackgroundSyncWorker.cancelPeriodicSync(context)
                    accountDataVault.deleteAccountData(targetUserId)
                    sessionStore.clearAuthKeepingServerUrl()
                    rescheduler.rescheduleAll()
                    household.value = null
                    activeInvite.value = null
                    infoMessage.value = "Аккаунт удалён"
                    onDone(true, "Аккаунт удалён")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isAuthBusy.value = false
        }
    }

    private fun accountAvatarDir(): File = File(context.filesDir, "account_avatar")

    private fun accountAvatarFile(avatarFileId: String?): File {
        val key = avatarFileId?.takeIf { it.isNotBlank() }?.hashCode()?.toString() ?: "local"
        return File(accountAvatarDir(), "avatar_$key.jpg")
    }

    private fun deleteLocalAvatarFilesSync() {
        runCatching { accountAvatarDir().deleteRecursively() }
    }

    private suspend fun deleteLocalAvatarFile() = withContext(Dispatchers.IO) {
        deleteLocalAvatarFilesSync()
    }

    private fun syncAvatarIfNeeded(avatarFileId: String?) {
        viewModelScope.launch {
            if (avatarFileId.isNullOrBlank()) {
                deleteLocalAvatarFile()
                sessionStore.updateLocalAvatarPath(null)
                return@launch
            }
            val dest = accountAvatarFile(avatarFileId)
            if (dest.exists() && dest.length() > 0L) {
                sessionStore.updateLocalAvatarPath(dest.absolutePath)
                return@launch
            }
            when (apiClient.downloadMyAvatar(dest)) {
                is ApiResult.Success -> {
                    withContext(Dispatchers.IO) {
                        dest.parentFile?.listFiles()?.forEach { f ->
                            if (f.absolutePath != dest.absolutePath) f.delete()
                        }
                    }
                    sessionStore.updateLocalAvatarPath(dest.absolutePath)
                }
                is ApiResult.Error -> Unit
            }
        }
    }

    fun refreshProfile(onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            isRefreshingProfile.value = true
            clearMessages()
            when (val res = apiClient.getMe()) {
                is ApiResult.Success -> {
                    val user = res.data
                    household.value = user.household
                    user.household?.let { hh ->
                        activeInvite.value = if (!hh.activeInviteCode.isNullOrBlank() && hh.activeInviteExpiresAt != null) {
                            HouseholdInviteResponse(hh.activeInviteCode, hh.id, hh.activeInviteExpiresAt)
                        } else {
                            null
                        }
                    }
                    val isPrem = user.premiumStatus?.isPremium ?: user.isPremium
                    syncPeriodicWorkerState(isPrem)
                    syncAvatarIfNeeded(user.avatarFileId)
                    syncPendingBirthDateIfNeeded(user.birthDate)
                    val msg = if (isPrem) "Premium активен" else "Базовый тариф Free"
                    infoMessage.value = "Права обновлены: $msg"
                    onDone(msg)
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(res.message)
                }
            }
            isRefreshingProfile.value = false
        }
    }

    fun logout(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            val prev = sessionStore.current()
            if (prev.canUseCloudFeatures) {
                runCatching { syncEngine.syncNow() }
            }
            BackgroundSyncWorker.cancelPeriodicSync(context)
            apiClient.logout(clearLocalSession = false)
            // Park current user's data into their per-user vault instead of deleting it.
            accountDataVault.parkCurrentUser(
                ownerUserId = prev.userId,
                lastSyncServerTs = prev.lastSyncServerTs,
                lastSyncLocalAt = prev.lastSyncLocalAt
            )
            sessionStore.clearAuthKeepingServerUrl()
            rescheduler.rescheduleAll()
            household.value = null
            activeInvite.value = null
            infoMessage.value = "Вы вышли из аккаунта"
            isAuthBusy.value = false
            onDone()
        }
    }

    fun syncNow(onDone: (String) -> Unit = {}) {
        runSyncInternal(forceFullPull = false, onDone = onDone)
    }

    fun forceFullPull(onDone: (String) -> Unit = {}) {
        runSyncInternal(forceFullPull = true, onDone = onDone)
    }

    private fun runSyncInternal(forceFullPull: Boolean, onDone: (String) -> Unit) {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            clearMessages()
            when (val outcome = syncEngine.syncNow(forceFullPull = forceFullPull)) {
                is SyncOutcome.Success -> {
                    val base = "Синхронизация завершена (↑${outcome.pushedCount} ↓${outcome.pulledCount})"
                    val msg = if (outcome.warningMessage != null) "$base · ${outcome.warningMessage}" else base
                    if (outcome.warningMessage != null) errorMessage.value = msg else infoMessage.value = msg
                    onDone(msg)
                }
                is SyncOutcome.Skipped -> {
                    errorMessage.value = outcome.reason
                    onDone(outcome.reason)
                }
                is SyncOutcome.PremiumRequired -> {
                    BackgroundSyncWorker.cancelPeriodicSync(context)
                    errorMessage.value = outcome.message
                    onDone(outcome.message)
                }
                is SyncOutcome.Error -> {
                    errorMessage.value = outcome.message
                    onDone(outcome.message)
                }
            }
            isSyncing.value = false
        }
    }

    fun loadHousehold() {
        viewModelScope.launch {
            val session = sessionStore.current()
            if (!session.isAuthenticated) return@launch
            isHouseholdBusy.value = true
            when (val res = apiClient.getCurrentHousehold()) {
                is ApiResult.Success -> {
                    household.value = res.data
                    activeInvite.value = if (!res.data.activeInviteCode.isNullOrBlank() && res.data.activeInviteExpiresAt != null) {
                        HouseholdInviteResponse(res.data.activeInviteCode, res.data.id, res.data.activeInviteExpiresAt)
                    } else {
                        null
                    }
                }
                is ApiResult.Error -> {
                    if (!res.isPremiumRequired) {
                        errorMessage.value = res.message
                    }
                }
            }
            isHouseholdBusy.value = false
        }
    }

    fun createInvite(onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            isHouseholdBusy.value = true
            clearMessages()
            when (val res = apiClient.createInvite()) {
                is ApiResult.Success -> {
                    activeInvite.value = res.data
                    infoMessage.value = "Код приглашения создан: ${res.data.code}"
                    onDone("Код создан")
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(res.message)
                }
            }
            isHouseholdBusy.value = false
        }
    }

    fun joinHousehold(code: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val cleaned = code.trim().uppercase()
        if (cleaned.length < 6) {
            errorMessage.value = "Введите 6-значный код приглашения"
            return
        }
        viewModelScope.launch {
            isHouseholdBusy.value = true
            clearMessages()
            // Push any local edits (including newly created pets & ownerUserId) before server merges households
            if (sessionStore.current().canUseCloudFeatures) {
                runCatching { syncEngine.syncNow() }
            }
            when (val res = apiClient.joinHousehold(cleaned)) {
                is ApiResult.Success -> {
                    household.value = res.data
                    activeInvite.value = null
                    // Refresh profile immediately to pick up inherited household Premium
                    val meRes = apiClient.getMe()
                    val isPrem = if (meRes is ApiResult.Success) {
                        meRes.data.premiumStatus?.isPremium ?: meRes.data.isPremium
                    } else {
                        sessionStore.current().isPremium
                    }
                    syncPeriodicWorkerState(isPrem)
                    if (isPrem) {
                        sessionStore.resetSyncCursor()
                        syncEngine.syncNow()
                    }
                    val msg = "Вы присоединились к «${res.data.name}»"
                    infoMessage.value = msg
                    onDone(true, msg)
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isHouseholdBusy.value = false
        }
    }

    fun leaveHousehold(onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            isHouseholdBusy.value = true
            clearMessages()
            val currentSession = sessionStore.current()
            // Push local edits before backend splits pets by ownerUserId
            if (currentSession.canUseCloudFeatures) {
                runCatching { syncEngine.syncNow() }
            }
            when (val res = apiClient.leaveHousehold()) {
                is ApiResult.Success -> {
                    household.value = res.data
                    activeInvite.value = null
                    val meRes = apiClient.getMe()
                    val isPrem = if (meRes is ApiResult.Success) {
                        meRes.data.premiumStatus?.isPremium ?: meRes.data.isPremium
                    } else {
                        sessionStore.current().isPremium
                    }
                    syncPeriodicWorkerState(isPrem)
                    if (isPrem) {
                        // Drop other owners' pets while preserving our own locally, then pull our split household
                        retainOnlyUserPetsLocally(currentSession.userId)
                        sessionStore.resetSyncCursor()
                        syncEngine.syncNow(forceFullPull = true)
                    } else {
                        // Inherited Premium ended: preserve user's own pets locally without wiping
                        retainOnlyUserPetsLocally(currentSession.userId)
                    }
                    val msg = "Вы покинули семью. Ваши питомцы остались с вами."
                    infoMessage.value = msg
                    onDone(true, msg)
                }
                is ApiResult.Error -> {
                    errorMessage.value = res.message
                    onDone(false, res.message)
                }
            }
            isHouseholdBusy.value = false
        }
    }

    private suspend fun syncPeriodicWorkerState(isPremium: Boolean) {
        val prefs = runCatching { preferencesRepository.current() }.getOrNull()
        val autoSyncEnabled = prefs?.autoSyncEnabled ?: true
        val wifiOnly = prefs?.autoSyncWifiOnly ?: false
        if (isPremium && autoSyncEnabled) {
            BackgroundSyncWorker.schedulePeriodicSync(context, wifiOnly = wifiOnly)
        } else {
            BackgroundSyncWorker.cancelPeriodicSync(context)
        }
    }
}
