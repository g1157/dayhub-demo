package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageStatsRepositoryAggregationTest {
    @Test
    fun mergeForegroundDurationsUsesSharedPerAppBaseline() {
        val merged = mergeForegroundDurations(
            usageTotals = mapOf(
                "app.a" to 40 * 60_000L,
                "app.b" to 15 * 60_000L,
            ),
            durationByEvents = mapOf(
                "app.a" to 30 * 60_000L,
                "app.c" to 20 * 60_000L,
            ),
        )

        assertEquals(40 * 60_000L, merged["app.a"])
        assertEquals(15 * 60_000L, merged["app.b"])
        assertEquals(20 * 60_000L, merged["app.c"])
        assertEquals(75 * 60_000L, merged.values.sum())
    }
}
