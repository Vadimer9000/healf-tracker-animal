package com.petpulse.tracker.feature.aichat

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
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
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun start(outputFile: File): Result<Unit> = runCatching {
        stopAndDelete()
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
        r.setOutputFile(outputFile.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        currentFile = outputFile
        startedAtMs = System.currentTimeMillis()
    }

    fun stopAndGetFile(): Pair<File, Long>? {
        val file = currentFile
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        return try {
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

    fun stopAndDelete() {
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

    fun isRecording(): Boolean = recorder != null

    fun getNormalizedAmplitude(): Float {
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        // Map raw 0..32767 PCM amplitude to visually expressive 0..1 curve
        val linear = (amp.toFloat() / 16_000f).coerceIn(0f, 1f)
        return kotlin.math.sqrt(linear.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        const val MAX_AUDIO_BYTES: Long = 10L * 1024L * 1024L
    }
}

@Singleton
class VoicePlayerHelper @Inject constructor() {
    private var mediaPlayer: MediaPlayer? = null
    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun toggle(path: String) {
        val current = _state.value
        if (current.activePath == path && mediaPlayer != null) {
            val mp = mediaPlayer!!
            if (mp.isPlaying) {
                mp.pause()
                _state.value = current.copy(isPlaying = false, positionMs = mp.currentPosition)
            } else {
                mp.start()
                _state.value = current.copy(isPlaying = true)
            }
            return
        }
        stop()
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    _state.value = VoicePlaybackState(
                        activePath = path,
                        isPlaying = false,
                        positionMs = 0,
                        durationMs = duration
                    )
                    runCatching { release() }
                    mediaPlayer = null
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _state.value = VoicePlaybackState(
                activePath = path,
                isPlaying = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(0)
            )
        }.onFailure {
            stop()
        }
    }

    fun pollProgress() {
        val mp = mediaPlayer ?: return
        val current = _state.value
        if (mp.isPlaying) {
            _state.value = current.copy(
                positionMs = mp.currentPosition.coerceAtLeast(0),
                durationMs = mp.duration.coerceAtLeast(0),
                isPlaying = true
            )
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        _state.value = VoicePlaybackState()
    }
}

fun formatDurationMmSs(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
