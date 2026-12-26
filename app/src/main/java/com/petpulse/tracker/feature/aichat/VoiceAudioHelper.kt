package com.petpulse.tracker.feature.aichat

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class VoicePlaybackState(
    val activePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

class VoiceRecorderHelper(private val context: Context) {
    private val lock = Any()
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    @Volatile
    var onMaxSizeReached: (() -> Unit)? = null

    fun start(outputFile: File): Result<Unit> = synchronized(lock) {
        runCatching {
            stopAndDeleteLocked()
            outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(44_100)
            r.setAudioChannels(1)
            r.setMaxFileSize(MAX_AUDIO_BYTES)
            r.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) {
                    onMaxSizeReached?.invoke()
                }
            }
            r.setOutputFile(outputFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentFile = outputFile
            startedAtMs = SystemClock.elapsedRealtime()
        }
    }

    fun stopAndGetFile(): Pair<File, Long>? = synchronized(lock) {
        val file = currentFile
        val elapsed = (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)
        try {
            recorder?.stop()
            recorder?.release()
            recorder = null
            currentFile = null
            if (file != null && file.exists() && file.length() > 0L) {
                file to elapsed
            } else {
                file?.delete()
                null
            }
        } catch (_: Exception) {
            runCatching { recorder?.release() }
            recorder = null
            currentFile = null
            runCatching { file?.delete() }
            null
        }
    }

    fun stopAndDelete() = synchronized(lock) {
        stopAndDeleteLocked()
    }

    private fun stopAndDeleteLocked() {
        val file = currentFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
            // Ignored when stopped too early
        }
        runCatching { recorder?.release() }
        recorder = null
        currentFile = null
        runCatching { file?.delete() }
    }

    fun isRecording(): Boolean = synchronized(lock) { recorder != null }

    fun getNormalizedAmplitude(): Float = synchronized(lock) {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        // Map raw 0..32767 PCM amplitude to visually expressive 0..1 curve
        val linear = (amp.toFloat() / 16_000f).coerceIn(0f, 1f)
        kotlin.math.sqrt(linear.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        const val MAX_AUDIO_BYTES: Long = 10L * 1024L * 1024L
    }
}

@Singleton
class VoicePlayerHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val audioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    private val playerThread by lazy {
        HandlerThread("PetPulseVoicePlayer").apply { start() }
    }
    private val handler by lazy { Handler(playerThread.looper) }
    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var isPrepared = false
    private var activeGeneration = 0L
    private var focusRequest: AudioFocusRequest? = null
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            pauseIfPlaying()
        }
    }
    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun toggle(path: String) {
        val current = _state.value
        val canToggleExisting = synchronized(lock) { mediaPlayer != null && isPrepared }
        if (current.activePath == path && canToggleExisting) {
            handler.post {
                synchronized(lock) {
                    val mp = mediaPlayer ?: return@post
                    if (!isPrepared) return@post
                    runCatching {
                        if (mp.isPlaying) {
                            mp.pause()
                            abandonFocusLocked()
                            _state.value = _state.value.copy(isPlaying = false, positionMs = mp.currentPosition.coerceAtLeast(0))
                        } else {
                            requestFocusLocked()
                            mp.start()
                            _state.value = _state.value.copy(isPlaying = true)
                        }
                    }.onFailure {
                        releaseLocked()
                        _state.value = VoicePlaybackState()
                    }
                }
            }
            return
        }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            stop()
            return
        }
        val generation: Long
        synchronized(lock) {
            releaseLocked()
            activeGeneration += 1L
            generation = activeGeneration
        }
        _state.value = VoicePlaybackState(activePath = path, isPlaying = false, positionMs = 0, durationMs = 0)
        handler.post {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                mp.setDataSource(file.absolutePath)
                mp.setOnPreparedListener { ready ->
                    synchronized(lock) {
                        if (generation != activeGeneration || mediaPlayer !== ready) {
                            runCatching { ready.release() }
                            return@synchronized
                        }
                        isPrepared = true
                        requestFocusLocked()
                        runCatching { ready.start() }
                        _state.value = VoicePlaybackState(
                            activePath = path,
                            isPlaying = true,
                            positionMs = 0,
                            durationMs = ready.duration.coerceAtLeast(0)
                        )
                    }
                }
                mp.setOnCompletionListener { done ->
                    synchronized(lock) {
                        if (generation != activeGeneration) return@synchronized
                        val dur = runCatching { done.duration.coerceAtLeast(0) }.getOrDefault(0)
                        releaseLocked()
                        _state.value = VoicePlaybackState(
                            activePath = path,
                            isPlaying = false,
                            positionMs = 0,
                            durationMs = dur
                        )
                    }
                }
                mp.setOnErrorListener { _, _, _ ->
                    synchronized(lock) {
                        if (generation == activeGeneration) {
                            releaseLocked()
                            _state.value = VoicePlaybackState()
                        }
                    }
                    true
                }
                synchronized(lock) {
                    if (generation != activeGeneration) {
                        runCatching { mp.release() }
                        return@post
                    }
                    mediaPlayer = mp
                    isPrepared = false
                }
                mp.prepareAsync()
            } catch (_: Exception) {
                runCatching { mp.release() }
                synchronized(lock) {
                    if (generation == activeGeneration) {
                        releaseLocked()
                        _state.value = VoicePlaybackState()
                    }
                }
            }
        }
    }

    private fun pauseIfPlaying() {
        handler.post {
            synchronized(lock) {
                val mp = mediaPlayer ?: return@post
                if (!isPrepared) return@post
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                        abandonFocusLocked()
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            positionMs = mp.currentPosition.coerceAtLeast(0)
                        )
                    }
                }
            }
        }
    }

    fun pollProgress() {
        synchronized(lock) {
            val mp = mediaPlayer ?: return
            if (!isPrepared) return
            runCatching {
                if (mp.isPlaying) {
                    _state.value = _state.value.copy(
                        positionMs = mp.currentPosition.coerceAtLeast(0),
                        durationMs = mp.duration.coerceAtLeast(0),
                        isPlaying = true
                    )
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            activeGeneration += 1L
            releaseLocked()
            _state.value = VoicePlaybackState()
        }
    }

    private fun releaseLocked() {
        isPrepared = false
        val mp = mediaPlayer
        mediaPlayer = null
        abandonFocusLocked()
        if (mp != null) {
            handler.post {
                runCatching { mp.stop() }
                runCatching { mp.release() }
            }
        }
    }

    private fun requestFocusLocked() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(audioFocusListener)
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun abandonFocusLocked() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusListener)
            }
        }
    }
}

fun formatDurationMmSs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
