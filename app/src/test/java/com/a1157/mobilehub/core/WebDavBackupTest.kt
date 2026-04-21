package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavBackupTest {
    @Test
    fun extractDirectChildCollectionNamesReturnsOnlyImmediateChildren() {
        val collectionUrl = "https://dav.example.com/remote.php/dav/files/demo/life-hub/backups/"
        val xml = """
            <d:multistatus xmlns:d="DAV:">
              <d:response><d:href>/remote.php/dav/files/demo/life-hub/backups/</d:href></d:response>
              <d:response><d:href>/remote.php/dav/files/demo/life-hub/backups/2026-04-21T10-00-00%2B08-00/</d:href></d:response>
              <d:response><d:href>/remote.php/dav/files/demo/life-hub/backups/folder%20with%20space/</d:href></d:response>
              <d:response><d:href>/remote.php/dav/files/demo/life-hub/backups/2026-04-21T10-00-00%2B08-00/manifest.json</d:href></d:response>
              <d:response><d:href>/remote.php/dav/files/demo/life-hub/backups/nested/child/</d:href></d:response>
            </d:multistatus>
        """.trimIndent()

        val names = extractDirectChildCollectionNames(xml, collectionUrl)

        assertEquals(listOf("2026-04-21T10-00-00+08-00", "folder with space"), names)
    }

    @Test
    fun mergeRestoredSettingsAppliesRedactedFieldsAndPreservesSecrets() {
        val current = AppSettings(
            readwiseToken = "rw_secret",
            maimemoToken = "mm_secret",
            openAiApiKey = "sk-secret",
            githubToken = "gh-secret",
            telegramBotToken = "tg-secret",
            cliproxyManagementKey = "clip-secret",
            webdavPassword = "dav-secret",
        )
        val restored = WebDavRedactedSettings(
            readwiseWindowDays = 14,
            openAiBaseUrl = "https://api.example.com/v1",
            openAiModel = "gpt-test",
            githubOwner = "owner",
            githubRepo = "repo",
            telegramChatId = "-1001",
            cliproxyBaseUrl = "https://clip.example.com",
            insightBlockOrder = listOf("courses", "usage"),
            hiddenInsightBlocks = listOf("bilibili"),
            semesterStartDate = "2026-02-24",
            webdavEnabled = true,
            webdavBaseUrl = "https://dav.example.com/root/",
            webdavUsername = "demo",
            webdavBasePath = "nested/mobile-hub",
            webdavAutoBackupEnabled = true,
            webdavBackupImages = false,
            webdavBackupRetentionCount = 21,
        )

        val merged = mergeRestoredSettings(current, restored)

        assertEquals("rw_secret", merged.readwiseToken)
        assertEquals("mm_secret", merged.maimemoToken)
        assertEquals("sk-secret", merged.openAiApiKey)
        assertEquals("gh-secret", merged.githubToken)
        assertEquals("tg-secret", merged.telegramBotToken)
        assertEquals("clip-secret", merged.cliproxyManagementKey)
        assertEquals("dav-secret", merged.webdavPassword)

        assertEquals(14, merged.readwiseWindowDays)
        assertEquals("https://api.example.com/v1", merged.openAiBaseUrl)
        assertEquals("gpt-test", merged.openAiModel)
        assertEquals("owner", merged.githubOwner)
        assertEquals("repo", merged.githubRepo)
        assertEquals("-1001", merged.telegramChatId)
        assertEquals("https://clip.example.com", merged.cliproxyBaseUrl)
        assertEquals(listOf("courses", "usage"), merged.insightBlockOrder)
        assertEquals(listOf("bilibili"), merged.hiddenInsightBlocks)
        assertEquals("2026-02-24", merged.semesterStartDate)
        assertTrue(merged.webdavEnabled)
        assertEquals("https://dav.example.com/root/", merged.webdavBaseUrl)
        assertEquals("demo", merged.webdavUsername)
        assertEquals("nested/mobile-hub", merged.webdavBasePath)
        assertTrue(merged.webdavAutoBackupEnabled)
        assertEquals(false, merged.webdavBackupImages)
        assertEquals(21, merged.webdavBackupRetentionCount)
    }
}
