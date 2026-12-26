package com.garminwidgets.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Base64

class GarminApiParserTest {

    @Test
    fun extractsJwtExpiration() {
        val header = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"alg":"RS256"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"sub":"user","exp":1800000000}""".toByteArray())
        val jwt = "$header.$payload.sig"
        assertEquals(1800000000L, GarminApiParser.extractJwtExpirationEpochSeconds(jwt))
    }

    @Test
    fun parsesDailySleepDto() {
        val sample = """
            {
              "dailySleepDTO": {
                "sleepTimeSeconds": 30180,
                "deepSleepSeconds": 5460,
                "lightSleepSeconds": 17580,
                "remSleepSeconds": 7200,
                "awakeSleepSeconds": 180,
                "sleepScores": {
                  "overall": { "value": 99, "qualifierKey": "EXCELLENT" }
                }
              }
            }
        """.trimIndent()

        val sleep = GarminApiParser.parseSleep(sample)
        assertEquals(30180, sleep.totalSleepSeconds)
        assertEquals(5460, sleep.deepSleepSeconds)
        assertEquals(17580, sleep.lightSleepSeconds)
        assertEquals(7200, sleep.remSleepSeconds)
        assertEquals(180, sleep.awakeSleepSeconds)
        assertEquals(99, sleep.sleepScore)
        assertEquals("EXCELLENT", sleep.sleepQuality)
    }

    @Test
    fun parsesV2DailySummaryNestedObjectsAndActivity() {
        val sample = """
            {
              "data": [
                {
                  "calendarDate": "2026-12-26",
                  "bodyBattery": {
                    "mostRecentValue": 86,
                    "chargedValue": 63,
                    "drainedValue": 15,
                    "highestValue": 100,
                    "lowestValue": 38
                  },
                  "stress": {
                    "averageStressLevel": 10,
                    "maxStressLevel": 58,
                    "restStressDuration": 24000
                  },
                  "heartRate": {
                    "restingHeartRate": 58,
                    "minHeartRate": 51,
                    "maxHeartRate": 132
                  },
                  "movement": {
                    "totalSteps": 7420,
                    "dailyStepGoal": 10000
                  },
                  "calories": {
                    "activeKilocalories": 420,
                    "totalKilocalories": 2140
                  },
                  "intensityMinutes": {
                    "moderate": 20,
                    "vigorous": 11
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GarminApiParser.parseDailySummary(sample)
        assertEquals(86, parsed.bodyBattery.current)
        assertEquals(63, parsed.bodyBattery.charged)
        assertEquals(15, parsed.bodyBattery.drained)
        assertEquals(10, parsed.stress.average)
        assertEquals(400, parsed.stress.restMinutes)
        assertEquals(58, parsed.heartRate.resting)
        assertEquals(7420, parsed.activity.steps)
        assertEquals(10000, parsed.activity.stepGoal)
        assertEquals(420, parsed.activity.activeCalories)
        assertEquals(42, parsed.activity.intensityMinutes)
    }

    @Test
    fun parsesBodyBatteryHeartRateAndHrvReports() {
        val bbSample = """
            [
              {
                "charged": 63,
                "drained": 15,
                "bodyBatteryValuesArray": [[1700000000000, 100], [1700003600000, 86]]
              }
            ]
        """.trimIndent()
        val bb = GarminApiParser.parseBodyBatteryReport(bbSample, BodyBatteryMetrics())
        assertEquals(86, bb.current)
        assertEquals(100, bb.highest)
        assertEquals(listOf(100, 86), bb.timeline)

        val hrSample = """
            {
              "restingHeartRate": 58,
              "minHeartRate": 51,
              "maxHeartRate": 132,
              "heartRateValues": [[1700000000000, 61], [1700003600000, null], [1700007200000, 78]]
            }
        """.trimIndent()
        val hr = GarminApiParser.parseDailyHeartRate(hrSample, HeartRateMetrics())
        assertEquals(78, hr.current)
        assertEquals(58, hr.resting)
        assertEquals(listOf(61, 78), hr.timeline)

        val hrvSample = """
            {
              "hrvSummary": {
                "lastNightAvg": 64,
                "weeklyAvg": 61,
                "status": "BALANCED"
              }
            }
        """.trimIndent()
        val hrv = GarminApiParser.parseDailyHrv(hrvSample)
        assertEquals(64, hrv.lastNightAvg)
        assertEquals(61, hrv.weeklyAvg)
        assertEquals("BALANCED", hrv.status)
    }
}
