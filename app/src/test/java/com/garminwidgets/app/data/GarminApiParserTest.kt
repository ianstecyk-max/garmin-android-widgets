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
                "sleepTimeSeconds": 27720,
                "deepSleepSeconds": 5640,
                "lightSleepSeconds": 15480,
                "remSleepSeconds": 6600,
                "awakeSleepSeconds": 1140,
                "sleepScores": {
                  "overall": { "value": 84, "qualifierKey": "GOOD" }
                }
              }
            }
        """.trimIndent()

        val sleep = GarminApiParser.parseSleep(sample)
        assertEquals(27720, sleep.totalSleepSeconds)
        assertEquals(5640, sleep.deepSleepSeconds)
        assertEquals(15480, sleep.lightSleepSeconds)
        assertEquals(6600, sleep.remSleepSeconds)
        assertEquals(1140, sleep.awakeSleepSeconds)
        assertEquals(84, sleep.sleepScore)
        assertEquals("GOOD", sleep.sleepQuality)
    }

    @Test
    fun parsesV2DailySummaryNestedObjects() {
        val sample = """
            {
              "data": [
                {
                  "calendarDate": "2026-12-26",
                  "bodyBattery": {
                    "mostRecentValue": 74,
                    "chargedValue": 60,
                    "drainedValue": 22,
                    "highestValue": 96,
                    "lowestValue": 36
                  },
                  "stress": {
                    "averageStressLevel": 28,
                    "maxStressLevel": 70,
                    "restStressDuration": 24000
                  },
                  "heartRate": {
                    "restingHeartRate": 51,
                    "minHeartRate": 47,
                    "maxHeartRate": 142
                  }
                }
              ]
            }
        """.trimIndent()

        val (bb, stress, hr) = GarminApiParser.parseDailySummary(sample)
        assertEquals(74, bb.current)
        assertEquals(60, bb.charged)
        assertEquals(22, bb.drained)
        assertEquals(28, stress.average)
        assertEquals(400, stress.restMinutes)
        assertEquals(51, hr.resting)
        assertEquals(47, hr.min)
        assertEquals(142, hr.max)
    }

    @Test
    fun parsesBodyBatteryAndHeartRateReports() {
        val bbSample = """
            [
              {
                "charged": 55,
                "drained": 19,
                "bodyBatteryValuesArray": [[1700000000000, 82], [1700003600000, 78]]
              }
            ]
        """.trimIndent()
        val bb = GarminApiParser.parseBodyBatteryReport(bbSample, BodyBatteryMetrics())
        assertEquals(78, bb.current)
        assertEquals(55, bb.charged)
        assertEquals(19, bb.drained)
        assertEquals(82, bb.highest)

        val hrSample = """
            {
              "restingHeartRate": 53,
              "minHeartRate": 49,
              "maxHeartRate": 130,
              "heartRateValues": [[1700000000000, 61], [1700003600000, null], [1700007200000, 64]]
            }
        """.trimIndent()
        val hr = GarminApiParser.parseDailyHeartRate(hrSample, HeartRateMetrics())
        assertEquals(64, hr.current)
        assertEquals(53, hr.resting)
    }
}
