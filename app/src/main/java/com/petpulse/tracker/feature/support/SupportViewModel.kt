package com.petpulse.tracker.feature.support

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.SupportAiChatResponseDto
import com.petpulse.tracker.core.network.api.SupportAiEscalateRequest
import com.petpulse.tracker.core.network.api.SupportAiHistoryItemDto
import com.petpulse.tracker.core.network.api.SupportTicketDetailDto
import com.petpulse.tracker.core.network.api.SupportTicketSummaryDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@Immutable
data class SupportAiBubble(
    val id: String = UUID.randomUUID().toString(),
    val role: String, // "USER" | "AI"
    val text: String,
    val meta: SupportAiChatResponseDto? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class SupportUiState(
    val userId: String = "",
    val aiMessages: List<SupportAiBubble> = listOf(
        SupportAiBubble(
            role = "AI",
            text = "Привет! Я ИИ-поддержка PetPulse. Расскажите о вопросе или ошибке в приложении — подскажу решение или помогу передать заявку администратору."
        )
    ),
    val isAiSending: Boolean = false,
    val isEscalating: Boolean = false,
    val tickets: List<SupportTicketSummaryDto> = emptyList(),
    val selectedTicket: SupportTicketDetailDto? = null,
    val isTicketsLoading: Boolean = false,
    val isTicketBusy: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class SupportViewModel @Inject constructor(
    private val apiClient: PetPulseApiClient,
    private val sessionStore: AccountSessionStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SupportUiState())
    val uiState: StateFlow<SupportUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionStore.session.collect { sess ->
                _uiState.update { it.copy(userId = sess.userId) }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }

    fun sendAiMessage(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || _uiState.value.isAiSending) return

        val priorHistory = _uiState.value.aiMessages
            .drop(1) // skip static welcome message
            .takeLast(12)
            .map { SupportAiHistoryItemDto(role = it.role, text = it.text.take(2000)) }

        val userBubble = SupportAiBubble(role = "USER", text = cleaned)
        _uiState.update {
            it.copy(
                aiMessages = it.aiMessages + userBubble,
                isAiSending = true,
                errorMessage = null,
                infoMessage = null
            )
        }

        viewModelScope.launch {
            when (val res = apiClient.sendSupportAiChat(cleaned, priorHistory, BuildConfig.VERSION_NAME)) {
                is ApiResult.Success -> {
                    val aiBubble = SupportAiBubble(
                        role = "AI",
                        text = res.data.replyText,
                        meta = res.data
                    )
                    _uiState.update {
                        it.copy(
                            aiMessages = it.aiMessages + aiBubble,
                            isAiSending = false
                        )
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isAiSending = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun escalateFromAi(
        bubble: SupportAiBubble? = null,
        onCreated: (SupportTicketDetailDto) -> Unit = {}
    ) {
        if (_uiState.value.isEscalating) return
        val state = _uiState.value
        val transcript = state.aiMessages
            .drop(1)
            .takeLast(20)
            .map { SupportAiHistoryItemDto(role = it.role, text = it.text.take(2000)) }

        val meta = bubble?.meta
        val category = meta?.escalationCategory ?: "BUG"
        val lastUserText = state.aiMessages.lastOrNull { it.role == "USER" }?.text
            ?: "Обращение из ИИ-поддержки"
        val subject = meta?.escalationSubject?.takeIf { it.isNotBlank() }
            ?: lastUserText.take(80)
        val summary = meta?.escalationSummary?.takeIf { it.isNotBlank() }
            ?: lastUserText
        val attempted = meta?.attemptedSolution?.takeIf { it.isNotBlank() }

        val req = SupportAiEscalateRequest(
            category = category,
            subject = subject,
            summary = summary,
            attemptedSolution = attempted,
            appVersion = BuildConfig.VERSION_NAME,
            transcript = transcript
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isEscalating = true, errorMessage = null, infoMessage = null) }
            when (val res = apiClient.escalateSupportAiChat(req)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isEscalating = false,
                            selectedTicket = res.data,
                            infoMessage = "Заявка передана администратору. Мы ответим в разделе «Мои заявки»."
                        )
                    }
                    loadTickets()
                    onCreated(res.data)
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isEscalating = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun loadTickets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTicketsLoading = true, errorMessage = null) }
            when (val res = apiClient.listMySupportTickets()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(tickets = res.data.tickets, isTicketsLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isTicketsLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun createTicket(
        category: String,
        subject: String,
        message: String,
        onSuccess: () -> Unit = {}
    ) {
        if (subject.isBlank() || message.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Заполните тему и описание проблемы") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTicketBusy = true, errorMessage = null, infoMessage = null) }
            when (val res = apiClient.createSupportTicket(category, subject, message)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isTicketBusy = false,
                            selectedTicket = res.data,
                            infoMessage = "Заявка отправлена администратору"
                        )
                    }
                    loadTickets()
                    onSuccess()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isTicketBusy = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun openTicket(ticketId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTicketBusy = true, errorMessage = null) }
            when (val res = apiClient.getMySupportTicket(ticketId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(selectedTicket = res.data, isTicketBusy = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isTicketBusy = false, errorMessage = res.message)
                }
            }
        }
    }

    fun closeTicket() {
        _uiState.update { it.copy(selectedTicket = null) }
    }

    fun sendTicketMessage(ticketId: String, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isTicketBusy = true, errorMessage = null) }
            when (val res = apiClient.sendMySupportMessage(ticketId, cleaned)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(selectedTicket = res.data, isTicketBusy = false) }
                    loadTickets()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isTicketBusy = false, errorMessage = res.message) }
                }
            }
        }
    }
}
