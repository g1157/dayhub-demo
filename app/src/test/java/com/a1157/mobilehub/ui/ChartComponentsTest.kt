package com.a1157.mobilehub.ui

import com.a1157.mobilehub.core.AppZoneId
import com.a1157.mobilehub.core.DAY_BOUNDARY_HOUR
import com.a1157.mobilehub.core.HourlyAppUsageEntry
import com.a1157.mobilehub.core.ScreenEvent
import com.a1157.mobilehub.core.UsageHourBucket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class ChartComponentsTest {
    @Test
    fun sleepTimelineDefaultsToLogicalDayBoundary() {
        assertEquals(4, DAY_BOUNDARY_HOUR)
        assertEquals(listOf(4, 10, 16, 22, 4), sleepTimelineTicks(DAY_BOUNDARY_HOUR))
        assertEquals(0f, sleepTimelineFraction(4, DAY_BOUNDARY_HOUR), 0.0001f)
        assertEquals(0.75f, sleepTimelineFraction(22, DAY_BOUNDARY_HOUR), 0.0001f)
    }

    @Test
    fun sleepTimelineSupportsCustomStartHour() {
        assertEquals(listOf(0, 6, 12, 18, 0), sleepTimelineTicks(0))
        assertEquals(0f, sleepTimelineFraction(0, 0), 0.0001f)
        assertEquals(0.25f, sleepTimelineFraction(6, 0), 0.0001f)
    }

    @Test
    fun inferSleepPrefersLastRealBedtimeActivityOverEarlyQuietGap() {
        val today = ZonedDateTime.now(AppZoneId).toLocalDate()
        val yesterday = today.minusDays(1)
        val buckets = buildBuckets(
            activeHours = mapOf(
                7 to 18 * 60_000L,
                19 to 35 * 60_000L,
            ),
        )
        val screenEvents = listOf(
            screenOn(yesterday, 19, 15),
            screenOff(yesterday, 19, 35),
            screenOn(yesterday, 22, 40),
            screenOff(yesterday, 23, 5),
            screenOn(today, 2, 10),
            screenOff(today, 2, 12),
            screenOn(today, 7, 15),
            screenOff(today, 7, 25),
        )

        val sleep = inferSleep(buckets = buckets, screenEvents = screenEvents)

        assertNotNull(sleep)
        assertEquals(23, sleep?.sleepStartHour)
        assertEquals(5, sleep?.sleepStartMinute)
        assertEquals(7, sleep?.sleepEndHour)
        assertEquals(15, sleep?.sleepEndMinute)
        assertEquals(1, sleep?.interruptions)
        assertEquals(490, sleep?.durationMinutes)
    }

    private fun buildBuckets(activeHours: Map<Int, Long>): List<UsageHourBucket> {
        return (0 until 24).map { hour ->
            val foreground = activeHours[hour] ?: 0L
            UsageHourBucket(
                hourOfDay = hour,
                label = "%02d:00".format(hour),
                foregroundTimeMs = foreground,
                topEntries = if (foreground > 0L) {
                    listOf(
                        HourlyAppUsageEntry(
                            packageName = "test.app",
                            appLabel = "Test App",
                            foregroundTimeMs = foreground,
                            launchCount = 1,
                        ),
                    )
                } else {
                    emptyList()
                },
            )
        }
    }

    private fun screenOn(date: LocalDate, hour: Int, minute: Int): ScreenEvent {
        return ScreenEvent(
            timestampMs = epochAt(date, hour, minute),
            isScreenOn = true,
            packageName = "test.app",
        )
    }

    private fun screenOff(date: LocalDate, hour: Int, minute: Int): ScreenEvent {
        return ScreenEvent(
            timestampMs = epochAt(date, hour, minute),
            isScreenOn = false,
            packageName = "test.app",
        )
    }

    private fun epochAt(date: LocalDate, hour: Int, minute: Int): Long {
        return date.atTime(hour, minute)
            .atZone(AppZoneId)
            .toInstant()
            .toEpochMilli()
    }
}
