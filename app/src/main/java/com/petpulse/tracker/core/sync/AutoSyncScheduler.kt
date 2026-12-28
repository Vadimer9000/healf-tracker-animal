package com.petpulse.tracker.core.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates fast bidirectional partner sync:
 * 1. Debounced immediate push on local Room changes (800ms) directly in foreground via SyncEngine.
 * 2. Lightweight foreground delta-polling every 15s while the app is visible, with backoff on errors.
 * 3. Instant sync when returning to foreground or regaining network connectivity.
 * 4. Background WorkManager flush on stop + 15-minute periodic fallback.
 */
@Singleton
class AutoSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncAndAiDao: SyncAndAiDao,
    private val syncEngine: SyncEngine,
    private val sessionStore: AccountSessionStore,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val isForeground = AtomicBoolean(false)
    private val networkCallbackRegistered = AtomicBoolean(false)
    private var observerJob: Job? = null
    private var pollingJob: Job? = null
    private val lastForegroundTriggerAt = AtomicLong(0L)
    private val lastNetworkSyncAt = AtomicLong(0L)
    private val _isInitialSyncRunning = MutableStateFlow(false)
    val isInitialSyncRunning: StateFlow<Boolean> = _isInitialSyncRunning.asStateFlow()
    private val _initialSyncError = MutableStateFlow<String?>(null)
    val initialSyncError: StateFlow<String?> = _initialSyncError.asStateFlow()

    private val connectivityManager: ConnectivityManager? by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (!isForeground.get()) return
            val now = System.currentTimeMillis()
            val prev = lastNetworkSyncAt.get()
            if (now - prev < NETWORK_RESUME_COOLDOWN_MS) return
            if (!lastNetworkSyncAt.compareAndSet(prev, now)) return
            scope.launch {
                runDirectOrEnqueue()
            }
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    fun startObserving() {
        if (!started.compareAndSet(false, true)) return
        observerJob = scope.launch {
            syncAndAiDao.observePendingUploadCount()
                .distinctUntilChanged()
                .filter { it > 0 }
                .debounce(LOCAL_CHANGE_DEBOUNCE_MS)
                .collect {
                    if (isForeground.get()) {
                        runDirectOrEnqueue()
                    } else {
                        triggerWorkManagerIfAllowed()
                    }
                }
        }
    }

    fun onAppForeground() {
        startObserving()
        isForeground.set(true)
        registerNetworkCallbackIfNeeded()
        startForegroundPolling()

        val now = System.currentTimeMillis()
        val prev = lastForegroundTriggerAt.get()
        if (now - prev < FOREGROUND_COOLDOWN_MS) return
        if (!lastForegroundTriggerAt.compareAndSet(prev, now)) return

        scope.launch {
            runDirectOrEnqueue()
        }
    }

    fun onAppBackground() {
        isForeground.set(false)
        pollingJob?.cancel()
        pollingJob = null
        unregisterNetworkCallbackIfNeeded()

        scope.launch {
            val pendingCount = runCatching {
                syncAndAiDao.observePendingUploadCount().first()
            }.getOrDefault(0)
            if (pendingCount > 0) {
                triggerWorkManagerIfAllowed()
            }
        }
    }

    fun notifyLocalChange() {
        startObserving()
        scope.launch {
            if (isForeground.get()) {
                runDirectOrEnqueue()
            } else {
                triggerWorkManagerIfAllowed()
            }
        }
    }

    fun onAccountSwitched(isPremium: Boolean, forceFullPull: Boolean = false) {
        startObserving()
        lastForegroundTriggerAt.set(0L)
        lastNetworkSyncAt.set(0L)
        _initialSyncError.value = null
        scope.launch {
            val prefs = preferencesRepository.current()
            if (!isPremium) {
                _isInitialSyncRunning.value = false
                pollingJob?.cancel()
                pollingJob = null
                BackgroundSyncWorker.cancelPeriodicSync(context)
                return@launch
            }
            if (prefs.autoSyncEnabled) {
                BackgroundSyncWorker.schedulePeriodicSync(
                    context = context,
                    wifiOnly = prefs.autoSyncWifiOnly,
                    replaceExisting = true
                )
            }
            if (!isNetworkAllowed(prefs.autoSyncWifiOnly)) {
                _isInitialSyncRunning.value = false
                if (prefs.autoSyncEnabled) {
                    BackgroundSyncWorker.triggerImmediateSync(context, wifiOnly = prefs.autoSyncWifiOnly)
                }
                return@launch
            }
            _isInitialSyncRunning.value = true
            try {
                when (val outcome = syncEngine.syncNow(forceFullPull = forceFullPull)) {
                    is SyncOutcome.Success -> {
                        _initialSyncError.value = null
                    }
                    is SyncOutcome.PremiumRequired -> {
                        _initialSyncError.value = null
                        BackgroundSyncWorker.cancelPeriodicSync(context)
                    }
                    is SyncOutcome.Skipped -> {
                        _initialSyncError.value = null
                    }
                    is SyncOutcome.Error -> {
                        _initialSyncError.value = outcome.message
                        if (!outcome.isTokenRevoked && prefs.autoSyncEnabled) {
                            BackgroundSyncWorker.triggerImmediateSync(context, wifiOnly = prefs.autoSyncWifiOnly)
                        }
                    }
                }
            } finally {
                _isInitialSyncRunning.value = false
            }
            if (isForeground.get() && prefs.autoSyncEnabled) {
                startForegroundPolling()
            }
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
                if (isForeground.get()) {
                    startForegroundPolling()
                    runDirectOrEnqueue()
                }
            } else {
                pollingJob?.cancel()
                pollingJob = null
                BackgroundSyncWorker.cancelPeriodicSync(context)
            }
        }
    }

    private fun startForegroundPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch {
            var currentDelayMs = FOREGROUND_POLL_INTERVAL_MS
            while (isActive && isForeground.get()) {
                delay(currentDelayMs)
                if (!isActive || !isForeground.get()) break

                val session = sessionStore.current()
                val prefs = preferencesRepository.current()
                if (!session.canUseCloudFeatures || !prefs.autoSyncEnabled) {
                    currentDelayMs = FOREGROUND_POLL_INTERVAL_MS
                    continue
                }
                if (!isNetworkAllowed(prefs.autoSyncWifiOnly)) {
                    currentDelayMs = FOREGROUND_POLL_INTERVAL_MS
                    continue
                }

                when (val outcome = syncEngine.syncNow()) {
                    is SyncOutcome.Success -> currentDelayMs = FOREGROUND_POLL_INTERVAL_MS
                    is SyncOutcome.Skipped -> currentDelayMs = FOREGROUND_POLL_INTERVAL_MS
                    is SyncOutcome.PremiumRequired -> {
                        BackgroundSyncWorker.cancelPeriodicSync(context)
                        currentDelayMs = MAX_POLL_BACKOFF_MS
                    }
                    is SyncOutcome.Error -> {
                        currentDelayMs = if (outcome.isTokenRevoked) {
                            MAX_POLL_BACKOFF_MS
                        } else {
                            (currentDelayMs * 2L).coerceAtMost(MAX_POLL_BACKOFF_MS)
                        }
                    }
                }
            }
        }
    }

    private suspend fun runDirectOrEnqueue() {
        val session = sessionStore.current()
        if (!session.canUseCloudFeatures) return
        val prefs = preferencesRepository.current()
        if (!prefs.autoSyncEnabled) {
            BackgroundSyncWorker.cancelPeriodicSync(context)
            return
        }
        BackgroundSyncWorker.schedulePeriodicSync(context, wifiOnly = prefs.autoSyncWifiOnly)

        if (!isNetworkAllowed(prefs.autoSyncWifiOnly)) {
            BackgroundSyncWorker.triggerImmediateSync(context, wifiOnly = prefs.autoSyncWifiOnly)
            return
        }

        val outcome = syncEngine.syncNow()
        if (outcome is SyncOutcome.Error && !outcome.isTokenRevoked) {
            // Queue WorkManager retry so pending edits still upload after connectivity returns.
            BackgroundSyncWorker.triggerImmediateSync(context, wifiOnly = prefs.autoSyncWifiOnly)
        }
    }

    private suspend fun triggerWorkManagerIfAllowed() {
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

    private fun isNetworkAllowed(wifiOnly: Boolean): Boolean {
        val cm = connectivityManager ?: return true
        return runCatching {
            val active = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (!hasInternet) return@runCatching false
            if (!wifiOnly) true
            else !cm.isActiveNetworkMetered
        }.getOrDefault(true)
    }

    private fun registerNetworkCallbackIfNeeded() {
        if (!networkCallbackRegistered.compareAndSet(false, true)) return
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }.onFailure {
            networkCallbackRegistered.set(false)
        }
    }

    private fun unregisterNetworkCallbackIfNeeded() {
        if (!networkCallbackRegistered.compareAndSet(true, false)) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
    }

    companion object {
        private const val LOCAL_CHANGE_DEBOUNCE_MS = 800L
        private const val FOREGROUND_COOLDOWN_MS = 5_000L
        private const val FOREGROUND_POLL_INTERVAL_MS = 15_000L
        private const val MAX_POLL_BACKOFF_MS = 120_000L
        private const val NETWORK_RESUME_COOLDOWN_MS = 3_000L
    }
}
