package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.ZonedDateTime

class GuardrailEvaluatorTest {
    private val evaluator = GuardrailEvaluator()

    @Test
    fun dailyLimitEntersWarningBeforeViolation() {
        val now = epochAt(2026, 4, 20, 18, 0)
        val result = evaluator.evaluate(
            inputFor(
                nowEpochMs = now,
                rule = baseRule(
                    ruleType = GuardrailRuleType.DAILY_LIMIT_MS,
                    thresholdMs = 60 * 60_000L,
                ),
                usageEntries = listOf(
                    AppUsageEntry(
                        packageName = TEST_PACKAGE,
                        appLabel = "Bilibili",
                        foregroundTimeMs = 50 * 60_000L,
                        launchCount = 4,
                    ),
                ),
            ),
        )

        assertNotNull(result)
        assertEquals(GuardrailStatus.WARNING, result?.status)
        assertEquals(50 * 60_000L, result?.observedMs)
    }

    @Test
    fun dailyLimitViolatesAtThreshold() {
        val now = epochAt(2026, 4, 20, 21, 30)
        val result = evaluator.evaluate(
            inputFor(
                nowEpochMs = now,
                rule = baseRule(
                    ruleType = GuardrailRuleType.DAILY_LIMIT_MS,
                    thresholdMs = 60 * 60_000L,
                ),
                usageEntries = listOf(
                    AppUsageEntry(
                        packageName = TEST_PACKAGE,
                        appLabel = "Bilibili",
                        foregroundTimeMs = 60 * 60_000L,
                        launchCount = 5,
                    ),
                ),
            ),
        )

        assertNotNull(result)
        assertEquals(GuardrailStatus.VIOLATED, result?.status)
        assertEquals(now, result?.triggeredAtEpochMs)
    }

    @Test
    fun quietHoursWarnsBeforeWindowAndViolatesAfterLaunch() {
        val warningNow = epochAt(2026, 4, 20, 22, 10)
        val warningResult = evaluator.evaluate(
            inputFor(
                nowEpochMs = warningNow,
                rule = baseRule(
                    ruleType = GuardrailRuleType.QUIET_HOURS_NO_OPEN,
                    windowStartMinuteOfDay = 22 * 60 + 30,
                    windowEndMinuteOfDay = 23 * 60 + 59,
                ),
            ),
        )

        assertNotNull(warningResult)
        assertEquals(GuardrailStatus.WARNING, warningResult?.status)

        val violatedNow = epochAt(2026, 4, 20, 22, 50)
        val violatedResult = evaluator.evaluate(
            inputFor(
                nowEpochMs = violatedNow,
                rule = baseRule(
                    ruleType = GuardrailRuleType.QUIET_HOURS_NO_OPEN,
                    windowStartMinuteOfDay = 22 * 60 + 30,
                    windowEndMinuteOfDay = 23 * 60 + 59,
                ),
                screenEvents = listOf(
                    ScreenEvent(
                        timestampMs = epochAt(2026, 4, 20, 22, 47),
                        isScreenOn = true,
                        packageName = TEST_PACKAGE,
                    ),
                ),
            ),
        )

        assertNotNull(violatedResult)
        assertEquals(GuardrailStatus.VIOLATED, violatedResult?.status)
        assertEquals(epochAt(2026, 4, 20, 22, 47), violatedResult?.triggeredAtEpochMs)
    }

    @Test
    fun launchCountViolatesAtConfiguredCount() {
        val now = epochAt(2026, 4, 20, 19, 0)
        val result = evaluator.evaluate(
            inputFor(
                nowEpochMs = now,
                rule = baseRule(
                    ruleType = GuardrailRuleType.LAUNCH_COUNT_LIMIT,
                    thresholdLaunchCount = 3,
                ),
                usageEntries = listOf(
                    AppUsageEntry(
                        packageName = TEST_PACKAGE,
                        appLabel = "Bilibili",
                        foregroundTimeMs = 12 * 60_000L,
                        launchCount = 3,
                    ),
                ),
            ),
        )

        assertNotNull(result)
        assertEquals(GuardrailStatus.VIOLATED, result?.status)
        assertEquals(3, result?.observedLaunchCount)
    }

    private fun inputFor(
        nowEpochMs: Long,
        rule: GuardrailRuleEntity,
        usageEntries: List<AppUsageEntry> = emptyList(),
        screenEvents: List<ScreenEvent> = emptyList(),
    ): GuardrailEvaluationInput {
        return GuardrailEvaluationInput(
            principle = PrincipleEntity(
                id = 1,
                category = "behavior",
                content = "晚上保护睡眠",
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            ),
            child = PrincipleChildEntity(
                id = 11,
                principleId = 1,
                kind = "guardrail",
                title = "22:30 后不开 B 站",
                note = "",
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            ),
            rule = rule,
            todayUsage = UsageSnapshot(
                dateKey = logicalDateKeyAt(nowEpochMs),
                entries = usageEntries,
            ),
            screenEvents = screenEvents,
            logicalDateKey = logicalDateKeyAt(nowEpochMs),
            nowEpochMs = nowEpochMs,
        )
    }

    private fun baseRule(
        ruleType: GuardrailRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
    ): GuardrailRuleEntity {
        return GuardrailRuleEntity(
            id = 21,
            principleRuleId = 11,
            targetPackageName = TEST_PACKAGE,
            conditionType = ruleType.name.lowercase(),
            thresholdMs = thresholdMs,
            thresholdLaunchCount = thresholdLaunchCount,
            windowStartMinuteOfDay = windowStartMinuteOfDay,
            windowEndMinuteOfDay = windowEndMinuteOfDay,
            createdAtEpochMs = 0L,
            updatedAtEpochMs = 0L,
        )
    }

    private fun epochAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, AppZoneId)
            .toInstant()
            .toEpochMilli()
    }

    companion object {
        private const val TEST_PACKAGE = "tv.danmaku.bili"
    }
}
