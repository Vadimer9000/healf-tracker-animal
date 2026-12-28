package com.petpulse.tracker.feature.aichat

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.AiChatRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatRole
import com.petpulse.tracker.core.model.AiChatThread
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.network.api.AccountSession
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.AiChatVerificationDto
import com.petpulse.tracker.core.network.api.AiUploadFile
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.ChatActionWarningDto
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.ProposedChatActionDto
import com.petpulse.tracker.core.notifications.AiChatForegroundState
import com.petpulse.tracker.core.notifications.AiChatPendingJobsStore
import com.petpulse.tracker.core.notifications.AiJobMonitorWorker
import com.petpulse.tracker.core.notifications.AiReplyNotifier
import com.petpulse.tracker.core.notifications.PendingAiJob
import com.petpulse.tracker.core.sync.SyncPayloadHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID
import javax.inject.Inject

@Immutable
data class PendingChatAttachment(
    val id: String,
    val displayName: String,
    val localPath: String,
    val mimeType: String,
    val isPdf: Boolean,
    val sizeBytes: Long
)

@Immutable
data class AiChatUiState(
    val session: AccountSession = AccountSession(),
    val pets: List<Pet> = emptyList(),
    val threads: List<AiChatThread> = emptyList(),
    val activeThreadUuid: String? = null,
    val messages: List<AiChatMessage> = emptyList(),
    val changeLogs: List<AiChangeLogEntry> = emptyList(),
    val pendingAttachments: List<PendingChatAttachment> = emptyList(),
    val isSending: Boolean = false,
    val isApplying: Boolean = false,
    val isRecording: Boolean = false,
    val isRecordingLocked: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val recordingAmplitude: Float = 0f,
    val recordingLevels: List<Float> = emptyList(),
    val sendingStageLabel: String = "Проверяю данные...",
    val playbackState: VoicePlaybackState = VoicePlaybackState(),
    val failedMessageUuids: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val activeThread: AiChatThread?
        get() = threads.firstOrNull { it.uuid == activeThreadUuid }
}

@HiltViewModel
class AiChatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val aiChatRepository: AiChatRepository,
    private val petRepository: PetRepository,
    private val photoStorage: PetPhotoStorage,
    private val sessionStore: AccountSessionStore,
    private val apiClient: PetPulseApiClient,
    private val actionExecutor: AiChatActionExecutor,
    val voicePlayer: VoicePlayerHelper
) : ViewModel() {

    private val activeThreadUuid = MutableStateFlow<String?>(null)
    private val pendingAttachments = MutableStateFlow<List<PendingChatAttachment>>(emptyList())
    private val localSendingThreads = MutableStateFlow<Set<String>>(emptySet())
    private val isApplying = MutableStateFlow(false)
    private val isRecording = MutableStateFlow(false)
    private val isRecordingLocked = MutableStateFlow(false)
    private val recordingElapsedMs = MutableStateFlow(0L)
    private val recordingAmplitude = MutableStateFlow(0f)
    private val recordingLevels = MutableStateFlow<List<Float>>(emptyList())
    private val sendingStageLabel = MutableStateFlow("Проверяю данные...")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val infoMessage = MutableStateFlow<String?>(null)

    private val recorder = VoiceRecorderHelper(context)
    private var recordingTimerJob: Job? = null
    private var recordingStartJob: Job? = null
    private var sendingStageJob: Job? = null
    private var playbackPollJob: Job? = null
    private val failedMessageUuids = MutableStateFlow<Set<String>>(emptySet())
    private val draftTextByThread = mutableMapOf<String, String>()
    private val recordingLock = Any()
    @Volatile
    private var recordingRequested: Boolean = false
    @Volatile
    private var pendingLockOnStart: Boolean = false
    @Volatile
    private var pendingCancelOnStart: Boolean = false
    @Volatile
    private var pendingStopOnStart: Boolean = false
    @Volatile
    private var activeRecordingPetUuid: String? = null

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val activeMessagesFlow = activeThreadUuid.flatMapLatest { threadId ->
        if (threadId == null || threadId == CHANGE_LOG_THREAD_UUID) flowOf(emptyList())
        else aiChatRepository.observeMessages(threadId)
    }

    private val recordingBundle = combine(
        isRecording,
        isRecordingLocked,
        recordingElapsedMs,
        recordingAmplitude,
        recordingLevels
    ) { rec, locked, elapsed, amp, levels ->
        RecordingBundle(rec, locked, elapsed, amp, levels)
    }

    private data class RecordingBundle(
        val isRecording: Boolean,
        val isLocked: Boolean,
        val elapsedMs: Long,
        val amplitude: Float,
        val levels: List<Float>
    )

    private val effectiveSendingBundle = combine(
        localSendingThreads,
        AiChatPendingJobsStore.pendingJobsFlow,
        activeThreadUuid,
        AiChatPendingJobsStore.lastErrorsByThread
    ) { localSet, pendingJobs, activeId, threadErrors ->
        val allBusy = localSet + pendingJobs.map { it.threadUuid }
        val activeBusy = activeId != null && activeId in allBusy
        val threadErr = activeId?.let { threadErrors[it] }
        Triple(activeBusy, allBusy, threadErr)
    }

    private val statusBundle = combine(
        effectiveSendingBundle,
        isApplying,
        sendingStageLabel,
        recordingBundle,
        combine(errorMessage, infoMessage, failedMessageUuids) { e, i, f -> Triple(e, i, f) }
    ) { sendTriple, applying, stage, rec, msgs ->
        StatusBundle(sendTriple.first, applying, stage, rec, msgs.first ?: sendTriple.third, msgs.second, msgs.third)
    }

    private data class StatusBundle(
        val sending: Boolean,
        val applying: Boolean,
        val stageLabel: String,
        val recording: RecordingBundle,
        val error: String?,
        val info: String?,
        val failedMessageUuids: Set<String>
    )

    val uiState: StateFlow<AiChatUiState> = combine(
        combine(sessionStore.session, petRepository.observeActivePets(), aiChatRepository.observeThreads()) { s, p, t ->
            Triple(s, p, t)
        },
        combine(activeThreadUuid, activeMessagesFlow, aiChatRepository.observeChangeLogs()) { id, msgs, logs ->
            Triple(id, msgs, logs)
        },
        pendingAttachments,
        voicePlayer.state,
        statusBundle
    ) { core, threadData, attachments, playback, status ->
        val (session, pets, dbThreads) = core
        val (activeId, messages, changeLogs) = threadData
        val pinnedChangeLogThread = AiChatThread(
            uuid = CHANGE_LOG_THREAD_UUID,
            title = "История изменений",
            isPinned = true,
            isChangeLog = true,
            lastMessagePreview = changeLogs.firstOrNull()?.let { "${it.operation.labelRu}: ${it.title}" }
                ?: "Подтверждённые действия из ИИ-чата",
            updatedAt = changeLogs.firstOrNull()?.createdAt ?: 0L
        )
        val mergedThreads = buildList {
            add(pinnedChangeLogThread)
            addAll(dbThreads.filterNot { it.isChangeLog || it.uuid == CHANGE_LOG_THREAD_UUID })
        }
        AiChatUiState(
            session = session,
            pets = pets,
            threads = mergedThreads,
            activeThreadUuid = activeId,
            messages = messages,
            changeLogs = changeLogs,
            pendingAttachments = attachments,
            isSending = status.sending,
            isApplying = status.applying,
            isRecording = status.recording.isRecording,
            isRecordingLocked = status.recording.isLocked,
            recordingElapsedMs = status.recording.elapsedMs,
            recordingAmplitude = status.recording.amplitude,
            recordingLevels = status.recording.levels,
            sendingStageLabel = status.stageLabel,
            playbackState = playback,
            failedMessageUuids = status.failedMessageUuids,
            errorMessage = status.error,
            infoMessage = status.info
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiChatUiState()
    )

    init {
        AiChatForegroundState.setScreenVisible(true, null)
        recorder.onMaxSizeReached = {
            viewModelScope.launch(Dispatchers.Main.immediate) {
                if (isRecording.value) {
                    infoMessage.value = "Достигнут лимит 10 МБ — отправляю запись"
                    stopRecordingAndSend(activeRecordingPetUuid)
                }
            }
        }
        if (AiChatPendingJobsStore.load(context).isNotEmpty()) {
            AiJobMonitorWorker.enqueue(context)
        }
        viewModelScope.launch {
            voicePlayer.state.collect { state ->
                if (state.isPlaying && playbackPollJob == null) {
                    playbackPollJob = viewModelScope.launch {
                        while (voicePlayer.state.value.isPlaying) {
                            delay(250L)
                            voicePlayer.pollProgress()
                        }
                        playbackPollJob = null
                    }
                }
            }
        }
    }

    fun getDraft(threadUuid: String?): String =
        threadUuid?.let { draftTextByThread[it] }.orEmpty()

    fun saveDraft(threadUuid: String?, text: String) {
        if (threadUuid == null || threadUuid == CHANGE_LOG_THREAD_UUID) return
        if (text.isEmpty()) draftTextByThread.remove(threadUuid)
        else draftTextByThread[threadUuid] = text
    }

    fun clearMessages() {
        errorMessage.value = null
        infoMessage.value = null
        activeThreadUuid.value?.let { AiChatPendingJobsStore.clearErrorForThread(it) }
    }

    fun openThread(threadUuid: String) {
        activeThreadUuid.value = threadUuid
        AiChatForegroundState.setScreenVisible(true, threadUuid)
        clearMessages()
    }

    fun closeActiveThread() {
        cancelRecording()
        voicePlayer.stop()
        activeThreadUuid.value = null
        AiChatForegroundState.setScreenVisible(true, null)
        clearMessages()
    }

    fun startNewDialog() {
        viewModelScope.launch {
            val session = sessionStore.current()
            val thread = aiChatRepository.saveThread(
                AiChatThread(
                    uuid = UUID.randomUUID().toString(),
                    title = "Новый диалог",
                    isPinned = false,
                    isChangeLog = false,
                    createdByUserId = session.userId,
                    createdByName = session.displayName.ifBlank { session.email.substringBefore("@") }
                )
            )
            activeThreadUuid.value = thread.uuid
            AiChatForegroundState.setScreenVisible(true, thread.uuid)
            clearMessages()
        }
    }

    fun deleteThread(threadUuid: String) {
        if (threadUuid == CHANGE_LOG_THREAD_UUID) return
        viewModelScope.launch {
            aiChatRepository.softDeleteThread(threadUuid)
            if (activeThreadUuid.value == threadUuid) {
                activeThreadUuid.value = null
                AiChatForegroundState.setScreenVisible(true, null)
            }
        }
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val room = MAX_FILES - pendingAttachments.value.size
            if (room <= 0) {
                errorMessage.value = "Можно прикрепить не более $MAX_FILES файлов"
                return@launch
            }
            val added = withContext(Dispatchers.IO) {
                uris.take(room).mapNotNull { uri ->
                    val id = UUID.randomUUID().toString()
                    val path = photoStorage.saveAiChatImage(uri, id) ?: return@mapNotNull null
                    val f = File(path)
                    PendingChatAttachment(
                        id = id,
                        displayName = queryDisplayName(uri) ?: "photo_${id.take(6)}.jpg",
                        localPath = path,
                        mimeType = "image/jpeg",
                        isPdf = false,
                        sizeBytes = f.length()
                    )
                }
            }
            if (added.isNotEmpty()) {
                pendingAttachments.value = pendingAttachments.value + added
            } else {
                errorMessage.value = "Не удалось подготовить фото"
            }
        }
    }

    fun addPdfs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val room = MAX_FILES - pendingAttachments.value.size
            if (room <= 0) {
                errorMessage.value = "Можно прикрепить не более $MAX_FILES файлов"
                return@launch
            }
            var oversized = false
            val added = withContext(Dispatchers.IO) {
                uris.take(room).mapNotNull { uri ->
                    val id = UUID.randomUUID().toString()
                    val path = photoStorage.saveAiChatPdf(uri, id, maxBytes = MAX_FILE_BYTES)
                    if (path == null) {
                        val size = queryDisplaySize(uri)
                        if (size != null && size > MAX_FILE_BYTES) {
                            oversized = true
                        } else {
                            // Also treat streaming limit rejection as oversized when size unknown
                            oversized = true
                        }
                        null
                    } else {
                        val f = File(path)
                        PendingChatAttachment(
                            id = id,
                            displayName = queryDisplayName(uri) ?: "document_${id.take(6)}.pdf",
                            localPath = path,
                            mimeType = "application/pdf",
                            isPdf = true,
                            sizeBytes = f.length()
                        )
                    }
                }
            }
            if (added.isNotEmpty()) {
                pendingAttachments.value = pendingAttachments.value + added
            }
            if (oversized) {
                errorMessage.value = "Файл превышает лимит 10 МБ"
            }
        }
    }

    fun removeAttachment(id: String) {
        val target = pendingAttachments.value.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.localPath).delete() }
        }
        pendingAttachments.value = pendingAttachments.value.filterNot { it.id == id }
    }

    fun startRecording(locked: Boolean = false, activePetUuid: String? = null) {
        synchronized(recordingLock) {
            if (isRecording.value || recordingRequested) {
                if (locked) {
                    if (isRecording.value) isRecordingLocked.value = true
                    else pendingLockOnStart = true
                }
                if (activePetUuid != null) activeRecordingPetUuid = activePetUuid
                return
            }
            recordingRequested = true
            pendingLockOnStart = locked
            pendingCancelOnStart = false
            pendingStopOnStart = false
            activeRecordingPetUuid = activePetUuid
        }
        val file = photoStorage.newAiChatAudioFile()
        recordingStartJob?.cancel()
        recordingStartJob = viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { recorder.start(file) }
            val actionAfterStart = synchronized(recordingLock) {
                recordingRequested = false
                when {
                    pendingCancelOnStart -> "CANCEL"
                    pendingStopOnStart -> "STOP"
                    pendingLockOnStart -> "LOCK"
                    else -> "HOLD"
                }
            }
            res.onSuccess {
                when (actionAfterStart) {
                    "CANCEL" -> {
                        withContext(Dispatchers.IO) { recorder.stopAndDelete() }
                        resetRecordingUiFlags()
                    }
                    "STOP" -> {
                        resetRecordingUiFlags()
                        val recorded = withContext(Dispatchers.IO) { recorder.stopAndGetFile() }
                        handleRecordedFile(recorded, activeRecordingPetUuid)
                    }
                    else -> {
                        isRecording.value = true
                        isRecordingLocked.value = (actionAfterStart == "LOCK")
                        recordingElapsedMs.value = 0L
                        recordingAmplitude.value = 0f
                        recordingLevels.value = List(24) { 0.08f }
                        recordingTimerJob?.cancel()
                        recordingTimerJob = viewModelScope.launch {
                            val startMs = System.currentTimeMillis()
                            while (isRecording.value) {
                                recordingElapsedMs.value = System.currentTimeMillis() - startMs
                                val raw = withContext(Dispatchers.IO) { recorder.getNormalizedAmplitude() }
                                val smoothed = (recordingAmplitude.value * 0.35f + raw * 0.65f).coerceIn(0f, 1f)
                                recordingAmplitude.value = smoothed
                                recordingLevels.value = (recordingLevels.value.drop(1) + smoothed.coerceAtLeast(0.06f))
                                delay(75L)
                            }
                        }
                    }
                }
            }.onFailure {
                resetRecordingUiFlags()
                errorMessage.value = "Не удалось начать запись аудио"
            }
        }
    }

    private fun resetRecordingUiFlags() {
        synchronized(recordingLock) {
            pendingLockOnStart = false
            pendingCancelOnStart = false
            pendingStopOnStart = false
        }
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        isRecording.value = false
        isRecordingLocked.value = false
        recordingElapsedMs.value = 0L
        recordingAmplitude.value = 0f
        recordingLevels.value = emptyList()
    }

    fun lockRecording() {
        synchronized(recordingLock) {
            if (isRecording.value) {
                isRecordingLocked.value = true
            } else if (recordingRequested) {
                pendingLockOnStart = true
            }
        }
    }

    fun cancelRecording() {
        val wasStarting = synchronized(recordingLock) {
            if (recordingRequested) {
                pendingCancelOnStart = true
                pendingStopOnStart = false
                pendingLockOnStart = false
                true
            } else {
                false
            }
        }
        resetRecordingUiFlags()
        if (!wasStarting) {
            viewModelScope.launch(Dispatchers.IO) { recorder.stopAndDelete() }
        }
    }

    fun stopRecordingAndSend(activePetUuid: String?) {
        val wasStarting = synchronized(recordingLock) {
            if (recordingRequested) {
                pendingStopOnStart = true
                pendingCancelOnStart = false
                if (activePetUuid != null) activeRecordingPetUuid = activePetUuid
                true
            } else {
                false
            }
        }
        if (wasStarting) {
            resetRecordingUiFlags()
            return
        }
        resetRecordingUiFlags()
        viewModelScope.launch {
            val recorded = withContext(Dispatchers.IO) { recorder.stopAndGetFile() }
            handleRecordedFile(recorded, activePetUuid ?: activeRecordingPetUuid)
        }
    }

    private fun handleRecordedFile(recorded: Pair<File, Long>?, activePetUuid: String?) {
        if (recorded == null) return
        val (file, durationMs) = recorded
        if (durationMs < 400L) {
            file.delete()
            errorMessage.value = "Слишком короткая запись"
            return
        }
        sendMessage(text = "", audioFile = file, audioDurationMs = durationMs, activePetUuid = activePetUuid)
    }

    fun sendMessage(
        text: String,
        audioFile: File? = null,
        audioDurationMs: Long? = null,
        activePetUuid: String? = null
    ) {
        val trimmed = text.trim()
        val attachments = pendingAttachments.value
        if (trimmed.isEmpty() && audioFile == null && attachments.isEmpty()) return
        val currentThreadId = activeThreadUuid.value?.takeIf { it != CHANGE_LOG_THREAD_UUID }
        if (currentThreadId != null && (currentThreadId in localSendingThreads.value ||
                AiChatPendingJobsStore.pendingJobsFlow.value.any { it.threadUuid == currentThreadId })
        ) {
            return
        }

        viewModelScope.launch {
            val session = sessionStore.current()
            if (!session.canUseAiChat) {
                errorMessage.value = if (session.isAuthenticated) {
                    "Пробные запросы к ИИ закончились (${session.aiTrialLimit}/${session.aiTrialLimit}). Оформите Premium."
                } else {
                    "Для ИИ-чата требуется вход и активный Premium"
                }
                return@launch
            }
            if (!session.isPremium && (audioFile != null || attachments.isNotEmpty())) {
                errorMessage.value = "Голосовые сообщения, фото и PDF доступны только в Premium."
                return@launch
            }

            val authorName = session.displayName.ifBlank { session.email.substringBefore("@") }
            val threadId = currentThreadId
                ?: aiChatRepository.saveThread(
                    AiChatThread(
                        uuid = UUID.randomUUID().toString(),
                        title = trimmed.take(36).ifBlank { if (audioFile != null) "Голосовое сообщение" else "Вложения" },
                        createdByUserId = session.userId,
                        createdByName = authorName
                    )
                ).uuid.also {
                    activeThreadUuid.value = it
                    AiChatForegroundState.setScreenVisible(true, it)
                }

            localSendingThreads.value = localSendingThreads.value + threadId
            clearMessages()
            val stages = buildList {
                if (audioFile != null) add("Слушаю голосовое...")
                if (attachments.isNotEmpty()) add("Анализирую вложения...")
                add("Проверяю данные и дозировки...")
                add("Проверяю орфографию и логику...")
                add("Формирую карточки...")
            }
            sendingStageLabel.value = stages.first()
            sendingStageJob?.cancel()
            sendingStageJob = viewModelScope.launch {
                var idx = 0
                while (localSendingThreads.value.isNotEmpty() || AiChatPendingJobsStore.pendingJobsFlow.value.isNotEmpty()) {
                    delay(1_800L)
                    idx = (idx + 1) % stages.size
                    sendingStageLabel.value = stages[idx]
                }
            }

            val userMsg = aiChatRepository.saveMessage(
                AiChatMessage(
                    uuid = UUID.randomUUID().toString(),
                    threadUuid = threadId,
                    role = AiChatRole.USER,
                    authorUserId = session.userId,
                    authorName = authorName,
                    text = trimmed,
                    audioPath = audioFile?.absolutePath,
                    audioDurationMs = audioDurationMs,
                    attachmentPaths = attachments.map { it.localPath },
                    attachmentNames = attachments.map { it.displayName }
                )
            )
            pendingAttachments.value = emptyList()
            draftTextByThread.remove(threadId)

            dispatchExistingMessage(threadId = threadId, userMsg = userMsg, activePetUuid = activePetUuid)
        }
    }

    fun retryMessage(userMsg: AiChatMessage, activePetUuid: String?) {
        val threadId = userMsg.threadUuid
        if (threadId in localSendingThreads.value ||
            AiChatPendingJobsStore.pendingJobsFlow.value.any { it.threadUuid == threadId }
        ) {
            return
        }
        viewModelScope.launch {
            val session = sessionStore.current()
            if (!session.canUseAiChat) {
                errorMessage.value = if (session.isAuthenticated) {
                    "Пробные запросы к ИИ закончились (${session.aiTrialLimit}/${session.aiTrialLimit}). Оформите Premium."
                } else {
                    "Для ИИ-чата требуется вход и активный Premium"
                }
                return@launch
            }
            if (!session.isPremium && (userMsg.audioPath != null || userMsg.attachmentPaths.isNotEmpty())) {
                errorMessage.value = "Голосовые сообщения, фото и PDF доступны только в Premium."
                return@launch
            }
            failedMessageUuids.value = failedMessageUuids.value - userMsg.uuid
            localSendingThreads.value = localSendingThreads.value + threadId
            clearMessages()
            sendingStageLabel.value = "Повторяю отправку..."
            dispatchExistingMessage(threadId = threadId, userMsg = userMsg, activePetUuid = activePetUuid)
        }
    }

    private suspend fun dispatchExistingMessage(
        threadId: String,
        userMsg: AiChatMessage,
        activePetUuid: String?
    ) {
        val existingThread = aiChatRepository.getThreadById(threadId)
        val allMsgs = aiChatRepository.getMessages(threadId)
        val msgIdx = allMsgs.indexOfFirst { it.uuid == userMsg.uuid }
        val priorMsgs = if (msgIdx >= 0) allMsgs.subList(0, msgIdx) else allMsgs.dropLast(1)
        val historyJson = buildHistoryJson(priorMsgs.takeLast(12))
        val pendingDraftsJson = buildPendingDraftsJson(priorMsgs)
        val contextJson = actionExecutor.buildHouseholdContextJson(activePetUuid)

        val uploadAudio = userMsg.audioPath
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
            ?.let { AiUploadFile(it, "audio/mp4", it.name) }
        val uploadFiles = userMsg.attachmentPaths.mapIndexedNotNull { idx, path ->
            val file = File(path)
            if (!file.exists() || file.length() <= 0L) return@mapIndexedNotNull null
            val mime = if (path.endsWith(".pdf", ignoreCase = true)) "application/pdf" else "image/jpeg"
            val name = userMsg.attachmentNames.getOrNull(idx) ?: file.name
            AiUploadFile(file, mime, name)
        }

        try {
            when (
                val jobRes = apiClient.enqueueAiChatJob(
                    householdContextJson = contextJson,
                    historyJson = historyJson,
                    pendingDraftsJson = pendingDraftsJson,
                    messageText = userMsg.text,
                    threadUuid = threadId,
                    clientMessageId = userMsg.uuid,
                    audio = uploadAudio,
                    files = uploadFiles
                )
            ) {
                is ApiResult.Success -> {
                    val dto = jobRes.data
                    val pending = PendingAiJob(
                        jobId = dto.jobId,
                        threadUuid = threadId,
                        userMessageUuid = userMsg.uuid,
                        petUuid = activePetUuid
                    )
                    when (dto.status.uppercase()) {
                        "DONE" -> {
                            failedMessageUuids.value = failedMessageUuids.value - userMsg.uuid
                            AiReplyNotifier.persistCompletedJobResult(context, aiChatRepository, pending, dto)
                        }
                        "ERROR" -> {
                            failedMessageUuids.value = failedMessageUuids.value + userMsg.uuid
                            errorMessage.value = dto.errorMessage ?: "Не удалось получить ответ ИИ"
                        }
                        else -> {
                            failedMessageUuids.value = failedMessageUuids.value - userMsg.uuid
                            AiChatPendingJobsStore.add(context, pending)
                            AiJobMonitorWorker.enqueue(context)
                        }
                    }
                }
                is ApiResult.Error -> {
                    // Graceful fallback if connected to an older backend without /v1/ai/chat/jobs
                    if (jobRes.httpCode == 404) {
                        when (
                            val syncRes = apiClient.sendAiChatMessage(
                                householdContextJson = contextJson,
                                historyJson = historyJson,
                                pendingDraftsJson = pendingDraftsJson,
                                messageText = userMsg.text,
                                audio = uploadAudio,
                                files = uploadFiles
                            )
                        ) {
                            is ApiResult.Success -> {
                                failedMessageUuids.value = failedMessageUuids.value - userMsg.uuid
                                val dto = syncRes.data
                                if (!dto.transcript.isNullOrBlank()) {
                                    aiChatRepository.saveMessage(userMsg.copy(transcript = dto.transcript))
                                }
                                val assistantMsg = aiChatRepository.saveMessage(
                                    AiChatMessage(
                                        uuid = UUID.randomUUID().toString(),
                                        threadUuid = threadId,
                                        role = AiChatRole.ASSISTANT,
                                        authorName = "PetPulse ИИ",
                                        text = dto.replyText,
                                        proposedActionsJson = if (dto.proposedActions.isNotEmpty()) {
                                            ApiJson.instance.encodeToString(
                                                ListSerializer(ProposedChatActionDto.serializer()),
                                                dto.proposedActions
                                            )
                                        } else null,
                                        appliedActionIdsJson = "[]",
                                        warningsJson = if (dto.warnings.isNotEmpty()) {
                                            ApiJson.instance.encodeToString(
                                                ListSerializer(ChatActionWarningDto.serializer()),
                                                dto.warnings
                                            )
                                        } else null,
                                        questionsJson = if (dto.questions.isNotEmpty()) {
                                            ApiJson.instance.encodeToString(
                                                ListSerializer(String.serializer()),
                                                dto.questions
                                            )
                                        } else null,
                                        verificationJson = dto.verification?.let { ver ->
                                            ApiJson.instance.encodeToString(AiChatVerificationDto.serializer(), ver)
                                        },
                                        disclaimer = dto.disclaimer
                                    )
                                )
                                if (existingThread != null) {
                                    val updatedTitle = if (existingThread.title == "Новый диалог" && !dto.threadTitle.isNullOrBlank()) {
                                        dto.threadTitle.take(48)
                                    } else existingThread.title
                                    aiChatRepository.saveThread(
                                        existingThread.copy(
                                            title = updatedTitle,
                                            lastMessagePreview = dto.replyText.take(90),
                                            updatedAt = assistantMsg.createdAt
                                        )
                                    )
                                }
                            }
                            is ApiResult.Error -> {
                                failedMessageUuids.value = failedMessageUuids.value + userMsg.uuid
                                errorMessage.value = syncRes.message
                            }
                        }
                    } else {
                        failedMessageUuids.value = failedMessageUuids.value + userMsg.uuid
                        errorMessage.value = jobRes.message
                    }
                }
            }
        } finally {
            localSendingThreads.value = localSendingThreads.value - threadId
            if (localSendingThreads.value.isEmpty() && AiChatPendingJobsStore.pendingJobsFlow.value.isEmpty()) {
                sendingStageJob?.cancel()
                sendingStageJob = null
            }
        }
    }

    fun updateProposedAction(message: AiChatMessage, updatedAction: ProposedChatActionDto) {
        viewModelScope.launch {
            val actions = decodeActions(message.proposedActionsJson).toMutableList()
            val idx = actions.indexOfFirst { it.actionId == updatedAction.actionId }
            if (idx >= 0) {
                actions[idx] = updatedAction
                aiChatRepository.saveMessage(
                    message.copy(
                        proposedActionsJson = ApiJson.instance.encodeToString(
                            ListSerializer(ProposedChatActionDto.serializer()),
                            actions
                        )
                    )
                )
            }
        }
    }

    fun sendCorrectionFeedback(feedbackText: String, activePetUuid: String?) {
        val trimmed = feedbackText.trim()
        if (trimmed.isEmpty()) return
        sendMessage(
            text = "Поправь черновик и перепроверь орфографию/логику: $trimmed",
            activePetUuid = activePetUuid
        )
    }

    fun requestReverify(activePetUuid: String?) {
        sendMessage(
            text = "Перепроверь орфографию, единицы измерения, даты и логику текущих неподтверждённых черновиков по моим предыдущим данным.",
            activePetUuid = activePetUuid
        )
    }

    fun applySelectedActions(
        assistantMessage: AiChatMessage,
        selectedActions: List<ProposedChatActionDto>
    ) {
        if (selectedActions.isEmpty() || isApplying.value) return
        viewModelScope.launch {
            isApplying.value = true
            clearMessages()
            val session = sessionStore.current()
            val authorName = session.displayName.ifBlank { session.email.substringBefore("@") }

            // Find preceding user message's attachments so files link seamlessly
            val threadMessages = aiChatRepository.getMessages(assistantMessage.threadUuid)
            val msgIdx = threadMessages.indexOfFirst { it.uuid == assistantMessage.uuid }
            val sourceAttachments = if (msgIdx > 0) {
                threadMessages.subList(0, msgIdx).lastOrNull { it.role == AiChatRole.USER }?.attachmentPaths.orEmpty()
            } else emptyList()

            val appliedIds = decodeAppliedIds(assistantMessage.appliedActionIdsJson).toMutableSet()
            var latestMessage = assistantMessage
            var successCount = 0
            val failures = mutableListOf<String>()
            val weightAlerts = mutableListOf<String>()

            selectedActions.forEach { act ->
                val result = actionExecutor.applyAction(
                    action = act,
                    threadUuid = assistantMessage.threadUuid,
                    messageUuid = assistantMessage.uuid,
                    sourceAttachmentPaths = sourceAttachments,
                    authorUserId = session.userId,
                    authorName = authorName,
                    onAlert = { alertMsg -> weightAlerts.add(alertMsg) }
                )
                result.fold(
                    onSuccess = {
                        appliedIds.add(act.actionId)
                        successCount++
                        latestMessage = latestMessage.copy(
                            appliedActionIdsJson = ApiJson.instance.encodeToString(
                                ListSerializer(String.serializer()),
                                appliedIds.toList()
                            )
                        )
                        aiChatRepository.saveMessage(latestMessage)
                    },
                    onFailure = { err ->
                        failures.add("${act.title}: ${err.message ?: "ошибка"}")
                    }
                )
            }

            if (successCount > 0) {
                infoMessage.value = "Применено: $successCount (добавлено в «Историю изменений»)"
            }
            val combinedAlerts = (weightAlerts + failures)
            if (combinedAlerts.isNotEmpty()) {
                errorMessage.value = combinedAlerts.joinToString("\n")
            }
            isApplying.value = false
        }
    }

    fun revertChangeLog(entry: AiChangeLogEntry) {
        viewModelScope.launch {
            clearMessages()
            actionExecutor.revertChangeLog(entry)
                .onSuccess {
                    infoMessage.value = "Откат выполнен: ${entry.title}"
                }
                .onFailure { err ->
                    errorMessage.value = err.message ?: "Не удалось откатить изменение"
                }
        }
    }

    private fun buildHistoryJson(messages: List<AiChatMessage>): String {
        val zoneId = java.time.ZoneId.systemDefault()
        val fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", java.util.Locale.US)
        val arr = buildJsonArray {
            messages.forEach { m ->
                add(buildJsonObject {
                    put("role", m.role.name)
                    put("createdAtIso", java.time.Instant.ofEpochMilli(m.createdAt).atZone(zoneId).format(fmt))
                    put("text", m.transcript?.takeIf { it.isNotBlank() } ?: m.text)
                    if (!m.audioPath.isNullOrBlank()) put("hadAudio", true)
                    if (m.attachmentPaths.isNotEmpty()) put("attachmentsCount", m.attachmentPaths.size)
                    val actionsCount = decodeActions(m.proposedActionsJson).size
                    if (actionsCount > 0) put("proposedActionsCount", actionsCount)
                    val questions = decodeQuestions(m.questionsJson)
                    if (questions.isNotEmpty()) {
                        put("questions", buildJsonArray { questions.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
                    }
                })
            }
        }
        return ApiJson.instance.encodeToString(JsonArray.serializer(), arr)
    }

    private fun buildPendingDraftsJson(messages: List<AiChatMessage>): String {
        val pending = messages
            .filter { it.role == AiChatRole.ASSISTANT && !it.proposedActionsJson.isNullOrBlank() }
            .takeLast(3)
            .flatMap { msg ->
                val applied = decodeAppliedIds(msg.appliedActionIdsJson)
                decodeActions(msg.proposedActionsJson).filterNot { it.actionId in applied }
            }
        if (pending.isEmpty()) return "[]"
        return ApiJson.instance.encodeToString(ListSerializer(ProposedChatActionDto.serializer()), pending)
    }

    private fun queryDisplaySize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    override fun onCleared() {
        AiChatForegroundState.setScreenVisible(false, null)
        sendingStageJob?.cancel()
        recorder.stopAndDelete()
        voicePlayer.stop()
        super.onCleared()
    }

    companion object {
        const val CHANGE_LOG_THREAD_UUID = "pinned_ai_change_log"
        const val MAX_FILES = 5
        const val MAX_FILE_BYTES = 10L * 1024L * 1024L

        fun decodeActions(json: String?): List<ProposedChatActionDto> =
            if (json.isNullOrBlank()) emptyList()
            else runCatching {
                ApiJson.instance.decodeFromString(ListSerializer(ProposedChatActionDto.serializer()), json)
            }.getOrDefault(emptyList())

        fun decodeAppliedIds(json: String?): Set<String> =
            if (json.isNullOrBlank()) emptySet()
            else runCatching {
                ApiJson.instance.decodeFromString(ListSerializer(String.serializer()), json).toSet()
            }.getOrDefault(emptySet())

        fun decodeWarnings(json: String?): List<ChatActionWarningDto> =
            if (json.isNullOrBlank()) emptyList()
            else runCatching {
                ApiJson.instance.decodeFromString(ListSerializer(ChatActionWarningDto.serializer()), json)
            }.getOrDefault(emptyList())

        fun decodeQuestions(json: String?): List<String> =
            if (json.isNullOrBlank()) emptyList()
            else runCatching {
                ApiJson.instance.decodeFromString(ListSerializer(String.serializer()), json)
            }.getOrDefault(emptyList())

        fun decodeVerification(json: String?): AiChatVerificationDto? =
            if (json.isNullOrBlank()) null
            else runCatching {
                ApiJson.instance.decodeFromString(AiChatVerificationDto.serializer(), json)
            }.getOrNull()
    }
}
