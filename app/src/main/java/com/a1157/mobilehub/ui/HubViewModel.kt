package com.a1157.mobilehub.ui

import android.app.Application
import android.content.Intent
import java.io.FileNotFoundException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.a1157.mobilehub.HubApplication
import com.a1157.mobilehub.core.AiConnectivityResult
import com.a1157.mobilehub.core.AiStreamPreview
import com.a1157.mobilehub.core.AppSettings
import com.a1157.mobilehub.core.BilibiliSnapshot
import com.a1157.mobilehub.core.CourseSchedule
import com.a1157.mobilehub.core.DetectableRuleConditionEntity
import com.a1157.mobilehub.core.DetectableRuleRuntimeEntity
import com.a1157.mobilehub.core.DetectableRuleType
import com.a1157.mobilehub.core.ExperimentalWhuPageCapture
import com.a1157.mobilehub.core.ExperimentalWhuScheduleImporter
import com.a1157.mobilehub.core.GuardrailTriggerSource
import com.a1157.mobilehub.core.GithubProbeResult
import com.a1157.mobilehub.core.HubModule
import com.a1157.mobilehub.core.JournalEntryEntity
import com.a1157.mobilehub.core.JournalMoodSummary
import com.a1157.mobilehub.core.PrincipleEntity
import com.a1157.mobilehub.core.PrincipleRuleEntity
import com.a1157.mobilehub.core.PrincipleRuleKind
import com.a1157.mobilehub.core.ScreenEvent
import com.a1157.mobilehub.core.SyncLogRecord
import com.a1157.mobilehub.core.SyncSnapshot
import com.a1157.mobilehub.core.SyncTrigger
import com.a1157.mobilehub.widget.HubWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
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

data class DetectableRuleOverviewUi(
    val principleId: Long,
    val principleContent: String,
    val principleRuleId: Long,
    val principleRuleTitle: String,
    val principleRuleNote: String,
    val conditionId: Long,
    val conditionType: DetectableRuleType,
    val packageName: String,
    val status: String,
    val message: String,
    val observedMs: Long,
    val observedLaunchCount: Int,
    val lastTriggeredAtEpochMs: Long?,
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
    val principleRules: List<PrincipleRuleEntity> = emptyList(),
    val detectableRuleConditions: List<DetectableRuleConditionEntity> = emptyList(),
    val detectableRuleRuntimes: List<DetectableRuleRuntimeEntity> = emptyList(),
    val topDetectableRule: DetectableRuleOverviewUi? = null,
    val courseSchedule: CourseSchedule = CourseSchedule(),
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
    private val courseScheduleState = MutableStateFlow(container.courseStore.current())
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
        val principleRules: List<PrincipleRuleEntity> = emptyList(),
        val detectableRuleConditions: List<DetectableRuleConditionEntity> = emptyList(),
        val detectableRuleRuntimes: List<DetectableRuleRuntimeEntity> = emptyList(),
    )

    // Query a full year of mood data so calendar can browse any month
    private fun moodQueryRange(): Pair<String, String> {
        val now = com.a1157.mobilehub.core.logicalDateNow()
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
        viewModelScope.launch {
            container.courseStore.scheduleFlow.collect { schedule ->
                courseScheduleState.value = schedule
            }
        }
        viewModelScope.launch {
            combine(
                combine(
                    container.settingsStore.settingsFlow,
                    container.snapshotStore.observeLatestSnapshot(),
                    container.courseStore.scheduleFlow,
                ) { _, _, _ -> Unit },
                combine(
                    container.principleChildStore.observeAll(),
                    container.guardrailRuleStore.observeAll(),
                    container.guardrailRuntimeStore.observeAll(),
                ) { _, _, _ -> Unit },
            ) { _, _ -> Unit }
                .collect {
                    HubWidgetUpdater.updateAll(getApplication())
                }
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
            container.journalStore.observeAll(),
            container.journalStore.observeMoodRange(monthStart, monthEnd),
            container.journalStore.observeCount(),
            container.principleStore.observeAll(),
        ) { journal, moods, count, principles -> arrayOf<Any?>(journal, moods, count, principles) },
        combine(
            container.principleChildStore.observeAll(),
            container.guardrailRuleStore.observeAll(),
            container.guardrailRuntimeStore.observeAll(),
        ) { children, rules, runtimes -> arrayOf<Any?>(children, rules, runtimes) },
    ) { sync, extra, guardrail ->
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
            principleRules = guardrail[0] as List<PrincipleRuleEntity>,
            detectableRuleConditions = guardrail[1] as List<DetectableRuleConditionEntity>,
            detectableRuleRuntimes = guardrail[2] as List<DetectableRuleRuntimeEntity>,
        )
    }

    val uiState = combine(
        combine(
            dataStoreState,
            syncState,
            testState,
            bilibiliState,
            courseScheduleState,
        ) { data, sync, test, bilibili, courseSchedule ->
            arrayOf(data, sync, test, bilibili, courseSchedule)
        },
        todayScreenEventsState,
    ) { combined, screenEvents ->
        val data = combined[0] as DataStoreState
        val sync = combined[1] as SyncUiState
        val test = combined[2] as TestUiState
        val bilibili = combined[3] as BilibiliSnapshot?
        val courseSchedule = combined[4] as CourseSchedule
        val topDetectableRule = buildTopDetectableRuleOverview(
            principles = data.principles,
            rules = data.principleRules,
            conditions = data.detectableRuleConditions,
            runtimes = data.detectableRuleRuntimes,
        )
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
            principleRules = data.principleRules,
            detectableRuleConditions = data.detectableRuleConditions,
            detectableRuleRuntimes = data.detectableRuleRuntimes,
            topDetectableRule = topDetectableRule,
            courseSchedule = courseSchedule,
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
            container.webDavBackupScheduler.schedule(settings)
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

    fun testWebDavConnection(settings: AppSettings) {
        runWebDavAction(
            settings = settings,
            pendingMessage = "正在测试 WebDAV 连接...",
        ) {
            val result = container.webDavBackupManager.testConnection(settings)
            "WebDAV 连接成功 | HTTP ${result.httpCode} | ${result.detail}"
        }
    }

    fun listRecentWebDavBackups(settings: AppSettings) {
        runWebDavAction(
            settings = settings,
            pendingMessage = "正在读取最近备份...",
        ) {
            val backups = container.webDavBackupManager.listRecentBackups(settings)
            if (backups.isEmpty()) {
                "远端还没有 WebDAV 备份"
            } else {
                "最近备份: ${backups.joinToString(" / ")}"
            }
        }
    }

    fun backupToWebDav(settings: AppSettings) {
        runWebDavAction(
            settings = settings,
            pendingMessage = "正在上传 WebDAV 备份...",
        ) {
            container.webDavBackupManager.backupNow(settings)
        }
    }

    fun restoreLatestWebDavBackup(settings: AppSettings) {
        runWebDavAction(
            settings = settings,
            pendingMessage = "正在从 WebDAV 恢复最近备份...",
        ) {
            val message = container.webDavBackupManager.restoreLatestBackup(settings)
            val restoredSettings = container.settingsStore.current()
            container.syncScheduler.schedule(restoredSettings)
            container.webDavBackupScheduler.schedule(restoredSettings)
            HubWidgetUpdater.updateAll(getApplication())
            message
        }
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

    /**
     * Persist a freshly picked image URI into internal storage immediately and
     * return the absolute local path. Prevents transient content:// URI
     * permissions from expiring while the user is still editing.
     */
    suspend fun importJournalImage(uri: android.net.Uri): String? {
        return runCatching { container.imageStorage.saveImage(uri) }.getOrNull()
    }

    /**
     * Delete a managed local image file only if it is not referenced by any
     * journal entry. Safe to call for both the previous editor selection and
     * the case where the user discards an unsaved pick.
     */
    fun cleanupOrphanJournalImage(path: String?) {
        if (path.isNullOrBlank() || !path.startsWith("/")) return
        viewModelScope.launch {
            val used = container.journalStore.observeAll().first()
                .mapNotNull { it.imageUri }
                .toSet()
            if (path !in used) {
                container.imageStorage.deleteImage(path)
            }
        }
    }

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

            // If it's a new content:// URI, copy into internal storage.
            // On failure, never persist the transient content:// URI — it will
            // expire once the process dies and leave the journal with a
            // permanently broken image reference.
            val finalImage = if (imageUri != null && imageUri.startsWith("content://")) {
                runCatching {
                    container.imageStorage.saveImage(android.net.Uri.parse(imageUri))
                }.getOrElse {
                    previousImage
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
        val entries = container.journalStore.observeAll().first()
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

    fun addPrincipleRule(principleId: Long, kind: PrincipleRuleKind, title: String, note: String) {
        viewModelScope.launch {
            when (kind) {
                PrincipleRuleKind.EXPERIMENT -> container.principleChildStore.addExperiment(principleId, title, note)
                PrincipleRuleKind.GUARDRAIL -> container.principleChildStore.addGuardrail(principleId, title, note)
            }
        }
    }

    fun updatePrincipleRule(id: Long, title: String, note: String) {
        viewModelScope.launch {
            val sortOrder = container.principleChildStore.getById(id)?.sortOrder ?: 0
            container.principleChildStore.update(id, title, note, sortOrder)
        }
    }

    fun deletePrincipleRule(id: Long) {
        viewModelScope.launch {
            container.principleChildStore.delete(id)
        }
    }

    fun togglePrincipleRule(id: Long) {
        viewModelScope.launch {
            container.principleChildStore.toggleActive(id)
        }
    }

    fun addDetectableRuleCondition(
        principleRuleId: Long,
        targetPackageName: String,
        ruleType: DetectableRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
        cooldownMinutes: Int = 30,
    ) {
        viewModelScope.launch {
            container.detectableRuleConditionStore.add(
                principleRuleId = principleRuleId,
                targetPackageName = targetPackageName,
                ruleType = ruleType,
                thresholdMs = thresholdMs,
                thresholdLaunchCount = thresholdLaunchCount,
                windowStartMinuteOfDay = windowStartMinuteOfDay,
                windowEndMinuteOfDay = windowEndMinuteOfDay,
                cooldownMinutes = cooldownMinutes,
            )
        }
    }

    fun updateDetectableRuleCondition(
        id: Long,
        targetPackageName: String,
        ruleType: DetectableRuleType,
        thresholdMs: Long? = null,
        thresholdLaunchCount: Int? = null,
        windowStartMinuteOfDay: Int? = null,
        windowEndMinuteOfDay: Int? = null,
        cooldownMinutes: Int = 30,
    ) {
        viewModelScope.launch {
            container.detectableRuleConditionStore.update(
                id = id,
                targetPackageName = targetPackageName,
                ruleType = ruleType,
                thresholdMs = thresholdMs,
                thresholdLaunchCount = thresholdLaunchCount,
                windowStartMinuteOfDay = windowStartMinuteOfDay,
                windowEndMinuteOfDay = windowEndMinuteOfDay,
                cooldownMinutes = cooldownMinutes,
            )
        }
    }

    fun deleteDetectableRuleCondition(id: Long) {
        viewModelScope.launch {
            container.detectableRuleConditionStore.delete(id)
        }
    }

    fun toggleDetectableRuleCondition(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            container.detectableRuleConditionStore.setEnabled(id, enabled)
        }
    }

    fun runDetectableRuleCheckNow() {
        viewModelScope.launch {
            val result = container.guardrailEngine.runOnce(GuardrailTriggerSource.MANUAL_SYNC)
            val message = when {
                result.evaluatedRules == 0 -> "没有可评估的可检测规则"
                result.violatedRules > 0 -> "规则检查完成：${result.violatedRules} 条触发，${result.notifiedRules} 条已通知"
                else -> "规则检查完成：${result.evaluatedRules} 条已评估，未发现违规"
            }
            syncState.update { it.copy(statusMessage = message) }
        }
    }

    // ── Bilibili ────────────────────────────────────────────────────────────────

    fun refreshBilibili() {
        viewModelScope.launch {
            val settings = container.settingsStore.current()
            if (settings.bilibiliSessdata.isBlank()) return@launch
            val today = com.a1157.mobilehub.core.logicalDateNow()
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

    fun importCourseSchedule(uri: android.net.Uri) {
        viewModelScope.launch {
            val content = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw FileNotFoundException("无法读取所选课表文件")
            }.getOrElse {
                syncState.update { state -> state.copy(statusMessage = "导入失败: ${it.message ?: "无法读取文件"}") }
                return@launch
            }

            val schedule = runCatching {
                container.courseStore.importFromIcs(content)
            }.getOrElse {
                syncState.update { state -> state.copy(statusMessage = "导入失败: ${it.message ?: "课表解析失败"}") }
                return@launch
            }

            val currentSettings = container.settingsStore.current()
            if (currentSettings.semesterStartDate.isBlank() && schedule.inferredSemesterStart.isNotBlank()) {
                container.settingsStore.save(currentSettings.copy(semesterStartDate = schedule.inferredSemesterStart))
            }
            syncState.update {
                it.copy(statusMessage = "课表已导入：${schedule.courses.size} 节课")
            }
        }
    }

    fun importExperimentalWhuSchedule(capture: ExperimentalWhuPageCapture) {
        viewModelScope.launch {
            val schedule = runCatching {
                ExperimentalWhuScheduleImporter.import(capture)
            }.getOrElse {
                syncState.update { state -> state.copy(statusMessage = "武大导入失败: ${it.message ?: "未识别到课表"}") }
                return@launch
            }

            container.courseStore.save(schedule)
            val currentSettings = container.settingsStore.current()
            if (currentSettings.semesterStartDate.isBlank() && schedule.inferredSemesterStart.isNotBlank()) {
                container.settingsStore.save(currentSettings.copy(semesterStartDate = schedule.inferredSemesterStart))
            }
            syncState.update {
                it.copy(statusMessage = "武大实验性课表已导入：${schedule.courses.size} 节课")
            }
        }
    }

    fun clearCourseSchedule() {
        viewModelScope.launch {
            container.courseStore.clear()
            syncState.update { it.copy(statusMessage = "课表已清空") }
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

    private fun runWebDavAction(
        settings: AppSettings,
        pendingMessage: String,
        action: suspend () -> String,
    ) {
        if (moduleStatus(HubModule.WEBDAV).running) return
        if (!settings.canUseWebDav()) {
            val message = "请先填写 WebDAV Base URL / Base Path"
            updateModuleStatus(HubModule.WEBDAV) {
                copy(
                    running = false,
                    lastMessage = message,
                    lastFinishedAtEpochMs = System.currentTimeMillis(),
                    lastSuccess = false,
                )
            }
            syncState.update { it.copy(statusMessage = message) }
            return
        }

        viewModelScope.launch {
            updateModuleStatus(HubModule.WEBDAV) {
                copy(
                    running = true,
                    lastMessage = pendingMessage,
                )
            }
            syncState.update { it.copy(statusMessage = pendingMessage) }
            val message = runCatching { action() }.getOrElse {
                val failure = it.message ?: "WebDAV 操作失败"
                updateModuleStatus(HubModule.WEBDAV) {
                    copy(
                        running = false,
                        lastMessage = failure,
                        lastFinishedAtEpochMs = System.currentTimeMillis(),
                        lastSuccess = false,
                    )
                }
                syncState.update { it.copy(statusMessage = failure) }
                return@launch
            }

            updateModuleStatus(HubModule.WEBDAV) {
                copy(
                    running = false,
                    lastMessage = message,
                    lastFinishedAtEpochMs = System.currentTimeMillis(),
                    lastSuccess = true,
                )
            }
            syncState.update { it.copy(statusMessage = message) }
        }
    }

    fun refreshTodayScreenEvents() {
        viewModelScope.launch {
            val logicalToday = com.a1157.mobilehub.core.logicalDateNow()
            val startMs = logicalToday.minusDays(1).atTime(12, 0)
                .atZone(com.a1157.mobilehub.core.AppZoneId)
                .toInstant()
                .toEpochMilli()
            val endMs = System.currentTimeMillis()
            todayScreenEventsState.value = runCatching {
                container.usageStatsRepository.queryScreenEvents(startMs, endMs)
            }.getOrDefault(emptyList())
        }
    }
}

private fun buildTopDetectableRuleOverview(
    principles: List<PrincipleEntity>,
    rules: List<PrincipleRuleEntity>,
    conditions: List<DetectableRuleConditionEntity>,
    runtimes: List<DetectableRuleRuntimeEntity>,
): DetectableRuleOverviewUi? {
    val topRuntime = runtimes.maxWithOrNull(
        compareByDescending<DetectableRuleRuntimeEntity> { guardrailStatusRank(it.currentStatus) }
            .thenByDescending { it.lastTriggeredAtEpochMs ?: 0L }
            .thenByDescending { it.lastEvaluatedAtEpochMs },
    ) ?: return null
    val condition = conditions.firstOrNull { it.id == topRuntime.conditionId } ?: return null
    val rule = rules.firstOrNull { it.id == condition.principleRuleId } ?: return null
    val principle = principles.firstOrNull { it.id == rule.principleId } ?: return null
    val ruleType = DetectableRuleType.entries.firstOrNull { it.name.lowercase() == condition.conditionType }
        ?: DetectableRuleType.DAILY_LIMIT_MS
    return DetectableRuleOverviewUi(
        principleId = principle.id,
        principleContent = principle.content,
        principleRuleId = rule.id,
        principleRuleTitle = rule.title,
        principleRuleNote = rule.note,
        conditionId = condition.id,
        conditionType = ruleType,
        packageName = condition.targetPackageName,
        status = topRuntime.currentStatus,
        message = topRuntime.currentMessage,
        observedMs = topRuntime.currentObservedMs,
        observedLaunchCount = topRuntime.currentObservedLaunchCount,
        lastTriggeredAtEpochMs = topRuntime.lastTriggeredAtEpochMs,
    )
}

private fun guardrailStatusRank(status: String): Int {
    return when (status) {
        "violated" -> 2
        "warning" -> 1
        else -> 0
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
        HubModule.WEBDAV -> "WebDAV 备份"
    }
}
