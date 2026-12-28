package com.petpulse.tracker.feature.admin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.network.api.AdminStatsResponse
import com.petpulse.tracker.core.network.api.AdminUserItemDto
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.AuthTokensResponse
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AdminUserFilter(val apiValue: String, val labelRu: String) {
    ALL("all", "Все"),
    PREMIUM("premium", "Premium"),
    FREE("free", "Free"),
    BLOCKED("blocked", "Блок"),
    ADMIN("admin", "Админы")
}

@Immutable
data class AdminUiState(
    val stats: AdminStatsResponse? = null,
    val users: List<AdminUserItemDto> = emptyList(),
    val searchQuery: String = "",
    val filter: AdminUserFilter = AdminUserFilter.ALL,
    val isLoading: Boolean = false,
    val isActionBusy: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val apiClient: PetPulseApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val current = _uiState.value
            val statsRes = apiClient.getAdminStats()
            val usersRes = apiClient.getAdminUsers(current.searchQuery, current.filter.apiValue)
            val err = (usersRes as? ApiResult.Error)?.message ?: (statsRes as? ApiResult.Error)?.message
            _uiState.update { state ->
                state.copy(
                    stats = (statsRes as? ApiResult.Success)?.data ?: state.stats,
                    users = (usersRes as? ApiResult.Success)?.data?.users ?: state.users,
                    isLoading = false,
                    errorMessage = err
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadUsersOnly()
    }

    fun selectFilter(filter: AdminUserFilter) {
        _uiState.update { it.copy(filter = filter) }
        loadUsersOnly()
    }

    private fun loadUsersOnly() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val current = _uiState.value
            when (val res = apiClient.getAdminUsers(current.searchQuery, current.filter.apiValue)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(users = res.data.users, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun grantPremium(
        user: AdminUserItemDto,
        days: Int?,
        lifetime: Boolean,
        aiQuota: Int?,
        onDone: (Boolean, String) -> Unit
    ) {
        performAction(
            block = {
                apiClient.adminGrantPremium(
                    email = user.email,
                    days = days,
                    lifetime = lifetime,
                    aiQuota = aiQuota
                )
            },
            successMsg = if (lifetime) {
                "Выдан Premium навсегда: ${user.email}"
            } else {
                "Выдан Premium на ${days ?: 0} дн.: ${user.email}"
            },
            onDone = onDone
        )
    }

    fun revokePremium(user: AdminUserItemDto, onDone: (Boolean, String) -> Unit) {
        performAction(
            block = { apiClient.adminRevokePremium(user.email) },
            successMsg = "Premium отозван: ${user.email}",
            onDone = onDone
        )
    }

    fun setBlocked(
        user: AdminUserItemDto,
        blocked: Boolean,
        reason: String?,
        onDone: (Boolean, String) -> Unit
    ) {
        performAction(
            block = { apiClient.adminSetUserBlocked(user.id, blocked, reason) },
            successMsg = if (blocked) {
                "Заблокирован: ${user.email}"
            } else {
                "Разблокирован: ${user.email}"
            },
            onDone = onDone
        )
    }

    fun setPassword(
        user: AdminUserItemDto,
        newPassword: String,
        onDone: (Boolean, String) -> Unit
    ) {
        if (newPassword.length < 8) {
            onDone(false, "Пароль должен быть не короче 8 символов")
            return
        }
        performAction(
            block = { apiClient.adminSetUserPassword(user.id, newPassword) },
            successMsg = "Пароль изменён, сессии сброшены: ${user.email}",
            onDone = onDone
        )
    }

    fun setAiQuota(
        user: AdminUserItemDto,
        quota: Int,
        onDone: (Boolean, String) -> Unit
    ) {
        performAction(
            block = { apiClient.adminSetUserQuota(user.id, quota) },
            successMsg = "Квота AI обновлена ($quota): ${user.email}",
            onDone = onDone
        )
    }

    fun setAdmin(
        user: AdminUserItemDto,
        isAdmin: Boolean,
        onDone: (Boolean, String) -> Unit
    ) {
        performAction(
            block = { apiClient.adminSetUserAdmin(user.id, isAdmin) },
            successMsg = if (isAdmin) {
                "Выданы права администратора: ${user.email}"
            } else {
                "Сняты права администратора: ${user.email}"
            },
            onDone = onDone
        )
    }

    fun revokeSessions(user: AdminUserItemDto, onDone: (Boolean, String) -> Unit) {
        performAction(
            block = { apiClient.adminRevokeUserSessions(user.id) },
            successMsg = "Все сессии завершены: ${user.email}",
            onDone = onDone
        )
    }

    fun impersonate(user: AdminUserItemDto, onDone: (Boolean, String, AuthTokensResponse?) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionBusy = true, errorMessage = null) }
            when (val res = apiClient.adminImpersonateUser(user.id, persistSession = false)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActionBusy = false) }
                    onDone(true, "Вы вошли как ${res.data.user.email}", res.data)
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isActionBusy = false, errorMessage = res.message) }
                    onDone(false, res.message, null)
                }
            }
        }
    }

    fun deleteUser(user: AdminUserItemDto, onDone: (Boolean, String) -> Unit) {
        performAction(
            block = { apiClient.adminDeleteUser(user.id) },
            successMsg = "Пользователь удалён: ${user.email}",
            onDone = onDone
        )
    }

    private fun <T> performAction(
        block: suspend () -> ApiResult<T>,
        successMsg: String,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionBusy = true, errorMessage = null) }
            when (val res = block()) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(isActionBusy = false) }
                    onDone(true, successMsg)
                    refreshAll()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isActionBusy = false, errorMessage = res.message) }
                    onDone(false, res.message)
                }
            }
        }
    }
}
