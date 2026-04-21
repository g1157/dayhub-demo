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
        val settings = SettingsForm.fromSettings(AppSettings())
            .copy(sleepTimelineStartHour = "99")
            .toSettings()

        assertEquals(DAY_BOUNDARY_HOUR, settings.sleepTimelineStartHour)
    }

    @Test
    fun webDavFieldsRoundTripThroughSettingsForm() {
        val settings = SettingsForm.fromSettings(AppSettings()).copy(
            webdavEnabled = true,
            webdavBaseUrl = " https://dav.example.com/root/ ",
            webdavUsername = "demo",
            webdavPassword = "secret",
            webdavBasePath = " backups/mobile-hub ",
            webdavAutoBackupEnabled = true,
            webdavBackupImages = false,
            webdavBackupRetentionCount = "99",
        ).toSettings()

        assertTrue(settings.webdavEnabled)
        assertEquals("https://dav.example.com/root/", settings.webdavBaseUrl)
        assertEquals("demo", settings.webdavUsername)
        assertEquals("secret", settings.webdavPassword)
        assertEquals("backups/mobile-hub", settings.webdavBasePath)
        assertTrue(settings.webdavAutoBackupEnabled)
        assertFalse(settings.webdavBackupImages)
        assertEquals(90, settings.webdavBackupRetentionCount)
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
    fun hasValidationErrorsReturnsTrueForInvalidWebDavRetention() {
        val form = SettingsForm.fromSettings(AppSettings()).copy(
            webdavBackupRetentionCount = "0",
        )

        assertTrue(form.hasValidationErrors())
    }

    @Test
    fun hasValidationErrorsReturnsFalseForDefaultSettings() {
        val form = SettingsForm.fromSettings(AppSettings())

        assertFalse(form.hasValidationErrors())
    }
}
