package com.a1157.mobilehub.core

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SyncZoneId: ZoneId = ZoneId.of("Asia/Shanghai")

class SyncCoordinator(
    private val settingsStore: SecureSettingsStore,
    private val snapshotStore: SnapshotStore,
    private val usageStatsRepository: UsageStatsRepository,
    private val readwiseRepository: ReadwiseRepository,
    private val maimemoRepository: MaimemoRepository,
    private val cliProxyRepository: CliProxyMonitorRepository,
    private val aiRepository: OpenAiCompatibleRepository,
    private val telegramRepository: TelegramRepository,
    private val githubRepository: GithubRepository,
    private val journalStore: JournalStore? = null,
    private val principleStore: PrincipleStore? = null,
    private val bilibiliRepository: BilibiliRepository? = null,
) {
    suspend fun runSync(
        trigger: SyncTrigger,
        onStage: ((String) -> Unit)? = null,
        onAiPreview: ((AiStreamPreview) -> Unit)? = null,
    ): SyncSnapshot = coroutineScope {
        val settings = settingsStore.current()
        val createdAt = System.currentTimeMillis()
        val dateKey = currentDateKey(createdAt)

        if (!settings.canRunAiSummary()) {
            return@coroutineScope failFast(
                trigger = trigger,
                createdAt = createdAt,
                dateKey = dateKey,
                message = "OpenAI-compatible 参数未配置完整",
            )
        }

        val usageGranted = usageStatsRepository.hasUsageAccess()
        if (!settings.hasAnySignalSource(usageGranted)) {
            return@coroutineScope failFast(
                trigger = trigger,
                createdAt = createdAt,
                dateKey = dateKey,
                message = "没有可用的数据源：至少配置 Readwise、Maimemo、CLIProxy 或 Usage Stats 之一",
            )
        }

        snapshotStore.appendLog("sync/start", true, "开始执行 ${trigger.name.lowercase()} 同步")
        onStage?.invoke("正在采集 7 天上下文")
        val context = collectContext(settings, createdAt, usageGranted)

        onStage?.invoke("正在生成 AI 总结")
        val aiExtra = buildAiExtraContext(settings, context)
        val summary = runCatching {
            if (trigger == SyncTrigger.MANUAL && settings.openAiPreferStream && onAiPreview != null) {
                aiRepository.generateSummaryStreaming(settings, context, onAiPreview, aiExtra)
            } else {
                aiRepository.generateSummary(settings, context, aiExtra)
            }
        }.getOrElse {
            val failure = SyncSnapshot(
                trigger = trigger,
                createdAtEpochMs = createdAt,
                context = context.copy(issues = replaceIssue(context.issues, "AI", "AI: ${it.message}")),
                errorMessage = "AI 总结失败: ${it.message}",
            )
            snapshotStore.saveSnapshot(failure)
            snapshotStore.appendLog("ai/generate", false, failure.errorMessage!!)
            return@coroutineScope failure
        }
        snapshotStore.appendLog("ai/generate", true, "AI 总结生成完成")

        var snapshot = SyncSnapshot(
            trigger = trigger,
            createdAtEpochMs = createdAt,
            context = context,
            summary = summary,
            summaryStale = false,
        )

        onStage?.invoke("正在分发结果")
        val telegramResult = if (settings.canSendTelegram()) {
            runCatching {
                telegramRepository.sendSummary(
                    botToken = settings.telegramBotToken,
                    chatId = settings.telegramChatId,
                    text = summary.telegramText,
                )
            }.getOrElse {
                snapshotStore.appendLog("telegram/send", false, "Telegram 推送失败: ${it.message}")
                TelegramDeliveryResult(
                    success = false,
                    detail = it.message ?: "Telegram 推送失败",
                )
            }
        } else {
            null
        }

        snapshot = snapshot.copy(telegramResult = telegramResult)

        val githubResult = if (settings.canSyncToGithub()) {
            runCatching {
                val markdown = MarkdownComposer.compose(snapshot)
                githubRepository.syncMarkdown(settings, markdown, createdAt)
            }.getOrElse {
                snapshotStore.appendLog("github/sync", false, "GitHub 同步失败: ${it.message}")
                GithubSyncResult(
                    success = false,
                    path = PathTemplateRenderer.render(settings.githubBasePathTemplate, createdAt),
                    detail = it.message ?: "GitHub 同步失败",
                    conclusion = "GitHub 写入阶段失败",
                )
            }
        } else {
            null
        }

        snapshot = snapshot.copy(githubResult = githubResult)
        snapshotStore.saveSnapshot(snapshot)
        snapshotStore.appendLog("sync/finish", true, "同步完成")
        snapshotStore.prune(settings.retentionDays)
        onStage?.invoke("同步完成")
        snapshot
    }

    suspend fun refreshModule(
        module: HubModule,
        onStage: ((String) -> Unit)? = null,
        onAiPreview: ((AiStreamPreview) -> Unit)? = null,
    ): SyncSnapshot = coroutineScope {
        val settings = settingsStore.current()
        val createdAt = System.currentTimeMillis()
        val dateKey = currentDateKey(createdAt)
        val baseSnapshot = currentDayBaseSnapshot(settings, createdAt, dateKey)
        val goalEntries = principleStore?.getByCategory("goal")
            ?.filter { it.isActive }
            ?.map { it.content.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        when (module) {
            HubModule.USAGE -> {
                onStage?.invoke("正在刷新用机数据")
                val refreshed = runCatching {
                    if (!usageStatsRepository.hasUsageAccess()) {
                        throw IllegalStateException("未授予 Usage Access")
                    }
                    val usageWeek = usageStatsRepository.queryUsageWeek(settings.usageStatsTopPackages, 7)
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            dateKey = dateKey,
                            capturedAtEpochMs = createdAt,
                            usageToday = usageWeek.days.lastOrNull { it.dateKey == dateKey } ?: UsageSnapshot(dateKey = dateKey),
                            usageWeek = usageWeek,
                            issues = replaceIssue(baseSnapshot.context.issues, "Usage", null),
                        ),
                        summaryStale = baseSnapshot.summary != null,
                        errorMessage = null,
                    )
                }.getOrElse {
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            issues = replaceIssue(baseSnapshot.context.issues, "Usage", "Usage: ${it.message}"),
                        ),
                        errorMessage = "用机数据刷新失败: ${it.message}",
                    )
                }
                saveModuleResult("usage/refresh", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.READWISE -> {
                onStage?.invoke("正在刷新 Readwise")
                val refreshed = runCatching {
                    val snapshot = readwiseRepository.fetchSnapshot(
                        token = settings.readwiseToken,
                        pageSize = settings.readwisePageSize,
                        windowDays = maxOf(settings.readwiseWindowDays, 7),
                    )
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            capturedAtEpochMs = createdAt,
                            readwiseSnapshot = snapshot,
                            issues = replaceIssue(baseSnapshot.context.issues, "Readwise", null),
                        ),
                        summaryStale = baseSnapshot.summary != null,
                        errorMessage = null,
                    )
                }.getOrElse {
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            issues = replaceIssue(baseSnapshot.context.issues, "Readwise", "Readwise: ${it.message}"),
                        ),
                        errorMessage = "Readwise 刷新失败: ${it.message}",
                    )
                }
                saveModuleResult("readwise/refresh", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.MAIMEMO -> {
                onStage?.invoke("正在刷新墨墨")
                val refreshed = runCatching {
                    val snapshot = maimemoRepository.fetchSnapshot(
                        token = settings.maimemoToken,
                        todayLimit = settings.maimemoTodayLimit,
                        recordLimit = settings.maimemoRecordLimit,
                        focusLimit = settings.maimemoFocusLimit,
                        enrichLimit = settings.maimemoEnrichLimit,
                        windowDays = maxOf(settings.maimemoWindowDays, 7),
                    )
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            capturedAtEpochMs = createdAt,
                            maimemoSnapshot = snapshot,
                            issues = replaceIssue(baseSnapshot.context.issues, "Maimemo", null),
                        ),
                        summaryStale = baseSnapshot.summary != null,
                        errorMessage = null,
                    )
                }.getOrElse {
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            issues = replaceIssue(baseSnapshot.context.issues, "Maimemo", "Maimemo: ${it.message}"),
                        ),
                        errorMessage = "墨墨刷新失败: ${it.message}",
                    )
                }
                saveModuleResult("maimemo/refresh", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.CLIPROXY -> {
                onStage?.invoke("正在刷新 CLIProxy")
                val refreshed = runCatching {
                    val status = cliProxyRepository.fetchStatus(settings)
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            capturedAtEpochMs = createdAt,
                            cliproxyStatus = status,
                            issues = replaceIssue(baseSnapshot.context.issues, "CLIProxy", null),
                        ),
                        errorMessage = null,
                    )
                }.getOrElse {
                    baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = baseSnapshot.context.copy(
                            issues = replaceIssue(baseSnapshot.context.issues, "CLIProxy", "CLIProxy: ${it.message}"),
                        ),
                        errorMessage = "CLIProxy 刷新失败: ${it.message}",
                    )
                }
                saveModuleResult("cliproxy/refresh", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.AI -> {
                if (!settings.canRunAiSummary()) {
                    val failure = baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        errorMessage = "OpenAI-compatible 参数未配置完整",
                    )
                    saveModuleResult("ai/generate", failure)
                    return@coroutineScope failure
                }
                onStage?.invoke("正在生成 AI 总结")
                val context = if (baseSnapshot.context.dateKey == dateKey && hasContextSignal(baseSnapshot.context)) {
                    baseSnapshot.context.copy(
                        goals = settings.goalContext(goalEntries),
                        capturedAtEpochMs = createdAt,
                        aiScoreHistory = buildAiScoreHistory(),
                    )
                } else {
                    collectContext(settings, createdAt, usageStatsRepository.hasUsageAccess())
                }
                val aiModuleExtra = buildAiExtraContext(settings, context)
                val summary = runCatching {
                    if (settings.openAiPreferStream && onAiPreview != null) {
                        aiRepository.generateSummaryStreaming(settings, context, onAiPreview, aiModuleExtra)
                    } else {
                        aiRepository.generateSummary(settings, context, aiModuleExtra)
                    }
                }.getOrElse {
                    val failure = baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        context = context.copy(issues = replaceIssue(context.issues, "AI", "AI: ${it.message}")),
                        errorMessage = "AI 总结失败: ${it.message}",
                    )
                    saveModuleResult("ai/generate", failure)
                    return@coroutineScope failure
                }
                val refreshed = baseSnapshot.copy(
                    createdAtEpochMs = createdAt,
                    context = context,
                    summary = summary,
                    summaryStale = false,
                    errorMessage = null,
                )
                saveModuleResult("ai/generate", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.TELEGRAM -> {
                val summary = baseSnapshot.summary
                    ?: return@coroutineScope saveAndReturn(
                        "telegram/send",
                        baseSnapshot.copy(
                            createdAtEpochMs = createdAt,
                            errorMessage = "还没有 AI 总结，无法推送 Telegram",
                        ),
                    )
                if (!settings.canSendTelegram()) {
                    return@coroutineScope saveAndReturn(
                        "telegram/send",
                        baseSnapshot.copy(
                            createdAtEpochMs = createdAt,
                            errorMessage = "Telegram 参数未配置完整",
                        ),
                    )
                }
                onStage?.invoke("正在推送 Telegram")
                val telegramResult = runCatching {
                    telegramRepository.sendSummary(
                        botToken = settings.telegramBotToken,
                        chatId = settings.telegramChatId,
                        text = summary.telegramText,
                    )
                }.getOrElse {
                    TelegramDeliveryResult(
                        success = false,
                        detail = it.message ?: "Telegram 推送失败",
                    )
                }
                val refreshed = baseSnapshot.copy(
                    createdAtEpochMs = createdAt,
                    telegramResult = telegramResult,
                    errorMessage = if (telegramResult.success) null else telegramResult.detail,
                )
                saveModuleResult("telegram/send", refreshed)
                return@coroutineScope refreshed
            }

            HubModule.GITHUB -> {
                val summary = baseSnapshot.summary
                    ?: return@coroutineScope saveAndReturn(
                        "github/sync",
                        baseSnapshot.copy(
                            createdAtEpochMs = createdAt,
                            errorMessage = "还没有 AI 总结，无法同步 GitHub",
                        ),
                    )
                if (!settings.canSyncToGithub()) {
                    return@coroutineScope saveAndReturn(
                        "github/sync",
                        baseSnapshot.copy(
                            createdAtEpochMs = createdAt,
                            errorMessage = "GitHub 参数未配置完整",
                        ),
                    )
                }
                onStage?.invoke("正在同步 GitHub")
                val githubResult = runCatching {
                    val snapshotForExport = baseSnapshot.copy(
                        createdAtEpochMs = createdAt,
                        summary = summary,
                    )
                    githubRepository.syncMarkdown(
                        settings = settings,
                        markdown = MarkdownComposer.compose(snapshotForExport),
                        timestampEpochMs = createdAt,
                    )
                }.getOrElse {
                    GithubSyncResult(
                        success = false,
                        path = PathTemplateRenderer.render(settings.githubBasePathTemplate, createdAt),
                        detail = it.message ?: "GitHub 同步失败",
                        conclusion = "GitHub 写入阶段失败",
                    )
                }
                val refreshed = baseSnapshot.copy(
                    createdAtEpochMs = createdAt,
                    githubResult = githubResult,
                    errorMessage = if (githubResult.success) null else githubResult.detail,
                )
                saveModuleResult("github/sync", refreshed)
                return@coroutineScope refreshed
            }
        }
    }

    suspend fun testAiConnection(settings: AppSettings): AiConnectivityResult {
        return aiRepository.testConnection(settings)
    }

    suspend fun testGithubConnection(settings: AppSettings): GithubProbeResult {
        return githubRepository.testWriteAccess(settings, System.currentTimeMillis())
    }

    private suspend fun collectContext(
        settings: AppSettings,
        createdAt: Long,
        usageGranted: Boolean,
    ): DailyContext = coroutineScope {
        val goalEntries = principleStore?.getByCategory("goal")
            ?.filter { it.isActive }
            ?.map { it.content.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val dateKey = currentDateKey(createdAt)
        val issues = mutableListOf<String>()
        val readwiseDeferred = async {
            runCatching {
                readwiseRepository.fetchSnapshot(
                    token = settings.readwiseToken,
                    pageSize = settings.readwisePageSize,
                    windowDays = maxOf(settings.readwiseWindowDays, 7),
                )
            }
        }
        val maimemoDeferred = async {
            runCatching {
                maimemoRepository.fetchSnapshot(
                    token = settings.maimemoToken,
                    todayLimit = settings.maimemoTodayLimit,
                    recordLimit = settings.maimemoRecordLimit,
                    focusLimit = settings.maimemoFocusLimit,
                    enrichLimit = settings.maimemoEnrichLimit,
                    windowDays = maxOf(settings.maimemoWindowDays, 7),
                )
            }
        }
        val cliProxyDeferred = async {
            runCatching {
                cliProxyRepository.fetchStatus(settings)
            }
        }

        val usageWeek = if (usageGranted) {
            runCatching {
                usageStatsRepository.queryUsageWeek(settings.usageStatsTopPackages, 7)
            }.getOrElse {
                issues += "Usage: ${it.message}"
                UsageWeekSnapshot()
            }
        } else {
            issues += "Usage: 未授予 Usage Access，无法读取 App 使用时长"
            UsageWeekSnapshot()
        }

        val readwiseSnapshot = readwiseDeferred.await().getOrElse {
            issues += "Readwise: ${it.message}"
            ReadwiseSnapshot(sourceWindowDays = maxOf(settings.readwiseWindowDays, 7))
        }
        val maimemoSnapshot = maimemoDeferred.await().getOrElse {
            issues += "Maimemo: ${it.message}"
            MaimemoSnapshot(sourceWindowDays = maxOf(settings.maimemoWindowDays, 7))
        }
        val cliProxyStatus = cliProxyDeferred.await().getOrElse {
            issues += "CLIProxy: ${it.message}"
            CliProxyStatus(
                state = CliProxyState.UNHEALTHY,
                baseUrl = settings.cliproxyBaseUrl,
                detail = it.message ?: "未知错误",
            )
        }

        DailyContext(
            dateKey = dateKey,
            capturedAtEpochMs = createdAt,
            goals = settings.goalContext(goalEntries),
            readwiseSnapshot = readwiseSnapshot,
            maimemoSnapshot = maimemoSnapshot,
            usageToday = usageWeek.days.lastOrNull { it.dateKey == dateKey } ?: UsageSnapshot(dateKey = dateKey),
            usageWeek = usageWeek,
            cliproxyStatus = cliProxyStatus,
            aiScoreHistory = buildAiScoreHistory(),
            issues = issues.toList(),
        )
    }

    private suspend fun currentDayBaseSnapshot(
        settings: AppSettings,
        createdAt: Long,
        dateKey: String,
    ): SyncSnapshot {
        val latest = snapshotStore.latestSnapshot()
        val goalEntries = principleStore?.getByCategory("goal")
            ?.filter { it.isActive }
            ?.map { it.content.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val context = if (latest?.context?.dateKey == dateKey) {
            latest.context.copy(
                dateKey = dateKey,
                capturedAtEpochMs = createdAt,
                goals = settings.goalContext(goalEntries),
                aiScoreHistory = buildAiScoreHistory(),
            )
        } else {
            DailyContext(
                dateKey = dateKey,
                capturedAtEpochMs = createdAt,
                goals = settings.goalContext(goalEntries),
                aiScoreHistory = buildAiScoreHistory(),
            )
        }
        return (latest ?: SyncSnapshot(trigger = SyncTrigger.MODULE, createdAtEpochMs = createdAt, context = context))
            .copy(
                trigger = SyncTrigger.MODULE,
                createdAtEpochMs = createdAt,
                context = context,
            )
    }

    private suspend fun buildAiScoreHistory(limit: Int = 7): List<AiScorePoint> {
        return snapshotStore.recentSnapshots(limit)
            .mapNotNull { snapshot ->
                snapshot.summary?.let { summary ->
                    AiScorePoint(
                        dateKey = snapshot.context.dateKey,
                        focusScore = summary.focusScore,
                    )
                }
            }
            .distinctBy { it.dateKey }
            .sortedBy { it.dateKey }
    }

    private fun hasContextSignal(context: DailyContext): Boolean {
        return context.usageWeek.days.isNotEmpty() ||
            context.readwiseSnapshot.stats.total > 0 ||
            context.maimemoSnapshot.stats.totalRecords > 0 ||
            context.cliproxyStatus.baseUrl.isNotBlank()
    }

    private suspend fun saveAndReturn(stage: String, snapshot: SyncSnapshot): SyncSnapshot {
        saveModuleResult(stage, snapshot)
        return snapshot
    }

    private suspend fun saveModuleResult(stage: String, snapshot: SyncSnapshot) {
        snapshotStore.saveSnapshot(snapshot)
        snapshotStore.appendLog(stage, snapshot.errorMessage == null, snapshot.errorMessage ?: "OK")
        snapshotStore.prune(settingsStore.current().retentionDays)
    }

    private suspend fun failFast(
        trigger: SyncTrigger,
        createdAt: Long,
        dateKey: String,
        message: String,
    ): SyncSnapshot {
        val failure = SyncSnapshot(
            trigger = trigger,
            createdAtEpochMs = createdAt,
            context = DailyContext(
                dateKey = dateKey,
                capturedAtEpochMs = createdAt,
                issues = listOf(message),
            ),
            errorMessage = message,
        )
        snapshotStore.saveSnapshot(failure)
        snapshotStore.appendLog("config", false, message)
        return failure
    }

    private fun currentDateKey(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs)
            .atZone(SyncZoneId)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }

    private fun replaceIssue(
        issues: List<String>,
        marker: String,
        replacement: String?,
    ): List<String> {
        val filtered = issues.filterNot { it.startsWith("$marker:", ignoreCase = true) }
        return if (replacement.isNullOrBlank()) filtered else filtered + replacement
    }

    private suspend fun buildAiExtraContext(
        settings: AppSettings,
        context: DailyContext,
    ): AiExtraContext {
        val principles = principleStore?.getByCategory("behavior")
            ?.filter { it.isActive }
            ?.map { it.content }
            ?: emptyList()

        val insights = principleStore?.getByCategory("insight")
            ?.filter { it.isActive }
            ?.map { it.content }
            ?: emptyList()

        val allPrinciples = principles + insights

        val bilibili = if (settings.bilibiliSessdata.isNotBlank() && bilibiliRepository != null) {
            runCatching {
                val repo = bilibiliRepository!!
                // Fetch today only; filter by 04:00 boundary below
                val snapshot = repo.fetchTodayHistory(
                    settings.bilibiliSessdata,
                    context.dateKey,
                )
                // Day boundary = 04:00 local time
                // Items between yesterday 04:00 ~ today 04:00 belong to "yesterday"
                // Items after today 04:00 belong to "today"
                val zone = java.time.ZoneId.of("Asia/Shanghai")
                val today4am = java.time.LocalDate.parse(context.dateKey)
                    .atTime(4, 0)
                    .atZone(zone)
                    .toEpochSecond()
                val todayFiltered = snapshot.todayItems.filter { it.viewAt >= today4am }

                BilibiliSummaryForAi(
                    videoCount = todayFiltered.size,
                    totalWatchMinutes = (todayFiltered.sumOf { it.watchedSeconds.toLong() } / 60L).toInt(),
                    videos = todayFiltered.map { item ->
                        val watchInfo = if (item.progress < 0) "看完" else "${item.watchedSeconds / 60}m/${item.duration / 60}m"
                        "${item.title} (${item.authorName}, $watchInfo)"
                    },
                    topAuthors = snapshot.topAuthors.take(5).map { "${it.name}: ${it.count}个, ${it.totalSeconds / 60}m" },
                )
            }.getOrNull()
        } else {
            null
        }

        val journal = journalStore?.let { store ->
            runCatching {
                store.observeByDate(context.dateKey).firstOrNull()?.let { entry ->
                    val moodLabels = listOf("", "很差", "低落", "一般", "不错", "很好")
                    JournalForAi(
                        mood = entry.mood,
                        moodLabel = moodLabels.getOrElse(entry.mood) { "" },
                        text = entry.text,
                        smallJoy = entry.smallJoy,
                        thoughts = entry.thoughts,
                    )
                }
            }.getOrNull()
        }

        val sleepEvents = if (context.usageToday.hourlyBuckets.isNotEmpty()) {
            val startMs = java.time.LocalDate.parse(context.dateKey)
                .minusDays(1)
                .atTime(12, 0)
                .atZone(SyncZoneId)
                .toInstant()
                .toEpochMilli()
            runCatching {
                usageStatsRepository.queryScreenEvents(startMs, context.capturedAtEpochMs)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        // Sleep inference from usage data
        val sleepInference = if (context.usageToday.hourlyBuckets.isNotEmpty()) {
            com.a1157.mobilehub.ui.inferSleep(
                buckets = context.usageToday.hourlyBuckets,
                screenEvents = sleepEvents,
            )
        } else {
            null
        }
        // 注意: 这是基于用机静默段的推断，非真实睡眠监测数据
        val sleep = sleepInference?.let {
            SleepForAi(
                inferredFromUsage = true,
                disclaimer = "基于手机静默时段推算，非真实睡眠监测",
                durationHours = it.durationHours,
                durationMinutes = it.durationMinutes,
                sleepStartHour = it.sleepStartHour,
                sleepStartMinute = it.sleepStartMinute,
                sleepEndHour = it.sleepEndHour,
                sleepEndMinute = it.sleepEndMinute,
                interruptions = it.interruptions,
                beforeSleepApps = it.beforeSleepApps.take(3).map { app -> "${app.appLabel} ${app.foregroundTimeMs / 60_000}m" },
                afterWakeApps = it.afterWakeApps.take(3).map { app -> "${app.appLabel} ${app.foregroundTimeMs / 60_000}m" },
            )
        }

        return AiExtraContext(
            principles = allPrinciples,
            bilibili = bilibili,
            journal = journal,
            sleep = sleep,
        )
    }
}
