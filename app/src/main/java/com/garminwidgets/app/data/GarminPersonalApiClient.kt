package com.garminwidgets.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class GarminApiException(
    val statusCode: Int? = null,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Client for the official Garmin Connect Personal API (https://personal.connectapi.garmin.com).
 *
 * Exchanges a Personal API Key for a short-lived (~24h) JWT bearer token and caches it in
 * [SecureStore], refreshing automatically within 1 hour of expiry or on HTTP 401.
 */
class GarminPersonalApiClient(
    private val store: SecureStore,
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {

    suspend fun fetchLatestSnapshot(date: LocalDate = LocalDate.now()): GarminSnapshot =
        withContext(Dispatchers.IO) {
            val apiKey = store.getApiKey()
                ?: throw GarminApiException(message = "No Garmin Personal API key configured.")

            val token = obtainBearerToken(apiKey, forceRefresh = false)
            try {
                fetchMetricsWithToken(token, date)
            } catch (e: GarminApiException) {
                if (e.statusCode == 401) {
                    store.clearBearerToken()
                    val freshToken = obtainBearerToken(apiKey, forceRefresh = true)
                    fetchMetricsWithToken(freshToken, date)
                } else {
                    throw e
                }
            }
        }

    private fun obtainBearerToken(apiKey: String, forceRefresh: Boolean): String {
        if (!forceRefresh) {
            store.getValidBearerToken(apiKey)?.let { return it }
        }

        val request = Request.Builder()
            .url("$BASE_URL$TOKEN_PATH")
            .post(ByteArray(0).toRequestBody(null))
            .header("Accept", "*/*")
            .header("Authorization", "ApiKey $apiKey")
            .build()

        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty().trim()
            if (!response.isSuccessful) {
                val hint = when (response.code) {
                    401, 403 -> "Invalid or expired Personal API key. Generate a new key in Garmin Connect settings."
                    429 -> "Garmin API rate limit reached. Will retry on next sync."
                    else -> "Token request failed (HTTP ${response.code})."
                }
                throw GarminApiException(statusCode = response.code, message = hint)
            }
            if (body.isBlank()) {
                throw GarminApiException(message = "Garmin returned an empty access token.")
            }
            val exp = runCatching { GarminApiParser.extractJwtExpirationEpochSeconds(body) }
                .getOrElse { (System.currentTimeMillis() / 1000L) + 23 * 3600L }
            store.saveBearerToken(apiKey, body, exp)
            return body
        }
    }

    private fun fetchMetricsWithToken(token: String, date: LocalDate): GarminSnapshot {
        val isoDate = date.toString()
        val errors = mutableListOf<String>()

        // 1. Daily Summary (gives resting HR, min/max HR, avg stress, Body Battery summary)
        val summaryRaw = safeGet(
            token = token,
            path = "/usersummary-service/v2/dailysummaries",
            queryParams = mapOf("startDate" to isoDate, "endDate" to isoDate),
            errors = errors,
        )
        val (summaryBb, summaryStress, summaryHr) = GarminApiParser.parseDailySummary(summaryRaw)

        // 2. Sleep (try today first; if empty, check yesterday for late-syncing nights)
        val sleepRaw = safeGet(
            token = token,
            path = "/sleep-service/sleep/dailySleep",
            queryParams = mapOf("date" to isoDate),
            errors = errors,
        )
        var sleep = GarminApiParser.parseSleep(sleepRaw)
        if (!sleep.hasData) {
            val yesterdaySleepRaw = safeGet(
                token = token,
                path = "/sleep-service/sleep/dailySleep",
                queryParams = mapOf("date" to date.minusDays(1).toString()),
                errors = mutableListOf(),
            )
            sleep = GarminApiParser.parseSleep(yesterdaySleepRaw)
        }

        // 3. Body Battery daily report (gives latest current reading + charged/drained)
        val bbRaw = safeGet(
            token = token,
            path = "/wellness-service/wellness/bodyBattery/reports/daily",
            queryParams = mapOf("startDate" to isoDate, "endDate" to isoDate),
            errors = errors,
        )
        val bodyBattery = GarminApiParser.parseBodyBatteryReport(bbRaw, summaryBb)

        // 4. Daily Stress stats
        val stressRaw = safeGet(
            token = token,
            path = "/usersummary-service/stats/stress/daily/$isoDate/$isoDate",
            queryParams = emptyMap(),
            errors = errors,
        )
        val stress = GarminApiParser.parseDailyStress(stressRaw, summaryStress)

        // 5. Daily Heart Rate (gives latest HR reading + resting/min/max)
        val hrRaw = safeGet(
            token = token,
            path = "/wellness-service/wellness/dailyHeartRate",
            queryParams = mapOf("date" to isoDate),
            errors = errors,
        )
        val heartRate = GarminApiParser.parseDailyHeartRate(hrRaw, summaryHr)

        val snapshot = GarminSnapshot(
            date = isoDate,
            syncedAtEpochMs = System.currentTimeMillis(),
            isDemo = false,
            sleep = sleep,
            bodyBattery = bodyBattery,
            stress = stress,
            heartRate = heartRate,
            lastError = if (errors.isNotEmpty() && !sleep.hasData && !bodyBattery.hasData && !stress.hasData && !heartRate.hasData) {
                errors.first()
            } else {
                null
            },
        )
        store.saveSnapshot(snapshot)
        return snapshot
    }

    private fun safeGet(
        token: String,
        path: String,
        queryParams: Map<String, String>,
        errors: MutableList<String>,
    ): String? {
        val urlBuilder = "$BASE_URL$path".toHttpUrl().newBuilder()
        queryParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 401) {
                    throw GarminApiException(statusCode = 401, message = "Bearer token expired.")
                }
                if (response.code == 404 || response.code == 204) {
                    return null
                }
                if (!response.isSuccessful) {
                    errors.add("HTTP ${response.code} on $path")
                    return null
                }
                response.body?.string()
            }
        } catch (e: GarminApiException) {
            throw e
        } catch (e: IOException) {
            errors.add("Network error: ${e.message ?: "unable to reach Garmin"}")
            null
        }
    }

    companion object {
        const val BASE_URL = "https://personal.connectapi.garmin.com"
        const val TOKEN_PATH = "/personalapitoken-service/personal-api/personal-api-key/token"
        const val PERSONAL_API_SETTINGS_URL = "https://connect.garmin.com/modern/settings"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
