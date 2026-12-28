package com.petpulse.tracker.core.notifications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.petpulse.tracker.MainActivity
import com.petpulse.tracker.R
import com.petpulse.tracker.core.database.AiChatRepository
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatRole
import com.petpulse.tracker.core.network.api.AiChatResponseDto
import com.petpulse.tracker.core.network.api.AiChatVerificationDto
import com.petpulse.tracker.core.network.api.AiJobResponseDto
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.ChatActionWarningDto
import com.petpulse.tracker.core.network.api.ProposedChatActionDto
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.util.concurrent.TimeUnit

object NotificationDeepLink {
    const val EXTRA_OPEN_ROUTE = "extra_open_route"
    const val EXTRA_THREAD_UUID = "extra_thread_uuid"
    const val EXTRA_PET_UUID = "extra_pet_uuid"

    const val ROUTE_AI_CHAT = "ai_chat"
    const val ROUTE_CALENDAR = "calendar"
    const val ROUTE_TODAY = "today"
    const val ROUTE_CARE = "care"
    const val ROUTE_NOTIFICATIONS = "notifications"
}

@Serializable
data class PendingAiJob(
    val jobId: String,
    val threadUuid: String,
    val userMessageUuid: String,
    val petUuid: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

object AiChatForegroundState {
    @Volatile
    private var visibleThreadUuid: String? = null

    @Volatile
    private var isChatScreenVisible: Boolean = false

    fun setScreenVisible(visible: Boolean, threadUuid: String?) {
        isChatScreenVisible = visible
        visibleThreadUuid = if (visible) threadUuid else null
    }

    fun isViewingThread(threadUuid: String): Boolean =
        isChatScreenVisible && visibleThreadUuid == threadUuid
}

object AiChatPendingJobsStore {
    private const val PREFS_NAME = "petpulse_ai_jobs"
    private const val KEY_JOBS = "pending_jobs_json"
    private val _pendingJobsFlow = MutableStateFlow<List<PendingAiJob>>(emptyList())
    val pendingJobsFlow: StateFlow<List<PendingAiJob>> = _pendingJobsFlow.asStateFlow()

    private val _lastErrorsByThread = MutableStateFlow<Map<String, String>>(emptyMap())
    val lastErrorsByThread: StateFlow<Map<String, String>> = _lastErrorsByThread.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context): List<PendingAiJob> {
        val raw = prefs(context).getString(KEY_JOBS, null).orEmpty()
        val parsed = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching {
                ApiJson.instance.decodeFromString(ListSerializer(PendingAiJob.serializer()), raw)
            }.getOrDefault(emptyList())
        }
        val cutoff = System.currentTimeMillis() - 30L * 60L * 1000L
        val alive = parsed.filter { it.createdAt >= cutoff }
        if (alive.size != parsed.size) {
            saveInternal(context, alive)
        } else {
            _pendingJobsFlow.value = alive
        }
        return alive
    }

    @Synchronized
    fun add(context: Context, job: PendingAiJob) {
        val current = load(context).filterNot { it.jobId == job.jobId }
        saveInternal(context, current + job)
        clearErrorForThread(job.threadUuid)
    }

    @Synchronized
    fun remove(context: Context, jobId: String) {
        val current = load(context).filterNot { it.jobId == jobId }
        saveInternal(context, current)
    }

    @Synchronized
    fun clearAll(context: Context) {
        prefs(context).edit().remove(KEY_JOBS).apply()
        _pendingJobsFlow.value = emptyList()
        _lastErrorsByThread.value = emptyMap()
    }

    fun setErrorForThread(threadUuid: String, message: String) {
        _lastErrorsByThread.value = _lastErrorsByThread.value + (threadUuid to message)
    }

    fun clearErrorForThread(threadUuid: String) {
        if (threadUuid in _lastErrorsByThread.value) {
            _lastErrorsByThread.value = _lastErrorsByThread.value - threadUuid
        }
    }

    private fun saveInternal(context: Context, list: List<PendingAiJob>) {
        val encoded = ApiJson.instance.encodeToString(ListSerializer(PendingAiJob.serializer()), list)
        prefs(context).edit().putString(KEY_JOBS, encoded).apply()
        _pendingJobsFlow.value = list
    }
}

object AiReplyNotifier {
    fun notifyReplyReady(
        context: Context,
        threadUuid: String,
        threadTitle: String?,
        petUuid: String?,
        replyPreview: String,
        showPreviewText: Boolean,
        isError: Boolean = false
    ) {
        if (!ReminderScheduler.canPostNotifications(context)) return
        NotificationChannels.ensureCreated(context)

        val notificationId = "ai_job_$threadUuid".hashCode()
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE, NotificationDeepLink.ROUTE_AI_CHAT)
            putExtra(NotificationDeepLink.EXTRA_THREAD_UUID, threadUuid)
            if (!petUuid.isNullOrBlank()) {
                putExtra(NotificationDeepLink.EXTRA_PET_UUID, petUuid)
            }
        }
        val tapPending = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            isError -> "Не удалось получить ответ ИИ"
            !threadTitle.isNullOrBlank() -> "ИИ ответил · $threadTitle"
            else -> "ИИ ответил в чате"
        }
        val body = when {
            isError -> replyPreview
            showPreviewText -> replyPreview.take(180)
            else -> "Нажмите, чтобы открыть ответ в чате"
        }

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_AI_REPLIES)
            .setSmallIcon(R.drawable.ic_stat_petpulse)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(tapPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    suspend fun persistCompletedJobResult(
        context: Context,
        aiChatRepository: AiChatRepository,
        pending: PendingAiJob,
        jobDto: AiJobResponseDto
    ): Boolean {
        val dto: AiChatResponseDto = jobDto.result ?: return false
        val deterministicAssistantUuid = "ai-reply-${pending.jobId}"
        val alreadyExists = aiChatRepository.getMessageById(deterministicAssistantUuid) != null

        val userMsg = aiChatRepository.getMessageById(pending.userMessageUuid)
        if (userMsg != null && !dto.transcript.isNullOrBlank() && userMsg.transcript.isNullOrBlank()) {
            aiChatRepository.saveMessage(userMsg.copy(transcript = dto.transcript))
        }

        val existingThread = aiChatRepository.getThreadById(pending.threadUuid)
        // Guard against resurrecting a soft-deleted thread
        if (existingThread == null || existingThread.isDeleted) {
            AiChatPendingJobsStore.remove(context, pending.jobId)
            return false
        }

        if (!alreadyExists) {
            val assistantMsg = aiChatRepository.saveMessage(
                AiChatMessage(
                    uuid = deterministicAssistantUuid,
                    threadUuid = pending.threadUuid,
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
            val updatedTitle = if (existingThread.title == "Новый диалог" && !dto.threadTitle.isNullOrBlank()) {
                dto.threadTitle.take(48)
            } else {
                existingThread.title
            }
            aiChatRepository.saveThread(
                existingThread.copy(
                    title = updatedTitle,
                    lastMessagePreview = dto.replyText.take(90),
                    updatedAt = assistantMsg.createdAt
                )
            )
        }
        AiChatPendingJobsStore.remove(context, pending.jobId)
        return !alreadyExists
    }
}

class AiJobMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(applicationContext, CareEntryPoint::class.java)
        val apiClient = entryPoint.petPulseApiClient()
        val aiChatRepository = entryPoint.aiChatRepository()
        val sessionStore = entryPoint.accountSessionStore()
        val prefsRepo = entryPoint.userPreferencesRepository()

        var latestQuotaCreatedAt = 0L
        val startedAt = System.currentTimeMillis()
        while (!isStopped && System.currentTimeMillis() - startedAt < MAX_POLL_WINDOW_MS) {
            val pendingJobs = AiChatPendingJobsStore.load(applicationContext)
            if (pendingJobs.isEmpty()) return Result.success()

            val prefs = runCatching { prefsRepo.current() }.getOrNull()
            val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
            val notifyEnabled = isPremium && (prefs?.aiRepliesNotifyEnabled ?: true)
            val showPreview = prefs?.aiRepliesShowPreview ?: true

            var stillRunning = false
            for (job in pendingJobs) {
                if (isStopped) break
                when (val res = apiClient.getAiJob(job.jobId)) {
                    is ApiResult.Success -> {
                        val dto = res.data
                        if (dto.status.uppercase() in setOf("DONE", "ERROR") && dto.updatedAt >= latestQuotaCreatedAt) {
                            latestQuotaCreatedAt = dto.updatedAt
                            dto.quotaRemaining?.let { sessionStore.updateAiQuotaRemaining(it) }
                        }
                        when (dto.status.uppercase()) {
                            "DONE" -> {
                                val inserted = AiReplyNotifier.persistCompletedJobResult(
                                    context = applicationContext,
                                    aiChatRepository = aiChatRepository,
                                    pending = job,
                                    jobDto = dto
                                )
                                if (inserted && notifyEnabled && !AiChatForegroundState.isViewingThread(job.threadUuid)) {
                                    val thread = aiChatRepository.getThreadById(job.threadUuid)
                                    AiReplyNotifier.notifyReplyReady(
                                        context = applicationContext,
                                        threadUuid = job.threadUuid,
                                        threadTitle = thread?.title,
                                        petUuid = job.petUuid,
                                        replyPreview = dto.result?.replyText.orEmpty(),
                                        showPreviewText = showPreview
                                    )
                                }
                            }
                            "ERROR" -> {
                                val errText = dto.errorMessage?.takeIf { it.isNotBlank() }
                                    ?: "Не удалось получить ответ ИИ"
                                AiChatPendingJobsStore.setErrorForThread(job.threadUuid, errText)
                                AiChatPendingJobsStore.remove(applicationContext, job.jobId)
                                if (notifyEnabled && !AiChatForegroundState.isViewingThread(job.threadUuid)) {
                                    AiReplyNotifier.notifyReplyReady(
                                        context = applicationContext,
                                        threadUuid = job.threadUuid,
                                        threadTitle = null,
                                        petUuid = job.petUuid,
                                        replyPreview = errText,
                                        showPreviewText = true,
                                        isError = true
                                    )
                                }
                            }
                            else -> stillRunning = true
                        }
                    }
                    is ApiResult.Error -> {
                        if (res.httpCode == 404) {
                            AiChatPendingJobsStore.remove(applicationContext, job.jobId)
                        } else {
                            stillRunning = true
                        }
                    }
                }
            }

            if (!stillRunning && AiChatPendingJobsStore.load(applicationContext).isEmpty()) {
                return Result.success()
            }
            delay(POLL_INTERVAL_MS)
        }
        return Result.retry()
    }

    companion object {
        private const val WORK_NAME = "petpulse_ai_job_monitor"
        private const val POLL_INTERVAL_MS = 2_500L
        private const val MAX_POLL_WINDOW_MS = 240_000L

        fun enqueue(context: Context) {
            runCatching {
                val request = OneTimeWorkRequestBuilder<AiJobMonitorWorker>()
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }
    }
}
