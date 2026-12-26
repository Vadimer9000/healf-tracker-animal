package com.petpulse.tracker.core.domain.vitals

import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPreset
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightRecord
import kotlin.math.max
import kotlin.math.roundToInt

private const val MILLIS_PER_DAY = 86_400_000L
private const val EPS = 1e-4f

enum class WeightTrendStatus {
    NO_DATA,
    SINGLE,
    GAINING,
    STABLE,
    WATCH_DROP,
    BELOW_RANGE,
    ABOVE_RANGE,
    ALERT_DROP
}

data class WeightAnalysisResult(
    val latestGrams: Float?,
    val previousGrams: Float?,
    val deltaGrams: Float?,
    val deltaPercent: Float?,
    val windowPeakGrams: Float?,
    val dropFromPeakPercent: Float,
    val status: WeightTrendStatus,
    val windowDays: Int,
    val targetMinGrams: Float? = null,
    val targetMaxGrams: Float? = null,
    val isBelowTarget: Boolean = false,
    val isAboveTarget: Boolean = false
) {
    val isOutOfTargetRange: Boolean get() = isBelowTarget || isAboveTarget
    val isCriticalAlert: Boolean
        get() = status == WeightTrendStatus.ALERT_DROP || isOutOfTargetRange
}

object WeightAlertAnalyzer {

    fun analyze(
        records: List<WeightRecord>,
        preset: SpeciesPreset,
        customWeightDropPercent: Float? = null,
        targetMinGrams: Float? = null,
        targetMaxGrams: Float? = null
    ): WeightAnalysisResult {
        val windowDays = preset.weightDropWindowDays
        val active = records
            .filter { !it.isDeleted }
            .sortedWith(
                compareByDescending<WeightRecord> { it.recordedAt }
                    .thenByDescending { it.createdAt }
            )

        val validBounds = targetMinGrams == null || targetMaxGrams == null || targetMinGrams <= targetMaxGrams
        val effMin = if (validBounds) targetMinGrams else null
        val effMax = if (validBounds) targetMaxGrams else null

        if (active.isEmpty()) {
            return WeightAnalysisResult(
                latestGrams = null,
                previousGrams = null,
                deltaGrams = null,
                deltaPercent = null,
                windowPeakGrams = null,
                dropFromPeakPercent = 0f,
                status = WeightTrendStatus.NO_DATA,
                windowDays = windowDays,
                targetMinGrams = effMin,
                targetMaxGrams = effMax
            )
        }

        val latest = active[0]
        val previous = active.getOrNull(1)
        val deltaGrams = previous?.let { latest.weightGrams - it.weightGrams }
        val deltaPercent = previous?.let {
            if (it.weightGrams > 0f) ((latest.weightGrams - it.weightGrams) / it.weightGrams) * 100f
            else null
        }

        val windowStart = latest.recordedAt - windowDays * MILLIS_PER_DAY
        val inWindow = active.filter { it.recordedAt >= windowStart && it.recordedAt <= latest.recordedAt }
        val peak = inWindow.maxOfOrNull { it.weightGrams } ?: latest.weightGrams
        val dropFromPeakPercent = if (peak > 0f && latest.weightGrams < peak) {
            ((peak - latest.weightGrams) / peak) * 100f
        } else {
            0f
        }

        val alertThreshold = (customWeightDropPercent ?: preset.weightDropAlertPercent).coerceAtLeast(0.5f)
        val watchThreshold = alertThreshold * 0.6f
        val isBelow = effMin != null && latest.weightGrams < effMin - EPS
        val isAbove = effMax != null && latest.weightGrams > effMax + EPS

        val status = when {
            dropFromPeakPercent >= alertThreshold - EPS -> WeightTrendStatus.ALERT_DROP
            isBelow -> WeightTrendStatus.BELOW_RANGE
            isAbove -> WeightTrendStatus.ABOVE_RANGE
            dropFromPeakPercent >= watchThreshold - EPS -> WeightTrendStatus.WATCH_DROP
            previous == null -> WeightTrendStatus.SINGLE
            (deltaGrams ?: 0f) > 0.01f -> WeightTrendStatus.GAINING
            else -> WeightTrendStatus.STABLE
        }

        return WeightAnalysisResult(
            latestGrams = latest.weightGrams,
            previousGrams = previous?.weightGrams,
            deltaGrams = deltaGrams,
            deltaPercent = deltaPercent,
            windowPeakGrams = peak,
            dropFromPeakPercent = dropFromPeakPercent,
            status = status,
            windowDays = windowDays,
            targetMinGrams = effMin,
            targetMaxGrams = effMax,
            isBelowTarget = isBelow,
            isAboveTarget = isAbove
        )
    }

    fun simulateWithCandidate(
        history: List<WeightRecord>,
        candidateGrams: Float,
        candidateRecordedAt: Long,
        preset: SpeciesPreset,
        customWeightDropPercent: Float? = null,
        targetMinGrams: Float? = null,
        targetMaxGrams: Float? = null
    ): WeightAnalysisResult {
        val candidate = WeightRecord(
            uuid = "__candidate__",
            petUuid = history.firstOrNull()?.petUuid.orEmpty(),
            weightGrams = candidateGrams,
            recordedAt = candidateRecordedAt,
            createdAt = candidateRecordedAt + 1L
        )
        return analyze(
            records = history + candidate,
            preset = preset,
            customWeightDropPercent = customWeightDropPercent,
            targetMinGrams = targetMinGrams,
            targetMaxGrams = targetMaxGrams
        )
    }

    fun buildAlertMessage(pet: Pet, analysis: WeightAnalysisResult): String? {
        val latest = analysis.latestGrams ?: return null
        val actualText = WeightFormatter.formatFromGrams(latest, pet.weightUnit)
        return when {
            analysis.isBelowTarget && analysis.targetMinGrams != null -> {
                val minText = WeightFormatter.formatFromGrams(analysis.targetMinGrams, pet.weightUnit)
                "Тревожный вес у ${pet.name}: $actualText ниже нижней границы нормы ($minText)."
            }
            analysis.isAboveTarget && analysis.targetMaxGrams != null -> {
                val maxText = WeightFormatter.formatFromGrams(analysis.targetMaxGrams, pet.weightUnit)
                "Тревожный вес у ${pet.name}: $actualText выше верхней границы нормы ($maxText)."
            }
            analysis.status == WeightTrendStatus.ALERT_DROP -> {
                val pct = String.format(java.util.Locale.US, "%.1f", analysis.dropFromPeakPercent)
                "Тревожное снижение веса у ${pet.name}: $actualText (−$pct% от пика за ${analysis.windowDays} дн.)."
            }
            else -> null
        }
    }
}

enum class TemperatureStatus(val labelRu: String) {
    HYPOTHERMIA("Гипотермия"),
    BELOW_NORMAL("Понижена"),
    NORMAL("В норме"),
    ELEVATED("Повышена"),
    FEVER("Жар")
}

data class TemperatureAnalysisResult(
    val tempCelsius: Float,
    val status: TemperatureStatus,
    val normalMin: Float,
    val normalMax: Float,
    val cautionMin: Float,
    val cautionMax: Float
)

object TemperatureAnalyzer {

    fun analyze(
        tempCelsius: Float,
        preset: SpeciesPreset,
        customTempMin: Float? = null,
        customTempMax: Float? = null
    ): TemperatureAnalysisResult {
        val rawMin = customTempMin ?: preset.tempNormalMin
        val rawMax = customTempMax ?: preset.tempNormalMax
        val hasValidCustom = rawMin <= rawMax && (customTempMin != null || customTempMax != null)
        val normalMin = if (rawMin <= rawMax) rawMin else preset.tempNormalMin
        val normalMax = if (rawMin <= rawMax) rawMax else preset.tempNormalMax

        val cautionMin: Float
        val cautionMax: Float
        if (hasValidCustom) {
            val margin = max(0.4f, (normalMax - normalMin) * 0.35f)
            cautionMin = normalMin - margin
            cautionMax = normalMax + margin
        } else {
            cautionMin = preset.tempCautionMin
            cautionMax = preset.tempCautionMax
        }

        val status = when {
            tempCelsius < cautionMin - EPS -> TemperatureStatus.HYPOTHERMIA
            tempCelsius < normalMin - EPS -> TemperatureStatus.BELOW_NORMAL
            tempCelsius <= normalMax + EPS -> TemperatureStatus.NORMAL
            tempCelsius <= cautionMax + EPS -> TemperatureStatus.ELEVATED
            else -> TemperatureStatus.FEVER
        }

        return TemperatureAnalysisResult(
            tempCelsius = tempCelsius,
            status = status,
            normalMin = normalMin,
            normalMax = normalMax,
            cautionMin = cautionMin,
            cautionMax = cautionMax
        )
    }

    fun cautionMarginFor(
        preset: SpeciesPreset,
        customTempMin: Float? = null,
        customTempMax: Float? = null
    ): Float {
        val sample = analyze(preset.tempNormalMin, preset, customTempMin, customTempMax)
        return max(
            sample.normalMin - sample.cautionMin,
            sample.cautionMax - sample.normalMax
        )
    }
}

enum class BreathingStatus(val labelRu: String) {
    LOW("Низкое"),
    NORMAL("В норме"),
    ELEVATED("Учащено"),
    HIGH("Высокое")
}

data class BreathingResult(
    val breathsPerMinute: Int,
    val tapCount: Int,
    val elapsedSeconds: Int,
    val isSleeping: Boolean,
    val normalMin: Int,
    val normalMax: Int,
    val status: BreathingStatus
)

object BreathingCounterLogic {
    const val MIN_VALID_SECONDS = 15
    const val DURATION_SHORT_SECONDS = 30
    const val DURATION_LONG_SECONDS = 60

    fun calculateBpm(tapCount: Int, elapsedSeconds: Int): Int {
        if (tapCount <= 0 || elapsedSeconds <= 0) return 0
        return (tapCount * 60.0 / elapsedSeconds).roundToInt()
    }

    fun evaluate(bpm: Int, preset: SpeciesPreset): BreathingStatus {
        val elevatedMax = (preset.sleepingRrMax * 1.25f).roundToInt()
        return when {
            bpm < preset.sleepingRrMin -> BreathingStatus.LOW
            bpm <= preset.sleepingRrMax -> BreathingStatus.NORMAL
            bpm <= elevatedMax -> BreathingStatus.ELEVATED
            else -> BreathingStatus.HIGH
        }
    }

    fun canFinishEarly(elapsedSeconds: Int, tapCount: Int): Boolean =
        elapsedSeconds >= MIN_VALID_SECONDS && tapCount > 0

    fun buildResult(
        tapCount: Int,
        elapsedSeconds: Int,
        isSleeping: Boolean,
        preset: SpeciesPreset
    ): BreathingResult {
        val bpm = calculateBpm(tapCount = tapCount, elapsedSeconds = elapsedSeconds)
        return BreathingResult(
            breathsPerMinute = bpm,
            tapCount = tapCount,
            elapsedSeconds = elapsedSeconds,
            isSleeping = isSleeping,
            normalMin = preset.sleepingRrMin,
            normalMax = preset.sleepingRrMax,
            status = evaluate(bpm = bpm, preset = preset)
        )
    }
}
