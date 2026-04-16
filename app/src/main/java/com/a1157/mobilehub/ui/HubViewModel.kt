package com.a1157.mobilehub.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.a1157.mobilehub.HubApplication
import com.a1157.mobilehub.core.AiConnectivityResult
import com.a1157.mobilehub.core.AiStreamPreview
import com.a1157.mobilehub.core.AppSettings
import com.a1157.mobilehub.core.BilibiliSnapshot
import com.a1157.mobilehub.core.GithubProbeResult
import com.a1157.mobilehub.core.HubModule
import com.a1157.mobilehub.core.JournalEntryEntity
import com.a1157.mobilehub.core.JournalMoodSummary
import com.a1157.mobilehub.core.PrincipleEntity
import com.a1157.mobilehub.core.ScreenEvent
import com.a1157.mobilehub.core.SyncLogRecord
import com.a1157.mobilehub.core.SyncSnapshot
import com.a1157.mobilehub.core.SyncTrigger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ModuleUiStatus(
    val running: Boolean = false,
    val lastMessage: String? = null,
    val lastFinishedAtEpochMs: Long? = null,
    val lastSuccess: Boolean? = null,
    val marksSummaryStale: Boolean = false,
)

data class HubUiState(
    val settings: AppSettings = AppSettings(),
    val latestSnapshot: SyncSnapshot? = null,
    val recentSnapshots: List<SyncSnapshot> = emptyList(),
    val logs: List<SyncLogRecord> = emptyList(),
    val syncing: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val statusMessage: String? = null,
    val syncStage: String? = null,
    val aiPreview: AiStreamPreview = AiStreamPreview(),
    val aiTestResult: AiConnectivityResult? = null,
    val githubTestResult: GithubProbeResult? = null,
    val testingAi: Boolean = false,
    val testingGithub: Boolean = false,
    val moduleStatuses: Map<HubModule, ModuleUiStatus> = emptyMap(),
    val todayScreenEvents: List<ScreenEvent> = emptyList(),
    // Journal
    val recentJournalEntries: List<JournalEntryEntity> = emptyList(),
    val monthMoods: List<JournalMoodSummary> = emptyList(),
    val journalCount: Int = 0,
    // Principles
    val principles: List<PrincipleEntity> = emptyList(),
    // Bilibili
    val bilibiliSnapshot: BilibiliSnapshot? = null,
) {
    fun moduleStatus(module: HubModule): ModuleUiStatus {
        return moduleStatuses[module] ?: ModuleUiStatus()
    }
}

private data class SyncUiState(
    val syncing: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val statusMessage: String? = null,
    val syncStage: String? = null,
    val aiPreview: AiStreamPreview = AiStreamPreview(),
    val moduleStatuses: Map<HubModule, ModuleUiStatus> = emptyMap(),
)

private data class TestUiState(
    val aiTestResult: AiConnectivityResult? = null,
    val githubTestResult: GithubProbeResult? = null,
    val testingAi: Boolean = false,
    val testingGithub: Boolean = false,
)

class HubViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as HubApplication).container

    private val syncState = MutableStateFlow(SyncUiState(
        usageAccessGranted = container.usageStatsRepository.hasUsageAccess(),
    ))
    private val testState = MutableStateFlow(TestUiState())
    private val bilibiliState = MutableStateFlow<BilibiliSnapshot?>(null)
    private val todayScreenEventsState = MutableStateFlow<List<ScreenEvent>>(emptyList())

    private data class DataStoreState(
        val settings: AppSettings = AppSettings(),
        val latestSnapshot: SyncSnapshot? = null,
        val recentSnapshots: List<SyncSnapshot> = emptyList(),
        val logs: List<SyncLogRecord> = emptyList(),
        val recentJournal: List<JournalEntryEntity> = emptyList(),
        val monthMoods: List<JournalMoodSummary> = emptyList(),
        val journalCount: Int = 0,
        val principles: List<PrincipleEntity> = emptyList(),
    )

    // Query a full year of mood data so calendar can browse any month
    private fun moodQueryRange(): Pair<String, String> {
        val now = java.time.LocalDate.now()
        val start = now.minusYears(1).withDayOfMonth(1).toString()
        val end = now.withDayOfMonth(now.lengthOfMonth()).toString()
        return start to end
    }

    private val monthRange = moodQueryRange()
    private val monthStart get() = monthRange.first
    private val monthEnd get() = monthRange.second

    init {
        viewModelScope.launch {
            migrateGoalsFromSettings()
        }
        refreshTodayScreenEvents()
    }

    private val dataStoreState = combine(
        combine(
            container.settingsStore.settingsFlow,
            container.snapshotStore.observeLatestSnapshot(),
            container.snapshotStore.observeRecentSnapshots(7),
            container.snapshotStore.observeRecentLogs(),
        ) { settings, latest, recent, logs -> arrayOf<Any?>(settings, latest, recent, logs) },
        combine(
            container.journalStore.observeRecent(30),
            container.journalStore.observeMoodRange(monthStart, monthEnd),
            container.journalStore.observeCount(),
            container.principleStore.observeAll(),
        ) { journal, moods, count, principles -> arrayOf<Any?>(journal, moods, count, principles) },
    ) { sync, extra ->
        @Suppress("UNCHECKED_CAST")
        DataStoreState(
            settings = sync[0] as AppSettings,
            latestSnapshot = sync[1] as SyncSnapshot?,
            recentSnapshots = sync[2] as List<SyncSnapshot>,
            logs = sync[3] as List<SyncLogRecord>,
            recentJournal = extra[0] as List<JournalEntryEntity>,
            monthMoods = extra[1] as List<JournalMoodSummary>,
            journalCount = extra[2] as Int,
            principles = extra[3] as List<PrincipleEntity>,
        )
    }

    val uiState = combine(
        dataStoreState,
        syncState,
        testState,
        bilibiliState,
        todayScreenEventsState,
    ) { data, sync, test, bilibili, screenEvents ->
        HubUiState(
            settings = data.settings,
            latestSnapshot = data.latestSnapshot,
            recentSnapshots = data.recentSnapshots,
            logs = data.logs,
            syncing = sync.syncing,
            usageAccessGranted = sync.usageAccessGranted,
            statusMessage = sync.statusMessage,
            syncStage = sync.syncStage,
            aiPreview = sync.aiPreview,
            aiTestResult = test.aiTestResult,
            githubTestResult = test.githubTestResult,
            testingAi = test.testingAi,
            testingGithub = test.testingGithub,
            moduleStatuses = sync.moduleStatuses,
            todayScreenEvents = screenEvents,
            recentJournalEntries = data.recentJournal,
            monthMoods = data.monthMoods,
            journalCount = data.journalCount,
            principles = data.principles,
            bilibiliSnapshot = bilibili,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HubUiState(),
    )

    fun saveSettings(settings: AppSettings) {
        viewModelScope.launch {
            container.settingsStore.save(settings)
            container.syncScheduler.schedule(settings)
            syncState.update { it.copy(statusMessage = "配置已保存") }
        }
    }

    fun syncNow() {
        if (syncState.value.syncing) return
        viewModelScope.launch {
            syncState.update {
                it.copy(
                    syncing = true,
                    statusMessage = "正在同步...",
                    syncStage = "准备中",
                    aiPreview = AiStreamPreview(status = "waiting"),
                )
            }
            val result = runCatching {
                container.syncCoordinator.runSync(
                    trigger = SyncTrigger.MANUAL,
                    onStage = { stage ->
                        syncState.update { it.copy(syncStage = stage, statusMessage = stage) }
                    },
                    onAiPreview = { preview ->
                        syncState.update { it.copy(aiPreview = preview) }
                    },
                )
            }.getOrElse {
                syncState.update {
                    it.copy(
                        statusMessage = "同步失败: ${it.statusMessage}",
                        syncStage = null,
                        syncing = false,
                    )
                }
                return@launch
            }
            refreshTodayScreenEvents()
            syncState.update {
                it.copy(
                    statusMessage = result.errorMessage ?: "同步完成",
                    syncStage = null,
                    syncing = false,
                )
            }
        }
    }

    fun refreshModule(module: HubModule) {
        if (syncState.value.syncing || moduleStatus(module).running) return
        viewModelScope.launch {
            updateModuleStatus(module) {
                copy(
                    running = true,
                    lastMessage = "执行中",
                )
            }
            syncState.update { it.copy(statusMessage = "正在执行 ${module.label()}") }
            if (module == HubModule.AI) {
                syncState.update { it.copy(aiPreview = AiStreamPreview(status = "waiting")) }
            }
            val result = runCatching {
                container.syncCoordinator.refreshModule(
                    module = module,
                    onStage = { stage ->
                        syncState.update { it.copy(syncStage = stage, statusMessage = stage) }
                    },
                    onAiPreview = { preview ->
                        syncState.update { it.copy(aiPreview = preview) }
                    },
                )
            }.getOrElse {
                val message = it.message ?: "${module.label()} 执行失败"
                updateModuleStatus(module) {
                    copy(
                        running = false,
                        lastMessage = message,
                        lastFinishedAtEpochMs = System.currentTimeMillis(),
                        lastSuccess = false,
                        marksSummaryStale = false,
                    )
                }
                syncState.update { it.copy(statusMessage = message, syncStage = null) }
                return@launch
            }

            val message = result.errorMessage ?: "${module.label()} 已更新"
            if (module == HubModule.USAGE) {
                refreshTodayScreenEvents()
            }
            updateModuleStatus(module) {
                copy(
                    running = false,
                    lastMessage = message,
                    lastFinishedAtEpochMs = System.currentTimeMillis(),
                    lastSuccess = result.errorMessage == null,
                    marksSummaryStale = result.summaryStale,
                )
            }
            syncState.update { it.copy(statusMessage = message, syncStage = null) }
        }
    }

    fun testAiConnection(settings: AppSettings) {
        if (testState.value.testingAi) return
        viewModelScope.launch {
            testState.update { it.copy(testingAi = true) }
            syncState.update { it.copy(statusMessage = "正在测试 AI 连通性...") }
            val result = runCatching {
                container.syncCoordinator.testAiConnection(settings)
            }.getOrElse {
                AiConnectivityResult(
                    success = false,
                    resolvedUrl = settings.openAiBaseUrl,
                    model = settings.openAiModel,
                    latencyMs = 0,
                    detail = it.message ?: "AI 连通性测试失败",
                )
            }
            testState.update { it.copy(aiTestResult = result, testingAi = false) }
            syncState.update { it.copy(statusMessage = result.detail) }
        }
    }

    fun testGithubConnection(settings: AppSettings) {
        if (testState.value.testingGithub) return
        viewModelScope.launch {
            testState.update { it.copy(testingGithub = true) }
            syncState.update { it.copy(statusMessage = "正在测试 GitHub 权限...") }
            val result = runCatching {
                container.syncCoordinator.testGithubConnection(settings)
            }.getOrElse {
                GithubProbeResult(
                    success = false,
                    owner = settings.githubOwner,
                    repo = settings.githubRepo,
                    branch = settings.githubBranch,
                    targetPath = "",
                    detail = it.message ?: "GitHub 测试失败",
                )
            }
            testState.update { it.copy(githubTestResult = result, testingGithub = false) }
            syncState.update { it.copy(statusMessage = result.detail) }
        }
    }

    fun refreshUsageAccess() {
        syncState.update {
            it.copy(usageAccessGranted = container.usageStatsRepository.hasUsageAccess())
        }
    }

    fun createUsageSettingsIntent(): Intent {
        return container.usageStatsRepository.createUsageSettingsIntent()
    }

    private suspend fun migrateGoalsFromSettings() {
        val settings = container.settingsStore.current()
        val legacyGoals = listOf(
            settings.shortTermGoal.trim().takeIf { it.isNotBlank() }?.let { "短期目标: $it" },
            settings.midTermGoal.trim().takeIf { it.isNotBlank() }?.let { "中期目标: $it" },
            settings.longTermGoal.trim().takeIf { it.isNotBlank() }?.let { "长期目标: $it" },
        ).filterNotNull()

        if (legacyGoals.isEmpty()) return

        val existingGoals = container.principleStore.getByCategory("goal")
            .map { it.content.trim() }
            .toSet()

        legacyGoals
            .filterNot { it in existingGoals }
            .forEach { container.principleStore.add("goal", it) }

        container.settingsStore.save(
            settings.copy(
                shortTermGoal = "",
                midTermGoal = "",
                longTermGoal = "",
            ),
        )
        syncState.update { it.copy(statusMessage = "已将旧目标迁移到原则页") }
    }

    // ── Journal ─────────────────────────────────────────────────────────────────

    fun saveJournalEntry(
        dateKey: String,
        mood: Int,
        text: String,
        imageUri: String?,
        smallJoy: String,
        thoughts: String,
    ) {
        viewModelScope.launch {
            val existing = container.journalStore.getByDate(dateKey)
            val previousImage = existing?.imageUri

            // If it's a new content:// URI, copy into internal storage (best-effort).
            val finalImage = if (imageUri != null && imageUri.startsWith("content://")) {
                runCatching {
                    container.imageStorage.saveImage(android.net.Uri.parse(imageUri))
                }.getOrElse {
                    // Degrade gracefully: keep original URI if copy fails.
                    imageUri
                }
            } else {
                imageUri
            }

            // Cleanup: delete previous managed file only when the new image is successfully stored internally,
            // or when user removes the image. Avoid deleting when we fall back to a transient content:// URI.
            val shouldDeletePreviousManaged = previousImage != null &&
                previousImage != finalImage &&
                (finalImage == null || finalImage.startsWith("/"))
            if (shouldDeletePreviousManaged) {
                container.imageStorage.deleteImage(previousImage!!)
            }

            container.journalStore.save(dateKey, mood, text, finalImage, smallJoy, thoughts)
        }
    }

    /**
     * Export all journal entries as a Markdown string.
     */
    suspend fun exportJournalMarkdown(): String {
        val moodLabels = listOf("", "😠 很差", "😔 低落", "😐 一般", "😊 不错", "🤩 很好")
        val entries = container.journalStore.observeRecent(9999).first()
        return buildString {
            appendLine("# Life Hub Journal Export")
            appendLine()
            appendLine("> 导出时间: ${java.time.LocalDateTime.now()}")
            appendLine()
            entries.sortedBy { it.dateKey }.forEach { entry ->
                appendLine("## ${entry.dateKey}")
                appendLine()
                if (entry.mood in 1..5) {
                    appendLine("- 心情: ${moodLabels[entry.mood]}")
                }
                if (entry.smallJoy.isNotBlank()) {
                    appendLine("- 小确幸: ${entry.smallJoy}")
                }
                if (entry.imageUri != null) {
                    val imageRef = if (entry.imageUri.startsWith("/")) {
                        java.io.File(entry.imageUri).name
                    } else {
                        entry.imageUri
                    }
                    appendLine("- 图片: ![图片]($imageRef)")
                }
                if (entry.text.isNotBlank()) {
                    appendLine()
                    appendLine(entry.text)
                } else {
                    appendLine()
                    appendLine("_这一天没有正文内容。_")
                }
                if (entry.thoughts.isNotBlank()) {
                    appendLine()
                    appendLine("### 今日想法")
                    appendLine(entry.thoughts)
                }
                appendLine()
                appendLine("---")
                appendLine()
            }
        }
    }

    // ── Principles ──────────────────────────────────────────────────────────────

    fun addPrinciple(category: String, content: String) {
        viewModelScope.launch {
            container.principleStore.add(category, content)
        }
    }

    fun updatePrinciple(id: Long, content: String) {
        viewModelScope.launch {
            container.principleStore.update(id, content)
        }
    }

    fun deletePrinciple(id: Long) {
        viewModelScope.launch {
            container.principleStore.delete(id)
        }
    }

    fun togglePrinciple(id: Long) {
        viewModelScope.launch {
            container.principleStore.toggleActive(id)
        }
    }

    // ── Bilibili ────────────────────────────────────────────────────────────────

    fun refreshBilibili() {
        viewModelScope.launch {
            val settings = container.settingsStore.current()
            if (settings.bilibiliSessdata.isBlank()) return@launch
            val today = java.time.LocalDate.now()
            val startDate = today.minusDays(6).toString()
            val endDate = today.toString()
            val result = runCatching {
                container.bilibiliRepo.fetchHistory(settings.bilibiliSessdata, startDate, endDate)
            }.getOrElse {
                BilibiliSnapshot(lastUpdated = endDate)
            }
            bilibiliState.value = result
        }
    }

    private fun moduleStatus(module: HubModule): ModuleUiStatus {
        return syncState.value.moduleStatuses[module] ?: ModuleUiStatus()
    }

    private fun updateModuleStatus(
        module: HubModule,
        transform: ModuleUiStatus.() -> ModuleUiStatus,
    ) {
        syncState.update { state ->
            val current = state.moduleStatuses[module] ?: ModuleUiStatus()
            state.copy(moduleStatuses = state.moduleStatuses + (module to current.transform()))
        }
    }

    fun refreshTodayScreenEvents() {
        viewModelScope.launch {
            val now = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))
            val startMs = now.toLocalDate().minusDays(1).atTime(12, 0)
                .atZone(now.zone)
                .toInstant()
                .toEpochMilli()
            val endMs = System.currentTimeMillis()
            todayScreenEventsState.value = runCatching {
                container.usageStatsRepository.queryScreenEvents(startMs, endMs)
            }.getOrDefault(emptyList())
        }
    }
}

internal fun HubModule.label(): String {
    return when (this) {
        HubModule.USAGE -> "用机数据"
        HubModule.READWISE -> "Readwise"
        HubModule.MAIMEMO -> "墨墨"
        HubModule.CLIPROXY -> "CLIProxy"
        HubModule.AI -> "AI 总结"
        HubModule.TELEGRAM -> "Telegram"
        HubModule.GITHUB -> "GitHub"
    }
}
