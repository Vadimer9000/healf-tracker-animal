package com.petpulse.tracker.feature.admin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.network.api.AdminStatsResponse
import com.petpulse.tracker.core.network.api.AdminUserItemDto
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.AuthTokensResponse
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.SupportTicketDetailDto
import com.petpulse.tracker.core.network.api.SupportTicketSummaryDto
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

enum class AdminSupportFilter(val apiValue: String, val labelRu: String) {
    ACTIVE("active", "Активные"),
    OPEN("open", "Открытые"),
    IN_PROGRESS("in_progress", "В работе"),
    RESOLVED("resolved", "Решённые"),
    ALL("all", "Все")
}

@Immutable
data class AdminUiState(
    val stats: AdminStatsResponse? = null,
    val users: List<AdminUserItemDto> = emptyList(),
    val searchQuery: String = "",
    val filter: AdminUserFilter = AdminUserFilter.ALL,
    val tickets: List<SupportTicketSummaryDto> = emptyList(),
    val supportFilter: AdminSupportFilter = AdminSupportFilter.ACTIVE,
    val selectedTicketDetail: SupportTicketDetailDto? = null,
    val isTicketsLoading: Boolean = false,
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
            _uiState.update { it.copy(isLoading = true, isTicketsLoading = true, errorMessage = null) }
            val current = _uiState.value
            val statsRes = apiClient.getAdminStats()
            val usersRes = apiClient.getAdminUsers(current.searchQuery, current.filter.apiValue)
            val ticketsRes = apiClient.getAdminSupportTickets(current.supportFilter.apiValue)
            val err = (usersRes as? ApiResult.Error)?.message
                ?: (statsRes as? ApiResult.Error)?.message
                ?: (ticketsRes as? ApiResult.Error)?.message
            _uiState.update { state ->
                state.copy(
                    stats = (statsRes as? ApiResult.Success)?.data ?: state.stats,
                    users = (usersRes as? ApiResult.Success)?.data?.users ?: state.users,
                    tickets = (ticketsRes as? ApiResult.Success)?.data?.tickets ?: state.tickets,
                    isLoading = false,
                    isTicketsLoading = false,
                    errorMessage = err
                )
            }
        }
    }

    fun selectSupportFilter(filter: AdminSupportFilter) {
        _uiState.update { it.copy(supportFilter = filter) }
        loadTicketsOnly()
    }

    fun loadTicketsOnly() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTicketsLoading = true, errorMessage = null) }
            val current = _uiState.value
            when (val res = apiClient.getAdminSupportTickets(current.supportFilter.apiValue)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(tickets = res.data.tickets, isTicketsLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isTicketsLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun openTicketDetail(ticketId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionBusy = true, errorMessage = null) }
            when (val res = apiClient.getAdminSupportTicket(ticketId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(selectedTicketDetail = res.data, isActionBusy = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isActionBusy = false, errorMessage = res.message)
                }
            }
        }
    }

    fun closeTicketDetail() {
        _uiState.update { it.copy(selectedTicketDetail = null) }
    }

    fun replyToTicket(
        ticketId: String,
        replyText: String,
        newStatus: String?,
        onDone: (Boolean, String) -> Unit
    ) {
        if (replyText.isBlank()) {
            onDone(false, "Введите текст ответа")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isActionBusy = true, errorMessage = null) }
            when (val res = apiClient.adminReplySupportTicket(ticketId, replyText, newStatus)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(selectedTicketDetail = res.data, isActionBusy = false) }
                    onDone(true, "Ответ отправлен")
                    refreshAll()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isActionBusy = false, errorMessage = res.message) }
                    onDone(false, res.message)
                }
            }
        }
    }

    fun updateTicketStatus(
        ticketId: String,
        newStatus: String,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActionBusy = true, errorMessage = null) }
            when (val res = apiClient.adminSetSupportTicketStatus(ticketId, newStatus)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(selectedTicketDetail = res.data, isActionBusy = false) }
                    onDone(true, "Статус обновлён")
                    refreshAll()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isActionBusy = false, errorMessage = res.message) }
                    onDone(false, res.message)
                }
            }
        }
    }

    fun extendPremiumByEmail(
        email: String,
        days: Int,
        reason: String?,
        onDone: (Boolean, String) -> Unit
    ) {
        performAction(
            block = {
                apiClient.adminExtendPremium(
                    email = email,
                    days = days,
                    reason = reason
                )
            },
            successMsg = "Добавлено +$days дн. Premium: $email",
            onDone = onDone
        )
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
