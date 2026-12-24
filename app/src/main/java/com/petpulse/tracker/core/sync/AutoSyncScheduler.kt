package com.petpulse.tracker.core.sync

import android.content.Context
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches PENDING_UPLOAD rows across all 17 synced tables and schedules debounced
 * immediate delta-sync via WorkManager, respecting user auto-sync and Wi-Fi-only settings.
 */
@Singleton
class AutoSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncAndAiDao: SyncAndAiDao,
    private val sessionStore: AccountSessionStore,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val started = AtomicBoolean(false)
    private var observerJob: Job? = null
    private val lastForegroundTriggerAt = AtomicLong(0L)

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    fun startObserving() {
        if (!started.compareAndSet(false, true)) return
        observerJob = scope.launch {
            syncAndAiDao.observePendingUploadCount()
                .distinctUntilChanged()
                .filter { it > 0 }
                .debounce(LOCAL_CHANGE_DEBOUNCE_MS)
                .collect {
                    triggerIfAllowed()
                }
        }
    }

    fun onAppForeground() {
        startObserving()
        val now = System.currentTimeMillis()
        val prev = lastForegroundTriggerAt.get()
        if (now - prev < FOREGROUND_COOLDOWN_MS) return
        if (!lastForegroundTriggerAt.compareAndSet(prev, now)) return

        scope.launch {
            triggerIfAllowed()
        }
    }

    fun notifyLocalChange() {
        startObserving()
        scope.launch {
            triggerIfAllowed()
        }
    }

    fun applyPreferencesChange() {
        scope.launch {
            val session = sessionStore.current()
            val prefs = preferencesRepository.current()
            if (session.canUseCloudFeatures && prefs.autoSyncEnabled) {
                BackgroundSyncWorker.schedulePeriodicSync(
                    context = context,
                    wifiOnly = prefs.autoSyncWifiOnly,
                    replaceExisting = true
                )
            } else {
                BackgroundSyncWorker.cancelPeriodicSync(context)
            }
        }
    }

    private suspend fun triggerIfAllowed() {
        val session = sessionStore.current()
        if (!session.canUseCloudFeatures) return
        val prefs = preferencesRepository.current()
        if (!prefs.autoSyncEnabled) {
            BackgroundSyncWorker.cancelPeriodicSync(context)
            return
        }
        BackgroundSyncWorker.schedulePeriodicSync(context, wifiOnly = prefs.autoSyncWifiOnly)
        BackgroundSyncWorker.triggerImmediateSync(context, wifiOnly = prefs.autoSyncWifiOnly)
    }

    companion object {
        private const val LOCAL_CHANGE_DEBOUNCE_MS = 3_500L
        private const val FOREGROUND_COOLDOWN_MS = 60_000L
    }
}
