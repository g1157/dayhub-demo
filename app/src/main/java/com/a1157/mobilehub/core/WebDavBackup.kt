package com.a1157.mobilehub.core

import androidx.room.withTransaction
import com.a1157.mobilehub.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.concurrent.TimeUnit

private const val WebDavTimeoutSeconds = 90
internal const val WebDavBackupSchemaVersion = 6
private val WebDavXmlMediaType = "application/xml; charset=utf-8".toMediaType()
private val WebDavJsonMediaType = "application/json; charset=utf-8".toMediaType()
private val WebDavOctetStreamMediaType = "application/octet-stream".toMediaType()
private val WebDavHrefRegex = Regex("""<[^>]*href[^>]*>(.*?)</[^>]*href>""", RegexOption.IGNORE_CASE)
private val WebDavBackupDirFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ssXXX")

@Serializable
data class WebDavBackupCounts(
    val journalEntries: Int = 0,
    val principles: Int = 0,
    val principleRules: Int = 0,
    val detectableRuleConditions: Int = 0,
    val detectableRuleRuntime: Int = 0,
    val detectableRuleEvents: Int = 0,
)

@Serializable
data class WebDavBackupManifest(
    val appVersion: String,
    val schemaVersion: Int,
    val exportedAt: String,
    val includesImages: Boolean,
    val counts: WebDavBackupCounts,
)

@Serializable
data class WebDavJournalEntryBackup(
    val dateKey: String,
    val mood: Int = 0,
    val text: String = "",
    val managedImageFileName: String? = null,
    val externalImageUri: String? = null,
    val smallJoy: String = "",
    val thoughts: String = "",
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class WebDavPrincipleBackup(
    val id: Long,
    val category: String,
    val content: String,
    val isActive: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class WebDavPrincipleRuleBackup(
    val id: Long,
    val principleId: Long,
    val kind: String,
    val title: String,
    val note: String = "",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class WebDavDetectableRuleConditionBackup(
    val id: Long,
    val principleRuleId: Long,
    val targetPackageName: String,
    val conditionType: String,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val windowStartMinuteOfDay: Int? = null,
    val windowEndMinuteOfDay: Int? = null,
    val actionType: String,
    val cooldownMinutes: Int,
    val isEnabled: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class WebDavDetectableRuleRuntimeBackup(
    val conditionId: Long,
    val currentStatus: String,
    val currentDateKey: String,
    val currentObservedMs: Long,
    val currentObservedLaunchCount: Int,
    val currentMessage: String,
    val lastEvaluatedAtEpochMs: Long,
    val lastTriggeredAtEpochMs: Long? = null,
    val lastNotifiedAtEpochMs: Long? = null,
)

@Serializable
data class WebDavDetectableRuleEventBackup(
    val id: Long,
    val principleRuleId: Long,
    val conditionId: Long,
    val status: String,
    val triggerSource: String,
    val packageName: String,
    val dateKey: String,
    val windowStartEpochMs: Long,
    val windowEndEpochMs: Long,
    val observedMs: Long = 0L,
    val observedLaunchCount: Int = 0,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val message: String,
    val dedupeKey: String,
    val createdAtEpochMs: Long,
)

@Serializable
data class WebDavRedactedSettings(
    val readwiseWindowDays: Int = Defaults.ReadwiseWindowDays,
    val maimemoWindowDays: Int = Defaults.MaimemoWindowDays,
    val maimemoRecordLimit: Int = Defaults.MaimemoRecordLimit,
    val maimemoFocusLimit: Int = Defaults.MaimemoFocusLimit,
    val maimemoEnrichLimit: Int = Defaults.MaimemoEnrichLimit,
    val openAiBaseUrl: String = Defaults.OpenAiBaseUrl,
    val openAiModel: String = Defaults.OpenAiModel,
    val openAiTimeoutSeconds: Int = Defaults.OpenAiTimeoutSeconds,
    val openAiPromptTemplate: String = Defaults.PromptTemplate.trimIndent(),
    val openAiPreferStream: Boolean = true,
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubBasePathTemplate: String = Defaults.GithubPathTemplate,
    val githubCommitMessageTemplate: String = Defaults.GithubCommitTemplate,
    val telegramChatId: String = "",
    val cliproxyBaseUrl: String = "",
    val cliproxyHealthPath: String = Defaults.CliProxyHealthPath,
    val cliproxyAuthFilesPath: String = Defaults.CliProxyAuthFilesPath,
    val insightBlockOrder: List<String> = emptyList(),
    val hiddenInsightBlocks: List<String> = emptyList(),
    val semesterStartDate: String = "",
    val syncIntervalHours: Int = 6,
    val periodicSyncEnabled: Boolean = true,
    val retentionDays: Int = 3,
    val readwisePageSize: Int = 20,
    val maimemoTodayLimit: Int = 50,
    val usageStatsTopPackages: Int = 8,
    val sleepTimelineStartHour: Int = DAY_BOUNDARY_HOUR,
    val webdavEnabled: Boolean = false,
    val webdavBaseUrl: String = "",
    val webdavUsername: String = "",
    val webdavBasePath: String = Defaults.WebDavBasePath,
    val webdavAutoBackupEnabled: Boolean = false,
    val webdavBackupImages: Boolean = true,
    val webdavBackupRetentionCount: Int = Defaults.WebDavBackupRetentionCount,
)

internal data class WebDavConnectionResult(
    val httpCode: Int,
    val detail: String,
)

private data class WebDavRawResponse(
    val code: Int,
    val bytes: ByteArray,
    val headers: Map<String, String> = emptyMap(),
) {
    val body: String
        get() = bytes.toString(StandardCharsets.UTF_8)

    fun header(name: String): String? {
        return headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }
}

internal data class PreparedWebDavBackup(
    val directoryName: String,
    val manifest: WebDavBackupManifest,
    val jsonFiles: Map<String, String>,
    val imageFiles: Map<String, ByteArray>,
)

internal data class DownloadedWebDavBackup(
    val directoryName: String,
    val manifest: WebDavBackupManifest,
    val journals: List<WebDavJournalEntryBackup>,
    val principles: List<WebDavPrincipleBackup>,
    val principleRules: List<WebDavPrincipleRuleBackup>,
    val detectableRuleConditions: List<WebDavDetectableRuleConditionBackup>,
    val detectableRuleRuntime: List<WebDavDetectableRuleRuntimeBackup>,
    val detectableRuleEvents: List<WebDavDetectableRuleEventBackup>,
    val settings: WebDavRedactedSettings,
    val imageFiles: Map<String, ByteArray>,
)

internal fun AppSettings.toRedactedWebDavSettings(): WebDavRedactedSettings {
    return WebDavRedactedSettings(
        readwiseWindowDays = readwiseWindowDays,
        maimemoWindowDays = maimemoWindowDays,
        maimemoRecordLimit = maimemoRecordLimit,
        maimemoFocusLimit = maimemoFocusLimit,
        maimemoEnrichLimit = maimemoEnrichLimit,
        openAiBaseUrl = openAiBaseUrl,
        openAiModel = openAiModel,
        openAiTimeoutSeconds = openAiTimeoutSeconds,
        openAiPromptTemplate = openAiPromptTemplate,
        openAiPreferStream = openAiPreferStream,
        githubOwner = githubOwner,
        githubRepo = githubRepo,
        githubBranch = githubBranch,
        githubBasePathTemplate = githubBasePathTemplate,
        githubCommitMessageTemplate = githubCommitMessageTemplate,
        telegramChatId = telegramChatId,
        cliproxyBaseUrl = cliproxyBaseUrl,
        cliproxyHealthPath = cliproxyHealthPath,
        cliproxyAuthFilesPath = cliproxyAuthFilesPath,
        insightBlockOrder = insightBlockOrder,
        hiddenInsightBlocks = hiddenInsightBlocks,
        semesterStartDate = semesterStartDate,
        syncIntervalHours = syncIntervalHours,
        periodicSyncEnabled = periodicSyncEnabled,
        retentionDays = retentionDays,
        readwisePageSize = readwisePageSize,
        maimemoTodayLimit = maimemoTodayLimit,
        usageStatsTopPackages = usageStatsTopPackages,
        sleepTimelineStartHour = sleepTimelineStartHour,
        webdavEnabled = webdavEnabled,
        webdavBaseUrl = webdavBaseUrl,
        webdavUsername = webdavUsername,
        webdavBasePath = webdavBasePath,
        webdavAutoBackupEnabled = webdavAutoBackupEnabled,
        webdavBackupImages = webdavBackupImages,
        webdavBackupRetentionCount = webdavBackupRetentionCount,
    )
}

internal fun mergeRestoredSettings(current: AppSettings, restored: WebDavRedactedSettings): AppSettings {
    return current.copy(
        readwiseWindowDays = restored.readwiseWindowDays,
        maimemoWindowDays = restored.maimemoWindowDays,
        maimemoRecordLimit = restored.maimemoRecordLimit,
        maimemoFocusLimit = restored.maimemoFocusLimit,
        maimemoEnrichLimit = restored.maimemoEnrichLimit,
        openAiBaseUrl = restored.openAiBaseUrl,
        openAiModel = restored.openAiModel,
        openAiTimeoutSeconds = restored.openAiTimeoutSeconds,
        openAiPromptTemplate = restored.openAiPromptTemplate,
        openAiPreferStream = restored.openAiPreferStream,
        githubOwner = restored.githubOwner,
        githubRepo = restored.githubRepo,
        githubBranch = restored.githubBranch,
        githubBasePathTemplate = restored.githubBasePathTemplate,
        githubCommitMessageTemplate = restored.githubCommitMessageTemplate,
        telegramChatId = restored.telegramChatId,
        cliproxyBaseUrl = restored.cliproxyBaseUrl,
        cliproxyHealthPath = restored.cliproxyHealthPath,
        cliproxyAuthFilesPath = restored.cliproxyAuthFilesPath,
        insightBlockOrder = restored.insightBlockOrder,
        hiddenInsightBlocks = restored.hiddenInsightBlocks,
        semesterStartDate = restored.semesterStartDate,
        syncIntervalHours = restored.syncIntervalHours,
        periodicSyncEnabled = restored.periodicSyncEnabled,
        retentionDays = restored.retentionDays,
        readwisePageSize = restored.readwisePageSize,
        maimemoTodayLimit = restored.maimemoTodayLimit,
        usageStatsTopPackages = restored.usageStatsTopPackages,
        sleepTimelineStartHour = restored.sleepTimelineStartHour,
        webdavEnabled = restored.webdavEnabled,
        webdavBaseUrl = restored.webdavBaseUrl,
        webdavUsername = restored.webdavUsername,
        webdavBasePath = restored.webdavBasePath,
        webdavAutoBackupEnabled = restored.webdavAutoBackupEnabled,
        webdavBackupImages = restored.webdavBackupImages,
        webdavBackupRetentionCount = restored.webdavBackupRetentionCount,
    )
}

internal fun extractDirectChildCollectionNames(xml: String, collectionUrl: String): List<String> {
    val collectionPath = runCatching { URI(collectionUrl).path.trimEnd('/') }.getOrDefault("").trimEnd('/')
    if (collectionPath.isBlank()) return emptyList()

    return WebDavHrefRegex.findAll(xml)
        .map { decodeXmlText(it.groupValues[1]) }
        .mapNotNull { href ->
            val path = runCatching {
                val decodedHref = URLDecoder.decode(href, StandardCharsets.UTF_8.name())
                URI(decodedHref).path
            }.getOrElse {
                runCatching { URI(collectionUrl).resolve(href).path }.getOrNull()
            }?.trimEnd('/') ?: return@mapNotNull null

            if (path == collectionPath || !path.startsWith("$collectionPath/")) {
                return@mapNotNull null
            }
            val remaining = path.removePrefix("$collectionPath/").trim('/')
            if (remaining.isBlank() || remaining.contains('/')) null else remaining
        }
        .distinct()
        .toList()
}

private fun decodeXmlText(value: String): String {
    return value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}

internal class WebDavRepository(
    private val okHttpClient: OkHttpClient,
) {
    suspend fun testConnection(settings: AppSettings): WebDavConnectionResult {
        val response = request(
            method = "PROPFIND",
            url = normalizeBaseUrl(settings.webdavBaseUrl),
            body = """
                <?xml version="1.0" encoding="utf-8" ?>
                <d:propfind xmlns:d="DAV:">
                    <d:prop><d:displayname /></d:prop>
                </d:propfind>
            """.trimIndent(),
            bodyMediaType = WebDavXmlMediaType,
            headers = authHeaders(settings) + mapOf("Depth" to "0"),
        )
        if (response.code !in setOf(200, 207)) {
            throw IllegalStateException("PROPFIND ${settings.webdavBaseUrl} failed with HTTP ${response.code}: ${response.body.take(200)}")
        }
        return WebDavConnectionResult(
            httpCode = response.code,
            detail = response.header("Server") ?: "连接成功",
        )
    }

    suspend fun listBackupDirectories(settings: AppSettings): List<String> {
        val backupsUrl = buildRemoteUrl(settings, "backups")
        val response = request(
            method = "PROPFIND",
            url = backupsUrl,
            body = """
                <?xml version="1.0" encoding="utf-8" ?>
                <d:propfind xmlns:d="DAV:">
                    <d:prop><d:displayname /></d:prop>
                </d:propfind>
            """.trimIndent(),
            bodyMediaType = WebDavXmlMediaType,
            headers = authHeaders(settings) + mapOf("Depth" to "1"),
        )
        if (response.code == 404) return emptyList()
        if (response.code !in setOf(200, 207)) {
            throw IllegalStateException("列出远端备份失败: HTTP ${response.code} ${response.body.take(200)}")
        }
        return extractDirectChildCollectionNames(response.body, backupsUrl)
            .sortedDescending()
    }

    suspend fun uploadBackup(settings: AppSettings, backup: PreparedWebDavBackup) {
        ensureCollection(settings, emptyList())
        ensureCollection(settings, listOf("backups"))
        ensureCollection(settings, listOf("backups", backup.directoryName))
        if (backup.imageFiles.isNotEmpty()) {
            ensureCollection(settings, listOf("backups", backup.directoryName, "images"))
        }

        backup.jsonFiles.forEach { (name, content) ->
            putText(settings, listOf("backups", backup.directoryName, name), content)
        }
        backup.imageFiles.forEach { (name, bytes) ->
            putBytes(settings, listOf("backups", backup.directoryName, "images", name), bytes)
        }
    }

    suspend fun deleteBackup(settings: AppSettings, directoryName: String) {
        val response = request(
            method = "DELETE",
            url = buildRemoteUrl(settings, "backups", directoryName),
            headers = authHeaders(settings),
        )
        if (response.code !in setOf(200, 204, 207, 404)) {
            throw IllegalStateException("删除旧备份失败: HTTP ${response.code} ${response.body.take(200)}")
        }
    }

    suspend fun downloadText(settings: AppSettings, directoryName: String, fileName: String): String {
        val response = request(
            method = "GET",
            url = buildRemoteUrl(settings, "backups", directoryName, fileName),
            headers = authHeaders(settings),
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("下载 $fileName 失败: HTTP ${response.code} ${response.body.take(200)}")
        }
        return response.body
    }

    suspend fun downloadBytes(settings: AppSettings, directoryName: String, relativePath: List<String>): ByteArray {
        val response = request(
            method = "GET",
            url = buildRemoteUrl(settings, "backups", directoryName, *relativePath.toTypedArray()),
            headers = authHeaders(settings),
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("下载 ${relativePath.joinToString("/")} 失败: HTTP ${response.code} ${response.body.take(200)}")
        }
        return response.bytes
    }

    private suspend fun ensureCollection(settings: AppSettings, pathSegments: List<String>) {
        val response = request(
            method = "MKCOL",
            url = buildRemoteUrl(settings, *pathSegments.toTypedArray()),
            headers = authHeaders(settings),
        )
        if (response.code !in setOf(201, 301, 405)) {
            throw IllegalStateException("创建 WebDAV 目录失败: HTTP ${response.code} ${response.body.take(200)}")
        }
    }

    private suspend fun putText(settings: AppSettings, pathSegments: List<String>, content: String) {
        val response = request(
            method = "PUT",
            url = buildRemoteUrl(settings, *pathSegments.toTypedArray()),
            body = content,
            bodyMediaType = WebDavJsonMediaType,
            headers = authHeaders(settings),
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("上传 ${pathSegments.last()} 失败: HTTP ${response.code} ${response.body.take(200)}")
        }
    }

    private suspend fun putBytes(settings: AppSettings, pathSegments: List<String>, bytes: ByteArray) {
        val response = request(
            method = "PUT",
            url = buildRemoteUrl(settings, *pathSegments.toTypedArray()),
            bodyBytes = bytes,
            bodyMediaType = WebDavOctetStreamMediaType,
            headers = authHeaders(settings),
        )
        if (response.code !in 200..299) {
            throw IllegalStateException("上传 ${pathSegments.last()} 失败: HTTP ${response.code} ${response.body.take(200)}")
        }
    }

    private suspend fun request(
        method: String,
        url: String,
        body: String? = null,
        bodyBytes: ByteArray? = null,
        bodyMediaType: okhttp3.MediaType? = null,
        headers: Map<String, String> = emptyMap(),
    ): WebDavRawResponse = withContext(Dispatchers.IO) {
        val requestBody = when {
            bodyBytes != null -> bodyBytes.toRequestBody(bodyMediaType ?: WebDavOctetStreamMediaType)
            body != null -> body.toRequestBody(bodyMediaType ?: WebDavJsonMediaType)
            else -> null
        }
        val requestBuilder = Request.Builder()
            .url(url)
            .method(method, requestBody)
        headers.forEach { (key, value) ->
            if (value.isNotBlank()) {
                requestBuilder.addHeader(key, value)
            }
        }
        okHttpClient.newBuilder()
            .connectTimeout(WebDavTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .readTimeout(WebDavTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .writeTimeout(WebDavTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .callTimeout(WebDavTimeoutSeconds.toLong(), TimeUnit.SECONDS)
            .build()
            .newCall(requestBuilder.build())
            .execute()
            .use { response ->
                WebDavRawResponse(
                    code = response.code,
                    bytes = response.body?.bytes() ?: ByteArray(0),
                    headers = response.headers.toMultimap().mapValues { (_, values) -> values.joinToString(",") },
                )
            }
    }

    private fun authHeaders(settings: AppSettings): Map<String, String> {
        if (settings.webdavUsername.isBlank() && settings.webdavPassword.isBlank()) return emptyMap()
        val token = Base64.getEncoder()
            .encodeToString("${settings.webdavUsername}:${settings.webdavPassword}".toByteArray(StandardCharsets.UTF_8))
        return mapOf("Authorization" to "Basic $token")
    }

    private fun buildRemoteUrl(settings: AppSettings, vararg extraSegments: String): String {
        val allSegments = settings.webdavBasePath
            .split('/')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .plus(extraSegments.toList())
            .filter { it.isNotBlank() }
        return normalizeBaseUrl(settings.webdavBaseUrl) + allSegments.joinToString("/") { encodePathSegment(it) }
    }

    private fun normalizeBaseUrl(value: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotBlank()) { "WebDAV Base URL 不能为空" }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    private fun encodePathSegment(segment: String): String {
        return java.net.URLEncoder.encode(segment, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }
}

internal class WebDavBackupManager(
    private val json: Json,
    private val database: HubDatabase,
    private val settingsStore: SecureSettingsStore,
    private val journalStore: JournalStore,
    private val principleStore: PrincipleStore,
    private val principleRuleStore: PrincipleRuleStore,
    private val detectableRuleConditionStore: DetectableRuleConditionStore,
    private val detectableRuleRuntimeStore: DetectableRuleRuntimeStore,
    private val detectableRuleEventStore: DetectableRuleEventStore,
    private val imageStorage: ImageStorage,
    private val webDavRepository: WebDavRepository,
) {
    suspend fun testConnection(settings: AppSettings): WebDavConnectionResult {
        return webDavRepository.testConnection(settings)
    }

    suspend fun listRecentBackups(settings: AppSettings, limit: Int = 5): List<String> {
        return webDavRepository.listBackupDirectories(settings).take(limit)
    }

    suspend fun backupNow(settings: AppSettings): String {
        val prepared = prepareBackup(settings)
        webDavRepository.uploadBackup(settings, prepared)
        trimRemoteBackups(settings)
        return buildString {
            append("WebDAV 备份完成：")
            append(prepared.directoryName)
            append("（")
            append(prepared.manifest.counts.journalEntries)
            append(" 篇日记 / ")
            append(prepared.manifest.counts.principles)
            append(" 条原则")
            if (prepared.manifest.includesImages) {
                append(" / ")
                append(prepared.imageFiles.size)
                append(" 张图片")
            }
            append("）")
        }
    }

    suspend fun restoreLatestBackup(settings: AppSettings): String {
        val recent = webDavRepository.listBackupDirectories(settings)
        val latest = recent.firstOrNull() ?: throw IllegalStateException("远端还没有可恢复备份")
        val downloaded = downloadBackup(settings, latest)
        restoreDownloadedBackup(downloaded)
        return "已从 $latest 恢复 ${downloaded.manifest.counts.journalEntries} 篇日记 / ${downloaded.manifest.counts.principles} 条原则"
    }

    private suspend fun prepareBackup(settings: AppSettings): PreparedWebDavBackup {
        val journals = journalStore.observeAll().first()
        val principles = principleStore.observeAll().first()
        val principleRules = principleRuleStore.observeAll().first()
        val detectableConditions = detectableRuleConditionStore.observeAll().first()
        val detectableRuntime = detectableRuleRuntimeStore.observeAll().first()
        val detectableEvents = detectableRuleEventStore.getRange(0L, Long.MAX_VALUE)

        val imageFiles = if (settings.webdavBackupImages) {
            journals.mapNotNull { entry ->
                entry.imageUri
                    ?.takeIf { it.startsWith("/") }
                    ?.let { path ->
                        val file = java.io.File(path)
                        if (file.exists()) file.name to file.readBytes() else null
                    }
            }.toMap()
        } else {
            emptyMap()
        }

        val journalBackups = journals.map { entry ->
            val managedImageFileName = entry.imageUri
                ?.takeIf { it.startsWith("/") }
                ?.let { java.io.File(it).name }
                ?.takeIf { settings.webdavBackupImages && it in imageFiles }

            WebDavJournalEntryBackup(
                dateKey = entry.dateKey,
                mood = entry.mood,
                text = entry.text,
                managedImageFileName = managedImageFileName,
                externalImageUri = entry.imageUri?.takeIf { !it.startsWith("/") },
                smallJoy = entry.smallJoy,
                thoughts = entry.thoughts,
                createdAtEpochMs = entry.createdAtEpochMs,
                updatedAtEpochMs = entry.updatedAtEpochMs,
            )
        }
        val principleBackups = principles.map {
            WebDavPrincipleBackup(
                id = it.id,
                category = it.category,
                content = it.content,
                isActive = it.isActive,
                createdAtEpochMs = it.createdAtEpochMs,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }
        val principleRuleBackups = principleRules.map {
            WebDavPrincipleRuleBackup(
                id = it.id,
                principleId = it.principleId,
                kind = it.kind,
                title = it.title,
                note = it.note,
                sortOrder = it.sortOrder,
                isActive = it.isActive,
                createdAtEpochMs = it.createdAtEpochMs,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }
        val detectableConditionBackups = detectableConditions.map {
            WebDavDetectableRuleConditionBackup(
                id = it.id,
                principleRuleId = it.principleRuleId,
                targetPackageName = it.targetPackageName,
                conditionType = it.conditionType,
                thresholdMs = it.thresholdMs,
                thresholdLaunchCount = it.thresholdLaunchCount,
                windowStartMinuteOfDay = it.windowStartMinuteOfDay,
                windowEndMinuteOfDay = it.windowEndMinuteOfDay,
                actionType = it.actionType,
                cooldownMinutes = it.cooldownMinutes,
                isEnabled = it.isEnabled,
                createdAtEpochMs = it.createdAtEpochMs,
                updatedAtEpochMs = it.updatedAtEpochMs,
            )
        }
        val detectableRuntimeBackups = detectableRuntime.map {
            WebDavDetectableRuleRuntimeBackup(
                conditionId = it.conditionId,
                currentStatus = it.currentStatus,
                currentDateKey = it.currentDateKey,
                currentObservedMs = it.currentObservedMs,
                currentObservedLaunchCount = it.currentObservedLaunchCount,
                currentMessage = it.currentMessage,
                lastEvaluatedAtEpochMs = it.lastEvaluatedAtEpochMs,
                lastTriggeredAtEpochMs = it.lastTriggeredAtEpochMs,
                lastNotifiedAtEpochMs = it.lastNotifiedAtEpochMs,
            )
        }
        val detectableEventBackups = detectableEvents.map {
            WebDavDetectableRuleEventBackup(
                id = it.id,
                principleRuleId = it.principleRuleId,
                conditionId = it.conditionId,
                status = it.status,
                triggerSource = it.triggerSource,
                packageName = it.packageName,
                dateKey = it.dateKey,
                windowStartEpochMs = it.windowStartEpochMs,
                windowEndEpochMs = it.windowEndEpochMs,
                observedMs = it.observedMs,
                observedLaunchCount = it.observedLaunchCount,
                thresholdMs = it.thresholdMs,
                thresholdLaunchCount = it.thresholdLaunchCount,
                message = it.message,
                dedupeKey = it.dedupeKey,
                createdAtEpochMs = it.createdAtEpochMs,
            )
        }

        val manifest = WebDavBackupManifest(
            appVersion = BuildConfig.VERSION_NAME,
            schemaVersion = WebDavBackupSchemaVersion,
            exportedAt = ZonedDateTime.now(AppZoneId).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            includesImages = settings.webdavBackupImages,
            counts = WebDavBackupCounts(
                journalEntries = journalBackups.size,
                principles = principleBackups.size,
                principleRules = principleRuleBackups.size,
                detectableRuleConditions = detectableConditionBackups.size,
                detectableRuleRuntime = detectableRuntimeBackups.size,
                detectableRuleEvents = detectableEventBackups.size,
            ),
        )

        val backupDirectory = WebDavBackupDirFormatter.format(ZonedDateTime.now(AppZoneId)).replace(":", "-")
        return PreparedWebDavBackup(
            directoryName = backupDirectory,
            manifest = manifest,
            jsonFiles = mapOf(
                "manifest.json" to json.encodeToString(manifest),
                "journal_entries.json" to json.encodeToString(journalBackups),
                "principles.json" to json.encodeToString(principleBackups),
                "principle_rules.json" to json.encodeToString(principleRuleBackups),
                "detectable_rule_conditions.json" to json.encodeToString(detectableConditionBackups),
                "detectable_rule_runtime.json" to json.encodeToString(detectableRuntimeBackups),
                "detectable_rule_events.json" to json.encodeToString(detectableEventBackups),
                "settings_redacted.json" to json.encodeToString(settings.toRedactedWebDavSettings()),
            ),
            imageFiles = imageFiles,
        )
    }

    private suspend fun trimRemoteBackups(settings: AppSettings) {
        val keep = settings.webdavBackupRetentionCount.coerceIn(1, 90)
        val recent = webDavRepository.listBackupDirectories(settings)
        recent.drop(keep).forEach { old ->
            webDavRepository.deleteBackup(settings, old)
        }
    }

    private suspend fun downloadBackup(settings: AppSettings, directoryName: String): DownloadedWebDavBackup {
        val manifest = json.decodeFromString<WebDavBackupManifest>(
            webDavRepository.downloadText(settings, directoryName, "manifest.json"),
        )
        require(manifest.schemaVersion <= WebDavBackupSchemaVersion) {
            "备份 schemaVersion=${manifest.schemaVersion} 高于当前应用支持的 $WebDavBackupSchemaVersion"
        }
        val journals = json.decodeFromString<List<WebDavJournalEntryBackup>>(
            webDavRepository.downloadText(settings, directoryName, "journal_entries.json"),
        )
        val principles = json.decodeFromString<List<WebDavPrincipleBackup>>(
            webDavRepository.downloadText(settings, directoryName, "principles.json"),
        )
        val principleRules = json.decodeFromString<List<WebDavPrincipleRuleBackup>>(
            webDavRepository.downloadText(settings, directoryName, "principle_rules.json"),
        )
        val detectableConditions = json.decodeFromString<List<WebDavDetectableRuleConditionBackup>>(
            webDavRepository.downloadText(settings, directoryName, "detectable_rule_conditions.json"),
        )
        val detectableRuntime = json.decodeFromString<List<WebDavDetectableRuleRuntimeBackup>>(
            webDavRepository.downloadText(settings, directoryName, "detectable_rule_runtime.json"),
        )
        val detectableEvents = json.decodeFromString<List<WebDavDetectableRuleEventBackup>>(
            webDavRepository.downloadText(settings, directoryName, "detectable_rule_events.json"),
        )
        val redactedSettings = json.decodeFromString<WebDavRedactedSettings>(
            webDavRepository.downloadText(settings, directoryName, "settings_redacted.json"),
        )
        val imageFiles = if (manifest.includesImages) {
            journals.mapNotNull { backup ->
                backup.managedImageFileName?.let { fileName ->
                    fileName to webDavRepository.downloadBytes(settings, directoryName, listOf("images", fileName))
                }
            }.toMap()
        } else {
            emptyMap()
        }

        return DownloadedWebDavBackup(
            directoryName = directoryName,
            manifest = manifest,
            journals = journals,
            principles = principles,
            principleRules = principleRules,
            detectableRuleConditions = detectableConditions,
            detectableRuleRuntime = detectableRuntime,
            detectableRuleEvents = detectableEvents,
            settings = redactedSettings,
            imageFiles = imageFiles,
        )
    }

    private suspend fun restoreDownloadedBackup(downloaded: DownloadedWebDavBackup) {
        val restoredImagePaths = mutableMapOf<String, String>()
        downloaded.imageFiles.forEach { (fileName, bytes) ->
            restoredImagePaths[fileName] = imageStorage.restoreImage(fileName, bytes)
        }

        val mergedSettings = mergeRestoredSettings(settingsStore.current(), downloaded.settings)

        database.withTransaction {
            database.detectableRuleEventDao().clearAll()
            database.detectableRuleRuntimeDao().clearAll()
            database.detectableRuleConditionDao().clearAll()
            database.principleRuleDao().clearAll()
            database.principleDao().clearAll()
            database.journalDao().clearAll()

            downloaded.principles.forEach { backup ->
                database.principleDao().upsert(
                    PrincipleEntity(
                        id = backup.id,
                        category = backup.category,
                        content = backup.content,
                        isActive = backup.isActive,
                        createdAtEpochMs = backup.createdAtEpochMs,
                        updatedAtEpochMs = backup.updatedAtEpochMs,
                    ),
                )
            }
            downloaded.principleRules.forEach { backup ->
                database.principleRuleDao().upsert(
                    PrincipleRuleEntity(
                        id = backup.id,
                        principleId = backup.principleId,
                        kind = backup.kind,
                        title = backup.title,
                        note = backup.note,
                        sortOrder = backup.sortOrder,
                        isActive = backup.isActive,
                        createdAtEpochMs = backup.createdAtEpochMs,
                        updatedAtEpochMs = backup.updatedAtEpochMs,
                    ),
                )
            }
            downloaded.detectableRuleConditions.forEach { backup ->
                database.detectableRuleConditionDao().upsert(
                    DetectableRuleConditionEntity(
                        id = backup.id,
                        principleRuleId = backup.principleRuleId,
                        targetPackageName = backup.targetPackageName,
                        conditionType = backup.conditionType,
                        thresholdMs = backup.thresholdMs,
                        thresholdLaunchCount = backup.thresholdLaunchCount,
                        windowStartMinuteOfDay = backup.windowStartMinuteOfDay,
                        windowEndMinuteOfDay = backup.windowEndMinuteOfDay,
                        actionType = backup.actionType,
                        cooldownMinutes = backup.cooldownMinutes,
                        isEnabled = backup.isEnabled,
                        createdAtEpochMs = backup.createdAtEpochMs,
                        updatedAtEpochMs = backup.updatedAtEpochMs,
                    ),
                )
            }
            downloaded.detectableRuleRuntime.forEach { backup ->
                database.detectableRuleRuntimeDao().upsert(
                    DetectableRuleRuntimeEntity(
                        conditionId = backup.conditionId,
                        currentStatus = backup.currentStatus,
                        currentDateKey = backup.currentDateKey,
                        currentObservedMs = backup.currentObservedMs,
                        currentObservedLaunchCount = backup.currentObservedLaunchCount,
                        currentMessage = backup.currentMessage,
                        lastEvaluatedAtEpochMs = backup.lastEvaluatedAtEpochMs,
                        lastTriggeredAtEpochMs = backup.lastTriggeredAtEpochMs,
                        lastNotifiedAtEpochMs = backup.lastNotifiedAtEpochMs,
                    ),
                )
            }
            downloaded.detectableRuleEvents.forEach { backup ->
                database.detectableRuleEventDao().insert(
                    DetectableRuleEventEntity(
                        id = backup.id,
                        principleRuleId = backup.principleRuleId,
                        conditionId = backup.conditionId,
                        status = backup.status,
                        triggerSource = backup.triggerSource,
                        packageName = backup.packageName,
                        dateKey = backup.dateKey,
                        windowStartEpochMs = backup.windowStartEpochMs,
                        windowEndEpochMs = backup.windowEndEpochMs,
                        observedMs = backup.observedMs,
                        observedLaunchCount = backup.observedLaunchCount,
                        thresholdMs = backup.thresholdMs,
                        thresholdLaunchCount = backup.thresholdLaunchCount,
                        message = backup.message,
                        dedupeKey = backup.dedupeKey,
                        createdAtEpochMs = backup.createdAtEpochMs,
                    ),
                )
            }
            downloaded.journals.forEach { backup ->
                database.journalDao().upsert(
                    JournalEntryEntity(
                        dateKey = backup.dateKey,
                        mood = backup.mood,
                        text = backup.text,
                        imageUri = backup.managedImageFileName?.let { restoredImagePaths[it] } ?: backup.externalImageUri,
                        smallJoy = backup.smallJoy,
                        thoughts = backup.thoughts,
                        createdAtEpochMs = backup.createdAtEpochMs,
                        updatedAtEpochMs = backup.updatedAtEpochMs,
                    ),
                )
            }
        }

        settingsStore.save(mergedSettings)
        imageStorage.deleteManagedImagesExcept(restoredImagePaths.keys)
    }
}
