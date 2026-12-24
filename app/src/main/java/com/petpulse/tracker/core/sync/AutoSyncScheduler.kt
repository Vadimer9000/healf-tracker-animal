package com.petpulse.tracker.core.sync

import android.content.Context
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.network.api.AccountSessionStore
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
 * immediate delta-sync via WorkManager (NetworkType.CONNECTED).
 * Offline changes stay queued locally and sync automatically when connectivity returns.
 */
@Singleton
class AutoSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncAndAiDao: SyncAndAiDao,
    private val sessionStore: AccountSessionStore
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
                    val session = sessionStore.current()
                    if (session.canUseCloudFeatures) {
                        BackgroundSyncWorker.schedulePeriodicSync(context)
                        BackgroundSyncWorker.triggerImmediateSync(context)
                    }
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
            val session = sessionStore.current()
            if (session.canUseCloudFeatures) {
                BackgroundSyncWorker.schedulePeriodicSync(context)
                BackgroundSyncWorker.triggerImmediateSync(context)
            }
        }
    }

    fun notifyLocalChange() {
        startObserving()
        scope.launch {
            val session = sessionStore.current()
            if (session.canUseCloudFeatures) {
                BackgroundSyncWorker.schedulePeriodicSync(context)
                BackgroundSyncWorker.triggerImmediateSync(context)
            }
        }
    }

    companion object {
        private const val LOCAL_CHANGE_DEBOUNCE_MS = 3_500L
        private const val FOREGROUND_COOLDOWN_MS = 60_000L
    }
}
