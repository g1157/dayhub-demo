package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableLongStateOf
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
import com.a1157.mobilehub.core.DetectableRuleConditionEntity
import com.a1157.mobilehub.core.DetectableRuleRuntimeEntity
import com.a1157.mobilehub.core.DetectableRuleType
import com.a1157.mobilehub.core.Defaults
import com.a1157.mobilehub.core.ExperimentalWhuPageCapture
import com.a1157.mobilehub.core.HubModule
import com.a1157.mobilehub.core.JournalEntryEntity
import com.a1157.mobilehub.core.PrincipleEntity
import com.a1157.mobilehub.core.PrincipleRuleEntity
import com.a1157.mobilehub.core.PrincipleRuleKind
import com.a1157.mobilehub.core.calculateAcademicWeek
import com.a1157.mobilehub.core.resolveTodayCourses
import com.a1157.mobilehub.core.resolveWeekCourses
import java.time.Instant
import java.time.LocalDate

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
    onTestWebDav: (AppSettings) -> Unit,
    onListRecentWebDavBackups: (AppSettings) -> Unit,
    onBackupToWebDav: (AppSettings) -> Unit,
    onRestoreLatestWebDavBackup: (AppSettings) -> Unit,
    onImportCourseSchedule: (android.net.Uri) -> Unit,
    onImportExperimentalWhuSchedule: (ExperimentalWhuPageCapture) -> Unit,
    onClearCourseSchedule: () -> Unit,
    onSyncNow: () -> Unit,
    onRefreshScreenEvents: () -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onTestAi: (AppSettings) -> Unit,
    onTestGithub: (AppSettings) -> Unit,
    onSaveJournal: (String, Int, String, String?, String, String) -> Unit,
    onExportJournal: suspend () -> String,
    onPickJournalImage: suspend (android.net.Uri) -> String?,
    onCleanupOrphanJournalImage: (String?) -> Unit,
    onAddPrinciple: (String, String) -> Unit,
    onUpdatePrinciple: (Long, String) -> Unit,
    onDeletePrinciple: (Long) -> Unit,
    onTogglePrinciple: (Long) -> Unit,
    onAddPrincipleRule: (Long, PrincipleRuleKind, String, String) -> Unit,
    onUpdatePrincipleRule: (Long, String, String) -> Unit,
    onDeletePrincipleRule: (Long) -> Unit,
    onTogglePrincipleRule: (Long) -> Unit,
    onAddDetectableRuleCondition: (Long, String, DetectableRuleType, Long?, Int?, Int?, Int?, Int) -> Unit,
    onUpdateDetectableRuleCondition: (Long, String, DetectableRuleType, Long?, Int?, Int?, Int?, Int) -> Unit,
    onDeleteDetectableRuleCondition: (Long) -> Unit,
    onToggleDetectableRuleCondition: (Long, Boolean) -> Unit,
    onRunDetectableRuleCheck: () -> Unit,
    onRefreshBilibili: () -> Unit = {},
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = LifeHubTab.entries[selectedTabIndex]
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showWhuExperimentalImport by rememberSaveable { mutableStateOf(false) }

    if (showWhuExperimentalImport) {
        WhuExperimentalImportScreen(
            onImportCapture = {
                onImportExperimentalWhuSchedule(it)
                showWhuExperimentalImport = false
            },
            onDismiss = { showWhuExperimentalImport = false },
        )
        return
    }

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
                    onTestWebDav = onTestWebDav,
                    onListRecentWebDavBackups = onListRecentWebDavBackups,
                    onBackupToWebDav = onBackupToWebDav,
                    onRestoreLatestWebDavBackup = onRestoreLatestWebDavBackup,
                    onImportCourseSchedule = onImportCourseSchedule,
                    onStartWhuExperimentalImport = {
                        showSettings = false
                        showWhuExperimentalImport = true
                    },
                    onClearCourseSchedule = onClearCourseSchedule,
                    onRefreshModule = onRefreshModule,
                    onRunDetectableRuleCheck = onRunDetectableRuleCheck,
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
                    onPickImage = onPickJournalImage,
                    onCleanupOrphanImage = onCleanupOrphanJournalImage,
                )

                LifeHubTab.PRINCIPLES -> PrinciplesScreen(
                    principles = uiState.principles,
                    principleRules = uiState.principleRules,
                    detectableRuleConditions = uiState.detectableRuleConditions,
                    detectableRuleRuntimes = uiState.detectableRuleRuntimes,
                    recentEntries = uiState.recentJournalEntries,
                    onAdd = onAddPrinciple,
                    onUpdate = onUpdatePrinciple,
                    onDelete = onDeletePrinciple,
                    onToggle = onTogglePrinciple,
                    onAddRule = onAddPrincipleRule,
                    onUpdateRule = onUpdatePrincipleRule,
                    onDeleteRule = onDeletePrincipleRule,
                    onToggleRule = onTogglePrincipleRule,
                    onAddDetectableCondition = onAddDetectableRuleCondition,
                    onUpdateDetectableCondition = onUpdateDetectableRuleCondition,
                    onDeleteDetectableCondition = onDeleteDetectableRuleCondition,
                    onToggleDetectableCondition = onToggleDetectableRuleCondition,
                    onRunDetectableRuleCheck = onRunDetectableRuleCheck,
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
    Schedule("schedule", "今日课程", "ICS 课表导入后的当日安排与学期周数"),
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
private fun ScheduleInsightCard(uiState: HubUiState) {
    val todaySummary = remember(uiState.courseSchedule, uiState.settings.semesterStartDate) {
        resolveTodayCourses(uiState.courseSchedule, uiState.settings.semesterStartDate)
    }
    val weekSummary = remember(uiState.courseSchedule, uiState.settings.semesterStartDate) {
        resolveWeekCourses(uiState.courseSchedule, uiState.settings.semesterStartDate)
    }
    val inferredWeek = remember(uiState.courseSchedule.inferredSemesterStart) {
        calculateAcademicWeek(uiState.courseSchedule.inferredSemesterStart)
    }

    if (uiState.courseSchedule.courses.isEmpty()) return

    GlassCard(
        accent = listOf(
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
    ) {
        SectionHeader(
            "SCHEDULE",
            "本周课表",
            when {
                weekSummary.currentWeek != null -> "第 ${weekSummary.currentWeek} 周 · 今日 ${todaySummary.courses.size} 节课"
                uiState.settings.semesterStartDate.isBlank() && uiState.courseSchedule.inferredSemesterStart.isNotBlank() -> "未设置学期开始日，已推断 ${uiState.courseSchedule.inferredSemesterStart}"
                else -> "已导入 ${uiState.courseSchedule.courses.size} 节课"
            },
        )
        MetricsRow(
            "课程数" to uiState.courseSchedule.courses.size.toString(),
            "本周" to (weekSummary.currentWeek?.toString() ?: "未设定"),
            "周区间" to "${weekSummary.weekStart.monthValue}/${weekSummary.weekStart.dayOfMonth}-${weekSummary.weekEnd.monthValue}/${weekSummary.weekEnd.dayOfMonth}",
            "来源" to if (uiState.courseSchedule.source.isBlank()) "本地" else uiState.courseSchedule.source.uppercase(),
        )
        if (uiState.settings.semesterStartDate.isBlank() && uiState.courseSchedule.inferredSemesterStart.isNotBlank()) {
            Text(
                text = "建议在设置中确认学期开始日期，当前推断起始周约为第 ${inferredWeek ?: 1} 周。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (todaySummary.courses.isNotEmpty()) {
            Text(
                text = "今天：${todaySummary.courses.joinToString(" · ") { "${it.startTime} ${it.title}" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        DailyCoursePager(
            schedule = uiState.courseSchedule,
            semesterStart = uiState.settings.semesterStartDate,
        )
        Text(
            text = "点按切换日期或周次，回到今日随时回到当前日。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DailyCoursePager(
    schedule: com.a1157.mobilehub.core.CourseSchedule,
    semesterStart: String,
) {
    val today = remember { com.a1157.mobilehub.core.logicalDateNow() }
    var selectedEpochDay by rememberSaveable(today) { mutableLongStateOf(today.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)
    val isOnToday = selectedDate == today
    val summary = remember(schedule, semesterStart, selectedDate) {
        resolveTodayCourses(schedule, semesterStart, selectedDate)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { selectedEpochDay = selectedDate.minusWeeks(1).toEpochDay() }) {
                Text("‹ 上周")
            }
            TextButton(
                onClick = { selectedEpochDay = today.toEpochDay() },
                enabled = !isOnToday,
            ) {
                Text(if (isOnToday) "今日" else "回到今日")
            }
            TextButton(onClick = { selectedEpochDay = selectedDate.plusWeeks(1).toEpochDay() }) {
                Text("下周 ›")
            }
        }

        DailyCoursePage(
            date = selectedDate,
            isToday = isOnToday,
            week = summary.currentWeek,
            courses = summary.courses,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { selectedEpochDay = selectedDate.minusDays(1).toEpochDay() }) {
                Text("‹ 前一日")
            }
            Text(
                text = "${selectedDate.year}/${selectedDate.monthValue}/${selectedDate.dayOfMonth}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { selectedEpochDay = selectedDate.plusDays(1).toEpochDay() }) {
                Text("后一日 ›")
            }
        }
    }
}

@Composable
private fun DailyCoursePage(
    date: LocalDate,
    isToday: Boolean,
    week: Int?,
    courses: List<com.a1157.mobilehub.core.CourseEvent>,
) {
    val headerBrush = if (isToday) {
        Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = if (isToday) 0.22f else 0.08f),
                    ),
                ),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(headerBrush)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = buildString {
                        append(weekdayTitle(date.dayOfWeek.value))
                        if (isToday) append("  · 今天")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${date.year}/${date.monthValue}/${date.dayOfMonth}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (week != null) {
                    Text(
                        text = "第 $week 周",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = if (courses.isEmpty()) "空闲" else "${courses.size} 节",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (courses.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "没有课程",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                courses.forEach { course ->
                    DailyCourseRow(course = course)
                }
            }
        }
    }
}

@Composable
private fun DailyCourseRow(course: com.a1157.mobilehub.core.CourseEvent) {
    val accentColor = when (course.color % 6) {
        0 -> MaterialTheme.colorScheme.primary
        1 -> MaterialTheme.colorScheme.secondary
        2 -> MaterialTheme.colorScheme.tertiary
        3 -> Color(0xFF6F8BFF)
        4 -> Color(0xFF4DB6AC)
        else -> Color(0xFFF59E0B)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(accentColor.copy(alpha = 0.10f))
            .border(1.dp, accentColor.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.width(68.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = course.startTime,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
            Text(
                text = course.endTime,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = course.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (course.location.isNotBlank()) {
                Text(
                    text = course.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (course.teacher.isNotBlank()) {
                Text(
                    text = course.teacher,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun weekdayTitle(dayOfWeek: Int): String {
    return when (dayOfWeek) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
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

        InsightBlock.Schedule -> {
            ScheduleInsightCard(uiState = uiState)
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
                        SleepCard(
                            sleep = sleepData,
                            displayStartHour = uiState.settings.sleepTimelineStartHour,
                        )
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
                        com.a1157.mobilehub.core.logicalDateKeyAt(item.viewAt * 1000L)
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
                                if (biliCurrentDate == com.a1157.mobilehub.core.logicalDateKeyNow()) "今天" else biliCurrentDate.takeLast(5),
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
            if (visibleBlocks.any { it == InsightBlock.Schedule } && uiState.courseSchedule.courses.isNotEmpty()) {
                ScheduleInsightCard(uiState = uiState)
                GlassCard {
                    SectionHeader("空状态", "其余洞察还没有数据", "你已经导入课表；完成一次同步后，这里会补齐 Focus Score 与行为分析。")
                }
                Spacer(modifier = Modifier.height(120.dp))
                return
            }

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
private fun RuleExecutionStatusCard(
    uiState: HubUiState,
    onRunDetectableRuleCheck: () -> Unit,
) {
    val enabledRuleCount = remember(uiState.detectableRuleConditions) { uiState.detectableRuleConditions.count { it.isEnabled } }
    val activeGuardrailCount = remember(uiState.principleRules) {
        uiState.principleRules.count { it.kind == "guardrail" && it.isActive }
    }
    val subtitle = when {
        uiState.topDetectableRule != null -> "当前最紧的是「${uiState.topDetectableRule.principleRuleTitle}」"
        !uiState.usageAccessGranted -> "这里仅显示可检测规则；未授权 Usage Stats 前不会生成运行态。"
        enabledRuleCount > 0 -> "已启用 $enabledRuleCount 条可检测规则，首次扫描后会在这里显示状态。"
        activeGuardrailCount > 0 -> "你已经写了护栏型规则，但还没有挂上可检测条件。"
        else -> "这里只显示能自动取证的规则；反思型、决策型规则仍留在原则页。"
    }
    val body = when {
        uiState.topDetectableRule != null -> uiState.topDetectableRule.message
        !uiState.usageAccessGranted -> "像「迷茫时选更难的一边」这类规则不会显示成手机运行态；只有能从 Usage Stats 取证的规则才会出现在这里。"
        enabledRuleCount > 0 -> "如果你刚配置完规则，点一次「立即检查」即可写入首批运行态；否则后台会按周期扫描。"
        activeGuardrailCount > 0 -> "当前这些规则还停留在语义层。只有补上包名、时段、阈值之类的可检测条件，才会进入运行态。"
        else -> "原则页里的规则可以很宽，比如尝试型、反思型、决策型；这里只负责展示其中“可检测”的那一小部分。"
    }

    GlassCard(
        accent = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        ),
    ) {
        SectionHeader("RULE ENGINE", "可检测规则运行态", subtitle)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.topDetectableRule?.let { detectableRule ->
            Text(
                text = "${guardrailStatusLabel(detectableRule.status)} · ${guardrailRuleTypeLabel(detectableRule.conditionType)} · ${detectableRule.packageName}",
                style = MaterialTheme.typography.labelLarge,
                color = guardrailStatusColor(detectableRule.status),
            )
            Text(
                text = "对应原则：${detectableRule.principleContent}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrimaryAction("立即检查", onClick = onRunDetectableRuleCheck)
            uiState.topDetectableRule?.lastTriggeredAtEpochMs?.let {
                Text(
                    text = "最近触发 ${formatGuardrailTimestamp(it)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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
                onContentChange = { updated ->
                    onValueChange(
                        TextFieldValue(
                            text = updated,
                            selection = TextRange(updated.length),
                        ),
                    )
                },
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
    onPickImage: suspend (android.net.Uri) -> String?,
    onCleanupOrphanImage: (String?) -> Unit,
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
    val today = remember { com.a1157.mobilehub.core.logicalDateNow().toString() }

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
    var imageSaving by remember { mutableStateOf(false) }

    // Image picker: persist the picked image to internal storage immediately
    // so the `content://` URI permission expiring (on config change, app
    // restart, or simply time) cannot corrupt the reference later.
    val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val previousPath = imageUri
            scope.launch {
                imageSaving = true
                val saved = onPickImage(uri)
                imageSaving = false
                if (saved != null) {
                    imageUri = saved
                    imageReloadKey += 1
                    if (previousPath != null && previousPath != saved) {
                        onCleanupOrphanImage(previousPath)
                    }
                }
            }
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
                SecondaryAction("选择图片", enabled = !imageSaving) {
                    imagePicker.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                }
                if (imageUri != null) {
                    SecondaryAction("移除图片") {
                        val previousPath = imageUri
                        imageUri = null
                        onCleanupOrphanImage(previousPath)
                    }
                }
            }

            if (imageSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "正在保存图片...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else imageUri?.let { uriString ->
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

            val canSave = selectedMood > 0 || smallJoy.isNotBlank() || journalText.isNotBlank() || thoughtsText.isNotBlank() || imageUri != null
            JournalActionBar(
                entryCount = journalCount,
                hasImage = imageUri != null,
                hasDraft = canSave,
                onExport = {
                    exportLauncher.launch("life-hub-journal-${com.a1157.mobilehub.core.logicalDateNow()}.md")
                },
                onSave = {
                    onSave(editingDate, selectedMood, journalText, imageUri, smallJoy, thoughtsText)
                },
                saveLabel = if (editingEntry != null) "更新" else "保存",
            )
        }

        // ── Mood calendar ──
        GlassCard {
            val realNow = remember { com.a1157.mobilehub.core.logicalDateNow() }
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

private data class PrincipleChildEditorState(
    val principleId: Long,
    val kind: PrincipleRuleKind,
    val childId: Long? = null,
    val initialTitle: String = "",
    val initialNote: String = "",
)

private data class GuardrailRuleEditorState(
    val childId: Long,
    val ruleId: Long? = null,
    val initialPackageName: String = "",
    val initialRuleType: DetectableRuleType = DetectableRuleType.QUIET_HOURS_NO_OPEN,
    val initialThresholdMs: Long? = null,
    val initialThresholdLaunchCount: Int? = null,
    val initialWindowStartMinuteOfDay: Int? = 22 * 60 + 30,
    val initialWindowEndMinuteOfDay: Int? = 23 * 60 + 59,
    val initialCooldownMinutes: Int = 30,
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
    principleRules: List<PrincipleRuleEntity>,
    detectableRuleConditions: List<DetectableRuleConditionEntity>,
    detectableRuleRuntimes: List<DetectableRuleRuntimeEntity>,
    recentEntries: List<JournalEntryEntity>,
    onAdd: (String, String) -> Unit,
    onUpdate: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onToggle: (Long) -> Unit,
    onAddRule: (Long, PrincipleRuleKind, String, String) -> Unit,
    onUpdateRule: (Long, String, String) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onToggleRule: (Long) -> Unit,
    onAddDetectableCondition: (Long, String, DetectableRuleType, Long?, Int?, Int?, Int?, Int) -> Unit,
    onUpdateDetectableCondition: (Long, String, DetectableRuleType, Long?, Int?, Int?, Int?, Int) -> Unit,
    onDeleteDetectableCondition: (Long) -> Unit,
    onToggleDetectableCondition: (Long, Boolean) -> Unit,
    onRunDetectableRuleCheck: () -> Unit,
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showThoughtPicker by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var expandedPrincipleId by rememberSaveable { mutableLongStateOf(0L) }
    var childEditorState by remember { mutableStateOf<PrincipleChildEditorState?>(null) }
    var ruleEditorState by remember { mutableStateOf<GuardrailRuleEditorState?>(null) }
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
    val ruleMap = remember(principleRules) { principleRules.groupBy { it.principleId } }
    val detectableConditionMap = remember(detectableRuleConditions) { detectableRuleConditions.groupBy { it.principleRuleId } }
    val detectableRuntimeMap = remember(detectableRuleRuntimes) { detectableRuleRuntimes.associateBy { it.conditionId } }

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
                    val rules = ruleMap[principle.id].orEmpty()
                    val experiments = rules.filter { it.kind == "experiment" }
                    val guardrails = rules.filter { it.kind == "guardrail" }
                    val expanded = expandedPrincipleId == principle.id

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedPrincipleId = if (expanded) 0L else principle.id },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(icon, style = MaterialTheme.typography.bodyLarge)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = principle.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (principle.isActive) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                )
                                Text(
                                    text = "${experiments.size} 条尝试型规则 · ${guardrails.size} 条护栏型规则",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = if (expanded) "收起" else "展开",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (expanded) {
                            PrincipleExecutionPanel(
                                principle = principle,
                                rules = rules,
                                detectableConditionMap = detectableConditionMap,
                                detectableRuntimeMap = detectableRuntimeMap,
                                onTogglePrinciple = { onToggle(principle.id) },
                                onEditPrinciple = { editingId = principle.id },
                                onAddExperiment = {
                                    childEditorState = PrincipleChildEditorState(
                                        principleId = principle.id,
                                        kind = PrincipleRuleKind.EXPERIMENT,
                                    )
                                },
                                onAddGuardrail = {
                                    childEditorState = PrincipleChildEditorState(
                                        principleId = principle.id,
                                        kind = PrincipleRuleKind.GUARDRAIL,
                                    )
                                },
                                onEditRuleItem = { rule ->
                                    childEditorState = PrincipleChildEditorState(
                                        principleId = principle.id,
                                        kind = if (rule.kind == "experiment") PrincipleRuleKind.EXPERIMENT else PrincipleRuleKind.GUARDRAIL,
                                        childId = rule.id,
                                        initialTitle = rule.title,
                                        initialNote = rule.note,
                                    )
                                },
                                onToggleRuleItem = onToggleRule,
                                onDeleteRuleItem = onDeleteRule,
                                onAddDetectableCondition = { rule ->
                                    ruleEditorState = GuardrailRuleEditorState(childId = rule.id)
                                },
                                onEditDetectableCondition = { condition ->
                                    ruleEditorState = GuardrailRuleEditorState(
                                        childId = condition.principleRuleId,
                                        ruleId = condition.id,
                                        initialPackageName = condition.targetPackageName,
                                        initialRuleType = parseGuardrailRuleType(condition.conditionType),
                                        initialThresholdMs = condition.thresholdMs,
                                        initialThresholdLaunchCount = condition.thresholdLaunchCount,
                                        initialWindowStartMinuteOfDay = condition.windowStartMinuteOfDay,
                                        initialWindowEndMinuteOfDay = condition.windowEndMinuteOfDay,
                                        initialCooldownMinutes = condition.cooldownMinutes,
                                    )
                                },
                                onToggleDetectableCondition = onToggleDetectableCondition,
                                onDeleteDetectableCondition = onDeleteDetectableCondition,
                                onRunDetectableRuleCheck = onRunDetectableRuleCheck,
                            )
                        }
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

    childEditorState?.let { editor ->
        PrincipleChildEditDialog(
            kind = editor.kind,
            initialTitle = editor.initialTitle,
            initialNote = editor.initialNote,
            onDismiss = { childEditorState = null },
            onConfirm = { title, note ->
                if (editor.childId != null) {
                    onUpdateRule(editor.childId, title, note)
                } else {
                    onAddRule(editor.principleId, editor.kind, title, note)
                }
                childEditorState = null
            },
            onDelete = if (editor.childId != null) {
                {
                    onDeleteRule(editor.childId)
                    childEditorState = null
                }
            } else {
                null
            },
        )
    }

    ruleEditorState?.let { editor ->
        GuardrailRuleEditDialog(
            initialPackageName = editor.initialPackageName,
            initialRuleType = editor.initialRuleType,
            initialThresholdMs = editor.initialThresholdMs,
            initialThresholdLaunchCount = editor.initialThresholdLaunchCount,
            initialWindowStartMinuteOfDay = editor.initialWindowStartMinuteOfDay,
            initialWindowEndMinuteOfDay = editor.initialWindowEndMinuteOfDay,
            initialCooldownMinutes = editor.initialCooldownMinutes,
            onDismiss = { ruleEditorState = null },
            onConfirm = { packageName, ruleType, thresholdMs, thresholdLaunchCount, startMinute, endMinute, cooldownMinutes ->
                if (editor.ruleId != null) {
                    onUpdateDetectableCondition(
                        editor.ruleId,
                        packageName,
                        ruleType,
                        thresholdMs,
                        thresholdLaunchCount,
                        startMinute,
                        endMinute,
                        cooldownMinutes,
                    )
                } else {
                    onAddDetectableCondition(
                        editor.childId,
                        packageName,
                        ruleType,
                        thresholdMs,
                        thresholdLaunchCount,
                        startMinute,
                        endMinute,
                        cooldownMinutes,
                    )
                }
                ruleEditorState = null
            },
            onDelete = if (editor.ruleId != null) {
                {
                    onDeleteDetectableCondition(editor.ruleId)
                    ruleEditorState = null
                }
            } else {
                null
            },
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
private fun PrincipleExecutionPanel(
    principle: PrincipleEntity,
    rules: List<PrincipleRuleEntity>,
    detectableConditionMap: Map<Long, List<DetectableRuleConditionEntity>>,
    detectableRuntimeMap: Map<Long, DetectableRuleRuntimeEntity>,
    onTogglePrinciple: () -> Unit,
    onEditPrinciple: () -> Unit,
    onAddExperiment: () -> Unit,
    onAddGuardrail: () -> Unit,
    onEditRuleItem: (PrincipleRuleEntity) -> Unit,
    onToggleRuleItem: (Long) -> Unit,
    onDeleteRuleItem: (Long) -> Unit,
    onAddDetectableCondition: (PrincipleRuleEntity) -> Unit,
    onEditDetectableCondition: (DetectableRuleConditionEntity) -> Unit,
    onToggleDetectableCondition: (Long, Boolean) -> Unit,
    onDeleteDetectableCondition: (Long) -> Unit,
    onRunDetectableRuleCheck: () -> Unit,
) {
    val experiments = remember(rules) { rules.filter { it.kind == "experiment" } }
    val guardrails = remember(rules) { rules.filter { it.kind == "guardrail" } }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                RoundedCornerShape(20.dp),
            )
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleRow(
                title = "原则生效",
                summary = if (principle.isActive) "这条方向会驱动下方规则；这里只是按尝试型 / 护栏型分开展示。" else "当前已停用，下方规则不会参与运行。",
                checked = principle.isActive,
                onCheckedChange = { onTogglePrinciple() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryAction("编辑原则", onClick = onEditPrinciple)
                SecondaryAction("立即检查", onClick = onRunDetectableRuleCheck)
            }

            PrincipleChildSection(
                title = "尝试型规则",
                subtitle = "用于把原则落成正向尝试，例如新增体验、主动探索、刻意练习。",
                emptyLabel = "还没有尝试型规则。",
                addLabel = "+ 添加尝试型规则",
                isEmpty = experiments.isEmpty(),
                onAdd = onAddExperiment,
            ) {
                experiments.forEach { child ->
                    ChildCard(
                        child = child,
                        summary = child.note.ifBlank { "正向尝试项" },
                        onEdit = { onEditRuleItem(child) },
                        onToggle = { onToggleRuleItem(child.id) },
                        onDelete = { onDeleteRuleItem(child.id) },
                    )
                }
            }

            PrincipleChildSection(
                title = "护栏型规则",
                subtitle = "用于保护原则不被日常惯性侵蚀；其中只有可检测的部分才会进入运行态。",
                emptyLabel = "还没有护栏型规则。",
                addLabel = "+ 添加护栏型规则",
                isEmpty = guardrails.isEmpty(),
                onAdd = onAddGuardrail,
            ) {
                guardrails.forEach { child ->
                    ChildCard(
                        child = child,
                        summary = child.note.ifBlank { "建议至少挂一条规则，才能变成可检测的护栏。" },
                        onEdit = { onEditRuleItem(child) },
                        onToggle = { onToggleRuleItem(child.id) },
                        onDelete = { onDeleteRuleItem(child.id) },
                    ) {
                        val conditions = detectableConditionMap[child.id].orEmpty()
                        if (conditions.isEmpty()) {
                            Text(
                                text = "还没有可检测条件；当前这条护栏型规则仍停留在语义层。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            conditions.forEach { condition ->
                                GuardrailRuleCard(
                                    rule = condition,
                                    runtime = detectableRuntimeMap[condition.id],
                                    onEdit = { onEditDetectableCondition(condition) },
                                    onToggle = { enabled -> onToggleDetectableCondition(condition.id, enabled) },
                                    onDelete = { onDeleteDetectableCondition(condition.id) },
                                )
                            }
                        }
                        SecondaryAction(
                            label = if (conditions.isEmpty()) "+ 新增可检测条件" else "+ 再加一条可检测条件",
                            onClick = { onAddDetectableCondition(child) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrincipleChildSection(
    title: String,
    subtitle: String,
    emptyLabel: String,
    addLabel: String,
    isEmpty: Boolean,
    onAdd: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SecondaryAction(addLabel, onClick = onAdd)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    RoundedCornerShape(18.dp),
                )
                .padding(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isEmpty) {
                    Text(
                        text = emptyLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ChildCard(
    child: PrincipleRuleEntity,
    summary: String,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.16f),
                RoundedCornerShape(16.dp),
            )
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleRow(
                title = child.title,
                summary = summary,
                checked = child.isActive,
                onCheckedChange = { onToggle() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
            }
            extraContent?.invoke(this)
        }
    }
}

@Composable
private fun GuardrailRuleCard(
    rule: DetectableRuleConditionEntity,
    runtime: DetectableRuleRuntimeEntity?,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                RoundedCornerShape(14.dp),
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = buildGuardrailRuleTitle(rule),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = buildGuardrailRuleSubtitle(rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = guardrailStatusLabel(runtime?.currentStatus ?: if (rule.isEnabled) "idle" else "disabled"),
                    style = MaterialTheme.typography.labelLarge,
                    color = guardrailStatusColor(runtime?.currentStatus ?: if (rule.isEnabled) "idle" else "disabled"),
                )
            }
            runtime?.currentMessage?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = { onToggle(!rule.isEnabled) }) {
                    Text(if (rule.isEnabled) "停用" else "启用")
                }
                TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
            }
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

@Composable
private fun PrincipleChildEditDialog(
    kind: PrincipleRuleKind,
    initialTitle: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var note by remember { mutableStateOf(initialNote) }
    val label = if (kind == PrincipleRuleKind.EXPERIMENT) "尝试型规则" else "护栏型规则"

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTitle.isBlank()) "新增 $label" else "编辑 $label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (kind == PrincipleRuleKind.EXPERIMENT) {
                        "尝试型规则适合把原则落成正向尝试，不直接变成限制。"
                    } else {
                        "护栏型规则用于保护某条原则；只有能自动取证的部分才会进入运行态。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("标题") },
                    singleLine = false,
                    minLines = 2,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("说明") },
                    singleLine = false,
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title.trim(), note.trim()) },
                enabled = title.isNotBlank(),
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GuardrailRuleEditDialog(
    initialPackageName: String,
    initialRuleType: DetectableRuleType,
    initialThresholdMs: Long?,
    initialThresholdLaunchCount: Int?,
    initialWindowStartMinuteOfDay: Int?,
    initialWindowEndMinuteOfDay: Int?,
    initialCooldownMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (String, DetectableRuleType, Long?, Int?, Int?, Int?, Int) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var packageName by remember { mutableStateOf(initialPackageName) }
    var selectedRuleType by remember { mutableStateOf(initialRuleType) }
    var thresholdMinutes by remember { mutableStateOf(initialThresholdMs?.div(60_000L)?.toString().orEmpty()) }
    var thresholdLaunchCount by remember { mutableStateOf(initialThresholdLaunchCount?.toString().orEmpty()) }
    var startTime by remember { mutableStateOf(formatMinuteOfDay(initialWindowStartMinuteOfDay ?: 22 * 60 + 30)) }
    var endTime by remember { mutableStateOf(formatMinuteOfDay(initialWindowEndMinuteOfDay ?: 23 * 60 + 59)) }
    var cooldownMinutes by remember { mutableStateOf(initialCooldownMinutes.toString()) }

    val parsedThresholdMs = thresholdMinutes.toLongOrNull()?.takeIf { it > 0 }?.times(60_000L)
    val parsedThresholdLaunchCount = thresholdLaunchCount.toIntOrNull()?.takeIf { it > 0 }
    val parsedStartMinute = parseMinuteOfDay(startTime)
    val parsedEndMinute = parseMinuteOfDay(endTime)
    val parsedCooldown = cooldownMinutes.toIntOrNull()?.takeIf { it > 0 }

    val canSave = packageName.isNotBlank() && parsedCooldown != null && when (selectedRuleType) {
        DetectableRuleType.DAILY_LIMIT_MS -> parsedThresholdMs != null
        DetectableRuleType.LAUNCH_COUNT_LIMIT -> parsedThresholdLaunchCount != null
        DetectableRuleType.QUIET_HOURS_NO_OPEN -> parsedStartMinute != null && parsedEndMinute != null
        DetectableRuleType.SESSION_LIMIT_MS -> false
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialPackageName.isBlank()) "新增规则" else "编辑规则") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("目标应用包名") },
                    placeholder = { Text("例如 tv.danmaku.bili") },
                    singleLine = true,
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        DetectableRuleType.QUIET_HOURS_NO_OPEN,
                        DetectableRuleType.DAILY_LIMIT_MS,
                        DetectableRuleType.LAUNCH_COUNT_LIMIT,
                    ).forEach { ruleType ->
                        val selected = selectedRuleType == ruleType
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    RoundedCornerShape(16.dp),
                                )
                                .clickable { selectedRuleType = ruleType }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = guardrailRuleTypeLabel(ruleType),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                when (selectedRuleType) {
                    DetectableRuleType.DAILY_LIMIT_MS -> {
                        androidx.compose.material3.OutlinedTextField(
                            value = thresholdMinutes,
                            onValueChange = { thresholdMinutes = it.filter(Char::isDigit) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("每日时长上限（分钟）") },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }

                    DetectableRuleType.LAUNCH_COUNT_LIMIT -> {
                        androidx.compose.material3.OutlinedTextField(
                            value = thresholdLaunchCount,
                            onValueChange = { thresholdLaunchCount = it.filter(Char::isDigit) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("每日打开次数上限") },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }

                    DetectableRuleType.QUIET_HOURS_NO_OPEN -> {
                        androidx.compose.material3.OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("开始时间（HH:mm）") },
                            placeholder = { Text("22:30") },
                            singleLine = true,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("结束时间（HH:mm）") },
                            placeholder = { Text("23:59") },
                            singleLine = true,
                        )
                    }

                    DetectableRuleType.SESSION_LIMIT_MS -> Unit
                }
                androidx.compose.material3.OutlinedTextField(
                    value = cooldownMinutes,
                    onValueChange = { cooldownMinutes = it.filter(Char::isDigit) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("通知冷却（分钟）") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        packageName.trim(),
                        selectedRuleType,
                        if (selectedRuleType == DetectableRuleType.DAILY_LIMIT_MS) parsedThresholdMs else null,
                        if (selectedRuleType == DetectableRuleType.LAUNCH_COUNT_LIMIT) parsedThresholdLaunchCount else null,
                        if (selectedRuleType == DetectableRuleType.QUIET_HOURS_NO_OPEN) parsedStartMinute else null,
                        if (selectedRuleType == DetectableRuleType.QUIET_HOURS_NO_OPEN) parsedEndMinute else null,
                        parsedCooldown ?: 30,
                    )
                },
                enabled = canSave,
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

private fun parseGuardrailRuleType(value: String): DetectableRuleType {
    return DetectableRuleType.entries.firstOrNull { it.name.lowercase() == value } ?: DetectableRuleType.QUIET_HOURS_NO_OPEN
}

private fun buildGuardrailRuleTitle(rule: DetectableRuleConditionEntity): String {
    return when (parseGuardrailRuleType(rule.conditionType)) {
        DetectableRuleType.DAILY_LIMIT_MS -> "${rule.targetPackageName} 每日时长限制"
        DetectableRuleType.LAUNCH_COUNT_LIMIT -> "${rule.targetPackageName} 每日打开次数限制"
        DetectableRuleType.QUIET_HOURS_NO_OPEN -> "${rule.targetPackageName} 静默时段"
        DetectableRuleType.SESSION_LIMIT_MS -> "${rule.targetPackageName} 单次会话限制"
    }
}

private fun buildGuardrailRuleSubtitle(rule: DetectableRuleConditionEntity): String {
    return when (parseGuardrailRuleType(rule.conditionType)) {
        DetectableRuleType.DAILY_LIMIT_MS -> "上限 ${rule.thresholdMs?.let(::formatDuration) ?: "未设置"} · 冷却 ${rule.cooldownMinutes} 分钟"
        DetectableRuleType.LAUNCH_COUNT_LIMIT -> "上限 ${rule.thresholdLaunchCount ?: 0} 次 · 冷却 ${rule.cooldownMinutes} 分钟"
        DetectableRuleType.QUIET_HOURS_NO_OPEN -> "时段 ${formatMinuteOfDay(rule.windowStartMinuteOfDay)} - ${formatMinuteOfDay(rule.windowEndMinuteOfDay)} · 冷却 ${rule.cooldownMinutes} 分钟"
        DetectableRuleType.SESSION_LIMIT_MS -> "预留类型"
    }
}

private fun guardrailRuleTypeLabel(ruleType: DetectableRuleType): String {
    return when (ruleType) {
        DetectableRuleType.DAILY_LIMIT_MS -> "每日时长"
        DetectableRuleType.QUIET_HOURS_NO_OPEN -> "静默时段"
        DetectableRuleType.LAUNCH_COUNT_LIMIT -> "打开次数"
        DetectableRuleType.SESSION_LIMIT_MS -> "单次会话"
    }
}

private fun guardrailStatusLabel(status: String): String {
    return when (status) {
        "violated" -> "已触发"
        "warning" -> "临近"
        "safe" -> "安全"
        "disabled" -> "已停用"
        else -> "待运行"
    }
}

@Composable
private fun guardrailStatusColor(status: String): Color {
    return when (status) {
        "violated" -> Color(0xFFFF7B7B)
        "warning" -> Color(0xFFFFC56B)
        "safe" -> Color(0xFF73D7A3)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

private fun parseMinuteOfDay(value: String): Int? {
    val match = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(value.trim()) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

private fun formatMinuteOfDay(value: Int?): String {
    if (value == null) return "--:--"
    val hour = value / 60
    val minute = value % 60
    return "%02d:%02d".format(hour, minute)
}

private fun formatGuardrailTimestamp(epochMs: Long): String {
    return Instant.ofEpochMilli(epochMs)
        .atZone(com.a1157.mobilehub.core.AppZoneId)
        .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}

// ─── Settings Screen ────────────────────────────────────────────────────────────

@Composable
private fun SettingsScreen(
    uiState: HubUiState,
    onOpenUsageAccess: () -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onTestWebDav: (AppSettings) -> Unit,
    onListRecentWebDavBackups: (AppSettings) -> Unit,
    onBackupToWebDav: (AppSettings) -> Unit,
    onRestoreLatestWebDavBackup: (AppSettings) -> Unit,
    onImportCourseSchedule: (android.net.Uri) -> Unit,
    onStartWhuExperimentalImport: () -> Unit,
    onClearCourseSchedule: () -> Unit,
    onRefreshModule: (HubModule) -> Unit,
    onRunDetectableRuleCheck: () -> Unit,
    onTestAi: (AppSettings) -> Unit,
    onTestGithub: (AppSettings) -> Unit,
) {
    var form by remember(uiState.settings) { mutableStateOf(SettingsForm.fromSettings(uiState.settings)) }
    LaunchedEffect(uiState.settings) {
        form = SettingsForm.fromSettings(uiState.settings)
    }
    fun saveFormIfValid(candidate: SettingsForm = form) {
        if (candidate.hasValidationErrors()) return
        val candidateSettings = candidate.toSettings()
        if (candidateSettings != uiState.settings) {
            onSaveSettings(candidateSettings)
        }
    }
    val currentSettings = form.toSettings()
    val hasValidationErrors = form.hasValidationErrors()

    var readwiseOpen by rememberSaveable { mutableStateOf(false) }
    var maimemoOpen by rememberSaveable { mutableStateOf(false) }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    var telegramOpen by rememberSaveable { mutableStateOf(false) }
    var githubOpen by rememberSaveable { mutableStateOf(false) }
    var backupOpen by rememberSaveable { mutableStateOf(false) }
    var bilibiliOpen by rememberSaveable { mutableStateOf(false) }
    var scheduleOpen by rememberSaveable { mutableStateOf(false) }
    var policyOpen by rememberSaveable { mutableStateOf(false) }
    var showRestoreWebDavConfirm by rememberSaveable { mutableStateOf(false) }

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

        RuleExecutionStatusCard(
            uiState = uiState,
            onRunDetectableRuleCheck = onRunDetectableRuleCheck,
        )

        // ── Readwise ──
        CollapsibleGlassCard("READWISE", "阅读高亮", if (form.readwiseToken.isNotBlank()) "已配置" else "未配置", readwiseOpen, { readwiseOpen = !readwiseOpen }) {
            SettingField("Readwise Token", form.readwiseToken, "rw_xxx", secret = true, onValueCommitted = { saveFormIfValid() }) { form = form.copy(readwiseToken = it) }
            SettingField("Page Size", form.readwisePageSize, "100", keyboardType = KeyboardType.Number, error = validateInt(form.readwisePageSize, 1, 1000), onValueCommitted = { saveFormIfValid() }) { form = form.copy(readwisePageSize = it.filter(Char::isDigit)) }
            SettingField("Window Days", form.readwiseWindowDays, "3", keyboardType = KeyboardType.Number, error = validateInt(form.readwiseWindowDays, 1, 90), onValueCommitted = { saveFormIfValid() }) { form = form.copy(readwiseWindowDays = it.filter(Char::isDigit)) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.READWISE))
        }

        // ── Maimemo ──
        CollapsibleGlassCard("MAIMEMO", "墨墨背单词", if (form.maimemoToken.isNotBlank()) "已配置" else "未配置", maimemoOpen, { maimemoOpen = !maimemoOpen }) {
            SettingField("Maimemo Token", form.maimemoToken, "mm_xxx", secret = true, onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoToken = it) }
            SettingField("Today Limit", form.maimemoTodayLimit, "120", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoTodayLimit, 1, 500), onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoTodayLimit = it.filter(Char::isDigit)) }
            SettingField("Record Limit", form.maimemoRecordLimit, "300", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoRecordLimit, 1, 500), onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoRecordLimit = it.filter(Char::isDigit)) }
            SettingField("Focus Limit", form.maimemoFocusLimit, "8", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoFocusLimit, 1, 50), onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoFocusLimit = it.filter(Char::isDigit)) }
            SettingField("Enrich Limit", form.maimemoEnrichLimit, "8", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoEnrichLimit, 1, 50), onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoEnrichLimit = it.filter(Char::isDigit)) }
            SettingField("Window Days", form.maimemoWindowDays, "14", keyboardType = KeyboardType.Number, error = validateInt(form.maimemoWindowDays, 1, 90), onValueCommitted = { saveFormIfValid() }) { form = form.copy(maimemoWindowDays = it.filter(Char::isDigit)) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.MAIMEMO))
        }

        // ── AI ──
        CollapsibleGlassCard("AI", "OpenAI-Compatible", if (form.openAiApiKey.isNotBlank()) "已配置" else "未配置", aiOpen, { aiOpen = !aiOpen }) {
            SettingField("Base URL", form.openAiBaseUrl, "https://api.openai.com/v1", onValueCommitted = { saveFormIfValid() }) { form = form.copy(openAiBaseUrl = it) }
            SettingField("API Key", form.openAiApiKey, "sk-xxx", secret = true, onValueCommitted = { saveFormIfValid() }) { form = form.copy(openAiApiKey = it) }
            SettingField("Model", form.openAiModel, "gpt-4o-mini", onValueCommitted = { saveFormIfValid() }) { form = form.copy(openAiModel = it) }
            SettingField("Timeout Seconds", form.openAiTimeoutSeconds, "90", keyboardType = KeyboardType.Number, error = validateInt(form.openAiTimeoutSeconds, 5, 600), onValueCommitted = { saveFormIfValid() }) { form = form.copy(openAiTimeoutSeconds = it.filter(Char::isDigit)) }
            ToggleRow(
                title = "Prefer Stream",
                summary = "支持 SSE 时优先流式渲染。",
                checked = form.openAiPreferStream,
                onCheckedChange = {
                    val updatedForm = form.copy(openAiPreferStream = it)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                },
            )
            SettingField(
                "Prompt Template",
                form.openAiPromptTemplate,
                "保留 {{date}} 和 {{context_json}} 占位符",
                singleLine = false,
                minLines = 6,
                onValueCommitted = { saveFormIfValid() },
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
            SettingField("Bot Token", form.telegramBotToken, "123456:ABC-xxx", secret = true, onValueCommitted = { saveFormIfValid() }) { form = form.copy(telegramBotToken = it) }
            SettingField("Chat ID", form.telegramChatId, "-1001234567890", onValueCommitted = { saveFormIfValid() }) { form = form.copy(telegramChatId = it) }
            ModuleStatusLine(uiState.moduleStatus(HubModule.TELEGRAM))
        }

        // ── GitHub ──
        CollapsibleGlassCard("GITHUB", "Obsidian 同步", if (form.githubToken.isNotBlank()) "已配置" else "未配置", githubOpen, { githubOpen = !githubOpen }) {
            SettingField("GitHub Token", form.githubToken, "ghp_xxx 或 github_pat_xxx", secret = true, onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubToken = it) }
            Text(
                "获取方式: GitHub → Settings → Developer settings → Personal access tokens → Fine-grained tokens → 对目标 repo 给 Contents: Read and write 权限",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingField("Owner", form.githubOwner, "your-username", onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubOwner = it) }
            SettingField("Repo", form.githubRepo, "my-obsidian-vault", onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubRepo = it) }
            SettingField("Branch", form.githubBranch, "main", onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubBranch = it) }
            SettingField("Path Template", form.githubBasePathTemplate, "DailyReviews/{yyyy}/{MM}/{yyyy-MM-dd}.md", onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubBasePathTemplate = it) }
            SettingField("Commit Template", form.githubCommitMessageTemplate, "docs: add review for {yyyy-MM-dd}", onValueCommitted = { saveFormIfValid() }) { form = form.copy(githubCommitMessageTemplate = it) }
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

        CollapsibleGlassCard(
            "BACKUP",
            "WebDAV 备份",
            if (form.webdavEnabled && form.webdavBaseUrl.isNotBlank()) "已配置" else "未配置",
            backupOpen,
            { backupOpen = !backupOpen },
        ) {
            ToggleRow(
                title = "启用 WebDAV",
                summary = "把结构化数据和日记图片备份到你自己的 WebDAV 存储。",
                checked = form.webdavEnabled,
                onCheckedChange = {
                    val updatedForm = form.copy(webdavEnabled = it)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                },
            )
            SettingField(
                "Base URL",
                form.webdavBaseUrl,
                "https://dav.example.com/remote.php/dav/files/name/",
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(webdavBaseUrl = it) }
            SettingField(
                "Username",
                form.webdavUsername,
                "dav-user",
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(webdavUsername = it) }
            SettingField(
                "Password",
                form.webdavPassword,
                "WebDAV 密码或应用专用密码",
                secret = true,
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(webdavPassword = it) }
            SettingField(
                "Base Path",
                form.webdavBasePath,
                Defaults.WebDavBasePath,
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(webdavBasePath = it) }
            ToggleRow(
                title = "自动备份",
                summary = "后台按 POLICY 里的 Sync Interval Hours 周期执行 WebDAV 备份。",
                checked = form.webdavAutoBackupEnabled,
                onCheckedChange = {
                    val updatedForm = form.copy(webdavAutoBackupEnabled = it)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                },
            )
            ToggleRow(
                title = "备份图片",
                summary = "把 `files/journal_images/` 一起上传，便于新设备整包恢复。",
                checked = form.webdavBackupImages,
                onCheckedChange = {
                    val updatedForm = form.copy(webdavBackupImages = it)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                },
            )
            SettingField(
                "Retention Count",
                form.webdavBackupRetentionCount,
                Defaults.WebDavBackupRetentionCount.toString(),
                keyboardType = KeyboardType.Number,
                error = validateInt(form.webdavBackupRetentionCount, 1, 90),
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(webdavBackupRetentionCount = it.filter(Char::isDigit)) }
            Text(
                text = "自动备份已接入后台 Worker；执行周期复用 POLICY -> Sync Interval Hours。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val webDavBusy = uiState.moduleStatus(HubModule.WEBDAV).running
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryAction("测试连接", enabled = !webDavBusy) { onTestWebDav(currentSettings) }
                SecondaryAction("查看最近备份", enabled = !webDavBusy) { onListRecentWebDavBackups(currentSettings) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryAction("立即备份", enabled = !webDavBusy) { onBackupToWebDav(currentSettings) }
                SecondaryAction("恢复最近一份", enabled = !webDavBusy) { showRestoreWebDavConfirm = true }
            }
            ModuleStatusLine(uiState.moduleStatus(HubModule.WEBDAV))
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
                    SecondaryAction("清除") {
                        val updatedForm = form.copy(bilibiliSessdata = "")
                        form = updatedForm
                        saveFormIfValid(updatedForm)
                    }
                }
            }

            SettingField(
                "SESSDATA（手动输入）",
                form.bilibiliSessdata,
                "也可以手动粘贴 SESSDATA 值",
                secret = true,
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(bilibiliSessdata = it) }

            if (showBiliLogin) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showBiliLogin = false },
                    confirmButton = {},
                    text = {
                        BilibiliLoginScreen(
                            onSessionObtained = { sessdata ->
                                val updatedForm = form.copy(bilibiliSessdata = sessdata)
                                form = updatedForm
                                saveFormIfValid(updatedForm)
                                showBiliLogin = false
                            },
                            onDismiss = { showBiliLogin = false },
                        )
                    },
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
            }
        }

        val scheduleLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        ) { uri ->
            uri?.let(onImportCourseSchedule)
        }

        CollapsibleGlassCard(
            "SCHEDULE",
            "课表导入",
            if (uiState.courseSchedule.courses.isNotEmpty()) "已导入 ${uiState.courseSchedule.courses.size} 节课" else "未导入",
            scheduleOpen,
            { scheduleOpen = !scheduleOpen },
        ) {
            SettingField(
                "学期开始日期",
                form.semesterStartDate,
                "2026-02-24",
                error = validateDate(form.semesterStartDate),
                onValueCommitted = { saveFormIfValid() },
            ) { form = form.copy(semesterStartDate = it) }
            Text(
                text = when {
                    uiState.courseSchedule.courses.isEmpty() -> "支持导入 .ics 课表文件，导入后会在洞察页和桌面小组件展示今日课程。"
                    uiState.courseSchedule.inferredSemesterStart.isNotBlank() -> "已推断首周起始：${uiState.courseSchedule.inferredSemesterStart}，你也可以手动覆盖。"
                    else -> "已导入课表，可手动确认学期开始日期以保证周次计算准确。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MetricsRow(
                "课程数" to uiState.courseSchedule.courses.size.toString(),
                "来源" to if (uiState.courseSchedule.source.isBlank()) "未导入" else uiState.courseSchedule.source.uppercase(),
                "更新" to if (uiState.courseSchedule.importedAt > 0L) formatTimestamp(uiState.courseSchedule.importedAt).takeLast(8) else "-",
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryAction("导入 ICS") {
                    scheduleLauncher.launch(arrayOf("text/*", "text/calendar", "application/octet-stream"))
                }
                SecondaryAction("武大实验性导入", onClick = onStartWhuExperimentalImport)
            }
            Text(
                text = "实验性 WHU 能力会打开内置 WebView，让你自己登录后直接读取当前页面内容来导入课表。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SecondaryAction("清空课表", enabled = uiState.courseSchedule.courses.isNotEmpty(), onClick = onClearCourseSchedule)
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
                    val updatedForm = form.copy(insightBlockOrder = updatedOrder)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                }
            },
            onMoveDown = { blockId ->
                val updatedOrder = resolveInsightBlockOrder(form.insightBlockOrder).map { it.id }.toMutableList()
                val index = updatedOrder.indexOf(blockId)
                if (index in 0 until updatedOrder.lastIndex) {
                    java.util.Collections.swap(updatedOrder, index, index + 1)
                    val updatedForm = form.copy(insightBlockOrder = updatedOrder)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                }
            },
            onVisibilityChange = { blockId, visible ->
                val updatedOrder = resolveInsightBlockOrder(form.insightBlockOrder).map { it.id }
                val updatedHidden = form.hiddenInsightBlocks.toMutableSet().apply {
                    if (visible) remove(blockId) else add(blockId)
                }
                val updatedForm = form.copy(hiddenInsightBlocks = updatedOrder.filter { it in updatedHidden })
                form = updatedForm
                saveFormIfValid(updatedForm)
            },
        )

        // ── Policy ──
        CollapsibleGlassCard("POLICY", "调度与保留", "本地数据保留策略", policyOpen, { policyOpen = !policyOpen }) {
            ToggleRow(
                title = "启用周期同步",
                summary = "后台通过 WorkManager 周期刷新。",
                checked = form.periodicSyncEnabled,
                onCheckedChange = {
                    val updatedForm = form.copy(periodicSyncEnabled = it)
                    form = updatedForm
                    saveFormIfValid(updatedForm)
                },
            )
            SettingField("Sync Interval Hours", form.syncIntervalHours, "6", keyboardType = KeyboardType.Number, error = validateInt(form.syncIntervalHours, 1, 48), onValueCommitted = { saveFormIfValid() }) { form = form.copy(syncIntervalHours = it.filter(Char::isDigit)) }
            SettingField("Retention Days", form.retentionDays, "3", keyboardType = KeyboardType.Number, error = validateInt(form.retentionDays, 1, 30), onValueCommitted = { saveFormIfValid() }) { form = form.copy(retentionDays = it.filter(Char::isDigit)) }
            SettingField("Usage Top Packages", form.usageStatsTopPackages, "8", keyboardType = KeyboardType.Number, error = validateInt(form.usageStatsTopPackages, 1, 50), onValueCommitted = { saveFormIfValid() }) { form = form.copy(usageStatsTopPackages = it.filter(Char::isDigit)) }
            SettingField("Sleep Timeline Start Hour", form.sleepTimelineStartHour, "4", keyboardType = KeyboardType.Number, error = validateInt(form.sleepTimelineStartHour, 0, 23), onValueCommitted = { saveFormIfValid() }) { form = form.copy(sleepTimelineStartHour = it.filter(Char::isDigit)) }
            Text(
                text = "控制睡眠卡 24 小时时轴的起点。默认 4 表示按逻辑日 04:00 → 次日 04:00 展示。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ── Save ──
        PrimaryAction(
            label = "保存配置",
            enabled = currentSettings != uiState.settings && !hasValidationErrors,
            onClick = { onSaveSettings(currentSettings) },
        )

        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showRestoreWebDavConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showRestoreWebDavConfirm = false },
            title = { Text("从最近备份恢复") },
            text = {
                Text("会用最近一份 WebDAV 备份覆盖当前本地日记 / 原则 / 规则 / 图片。这个操作不可撤销。")
            },
            confirmButton = {
                PrimaryAction("继续恢复") {
                    showRestoreWebDavConfirm = false
                    onRestoreLatestWebDavBackup(currentSettings)
                }
            },
            dismissButton = {
                SecondaryAction("取消") { showRestoreWebDavConfirm = false }
            },
        )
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
