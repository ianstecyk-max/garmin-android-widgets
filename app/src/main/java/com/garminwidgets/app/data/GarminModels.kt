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
    val sleepStartTimestampLocal: Long? = null,
    val sleepEndTimestampLocal: Long? = null,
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
    val timeline: List<Int> = emptyList(),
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
    val timeline: List<Int> = emptyList(),
) {
    val hasData: Boolean
        get() = resting != null || current != null
}

@Serializable
data class HrvMetrics(
    val lastNightAvg: Int? = null,
    val weeklyAvg: Int? = null,
    val status: String? = null,
) {
    val hasData: Boolean
        get() = lastNightAvg != null || weeklyAvg != null
}

@Serializable
data class ActivityMetrics(
    val steps: Int? = null,
    val stepGoal: Int? = null,
    val activeCalories: Int? = null,
    val totalCalories: Int? = null,
    val intensityMinutes: Int? = null,
) {
    val hasData: Boolean
        get() = steps != null || activeCalories != null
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
    val hrv: HrvMetrics = HrvMetrics(),
    val activity: ActivityMetrics = ActivityMetrics(),
    val lastError: String? = null,
) {
    val hasAnyMetric: Boolean
        get() = sleep.hasData || bodyBattery.hasData || stress.hasData ||
            heartRate.hasData || hrv.hasData || activity.hasData

    companion object {
        fun demo(date: String, nowMs: Long = System.currentTimeMillis()): GarminSnapshot =
            GarminSnapshot(
                date = date,
                syncedAtEpochMs = nowMs,
                isDemo = true,
                sleep = SleepMetrics(
                    totalSleepSeconds = 8 * 3600 + 23 * 60,
                    deepSleepSeconds = 1 * 3600 + 31 * 60,
                    lightSleepSeconds = 4 * 3600 + 53 * 60,
                    remSleepSeconds = 2 * 3600,
                    awakeSleepSeconds = 3 * 60,
                    sleepScore = 99,
                    sleepQuality = "EXCELLENT",
                ),
                bodyBattery = BodyBatteryMetrics(
                    current = 86,
                    charged = 63,
                    drained = 15,
                    highest = 100,
                    lowest = 38,
                    timeline = listOf(
                        42, 48, 56, 65, 74, 83, 91, 97, 100, 98, 95, 92, 89, 86,
                    ),
                ),
                stress = StressMetrics(
                    current = 10,
                    average = 18,
                    max = 58,
                    restMinutes = 510,
                    lowMinutes = 140,
                    mediumMinutes = 35,
                    highMinutes = 5,
                ),
                heartRate = HeartRateMetrics(
                    current = 78,
                    resting = 58,
                    min = 51,
                    max = 132,
                    timeline = listOf(
                        55, 53, 52, 54, 58, 64, 72, 88, 114, 96, 74, 68, 72, 78,
                    ),
                ),
                hrv = HrvMetrics(
                    lastNightAvg = 64,
                    weeklyAvg = 61,
                    status = "BALANCED",
                ),
                activity = ActivityMetrics(
                    steps = 7420,
                    stepGoal = 10000,
                    activeCalories = 420,
                    totalCalories = 2140,
                    intensityMinutes = 42,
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

    fun compactNumber(value: Int?): String {
        if (value == null) return "--"
        return if (value >= 1000) {
            val k = value / 1000.0
            String.format(java.util.Locale.US, "%.1fk", k)
        } else {
            value.toString()
        }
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

    fun hrvStatusLabel(status: String?): String {
        if (status.isNullOrBlank()) return "ms"
        return status.lowercase().replace("_", " ").replaceFirstChar { it.uppercase() }
    }
}
