package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import kotlinx.coroutines.launch
import com.a1157.mobilehub.core.AppSettings
import com.a1157.mobilehub.core.BilibiliSnapshot
import com.a1157.mobilehub.core.HubModule
import com.a1157.mobilehub.core.JournalEntryEntity
import com.a1157.mobilehub.core.PrincipleEntity

private enum class LifeHubTab(
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector,
) {
    INSIGHTS("洞察", Icons.Filled.Home, Icons.Outlined.Home),
    JOURNAL("日记", Icons.Filled.Edit, Icons.Outlined.Edit),
    PRINCIPLES("原则", Icons.Filled.Star, Icons.Outlined.Star),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileHubApp(
    uiState: HubUiState,
    onSaveSettings: (AppSettings) -> Unit,
    onSyncNow: () -> Unit,
    onRefreshScreenEvents: () -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onTestAi: (AppSettings) -> Unit,
    onTestGithub: (AppSettings) -> Unit,
    onSaveJournal: (String, Int, String, String?, String, String) -> Unit,
    onExportJournal: suspend () -> String,
    onAddPrinciple: (String, String) -> Unit,
    onUpdatePrinciple: (Long, String) -> Unit,
    onDeletePrinciple: (Long) -> Unit,
    onTogglePrinciple: (Long) -> Unit,
    onRefreshBilibili: () -> Unit = {},
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = LifeHubTab.entries[selectedTabIndex]
    var showSettings by rememberSaveable { mutableStateOf(false) }

    if (showSettings) {
        // Settings as full-screen overlay
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("设置", style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        androidx.compose.material3.IconButton(onClick = { showSettings = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                )
            },
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                SettingsScreen(
                    uiState = uiState,
                    onOpenUsageAccess = onOpenUsageAccess,
                    onSaveSettings = onSaveSettings,
                    onRefreshModule = onRefreshModule,
                    onTestAi = onTestAi,
                    onTestGithub = onTestGithub,
                )
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Life Hub", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "你的生活数字化中枢",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (selectedTab == LifeHubTab.INSIGHTS) {
                        TextButton(onClick = onSyncNow, enabled = !uiState.syncing) {
                            Text(if (uiState.syncing) "同步中" else "同步")
                        }
                    }
                    // Settings gear button
                    androidx.compose.material3.IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "设置")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                LifeHubTab.entries.forEachIndexed { index, tab ->
                    val selected = selectedTabIndex == index
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                                contentDescription = tab.label,
                            )
                        },
                        label = { Text(tab.label) },
                        selected = selected,
                        onClick = { selectedTabIndex = index },
                    )
                }
            }
        },
    ) { paddingValues ->
        val pagerState = rememberPagerState(
            initialPage = selectedTabIndex,
            pageCount = { LifeHubTab.entries.size },
        )

        // Sync bottom navigation -> pager
        LaunchedEffect(selectedTabIndex) {
            if (pagerState.currentPage != selectedTabIndex) {
                pagerState.animateScrollToPage(selectedTabIndex)
            }
        }

        // Sync pager -> bottom navigation
        LaunchedEffect(pagerState.currentPage) {
            if (selectedTabIndex != pagerState.currentPage) {
                selectedTabIndex = pagerState.currentPage
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            beyondViewportPageCount = 2, // keep all 3 tabs alive
            userScrollEnabled = true,
        ) { page ->
            when (LifeHubTab.entries[page]) {
                LifeHubTab.INSIGHTS -> ConfiguredInsightsScreen(
                    uiState = uiState,
                    onOpenUsageAccess = onOpenUsageAccess,
                    onRefreshScreenEvents = onRefreshScreenEvents,
                    onRefreshModule = onRefreshModule,
                    onRefreshBilibili = onRefreshBilibili,
                )

                LifeHubTab.JOURNAL -> JournalScreen(
                    recentEntries = uiState.recentJournalEntries,
                    monthMoods = uiState.monthMoods,
                    journalCount = uiState.journalCount,
                    onSave = onSaveJournal,
                    onExport = onExportJournal,
                )

                LifeHubTab.PRINCIPLES -> PrinciplesScreen(
                    principles = uiState.principles,
                    recentEntries = uiState.recentJournalEntries,
                    onAdd = onAddPrinciple,
                    onUpdate = onUpdatePrinciple,
                    onDelete = onDeletePrinciple,
                    onToggle = onTogglePrinciple,
                )
            }
        }
    }
}

// ─── Insights Screen ────────────────────────────────────────────────────────────

private enum class InsightBlock(
    val id: String,
    val label: String,
    val summary: String,
) {
    Overview("overview", "总览分数", "Focus Score、日期与核心指标"),
    AiStream("ai_stream", "AI 流式预览", "同步中展示模型返回片段"),
    AiAnalysis("ai_analysis", "AI 深度分析", "今日结论、对照与建议"),
    Usage("usage", "使用统计", "天/周切换、时间线与热力图"),
    Sleep("sleep", "睡眠推断", "基于静默时段推测睡眠"),
    Bilibili("bilibili", "B站观看", "历史、作者与时长概览"),
    Learning("learning", "学习追踪", "Readwise 与墨墨学习信号"),
    Sync("sync", "分发状态", "Telegram / GitHub 同步结果"),
    Issues("issues", "同步问题", "异常与失败信息"),
}

private val DefaultInsightBlocks = InsightBlock.entries

private fun resolveInsightBlockOrder(savedOrder: List<String>): List<InsightBlock> {
    val known = DefaultInsightBlocks.associateBy { it.id }
    return buildList {
        savedOrder.forEach { id ->
            known[id]?.takeIf { it !in this }?.let(::add)
        }
        DefaultInsightBlocks.forEach { block ->
            if (block !in this) add(block)
        }
    }
}

private fun resolveInsightBlocks(settings: AppSettings): List<InsightBlock> {
    val hidden = settings.hiddenInsightBlocks.toSet()
    return resolveInsightBlockOrder(settings.insightBlockOrder)
        .filterNot { it.id in hidden }
}

@Composable
private fun InsightLayoutSettingsCard(
    orderedBlocks: List<InsightBlock>,
    hiddenBlockIds: Set<String>,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onVisibilityChange: (String, Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    CollapsibleGlassCard(
        eyebrow = "LAYOUT",
        title = "洞察页组件布局",
        subtitle = "可开关组件，也可调整展示顺序。",
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(orderedBlocks, key = { _, block -> block.id }) { index, block ->
                val enabled = block.id !in hiddenBlockIds
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                            RoundedCornerShape(20.dp),
                        )
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = block.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = block.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = enabled,
                                onCheckedChange = { onVisibilityChange(block.id, it) },
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SecondaryAction("上移", enabled = index > 0) { onMoveUp(block.id) }
                            SecondaryAction("下移", enabled = index < orderedBlocks.lastIndex) { onMoveDown(block.id) }
                            Text(
                                text = if (enabled) "已显示" else "已隐藏",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightBlockContent(
    block: InsightBlock,
    uiState: HubUiState,
    latestSnapshot: com.a1157.mobilehub.core.SyncSnapshot,
    onRefreshScreenEvents: () -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onRefreshBilibili: () -> Unit,
) {
    val context = latestSnapshot.context
    val summary = latestSnapshot.summary

    when (block) {
        InsightBlock.Overview -> {
            GlassCard(
                accent = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column {
                        Text(
                            text = "FOCUS SCORE",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = "${summary?.focusScore ?: 0}",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = context.dateKey,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatTimestamp(latestSnapshot.createdAtEpochMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                summary?.summaryBullets?.firstOrNull()?.let { firstBullet ->
                    Text(
                        text = firstBullet,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                MetricsRow(
                    "用机" to formatDuration(context.usageToday.totalForegroundTimeMs),
                    "切换" to "${context.usageToday.totalLaunchCount}次",
                    "焦点" to "${context.usageToday.focusHourCount}h",
                    "碎片" to "${context.usageToday.fragmentedHourCount}h",
                )
            }
        }

        InsightBlock.AiStream -> {
            if (uiState.syncing && uiState.aiPreview.rawText.isNotBlank()) {
                GlassCard {
                    SectionHeader(
                        "AI STREAM",
                        "模型返回中",
                        uiState.syncStage ?: uiState.aiPreview.status,
                    )
                    uiState.aiPreview.focusScore?.let { score ->
                        Text("Focus Score: $score", style = MaterialTheme.typography.titleMedium)
                    }
                    if (uiState.aiPreview.todayConclusion.isNotEmpty()) {
                        BulletGroup("今日结论", uiState.aiPreview.todayConclusion)
                    }
                }
            }
        }

        InsightBlock.AiAnalysis -> {
            if (summary != null) {
                GlassCard {
                    var aiExpanded by rememberSaveable { mutableStateOf(false) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader("AI", "深度分析", "从「我在干嘛」的角度回顾你的一天。")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SecondaryAction(if (aiExpanded) "收起" else "展开") { aiExpanded = !aiExpanded }
                            ModuleRefreshButton(HubModule.AI, uiState.moduleStatus(HubModule.AI), uiState.syncing, onRefreshModule)
                        }
                    }
                    BulletGroup("关键摘要", summary.summaryBullets)
                    if (aiExpanded) {
                        BulletGroup("评分依据", summary.focusReasons)
                        BulletGroup("今日结论", summary.todayConclusion)
                        BulletGroup("我在干嘛", summary.whatAmIDoing)
                        BulletGroup("目标对照", summary.goalAlignment)
                        if (summary.principleViolations.isNotEmpty()) {
                            BulletGroup("⚠ 原则违反", summary.principleViolations)
                        }
                        if (summary.principleAlignments.isNotEmpty()) {
                            BulletGroup("✓ 原则符合", summary.principleAlignments)
                        }
                        BulletGroup("高价值行为", summary.highValueActions)
                        BulletGroup("低价值/分心行为", summary.lowValueActions)
                        if (summary.contentQuality.isNotEmpty()) {
                            BulletGroup("B站内容质量", summary.contentQuality)
                        }
                        BulletGroup("学习启发", summary.learningSignals)
                        if (summary.blindSpots.isNotEmpty()) {
                            BulletGroup("🔍 你可能忽视了", summary.blindSpots)
                        }
                        BulletGroup("明日规划", summary.tomorrowPlan)
                        BulletGroup("可执行清单", summary.actionChecklist)
                    }
                }
            }
        }

        InsightBlock.Usage -> {
            if (context.usageWeek.days.isNotEmpty()) {
                val weekDays = context.usageWeek.days
                val todayKey = context.dateKey
                var selectedDayKey by rememberSaveable { mutableStateOf(todayKey) }
                var selectedApp by rememberSaveable { mutableStateOf<String?>(null) }
                var showWeekView by rememberSaveable { mutableStateOf(false) }

                val dayData = weekDays.find { it.dateKey == selectedDayKey }
                    ?: weekDays.lastOrNull()
                    ?: context.usageToday
                val dayColorMap = remember(dayData.entries) {
                    buildAppColorMap(dayData.entries)
                }
                val dayIndex = weekDays.indexOfFirst { it.dateKey == selectedDayKey }
                val canGoPrev = dayIndex > 0
                val canGoNext = dayIndex < weekDays.lastIndex

                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "使用统计",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = if (showWeekView) "本周" else formatDuration(dayData.totalForegroundTimeMs),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SecondaryAction(if (showWeekView) "天" else "周") {
                                showWeekView = !showWeekView
                                selectedApp = null
                            }
                            ModuleRefreshButton(
                                module = HubModule.USAGE,
                                status = uiState.moduleStatus(HubModule.USAGE),
                                syncing = uiState.syncing,
                                onRefresh = onRefreshModule,
                            )
                        }
                    }

                    if (!showWeekView) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    if (canGoPrev) {
                                        selectedDayKey = weekDays[dayIndex - 1].dateKey
                                        selectedApp = null
                                    }
                                },
                                enabled = canGoPrev,
                            ) { Text("◀") }

                            Text(
                                text = if (selectedDayKey == todayKey) "今天" else selectedDayKey.takeLast(5),
                                style = MaterialTheme.typography.titleMedium,
                            )

                            androidx.compose.material3.TextButton(
                                onClick = {
                                    if (canGoNext) {
                                        selectedDayKey = weekDays[dayIndex + 1].dateKey
                                        selectedApp = null
                                    }
                                },
                                enabled = canGoNext,
                            ) { Text("▶") }
                        }

                        if (selectedDayKey != todayKey) {
                            androidx.compose.material3.TextButton(onClick = {
                                selectedDayKey = todayKey
                                selectedApp = null
                            }) {
                                Text("回到今天", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Text(
                            "夜间 ${formatDuration(dayData.nightUsageMs)} · 焦点 ${dayData.focusHourCount}h · 碎片 ${dayData.fragmentedHourCount}h · ${dayData.totalLaunchCount}次切换",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (dayData.hourlyBuckets.isNotEmpty()) {
                            AppTimelineChart(
                                hourlyBuckets = dayData.hourlyBuckets,
                                appColorMap = dayColorMap,
                                selectedPackage = selectedApp,
                            )
                        }

                        if (dayData.entries.isNotEmpty()) {
                            AppRankingList(
                                entries = dayData.entries,
                                appColorMap = dayColorMap,
                                selectedPackage = selectedApp,
                                onAppClick = { pkg ->
                                    selectedApp = if (selectedApp == pkg) null else pkg
                                },
                                maxItems = 5,
                            )
                        }
                    } else {
                        val weeklyTotals = weekDays.map { it.totalForegroundTimeMs.toFloat() / 60_000f }
                        MiniTrendBars(values = weeklyTotals)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            weekDays.forEach { day ->
                                Text(
                                    day.dateKey.takeLast(5),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        weekDays.reversed().forEach { day ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedDayKey = day.dateKey
                                        showWeekView = false
                                        selectedApp = null
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(day.dateKey.takeLast(5), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${formatDuration(day.totalForegroundTimeMs)} · ${day.totalLaunchCount}次 · 焦点${day.focusHourCount}h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (!showWeekView && dayData.hourlyBuckets.isNotEmpty()) {
                    GlassCard {
                        Text(
                            text = "使用强度分布",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        UsageIntensityHeatmap(
                            hourlyBuckets = dayData.hourlyBuckets,
                        )
                    }
                }
            }
        }

        InsightBlock.Sleep -> {
            if (context.usageToday.hourlyBuckets.isNotEmpty()) {
                val sleepData = remember(context.usageToday.hourlyBuckets, uiState.todayScreenEvents) {
                    inferSleep(
                        buckets = context.usageToday.hourlyBuckets,
                        screenEvents = uiState.todayScreenEvents,
                    )
                }
                if (sleepData != null) {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            SecondaryAction("刷新睡眠") { onRefreshScreenEvents() }
                        }
                        SleepCard(sleep = sleepData)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MetricPill("步数", "待接入")
                        }
                    }
                }
            }
        }

        InsightBlock.Bilibili -> {
            val bilibili = uiState.bilibiliSnapshot
            if (bilibili != null && bilibili.todayItems.isNotEmpty()) {
                val biliByDate = remember(bilibili.todayItems) {
                    bilibili.todayItems.groupBy { item ->
                        java.time.Instant.ofEpochSecond(item.viewAt)
                            .atZone(java.time.ZoneId.of("Asia/Shanghai"))
                            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                    }
                }
                val biliDates = remember(biliByDate) { biliByDate.keys.sortedDescending() }
                var biliDateIndex by rememberSaveable { mutableIntStateOf(0) }
                val biliCurrentDate = biliDates.getOrElse(biliDateIndex) { biliDates.firstOrNull() ?: "" }
                val biliDayItems = biliByDate[biliCurrentDate] ?: emptyList()
                val biliDaySeconds = biliDayItems.sumOf { it.watchedSeconds.toLong() }

                GlassCard(
                    accent = listOf(
                        Color(0xFFFB7299).copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeader(
                                "BILIBILI",
                                "观看历史",
                                "共 ${bilibili.videoCount} 个视频 · ${formatDuration(bilibili.totalWatchSeconds * 1000L)}",
                            )
                        }
                        SecondaryAction("刷新") { onRefreshBilibili() }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.TextButton(
                            onClick = { if (biliDateIndex < biliDates.lastIndex) biliDateIndex++ },
                            enabled = biliDateIndex < biliDates.lastIndex,
                        ) { Text("◀") }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (biliDateIndex == 0) "今天" else biliCurrentDate.takeLast(5),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "${biliDayItems.size} 个视频 · ${formatDuration(biliDaySeconds * 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        androidx.compose.material3.TextButton(
                            onClick = { if (biliDateIndex > 0) biliDateIndex-- },
                            enabled = biliDateIndex > 0,
                        ) { Text("▶") }
                    }

                    biliDayItems.take(8).forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("▶", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFB7299))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(item.authorName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val watchText = if (item.progress < 0) "看完" else "${formatDuration(item.watchedSeconds * 1000L)}/${formatDuration(item.duration * 1000L)}"
                                    Text(watchText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (item.tagName != null) {
                                        Text(item.tagName, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7299).copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                    if (biliDayItems.size > 8) {
                        Text("还有 ${biliDayItems.size - 8} 个视频", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (bilibili.topAuthors.isNotEmpty()) {
                        Text("本周常看 UP 主", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        bilibili.topAuthors.take(3).forEach { author ->
                            Text("• ${author.name} · ${author.count}个 · ${formatDuration(author.totalSeconds * 1000L)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (uiState.settings.bilibiliSessdata.isNotBlank() && bilibili == null) {
                GlassCard(
                    accent = listOf(
                        Color(0xFFFB7299).copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    ),
                ) {
                    SectionHeader("BILIBILI", "B站观看历史", "点击刷新拉取近 7 天数据")
                    PrimaryAction("刷新B站") { onRefreshBilibili() }
                }
            }
        }

        InsightBlock.Learning -> {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionHeader("LEARNING", "学习追踪", "Readwise 阅读 + 墨墨背单词")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ModuleRefreshButton(HubModule.READWISE, uiState.moduleStatus(HubModule.READWISE), uiState.syncing, onRefreshModule)
                        ModuleRefreshButton(HubModule.MAIMEMO, uiState.moduleStatus(HubModule.MAIMEMO), uiState.syncing, onRefreshModule)
                    }
                }
                MetricsRow(
                    "Readwise" to "${context.readwiseSnapshot.stats.total}条",
                    "墨墨记录" to "${context.maimemoSnapshot.stats.totalRecords}",
                    "今日新词" to "${context.maimemoSnapshot.stats.newToday}",
                    "待复习" to "${context.maimemoSnapshot.stats.pendingToday}",
                )

                val maimemoVolume = context.maimemoSnapshot.stats.sevenDayVolume.map { it.toFloat() }
                if (maimemoVolume.any { it > 0f }) {
                    Text("墨墨 7 天复习量", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MiniTrendBars(values = maimemoVolume)
                }

                context.readwiseSnapshot.groupedHighlights.take(2).forEach { group ->
                    Text("${group.dateKey} · ${group.highlights.size} 条", style = MaterialTheme.typography.titleMedium)
                    group.highlights.take(2).forEach { highlight ->
                        Text("• ${highlight.title ?: "Untitled"}: ${highlight.text}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        InsightBlock.Sync -> {
            GlassCard {
                SectionHeader("SYNC", "分发状态", "Telegram + GitHub 同步结果")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ModuleRefreshButton(HubModule.TELEGRAM, uiState.moduleStatus(HubModule.TELEGRAM), uiState.syncing, onRefreshModule)
                    ModuleRefreshButton(HubModule.GITHUB, uiState.moduleStatus(HubModule.GITHUB), uiState.syncing, onRefreshModule)
                }
                latestSnapshot.telegramResult?.let { telegram ->
                    StatusDot(
                        color = if (telegram.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        label = "Telegram: ${telegram.detail}",
                    )
                }
                latestSnapshot.githubResult?.let { github ->
                    StatusDot(
                        color = if (github.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        label = "GitHub: ${github.conclusion.ifBlank { github.detail }}",
                    )
                }
            }
        }

        InsightBlock.Issues -> {
            if (context.issues.isNotEmpty()) {
                GlassCard(
                    accent = listOf(
                        MaterialTheme.colorScheme.error.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    ),
                ) {
                    SectionHeader("ISSUES", "同步问题", null)
                    context.issues.forEach { issue ->
                        Text("• $issue", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfiguredInsightsScreen(
    uiState: HubUiState,
    onOpenUsageAccess: () -> Unit,
    onRefreshScreenEvents: () -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onRefreshBilibili: () -> Unit,
) {
    val latestSnapshot = uiState.latestSnapshot
    val visibleBlocks = remember(uiState.settings.insightBlockOrder, uiState.settings.hiddenInsightBlocks) {
        resolveInsightBlocks(uiState.settings)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.statusMessage != null && uiState.syncing) {
            GlassCard(
                accent = listOf(
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                ),
            ) {
                Text(uiState.statusMessage, style = MaterialTheme.typography.bodyMedium)
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (!uiState.usageAccessGranted) {
            GlassCard(
                accent = listOf(
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                ),
            ) {
                SectionHeader("权限", "Usage Stats 未授权", "授权后才能看到 App 使用时间线。")
                PrimaryAction("打开授权设置", onClick = onOpenUsageAccess)
            }
        }

        if (latestSnapshot == null) {
            GlassCard {
                SectionHeader("空状态", "还没有数据", "先去设置页填好参数，然后点「同步」。")
            }
            Spacer(modifier = Modifier.height(120.dp))
            return
        }

        visibleBlocks.forEach { block ->
            key(block.id) {
                InsightBlockContent(
                    block = block,
                    uiState = uiState,
                    latestSnapshot = latestSnapshot,
                    onRefreshScreenEvents = onRefreshScreenEvents,
                    onRefreshModule = onRefreshModule,
                    onRefreshBilibili = onRefreshBilibili,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ModuleRefreshButton(
    module: HubModule,
    status: ModuleUiStatus,
    syncing: Boolean,
    onRefresh: (HubModule) -> Unit,
) {
    val enabled = !syncing && !status.running
    val label = when {
        status.running -> "..."
        else -> "刷新"
    }
    SecondaryAction(label = label, enabled = enabled) { onRefresh(module) }
}

// ─── Journal Screen ─────────────────────────────────────────────────────────────

private val MoodEmojis = listOf("😠", "😔", "😐", "😊", "🤩")
private val MoodColors = listOf(
    Color(0xFFE53935), Color(0xFFFF9800), Color(0xFF9E9E9E),
    Color(0xFF4CAF50), Color(0xFFFFC107),
)

@Composable
private fun PreviewEditSegmentedControl(
    isPreviewMode: Boolean,
    onPreviewSelected: () -> Unit,
    onEditSelected: () -> Unit,
) {
    Row(
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                RoundedCornerShape(18.dp),
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val activeBrush = Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.90f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.86f),
            ),
        )
        val inactiveContainer = MaterialTheme.colorScheme.surface.copy(alpha = 0.22f)

        PreviewSegmentButton(
            label = "预览",
            active = isPreviewMode,
            activeBrush = activeBrush,
            inactiveColor = inactiveContainer,
            onClick = onPreviewSelected,
        )
        PreviewSegmentButton(
            label = "编辑",
            active = !isPreviewMode,
            activeBrush = activeBrush,
            inactiveColor = inactiveContainer,
            onClick = onEditSelected,
        )
    }
}

@Composable
private fun PreviewSegmentButton(
    label: String,
    active: Boolean,
    activeBrush: Brush,
    inactiveColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.Transparent else inactiveColor)
            .then(
                if (active) {
                    Modifier.background(activeBrush, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun JournalMarkdownSection(
    title: String,
    subtitle: String,
    textFieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    isPreviewMode: Boolean,
    onPreviewSelected: () -> Unit,
    onEditSelected: () -> Unit,
    fieldLabel: String,
    placeholder: String,
    emptyText: String,
    modifier: Modifier = Modifier,
    previewMinHeight: Dp = 112.dp,
    minLines: Int = 4,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            PreviewEditSegmentedControl(
                isPreviewMode = isPreviewMode,
                onPreviewSelected = onPreviewSelected,
                onEditSelected = onEditSelected,
            )
        }

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (isPreviewMode) {
            MarkdownPreviewCard(
                content = textFieldValue.text,
                modifier = Modifier.heightIn(min = previewMinHeight),
                emptyText = emptyText,
            )
        } else {
            androidx.compose.material3.OutlinedTextField(
                value = textFieldValue,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(fieldLabel) },
                placeholder = { Text(placeholder) },
                minLines = minLines,
                singleLine = false,
            )
            MarkdownToolbar(
                textFieldValue = textFieldValue,
                onValueChange = onValueChange,
            )
        }
    }
}

@Composable
private fun JournalActionBar(
    entryCount: Int,
    hasImage: Boolean,
    hasDraft: Boolean,
    onExport: () -> Unit,
    onSave: () -> Unit,
    saveLabel: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                    ),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .background(
                brush = Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    ),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "ACTIONS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = if (hasDraft) "把今天的片段收进日记，再决定要不要导出。" else "写下几句、选一张图，今天这一页就会开始有形状。",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "累计 $entryCount 篇 · 导出为 Markdown 文件",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (hasImage) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = if (hasImage) "已附图" else "纯文字草稿",
                style = MaterialTheme.typography.labelLarge,
                color = if (hasImage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = if (hasDraft) "草稿就绪，可以直接保存。" else "还没有可保存的内容。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SecondaryAction("导出 Markdown") { onExport() }
            PrimaryAction(
                label = saveLabel,
                enabled = hasDraft,
                onClick = onSave,
            )
        }
    }
}

@Composable
private fun JournalScreen(
    recentEntries: List<JournalEntryEntity>,
    monthMoods: List<com.a1157.mobilehub.core.JournalMoodSummary>,
    journalCount: Int,
    onSave: (String, Int, String, String?, String, String) -> Unit,
    onExport: suspend () -> String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val markdown = onExport()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                    writer.write(markdown)
                }
            }
        }
    }
    val today = remember { java.time.LocalDate.now().toString() }

    // Which date is being edited — defaults to today, can switch to any past date
    var editingDate by rememberSaveable { mutableStateOf(today) }
    val isToday = editingDate == today
    val editingEntry = recentEntries.find { it.dateKey == editingDate }

    var selectedMood by rememberSaveable { mutableIntStateOf(editingEntry?.mood ?: 0) }
    var smallJoy by rememberSaveable { mutableStateOf(editingEntry?.smallJoy ?: "") }
    var journalPreviewMode by rememberSaveable { mutableStateOf(true) }
    var journalTextFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(editingEntry?.text ?: "", TextRange((editingEntry?.text ?: "").length)))
    }
    val journalText = journalTextFieldValue.text
    var thoughtsPreviewMode by rememberSaveable { mutableStateOf(true) }
    var thoughtsFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(editingEntry?.thoughts ?: "", TextRange((editingEntry?.thoughts ?: "").length)))
    }
    val thoughtsText = thoughtsFieldValue.text
    var imageUri by rememberSaveable { mutableStateOf(editingEntry?.imageUri) }
    var imageReloadKey by rememberSaveable { mutableIntStateOf(0) }

    // Image picker
    val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            imageUri = uri.toString()
            imageReloadKey += 1
        }
    }

    // Sync form when editing date or entry changes
    LaunchedEffect(editingDate, editingEntry) {
        selectedMood = editingEntry?.mood ?: 0
        smallJoy = editingEntry?.smallJoy ?: ""
        journalPreviewMode = true
        thoughtsPreviewMode = true
        val text = editingEntry?.text ?: ""
        journalTextFieldValue = TextFieldValue(text = text, selection = TextRange(text.length))
        val thoughts = editingEntry?.thoughts ?: ""
        thoughtsFieldValue = TextFieldValue(text = thoughts, selection = TextRange(thoughts.length))
        imageUri = editingEntry?.imageUri
        imageReloadKey += 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Entry editor ──
        GlassCard(
            accent = listOf(
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            ),
        ) {
            // Date header — show which date is being edited, with "回到今天" button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (isToday) "TODAY" else editingDate,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = if (isToday) "今日记录" else "编辑 $editingDate",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (editingEntry != null) {
                        Text(
                            "已有记录，可修改",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!isToday) {
                    SecondaryAction("回到今天") { editingDate = today }
                }
            }

            // Mood selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MoodEmojis.forEachIndexed { index, emoji ->
                    val mood = index + 1
                    val isSelected = selectedMood == mood
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 56.dp else 48.dp)
                            .background(
                                if (isSelected) MoodColors[index].copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                shape = androidx.compose.foundation.shape.CircleShape,
                            )
                            .then(
                                if (isSelected) Modifier.border(
                                    2.dp, MoodColors[index],
                                    androidx.compose.foundation.shape.CircleShape,
                                ) else Modifier
                            )
                            .clickable { selectedMood = if (selectedMood == mood) 0 else mood },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji, style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }

            // Small joy
            androidx.compose.material3.OutlinedTextField(
                value = smallJoy,
                onValueChange = { smallJoy = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("今日小确幸 ✨") },
                placeholder = { Text("记录一件让你开心的小事...") },
                minLines = 1,
                maxLines = 3,
                singleLine = false,
            )

            JournalMarkdownSection(
                title = "内容",
                subtitle = "正文默认保持预览，避免一进来就出现闪烁光标。",
                textFieldValue = journalTextFieldValue,
                onValueChange = { journalTextFieldValue = it },
                isPreviewMode = journalPreviewMode,
                onPreviewSelected = { journalPreviewMode = true },
                onEditSelected = {
                    journalPreviewMode = false
                    journalTextFieldValue = journalTextFieldValue.copy(
                        selection = TextRange(journalTextFieldValue.text.length),
                    )
                },
                fieldLabel = "内容（支持 Markdown）",
                placeholder = "今天发生了什么？",
                emptyText = "还没有写内容，切到编辑开始记录。",
                previewMinHeight = 112.dp,
                minLines = 4,
            )

            JournalMarkdownSection(
                title = "今日想法",
                subtitle = "记录灵感、待办、思考，后续可提炼到原则页的洞见精选。",
                textFieldValue = thoughtsFieldValue,
                onValueChange = { thoughtsFieldValue = it },
                isPreviewMode = thoughtsPreviewMode,
                onPreviewSelected = { thoughtsPreviewMode = true },
                onEditSelected = {
                    thoughtsPreviewMode = false
                    thoughtsFieldValue = thoughtsFieldValue.copy(
                        selection = TextRange(thoughtsFieldValue.text.length),
                    )
                },
                fieldLabel = "今日想法（支持 Markdown）",
                placeholder = "- [ ] 明天先做什么\n- 一个突然想到的点子",
                emptyText = "还没有今日想法，切到编辑开始记录。",
                previewMinHeight = 112.dp,
                minLines = 3,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SecondaryAction("选择图片") {
                    imagePicker.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                }
                if (imageUri != null) {
                    SecondaryAction("移除图片") { imageUri = null }
                }
            }

            imageUri?.let { uriString ->
                val imageModel = remember(uriString, imageReloadKey) {
                    if (uriString.startsWith("/")) {
                        java.io.File(uriString)
                    } else {
                        android.net.Uri.parse(uriString)
                    }
                }
                val painter = coil.compose.rememberAsyncImagePainter(imageModel)
                if (painter.state is AsyncImagePainter.State.Error) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "图片已失效，请重新选择",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    androidx.compose.foundation.Image(
                        painter = painter,
                        contentDescription = "日记附图",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                }
            }

            val canSave = selectedMood > 0 || smallJoy.isNotBlank() || journalText.isNotBlank() || thoughtsText.isNotBlank()
            JournalActionBar(
                entryCount = journalCount,
                hasImage = imageUri != null,
                hasDraft = canSave,
                onExport = {
                    exportLauncher.launch("life-hub-journal-${java.time.LocalDate.now()}.md")
                },
                onSave = {
                    onSave(editingDate, selectedMood, journalText, imageUri, smallJoy, thoughtsText)
                },
                saveLabel = if (editingEntry != null) "更新" else "保存",
            )
        }

        // ── Mood calendar ──
        GlassCard {
            val realNow = remember { java.time.LocalDate.now() }
            var calendarMonth by remember { mutableStateOf(java.time.YearMonth.from(realNow)) }
            val isCurrentMonth = calendarMonth == java.time.YearMonth.from(realNow)

            // Month navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.TextButton(onClick = { calendarMonth = calendarMonth.minusMonths(1) }) {
                    Text("◀")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${calendarMonth.year}年${calendarMonth.monthValue}月",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "共 $journalCount 篇日记 · 点击日期编辑",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                androidx.compose.material3.TextButton(
                    onClick = { calendarMonth = calendarMonth.plusMonths(1) },
                    enabled = !isCurrentMonth,
                ) {
                    Text("▶")
                }
            }

            val daysInMonth = calendarMonth.lengthOfMonth()
            val startDayOfWeek = calendarMonth.atDay(1).dayOfWeek.value % 7

            // Weekday headers
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }

            // Calendar grid
            val moodMap = monthMoods.associate { it.dateKey to it.mood }
            var dayIndex = 1
            val rows = (startDayOfWeek + daysInMonth + 6) / 7

            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        if (cellIndex < startDayOfWeek || dayIndex > daysInMonth) {
                            Box(modifier = Modifier.weight(1f).height(36.dp))
                        } else {
                            val dateKey = "${calendarMonth.year}-${"%02d".format(calendarMonth.monthValue)}-${"%02d".format(dayIndex)}"
                            val mood = moodMap[dateKey]
                            val isTodayCell = isCurrentMonth && dayIndex == realNow.dayOfMonth
                            val isEditing = dateKey == editingDate
                            val isFuture = calendarMonth.atDay(dayIndex).isAfter(realNow)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .then(
                                        if (!isFuture) Modifier.clickable { editingDate = dateKey }
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (mood != null && mood in 1..5) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(
                                                MoodColors[mood - 1].copy(alpha = 0.25f),
                                                androidx.compose.foundation.shape.CircleShape,
                                            ),
                                    )
                                }
                                if (isEditing) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .border(
                                                2.dp,
                                                MaterialTheme.colorScheme.primary,
                                                androidx.compose.foundation.shape.CircleShape,
                                            ),
                                    )
                                }
                                Text(
                                    text = dayIndex.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isTodayCell) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                        isTodayCell -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            dayIndex++
                        }
                    }
                }
            }

            // "回到本月" button when browsing other months
            if (!isCurrentMonth) {
                androidx.compose.material3.TextButton(onClick = { calendarMonth = java.time.YearMonth.from(realNow) }) {
                    Text("回到本月")
                }
            }
        }

        // ── 心情统计 ──
        if (monthMoods.isNotEmpty()) {
            GlassCard {
                SectionHeader("MOOD STATS", "心情统计", "本月情绪分布")

                val moodCounts = IntArray(6) // index 0 unused, 1-5 = mood levels
                monthMoods.forEach { if (it.mood in 1..5) moodCounts[it.mood]++ }
                val totalWithMood = moodCounts.sum()
                val avgMood = if (totalWithMood > 0) monthMoods.filter { it.mood in 1..5 }.map { it.mood }.average() else 0.0

                // Average mood
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    MetricPill("平均心情", "%.1f / 5".format(avgMood))
                    MetricPill("记录天数", "$totalWithMood 天")
                }

                // Mood distribution bars
                for (level in 5 downTo 1) {
                    val count = moodCounts[level]
                    val ratio = if (totalWithMood > 0) count.toFloat() / totalWithMood else 0f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(MoodEmojis[level - 1], style = MaterialTheme.typography.bodyMedium)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MoodColors[level - 1].copy(alpha = 0.7f)),
                            )
                        }
                        Text(
                            "$count",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        // ── Recent entries ──
        if (recentEntries.isNotEmpty()) {
            GlassCard {
                SectionHeader("RECENT", "最近日记", "点击条目可编辑")
                recentEntries.take(10).forEach { entry ->
                    val moodEmoji = if (entry.mood in 1..5) MoodEmojis[entry.mood - 1] else "📝"
                    val isEditing = entry.dateKey == editingDate
                    val hasJoy = entry.smallJoy.isNotBlank()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isEditing) Modifier.background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                                    RoundedCornerShape(8.dp),
                                ) else Modifier
                            )
                            .clickable { editingDate = entry.dateKey }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(moodEmoji, style = MaterialTheme.typography.bodyLarge)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${entry.dateKey}${if (hasJoy) " ✨" else ""}${if (isEditing) " ← 编辑中" else ""}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (entry.text.isNotBlank()) {
                                MarkdownPreviewCard(
                                    content = entry.text,
                                    modifier = Modifier.padding(top = 4.dp),
                                    emptyText = "",
                                    maxHeight = 104.dp,
                                    showFade = true,
                                )
                            }
                        }
                        if (entry.imageUri != null) {
                            val imageModel = remember(entry.imageUri) {
                                if (entry.imageUri.startsWith("/")) {
                                    val imageFile = java.io.File(entry.imageUri)
                                    val thumbFile = java.io.File(context.filesDir, "journal_thumbs/${imageFile.name}")
                                    if (thumbFile.exists()) thumbFile else imageFile
                                } else {
                                    android.net.Uri.parse(entry.imageUri)
                                }
                            }
                            val painter = coil.compose.rememberAsyncImagePainter(imageModel)
                            if (painter.state is AsyncImagePainter.State.Error) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("失效", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                androidx.compose.foundation.Image(
                                    painter = painter,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

// ─── Principles Screen ──────────────────────────────────────────────────────────

private val PrincipleCategories = listOf(
    "insight" to "洞见精选",
    "behavior" to "行为原则",
    "goal" to "目标",
)

private data class ThoughtCandidate(
    val dateKey: String,
    val content: String,
)

private fun buildThoughtCandidates(
    recentEntries: List<JournalEntryEntity>,
    existingInsights: Set<String>,
): List<ThoughtCandidate> {
    return recentEntries
        .flatMap { entry ->
            entry.thoughts.lineSequence()
                .mapNotNull { line ->
                    normalizeThoughtCandidate(line)?.takeIf { it !in existingInsights }
                        ?.let { ThoughtCandidate(entry.dateKey, it) }
                }
                .toList()
        }
        .distinctBy { it.content }
}

private fun normalizeThoughtCandidate(line: String): String? {
    val trimmed = line.trim()
    if (trimmed.isBlank()) return null

    val normalized = trimmed
        .replaceFirst(Regex("^[-*] \\[[ xX]\\]\\s*"), "")
        .replaceFirst(Regex("^[-*]\\s+"), "")
        .replaceFirst(Regex("^\\d+\\.\\s+"), "")
        .replaceFirst(Regex("^#+\\s*"), "")
        .trim()

    return normalized.ifBlank { null }
}

@Composable
private fun PrinciplesScreen(
    principles: List<PrincipleEntity>,
    recentEntries: List<JournalEntryEntity>,
    onAdd: (String, String) -> Unit,
    onUpdate: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggle: (Long) -> Unit,
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showThoughtPicker by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val existingInsights = remember(principles) {
        principles
            .asSequence()
            .filter { it.category == "insight" }
            .map { it.content.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val thoughtCandidates = remember(recentEntries, existingInsights) {
        buildThoughtCandidates(recentEntries, existingInsights)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Add button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("原则", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            PrimaryAction("+ 新增") { showAddDialog = true }
        }

        // Group by category
        PrincipleCategories.forEach { (category, label) ->
            val items = principles.filter { it.category == category }

            GlassCard(
                accent = when (category) {
                    "behavior" -> listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    )
                    "goal" -> listOf(
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    )
                    else -> listOf(
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    )
                },
            ) {
                val icon = when (category) {
                    "behavior" -> "📌"
                    "goal" -> "🎯"
                    else -> "💡"
                }
                val subtitle = when (category) {
                    "goal" -> if (items.isEmpty()) "长期目标已统一管理在这里" else "${items.size} 条"
                    "insight" -> if (items.isEmpty()) "把日记里的想法提炼成可复用洞见" else "${items.size} 条"
                    else -> if (items.isEmpty()) "点击右上角「+ 新增」添加" else "${items.size} 条"
                }
                SectionHeader(
                    label.uppercase(),
                    label,
                    subtitle,
                )

                items.forEach { principle ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingId = principle.id }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(icon, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = principle.content,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                            color = if (principle.isActive) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                }

                if (category == "insight") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SecondaryAction(
                        label = if (thoughtCandidates.isEmpty()) "暂无可提炼内容" else "从日记提炼",
                        enabled = thoughtCandidates.isNotEmpty(),
                        onClick = { showThoughtPicker = true },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }

    // ── Add dialog ──
    if (showAddDialog) {
        PrincipleEditDialog(
            title = "新增原则",
            initialContent = "",
            initialCategory = "behavior",
            onDismiss = { showAddDialog = false },
            onConfirm = { category, content ->
                onAdd(category, content)
                showAddDialog = false
            },
            onDelete = null,
        )
    }

    if (showThoughtPicker) {
        ThoughtPickerDialog(
            candidates = thoughtCandidates,
            onPick = { content ->
                onAdd("insight", content)
                showThoughtPicker = false
            },
            onDismiss = { showThoughtPicker = false },
        )
    }

    // ── Edit dialog ──
    editingId?.let { id ->
        val principle = principles.find { it.id == id }
        if (principle != null) {
            PrincipleEditDialog(
                title = "编辑",
                initialContent = principle.content,
                initialCategory = principle.category,
                onDismiss = { editingId = null },
                onConfirm = { _, content ->
                    onUpdate(id, content)
                    editingId = null
                },
                onDelete = {
                    onDelete(id)
                    editingId = null
                },
            )
        }
    }
}

@Composable
private fun ThoughtPickerDialog(
    candidates: List<ThoughtCandidate>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择想法提炼为洞见") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (candidates.isEmpty()) {
                    Text(
                        text = "最近没有可提炼的新想法。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    candidates.forEach { candidate ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f),
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable { onPick(candidate.content) }
                                .padding(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = candidate.dateKey,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = candidate.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PrincipleEditDialog(
    title: String,
    initialContent: String,
    initialCategory: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var content by remember { mutableStateOf(initialContent) }
    var selectedCategory by remember { mutableStateOf(initialCategory) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Category selector
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrincipleCategories.forEach { (key, label) ->
                        val selected = selectedCategory == key
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    RoundedCornerShape(16.dp),
                                )
                                .clickable { selectedCategory = key }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                androidx.compose.material3.OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("内容") },
                    minLines = 3,
                    singleLine = false,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedCategory, content) },
                enabled = content.isNotBlank(),
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("取消")
                }
            }
        },
    )
}

// ─── Settings Screen ────────────────────────────────────────────────────────────

@Composable
private fun SettingsScreen(
    uiState: HubUiState,
    onOpenUsageAccess: () -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onTestAi: (AppSettings) -> Unit,
    onTestGithub: (AppSettings) -> Unit,
) {
    var form by remember(uiState.settings) { mutableStateOf(SettingsForm.fromSettings(uiState.settings)) }
    LaunchedEffect(uiState.settings) {
        form = SettingsForm.fromSettings(uiState.settings)
    }
    val currentSettings = form.toSettings()

    var readwiseOpen by rememberSaveable { mutableStateOf(false) }
    var maimemoOpen by rememberSaveable { mutableStateOf(false) }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    var telegramOpen by rememberSaveable { mutableStateOf(false) }
    var githubOpen by rememberSaveable { mutableStateOf(false) }
    var bilibiliOpen by rememberSaveable { mutableStateOf(false) }
    var policyOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── System ──
        GlassCard {
            SectionHeader("SYSTEM", "设备权限", "Usage Access 用来生成 App 使用时间线。")
            MetricsRow("Usage Access" to if (uiState.usageAccessGranted) "已授权" else "未授权")
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PrimaryAction("打开 Usage Access 设置", onClick = onOpenUsageAccess)
                ModuleRefreshButton(HubModule.USAGE, uiState.moduleStatus(HubModule.USAGE), uiState.syncing, onRefreshModule)
            }
        }

        // ── Readwise ──
        CollapsibleGlassCard("READWISE", "阅读高亮", if (form.readwiseToken.isNotBlank()) "已配置" else "未配置", readwiseOpen, { readwiseOpen = !readwiseOpen }) {
            SettingField("Readwise Token", form.readwiseToken, "rw_xxx", secret = true) { form = form.copy(readwiseToken = it) }
            SettingField("Page Size", form.readwisePageSize, "100", keyboardType = KeyboardType.Number, error = validateInt(form.readwisePageSize, 1, 1000)) { form = form.copy(readwisePageSize = it.filter(Char::isDigit)) }
            SettingField("Window Days", form.readwiseWindowDays, "3", keyboardType = KeyboardType.Number, error = validateInt(form.readwiseWindowDays, 1, 90)) { form = form.copy(readwiseWindowDays = it.filter(Char::isDigit)) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.READWISE))
        }

        // ── Maimemo ──
        CollapsibleGlassCard("MAIMEMO", "墨墨背单词", if (form.maimemoToken.isNotBlank()) "已配置" else "未配置", maimemoOpen, { maimemoOpen = !maimemoOpen }) {
            SettingField("Maimemo Token", form.maimemoToken, "mm_xxx", secret = true) { form = form.copy(maimemoToken = it) }
            SettingField("Today Limit", form.maimemoTodayLimit, "120", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoTodayLimit, 1, 500)) { form = form.copy(maimemoTodayLimit = it.filter(Char::isDigit)) }
            SettingField("Record Limit", form.maimemoRecordLimit, "300", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoRecordLimit, 1, 500)) { form = form.copy(maimemoRecordLimit = it.filter(Char::isDigit)) }
            SettingField("Focus Limit", form.maimemoFocusLimit, "8", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoFocusLimit, 1, 50)) { form = form.copy(maimemoFocusLimit = it.filter(Char::isDigit)) }
            SettingField("Enrich Limit", form.maimemoEnrichLimit, "8", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoEnrichLimit, 1, 50)) { form = form.copy(maimemoEnrichLimit = it.filter(Char::isDigit)) }
            SettingField("Window Days", form.maimemoWindowDays, "14", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoWindowDays, 1, 90)) { form = form.copy(maimemoWindowDays = it.filter(Char::isDigit)) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.MAIMEMO))
        }

        // ── AI ──
        CollapsibleGlassCard("AI", "OpenAI-Compatible", if (form.openAiApiKey.isNotBlank()) "已配置" else "未配置", aiOpen, { aiOpen = !aiOpen }) {
            SettingField("Base URL", form.openAiBaseUrl, "https://api.openai.com/v1") { form = form.copy(openAiBaseUrl = it) }
            SettingField("API Key", form.openAiApiKey, "sk-xxx", secret = true) { form = form.copy(openAiApiKey = it) }
            SettingField("Model", form.openAiModel, "gpt-4o-mini") { form = form.copy(openAiModel = it) }
            SettingField("Timeout Seconds", form.openAiTimeoutSeconds, "90", keyboardType = KeyboardType.Number, error = validateInt(form.openAiTimeoutSeconds, 5, 600)) { form = form.copy(openAiTimeoutSeconds = it.filter(Char::isDigit)) }
            ToggleRow(
                title = "Prefer Stream",
                summary = "支持 SSE 时优先流式渲染。",
                checked = form.openAiPreferStream,
                onCheckedChange = { form = form.copy(openAiPreferStream = it) },
            )
            SettingField(
                "Prompt Template",
                form.openAiPromptTemplate,
                "保留 {{date}} 和 {{context_json}} 占位符",
                singleLine = false,
                minLines = 6,
            ) { form = form.copy(openAiPromptTemplate = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryAction("测试 AI", enabled = !uiState.testingAi) { onTestAi(currentSettings) }
                ModuleRefreshButton(HubModule.AI, uiState.moduleStatus(HubModule.AI), uiState.syncing, onRefreshModule)
            }
            uiState.aiTestResult?.let { result ->
                Text(
                    "${if (result.success) "成功" else "失败"} | ${result.httpCode ?: "N/A"} | ${result.latencyMs}ms | ${result.detail}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (result.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            ModuleStatusLine(uiState.moduleStatus(HubModule.AI))
        }

        // ── Telegram ──
        CollapsibleGlassCard("TELEGRAM", "即时推送", if (form.telegramBotToken.isNotBlank()) "已配置" else "未配置", telegramOpen, { telegramOpen = !telegramOpen }) {
            SettingField("Bot Token", form.telegramBotToken, "123456:ABC-xxx", secret = true) { form = form.copy(telegramBotToken = it) }
            SettingField("Chat ID", form.telegramChatId, "-1001234567890") { form = form.copy(telegramChatId = it) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.TELEGRAM))
        }

        // ── GitHub ──
        CollapsibleGlassCard("GITHUB", "Obsidian 同步", if (form.githubToken.isNotBlank()) "已配置" else "未配置", githubOpen, { githubOpen = !githubOpen }) {
            SettingField("GitHub Token", form.githubToken, "ghp_xxx 或 github_pat_xxx", secret = true) { form = form.copy(githubToken = it) }
            Text(
                "获取方式: GitHub → Settings → Developer settings → Personal access tokens → Fine-grained tokens → 对目标 repo 给 Contents: Read and write 权限",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingField("Owner", form.githubOwner, "your-username") { form = form.copy(githubOwner = it) }
            SettingField("Repo", form.githubRepo, "my-obsidian-vault") { form = form.copy(githubRepo = it) }
            SettingField("Branch", form.githubBranch, "main") { form = form.copy(githubBranch = it) }
            SettingField("Path Template", form.githubBasePathTemplate, "DailyReviews/{yyyy}/{MM}/{yyyy-MM-dd}.md") { form = form.copy(githubBasePathTemplate = it) }
            SettingField("Commit Template", form.githubCommitMessageTemplate, "docs: add review for {yyyy-MM-dd}") { form = form.copy(githubCommitMessageTemplate = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryAction("测试 GitHub", enabled = !uiState.testingGithub) { onTestGithub(currentSettings) }
                ModuleRefreshButton(HubModule.GITHUB, uiState.moduleStatus(HubModule.GITHUB), uiState.syncing, onRefreshModule)
            }
            uiState.githubTestResult?.let { probe ->
                Text(
                    "${if (probe.success) "成功" else "失败"} | repo=${probe.repoHttpCode ?: "N/A"} | ${probe.detail}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (probe.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            ModuleStatusLine(uiState.moduleStatus(HubModule.GITHUB))
        }

        // ── Bilibili ──
        CollapsibleGlassCard("BILIBILI", "B站观看历史", if (form.bilibiliSessdata.isNotBlank()) "已配置" else "未配置", bilibiliOpen, { bilibiliOpen = !bilibiliOpen }) {
            var showBiliLogin by rememberSaveable { mutableStateOf(false) }

            if (form.bilibiliSessdata.isNotBlank()) {
                Text(
                    "SESSDATA 已配置（${form.bilibiliSessdata.take(8)}...）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryAction("登录B站获取") { showBiliLogin = true }
                if (form.bilibiliSessdata.isNotBlank()) {
                    SecondaryAction("清除") { form = form.copy(bilibiliSessdata = "") }
                }
            }

            SettingField(
                "SESSDATA（手动输入）",
                form.bilibiliSessdata,
                "也可以手动粘贴 SESSDATA 值",
                secret = true,
            ) { form = form.copy(bilibiliSessdata = it) }

            if (showBiliLogin) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showBiliLogin = false },
                    confirmButton = {},
                    text = {
                        BilibiliLoginScreen(
                            onSessionObtained = { sessdata ->
                                form = form.copy(bilibiliSessdata = sessdata)
                                showBiliLogin = false
                            },
                            onDismiss = { showBiliLogin = false },
                        )
                    },
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
            }
        }

        val orderedInsightBlocks = resolveInsightBlockOrder(form.insightBlockOrder)
        val hiddenInsightBlockIds = form.hiddenInsightBlocks.toSet()
        InsightLayoutSettingsCard(
            orderedBlocks = orderedInsightBlocks,
            hiddenBlockIds = hiddenInsightBlockIds,
            onMoveUp = { blockId ->
                val updatedOrder = resolveInsightBlockOrder(form.insightBlockOrder).map { it.id }.toMutableList()
                val index = updatedOrder.indexOf(blockId)
                if (index > 0) {
                    java.util.Collections.swap(updatedOrder, index, index - 1)
                    form = form.copy(insightBlockOrder = updatedOrder)
                }
            },
            onMoveDown = { blockId ->
                val updatedOrder = resolveInsightBlockOrder(form.insightBlockOrder).map { it.id }.toMutableList()
                val index = updatedOrder.indexOf(blockId)
                if (index in 0 until updatedOrder.lastIndex) {
                    java.util.Collections.swap(updatedOrder, index, index + 1)
                    form = form.copy(insightBlockOrder = updatedOrder)
                }
            },
            onVisibilityChange = { blockId, visible ->
                val updatedOrder = resolveInsightBlockOrder(form.insightBlockOrder).map { it.id }
                val updatedHidden = form.hiddenInsightBlocks.toMutableSet().apply {
                    if (visible) remove(blockId) else add(blockId)
                }
                form = form.copy(hiddenInsightBlocks = updatedOrder.filter { it in updatedHidden })
            },
        )

        // ── Policy ──
        CollapsibleGlassCard("POLICY", "调度与保留", "本地数据保留策略", policyOpen, { policyOpen = !policyOpen }) {
            ToggleRow(
                title = "启用周期同步",
                summary = "后台通过 WorkManager 周期刷新。",
                checked = form.periodicSyncEnabled,
                onCheckedChange = { form = form.copy(periodicSyncEnabled = it) },
            )
            SettingField("Sync Interval Hours", form.syncIntervalHours, "6", keyboardType = KeyboardType.Number, error = validateInt(form.syncIntervalHours, 1, 48)) { form = form.copy(syncIntervalHours = it.filter(Char::isDigit)) }
            SettingField("Retention Days", form.retentionDays, "3", keyboardType = KeyboardType.Number, error = validateInt(form.retentionDays, 1, 30)) { form = form.copy(retentionDays = it.filter(Char::isDigit)) }
            SettingField("Usage Top Packages", form.usageStatsTopPackages, "8", keyboardType = KeyboardType.Number, error = validateInt(form.usageStatsTopPackages, 1, 50)) { form = form.copy(usageStatsTopPackages = it.filter(Char::isDigit)) }
        }

        // ── Save ──
        val hasValidationErrors = listOf(
            form.readwisePageSize to (1 to 1000),
            form.readwiseWindowDays to (1 to 90),
            form.maimemoTodayLimit to (1 to 500),
            form.maimemoRecordLimit to (1 to 500),
            form.maimemoFocusLimit to (1 to 50),
            form.maimemoEnrichLimit to (1 to 50),
            form.maimemoWindowDays to (1 to 90),
            form.openAiTimeoutSeconds to (5 to 600),
            form.syncIntervalHours to (1 to 48),
            form.retentionDays to (1 to 30),
            form.usageStatsTopPackages to (1 to 50),
        ).any { (value, range) -> validateInt(value, range.first, range.second) != null }

        PrimaryAction(
            label = "保存配置",
            enabled = currentSettings != uiState.settings && !hasValidationErrors,
            onClick = { onSaveSettings(currentSettings) },
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ModuleStatusLine(status: ModuleUiStatus) {
    val message = status.lastMessage ?: return
    val finishedAt = status.lastFinishedAtEpochMs?.let { formatTimestamp(it) }
    val color = when (status.lastSuccess) {
        true -> MaterialTheme.colorScheme.primary
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = buildString {
            append(message)
            if (finishedAt != null) append(" · $finishedAt")
            if (status.marksSummaryStale) append(" · AI 总结已过期")
        },
        style = MaterialTheme.typography.labelLarge,
        color = color,
    )
}
