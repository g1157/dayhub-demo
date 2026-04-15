package com.a1157.mobilehub.core

import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownComposerTest {
    @Test
    fun includesKeySections() {
        val snapshot = SyncSnapshot(
            trigger = SyncTrigger.MANUAL,
            createdAtEpochMs = 1_744_169_600_000,
            context = DailyContext(
                dateKey = "2026-04-09",
                capturedAtEpochMs = 1_744_169_600_000,
                readwiseSnapshot = ReadwiseSnapshot(
                    highlights = listOf(
                        ReadwiseHighlight(id = "1", text = "Focus on the bottleneck.", title = "Systems"),
                    ),
                    groupedHighlights = listOf(
                        ReadwiseDayGroup(
                            dateKey = "2026-04-09",
                            highlights = listOf(
                                ReadwiseHighlight(id = "1", text = "Focus on the bottleneck.", title = "Systems"),
                            ),
                        ),
                    ),
                    stats = ReadwiseStats(total = 1, days = 1),
                ),
                maimemoSnapshot = MaimemoSnapshot(
                    progress = MaimemoProgress(finished = 20, total = 30, studyTimeMs = 3_600_000),
                ),
                usageToday = UsageSnapshot(
                    totalForegroundTimeMs = 7_200_000,
                    totalLaunchCount = 9,
                    hourlyBuckets = listOf(
                        UsageHourBucket(hourOfDay = 9, label = "09:00", foregroundTimeMs = 3_600_000, launchCount = 4),
                    ),
                ),
            ),
            summary = AiSummary(
                focusScore = 78,
                focusReasons = listOf("Usage stats show fragmented app switching."),
                summaryBullets = listOf("Readwise had one high-signal highlight."),
                todayConclusion = listOf("You were fragmented in the afternoon."),
                tomorrowPlan = listOf("Batch context switching after 6 PM."),
                telegramText = "Daily summary",
            ),
        )

        val markdown = MarkdownComposer.compose(snapshot)

        assertTrue(markdown.contains("# 2026-04-09 Daily Review"))
        assertTrue(markdown.contains("## Today Conclusion"))
        assertTrue(markdown.contains("## Readwise"))
        assertTrue(markdown.contains("## Maimemo"))
        assertTrue(markdown.contains("### Hourly Pattern"))
    }
}
