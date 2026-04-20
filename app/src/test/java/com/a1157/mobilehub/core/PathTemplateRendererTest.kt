package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PathTemplateRendererTest {
    @Test
    fun rendersDateTokens() {
        val timestamp = ZonedDateTime.of(2026, 4, 9, 10, 20, 0, 0, ZoneId.of("Asia/Shanghai"))
            .toInstant()
            .toEpochMilli()

        val rendered = PathTemplateRenderer.render(
            "DailyReviews/{yyyy}/{MM}/{yyyy-MM-dd}-daily-review.md",
            timestamp,
        )

        assertEquals("DailyReviews/2026/04/2026-04-09-daily-review.md", rendered)
    }

    @Test
    fun rendersDateTokensUsingFourAmBoundary() {
        val timestamp = ZonedDateTime.of(2026, 4, 9, 2, 20, 0, 0, ZoneId.of("Asia/Shanghai"))
            .toInstant()
            .toEpochMilli()

        val rendered = PathTemplateRenderer.render(
            "DailyReviews/{yyyy}/{MM}/{yyyy-MM-dd}-daily-review.md",
            timestamp,
        )

        assertEquals("DailyReviews/2026/04/2026-04-08-daily-review.md", rendered)
    }
}
