package com.petpulse.tracker.feature.account

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.network.api.AccountSession
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.HouseholdInviteResponse
import com.petpulse.tracker.core.network.api.HouseholdSummaryDto
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.ServerUrlNormalizer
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
    val session: AccountSession = AccountSession(),
    val pendingUploadCount: Int = 0,
    val healthStatus: HealthCheckStatus = HealthCheckStatus.Idle,
    val isAuthBusy: Boolean = false,
    val isRefreshingProfile: Boolean = false,
    val isSyncing: Boolean = false,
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
    private val syncAndAiDao: SyncAndAiDao
) : ViewModel() {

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
        val household: Boolean
    )

    private data class Messages(
        val error: String?,
        val info: String?
    )

    private val busyFlags = combine(
        isAuthBusy,
        isRefreshingProfile,
        isSyncing,
        isHouseholdBusy
    ) { auth, refresh, sync, hh -> BusyFlags(auth, refresh, sync, hh) }

    private val messages = combine(errorMessage, infoMessage) { err, info -> Messages(err, info) }

    val uiState: StateFlow<AccountUiState> = combine(
        sessionStore.session,
        syncAndAiDao.observePendingUploadCount(),
        healthStatus,
        busyFlags,
        combine(household, activeInvite, messages) { hh, inv, msg -> Triple(hh, inv, msg) }
    ) { session, pendingCount, health, busy, hhBundle ->
        AccountUiState(
            session = session,
            pendingUploadCount = pendingCount,
            healthStatus = health,
            isAuthBusy = busy.auth,
            isRefreshingProfile = busy.refresh,
            isSyncing = busy.sync,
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
            when (val res = apiClient.login(email, password)) {
                is ApiResult.Success -> {
                    household.value = res.data.user.household
                    res.data.user.household?.let { hh ->
                        if (!hh.activeInviteCode.isNullOrBlank() && hh.activeInviteExpiresAt != null) {
                            activeInvite.value = HouseholdInviteResponse(
                                code = hh.activeInviteCode,
                                householdId = hh.id,
                                expiresAt = hh.activeInviteExpiresAt
                            )
                        }
                    }
                    syncPeriodicWorkerState(res.data.user.premiumStatus?.isPremium ?: res.data.user.isPremium)
                    infoMessage.value = "Вход выполнен"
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
        viewModelScope.launch {
            isAuthBusy.value = true
            clearMessages()
            sessionStore.setServerBaseUrl(normalized)
            when (val res = apiClient.register(email = email, password = password, displayName = displayName)) {
                is ApiResult.Success -> {
                    household.value = res.data.user.household
                    syncPeriodicWorkerState(res.data.user.premiumStatus?.isPremium ?: res.data.user.isPremium)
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
            BackgroundSyncWorker.cancelPeriodicSync(context)
            apiClient.logout()
            household.value = null
            activeInvite.value = null
            infoMessage.value = "Вы вышли из аккаунта. Локальные данные сохранены."
            isAuthBusy.value = false
            onDone()
        }
    }

    fun syncNow(onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            isSyncing.value = true
            clearMessages()
            when (val outcome = syncEngine.syncNow()) {
                is SyncOutcome.Success -> {
                    val msg = "Синхронизация завершена (↑${outcome.pushedCount} ↓${outcome.pulledCount})"
                    infoMessage.value = msg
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
                    val msg = "Вы покинули семью. Создано личное домохозяйство."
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

    private fun syncPeriodicWorkerState(isPremium: Boolean) {
        if (isPremium) {
            BackgroundSyncWorker.schedulePeriodicSync(context)
        } else {
            BackgroundSyncWorker.cancelPeriodicSync(context)
        }
    }
}
