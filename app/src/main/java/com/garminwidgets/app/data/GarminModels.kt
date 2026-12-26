package com.garminwidgets.app.data

import kotlinx.serialization.Serializable

@Serializable
data class SleepMetrics(
    val totalSleepSeconds: Int? = null,
    val deepSleepSeconds: Int? = null,
    val lightSleepSeconds: Int? = null,
    val remSleepSeconds: Int? = null,
    val awakeSleepSeconds: Int? = null,
    val sleepScore: Int? = null,
    val sleepQuality: String? = null,
) {
    val hasData: Boolean
        get() = totalSleepSeconds != null || sleepScore != null
}

@Serializable
data class BodyBatteryMetrics(
    val current: Int? = null,
    val charged: Int? = null,
    val drained: Int? = null,
    val highest: Int? = null,
    val lowest: Int? = null,
) {
    val hasData: Boolean
        get() = current != null || highest != null
}

@Serializable
data class StressMetrics(
    val current: Int? = null,
    val average: Int? = null,
    val max: Int? = null,
    val restMinutes: Int? = null,
    val lowMinutes: Int? = null,
    val mediumMinutes: Int? = null,
    val highMinutes: Int? = null,
) {
    val displayLevel: Int?
        get() = current ?: average

    val hasData: Boolean
        get() = displayLevel != null
}

@Serializable
data class HeartRateMetrics(
    val current: Int? = null,
    val resting: Int? = null,
    val min: Int? = null,
    val max: Int? = null,
) {
    val hasData: Boolean
        get() = resting != null || current != null
}

@Serializable
data class GarminSnapshot(
    val date: String = "",
    val syncedAtEpochMs: Long = 0L,
    val isDemo: Boolean = false,
    val sleep: SleepMetrics = SleepMetrics(),
    val bodyBattery: BodyBatteryMetrics = BodyBatteryMetrics(),
    val stress: StressMetrics = StressMetrics(),
    val heartRate: HeartRateMetrics = HeartRateMetrics(),
    val lastError: String? = null,
) {
    val hasAnyMetric: Boolean
        get() = sleep.hasData || bodyBattery.hasData || stress.hasData || heartRate.hasData

    companion object {
        fun demo(date: String, nowMs: Long = System.currentTimeMillis()): GarminSnapshot =
            GarminSnapshot(
                date = date,
                syncedAtEpochMs = nowMs,
                isDemo = true,
                sleep = SleepMetrics(
                    totalSleepSeconds = 7 * 3600 + 42 * 60,
                    deepSleepSeconds = 1 * 3600 + 34 * 60,
                    lightSleepSeconds = 4 * 3600 + 18 * 60,
                    remSleepSeconds = 1 * 3600 + 50 * 60,
                    awakeSleepSeconds = 19 * 60,
                    sleepScore = 84,
                    sleepQuality = "GOOD",
                ),
                bodyBattery = BodyBatteryMetrics(
                    current = 76,
                    charged = 58,
                    drained = 24,
                    highest = 94,
                    lowest = 36,
                ),
                stress = StressMetrics(
                    current = 26,
                    average = 29,
                    max = 72,
                    restMinutes = 420,
                    lowMinutes = 195,
                    mediumMinutes = 68,
                    highMinutes = 14,
                ),
                heartRate = HeartRateMetrics(
                    current = 62,
                    resting = 52,
                    min = 48,
                    max = 138,
                ),
            )
    }
}

object Formatters {
    fun durationHoursMinutes(seconds: Int?): String {
        if (seconds == null || seconds <= 0) return "--"
        val totalMinutes = seconds / 60
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }

    fun stressCategory(level: Int?): String = when {
        level == null || level < 0 -> "--"
        level <= 25 -> "Rest"
        level <= 50 -> "Low"
        level <= 75 -> "Medium"
        else -> "High"
    }

    fun sleepQualityLabel(score: Int?, qualifier: String?): String {
        if (!qualifier.isNullOrBlank()) {
            return qualifier.lowercase().replaceFirstChar { it.uppercase() }
        }
        return when {
            score == null -> "--"
            score >= 90 -> "Excellent"
            score >= 80 -> "Good"
            score >= 60 -> "Fair"
            else -> "Poor"
        }
    }
}
