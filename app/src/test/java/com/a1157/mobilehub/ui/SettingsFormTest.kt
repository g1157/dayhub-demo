package com.a1157.mobilehub.ui

import com.a1157.mobilehub.core.AppSettings
import com.a1157.mobilehub.core.DAY_BOUNDARY_HOUR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFormTest {
    @Test
    fun fromSettingsIncludesSleepTimelineStartHour() {
        val form = SettingsForm.fromSettings(
            AppSettings(
                usageStatsTopPackages = 12,
                sleepTimelineStartHour = 6,
            ),
        )

        assertEquals("12", form.usageStatsTopPackages)
        assertEquals("6", form.sleepTimelineStartHour)
    }

    @Test
    fun toSettingsFallsBackToLogicalDayBoundaryForInvalidSleepTimelineHour() {
        val settings = SettingsForm(
            readwiseToken = "",
            readwiseWindowDays = "7",
            maimemoToken = "",
            maimemoWindowDays = "7",
            maimemoRecordLimit = "300",
            maimemoFocusLimit = "8",
            maimemoEnrichLimit = "8",
            openAiBaseUrl = "",
            openAiApiKey = "",
            openAiModel = "",
            openAiTimeoutSeconds = "90",
            openAiPromptTemplate = "",
            openAiPreferStream = true,
            githubToken = "",
            githubOwner = "",
            githubRepo = "",
            githubBranch = "main",
            githubBasePathTemplate = "",
            githubCommitMessageTemplate = "",
            telegramBotToken = "",
            telegramChatId = "",
            cliproxyBaseUrl = "",
            cliproxyManagementKey = "",
            cliproxyHealthPath = "/",
            cliproxyAuthFilesPath = "/v0/management/auth-files",
            shortTermGoal = "",
            midTermGoal = "",
            longTermGoal = "",
            insightBlockOrder = emptyList(),
            hiddenInsightBlocks = emptyList(),
            semesterStartDate = "",
            syncIntervalHours = "6",
            periodicSyncEnabled = true,
            retentionDays = "3",
            readwisePageSize = "20",
            maimemoTodayLimit = "50",
            usageStatsTopPackages = "8",
            sleepTimelineStartHour = "99",
            bilibiliSessdata = "",
        ).toSettings()

        assertEquals(DAY_BOUNDARY_HOUR, settings.sleepTimelineStartHour)
    }

    @Test
    fun hasValidationErrorsReturnsTrueForOutOfRangeValues() {
        val form = SettingsForm.fromSettings(AppSettings()).copy(
            readwisePageSize = "0",
            semesterStartDate = "2026/04/21",
        )

        assertTrue(form.hasValidationErrors())
    }

    @Test
    fun hasValidationErrorsReturnsFalseForDefaultSettings() {
        val form = SettingsForm.fromSettings(AppSettings())

        assertFalse(form.hasValidationErrors())
    }
}
