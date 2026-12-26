package com.garminwidgets.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/**
 * Defensive JSON parsers for the official Garmin Connect Personal API payloads.
 * Pure Kotlin (no Android framework dependencies) so it can be unit-tested on JVM.
 */
object GarminApiParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun extractJwtExpirationEpochSeconds(jwt: String): Long {
        val parts = jwt.trim().split(".")
        require(parts.size >= 2) { "Token is not a valid JWT" }
        val payloadBytes = Base64.getUrlDecoder().decode(parts[1])
        val payloadObj = json.parseToJsonElement(String(payloadBytes, Charsets.UTF_8)).jsonObject
        return payloadObj["exp"]?.asLongOrNull()
            ?: throw IllegalArgumentException("JWT payload missing exp claim")
    }

    fun parseSleep(rawJson: String?): SleepMetrics {
        if (rawJson.isNullOrBlank()) return SleepMetrics()
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return SleepMetrics()

        // Support single-day /dailySleep (with or without dailySleepDTO wrapper)
        // as well as /dailySleepSummariesByDate (array or { data: [...] }).
        val node = when {
            root is JsonObject && root["dailySleepDTO"] is JsonObject -> root["dailySleepDTO"] as JsonObject
            root is JsonObject && root["data"] is JsonArray ->
                (root["data"] as JsonArray).lastOrNull() as? JsonObject
            root is JsonArray -> root.lastOrNull() as? JsonObject
            root is JsonObject -> root
            else -> null
        } ?: return SleepMetrics()

        val sleepScores = node["sleepScores"] as? JsonObject
        val overallScoreObj = sleepScores?.get("overall") as? JsonObject
        val score = overallScoreObj?.get("value")?.asIntOrNull()
            ?: node["overallSleepScore"]?.asIntOrNull()
            ?: node["sleepScore"]?.asIntOrNull()
        val quality = overallScoreObj?.get("qualifierKey")?.asStringOrNull()
            ?: node["sleepQualityTypePK"]?.asStringOrNull()

        return SleepMetrics(
            totalSleepSeconds = node["sleepTimeSeconds"]?.asIntOrNull()
                ?: node["durationInSeconds"]?.asIntOrNull(),
            deepSleepSeconds = node["deepSleepSeconds"]?.asIntOrNull(),
            lightSleepSeconds = node["lightSleepSeconds"]?.asIntOrNull(),
            remSleepSeconds = node["remSleepSeconds"]?.asIntOrNull(),
            awakeSleepSeconds = node["awakeSleepSeconds"]?.asIntOrNull(),
            sleepScore = score,
            sleepQuality = quality,
        )
    }

    fun parseDailySummary(rawJson: String?): Triple<BodyBatteryMetrics, StressMetrics, HeartRateMetrics> {
        val empty = Triple(BodyBatteryMetrics(), StressMetrics(), HeartRateMetrics())
        if (rawJson.isNullOrBlank()) return empty
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return empty

        val node = when {
            root is JsonObject && root["data"] is JsonArray ->
                (root["data"] as JsonArray).lastOrNull() as? JsonObject
            root is JsonArray -> root.lastOrNull() as? JsonObject
            root is JsonObject -> root
            else -> null
        } ?: return empty

        // v2 dailysummaries nests under bodyBattery / stress / heartRate,
        // while older shapes use flat top-level keys. Support both seamlessly.
        val bbObj = node["bodyBattery"] as? JsonObject
        val bodyBattery = BodyBatteryMetrics(
            current = bbObj?.get("mostRecentValue")?.asIntOrNull()
                ?: bbObj?.get("currentValue")?.asIntOrNull()
                ?: node["bodyBatteryMostRecentValue"]?.asIntOrNull(),
            charged = bbObj?.get("chargedValue")?.asIntOrNull()
                ?: bbObj?.get("charged")?.asIntOrNull()
                ?: node["bodyBatteryChargedValue"]?.asIntOrNull(),
            drained = bbObj?.get("drainedValue")?.asIntOrNull()
                ?: bbObj?.get("drained")?.asIntOrNull()
                ?: node["bodyBatteryDrainedValue"]?.asIntOrNull(),
            highest = bbObj?.get("highestValue")?.asIntOrNull()
                ?: node["bodyBatteryHighestValue"]?.asIntOrNull(),
            lowest = bbObj?.get("lowestValue")?.asIntOrNull()
                ?: node["bodyBatteryLowestValue"]?.asIntOrNull(),
        )

        val stressObj = node["stress"] as? JsonObject
        val stress = StressMetrics(
            current = stressObj?.get("currentStressLevel")?.asIntOrNull()?.takeIf { it >= 0 },
            average = (stressObj?.get("averageStressLevel")?.asIntOrNull()
                ?: node["averageStressLevel"]?.asIntOrNull())?.takeIf { it >= 0 },
            max = (stressObj?.get("maxStressLevel")?.asIntOrNull()
                ?: node["maxStressLevel"]?.asIntOrNull())?.takeIf { it >= 0 },
            restMinutes = (stressObj?.get("restStressDuration")?.asIntOrNull()
                ?: node["restStressDuration"]?.asIntOrNull())?.let { it / 60 },
            lowMinutes = (stressObj?.get("lowStressDuration")?.asIntOrNull()
                ?: node["lowStressDuration"]?.asIntOrNull())?.let { it / 60 },
            mediumMinutes = (stressObj?.get("mediumStressDuration")?.asIntOrNull()
                ?: node["mediumStressDuration"]?.asIntOrNull())?.let { it / 60 },
            highMinutes = (stressObj?.get("highStressDuration")?.asIntOrNull()
                ?: node["highStressDuration"]?.asIntOrNull())?.let { it / 60 },
        )

        val hrObj = node["heartRate"] as? JsonObject
        val heartRate = HeartRateMetrics(
            current = hrObj?.get("lastHeartRate")?.asIntOrNull()?.takeIf { it > 0 },
            resting = (hrObj?.get("restingHeartRate")?.asIntOrNull()
                ?: node["restingHeartRate"]?.asIntOrNull())?.takeIf { it > 0 },
            min = (hrObj?.get("minHeartRate")?.asIntOrNull()
                ?: node["minHeartRate"]?.asIntOrNull())?.takeIf { it > 0 },
            max = (hrObj?.get("maxHeartRate")?.asIntOrNull()
                ?: node["maxHeartRate"]?.asIntOrNull())?.takeIf { it > 0 },
        )

        return Triple(bodyBattery, stress, heartRate)
    }

    fun parseBodyBatteryReport(rawJson: String?, fallback: BodyBatteryMetrics): BodyBatteryMetrics {
        if (rawJson.isNullOrBlank()) return fallback
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return fallback
        val node = when {
            root is JsonArray -> root.lastOrNull() as? JsonObject
            root is JsonObject && root["data"] is JsonArray ->
                (root["data"] as JsonArray).lastOrNull() as? JsonObject
            root is JsonObject -> root
            else -> null
        } ?: return fallback

        val valuesArray = node["bodyBatteryValuesArray"] as? JsonArray
        val readings = valuesArray?.mapNotNull { entry ->
            (entry as? JsonArray)?.getOrNull(1)?.asIntOrNull()?.takeIf { it in 0..100 }
        }.orEmpty()

        return BodyBatteryMetrics(
            current = readings.lastOrNull() ?: fallback.current,
            charged = node["charged"]?.asIntOrNull() ?: fallback.charged,
            drained = node["drained"]?.asIntOrNull() ?: fallback.drained,
            highest = readings.maxOrNull() ?: fallback.highest,
            lowest = readings.minOrNull() ?: fallback.lowest,
        )
    }

    fun parseDailyStress(rawJson: String?, fallback: StressMetrics): StressMetrics {
        if (rawJson.isNullOrBlank()) return fallback
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return fallback
        val node = when {
            root is JsonArray -> root.lastOrNull() as? JsonObject
            root is JsonObject && root["data"] is JsonArray ->
                (root["data"] as JsonArray).lastOrNull() as? JsonObject
            root is JsonObject -> root
            else -> null
        } ?: return fallback

        val valuesObj = (node["values"] as? JsonObject) ?: node
        val overall = valuesObj["overallStressLevel"]?.asIntOrNull()?.takeIf { it >= 0 }
        return fallback.copy(
            average = overall ?: fallback.average,
            restMinutes = valuesObj["restStressDuration"]?.asIntOrNull()?.let { it / 60 } ?: fallback.restMinutes,
            lowMinutes = valuesObj["lowStressDuration"]?.asIntOrNull()?.let { it / 60 } ?: fallback.lowMinutes,
            mediumMinutes = valuesObj["mediumStressDuration"]?.asIntOrNull()?.let { it / 60 } ?: fallback.mediumMinutes,
            highMinutes = valuesObj["highStressDuration"]?.asIntOrNull()?.let { it / 60 } ?: fallback.highMinutes,
        )
    }

    fun parseDailyHeartRate(rawJson: String?, fallback: HeartRateMetrics): HeartRateMetrics {
        if (rawJson.isNullOrBlank()) return fallback
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return fallback
        val node = root as? JsonObject ?: return fallback

        val hrArray = node["heartRateValues"] as? JsonArray
        val latestReading = hrArray?.asReversed()?.firstNotNullOfOrNull { entry ->
            (entry as? JsonArray)?.getOrNull(1)?.asIntOrNull()?.takeIf { it > 0 }
        }

        return HeartRateMetrics(
            current = latestReading ?: fallback.current,
            resting = node["restingHeartRate"]?.asIntOrNull()?.takeIf { it > 0 } ?: fallback.resting,
            min = node["minHeartRate"]?.asIntOrNull()?.takeIf { it > 0 } ?: fallback.min,
            max = node["maxHeartRate"]?.asIntOrNull()?.takeIf { it > 0 } ?: fallback.max,
        )
    }

    private fun JsonElement.asIntOrNull(): Int? {
        if (this is JsonNull || this !is JsonPrimitive) return null
        return intOrNull ?: doubleOrNull?.toInt()
    }

    private fun JsonElement.asLongOrNull(): Long? {
        if (this is JsonNull || this !is JsonPrimitive) return null
        return longOrNull ?: doubleOrNull?.toLong()
    }

    private fun JsonElement.asStringOrNull(): String? {
        if (this is JsonNull || this !is JsonPrimitive) return null
        return if (isString) content else null
    }
}
