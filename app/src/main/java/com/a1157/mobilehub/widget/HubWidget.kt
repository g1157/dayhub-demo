package com.a1157.mobilehub.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.a1157.mobilehub.HubApplication
import com.a1157.mobilehub.MainActivity
import com.a1157.mobilehub.core.CourseSchedule
import com.a1157.mobilehub.core.DetectableRuleType
import com.a1157.mobilehub.core.SyncSnapshot
import com.a1157.mobilehub.core.TodayCoursesSummary
import com.a1157.mobilehub.core.calculateAcademicWeek
import com.a1157.mobilehub.core.resolveTodayCourses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class WidgetDetectableRuleSummary(
    val title: String,
    val principleContent: String,
    val ruleType: DetectableRuleType,
    val packageName: String,
    val status: String,
    val message: String,
)

class HubWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val container = (context.applicationContext as HubApplication).container
        val snapshot = container.snapshotStore.latestSnapshot()
        val settings = container.settingsStore.current()
        val schedule = container.courseStore.current()
        val todayCourses = resolveTodayCourses(schedule, settings.semesterStartDate)
        val topDetectableRule = container.detectableRuleRuntimeStore.getTopUrgent()?.let { runtime ->
            val rule = container.detectableRuleConditionStore.getById(runtime.conditionId) ?: return@let null
            val child = container.principleRuleStore.getById(rule.principleRuleId) ?: return@let null
            val principle = container.principleStore.getById(child.principleId) ?: return@let null
            WidgetDetectableRuleSummary(
                title = child.title,
                principleContent = principle.content,
                ruleType = DetectableRuleType.entries.firstOrNull { it.name.lowercase() == rule.conditionType }
                    ?: DetectableRuleType.QUIET_HOURS_NO_OPEN,
                packageName = rule.targetPackageName,
                status = runtime.currentStatus,
                message = runtime.currentMessage,
            )
        }

        provideContent {
            HubWidgetContent(
                snapshot = snapshot,
                schedule = schedule,
                todayCourses = todayCourses,
                topDetectableRule = topDetectableRule,
            )
        }
    }
}

class HubWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HubWidget()
}

object HubWidgetUpdater {
    suspend fun updateAll(context: Context) {
        withContext(Dispatchers.IO) {
            HubWidget().updateAll(context)
        }
    }
}

@Composable
private fun HubWidgetContent(
    snapshot: SyncSnapshot?,
    schedule: CourseSchedule,
    todayCourses: TodayCoursesSummary,
    topDetectableRule: WidgetDetectableRuleSummary?,
) {
    val dateLabel = snapshot?.context?.dateKey ?: "Life Hub"
    val focusScore = snapshot?.summary?.focusScore ?: 0
    val updatedAt = snapshot?.createdAtEpochMs?.let(::formatWidgetTime) ?: "未同步"
    val weekLabel = todayCourses.currentWeek?.let { "第 ${it} 周" }
        ?: schedule.inferredSemesterStart.takeIf { it.isNotBlank() }?.let {
            "推断第 ${calculateAcademicWeek(it) ?: 1} 周"
        }
        ?: "未设周次"
    val summary = snapshot?.summary?.summaryBullets?.firstOrNull() ?: "打开 App 查看今日概览"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF111318)))
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Vertical.Top,
        horizontalAlignment = Alignment.Horizontal.Start,
    ) {
        Text(
            text = "Life Hub",
            style = TextStyle(
                color = ColorProvider(Color.White),
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = dateLabel,
            style = TextStyle(color = ColorProvider(Color(0xFFD7DBE4))),
        )
        Spacer(modifier = GlanceModifier.height(10.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Text(
                text = "Focus $focusScore",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF8DD0FF)),
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = weekLabel,
            style = TextStyle(color = ColorProvider(Color(0xFFE7EAF0))),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = updatedAt,
            style = TextStyle(color = ColorProvider(Color(0xFF8E95A3))),
        )
        Spacer(modifier = GlanceModifier.height(10.dp))

        if (topDetectableRule != null) {
            Text(
                text = "最紧可检测规则",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF8DD0FF)),
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            WidgetChip(
                text = "${widgetStatusLabel(topDetectableRule.status)} · ${widgetRuleTypeLabel(topDetectableRule.ruleType)}",
                backgroundColor = widgetStatusBackground(topDetectableRule.status),
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = topDetectableRule.title,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = topDetectableRule.message,
                style = TextStyle(color = ColorProvider(Color(0xFFE7EAF0))),
                maxLines = 2,
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = "${topDetectableRule.packageName} · ${topDetectableRule.principleContent}",
                style = TextStyle(color = ColorProvider(Color(0xFF8E95A3))),
                maxLines = 2,
            )
        } else {
            Text(
                text = summary,
                style = TextStyle(color = ColorProvider(Color(0xFFE7EAF0))),
                maxLines = 2,
            )
        }

        Spacer(modifier = GlanceModifier.height(12.dp))
        Text(
            text = if (schedule.courses.isEmpty()) "还没有导入课表" else "今日课程",
            style = TextStyle(
                color = ColorProvider(Color(0xFF8DD0FF)),
                fontWeight = FontWeight.Medium,
            ),
        )
        Spacer(modifier = GlanceModifier.height(8.dp))

        if (schedule.courses.isEmpty()) {
            WidgetChip("在设置页导入 .ics 课表文件")
        } else {
            val items = todayCourses.courses.take(if (topDetectableRule != null) 3 else 4).map {
                buildString {
                    append("${it.startTime}-${it.endTime} ${it.title}")
                    if (it.location.isNotBlank()) append(" · ${it.location}")
                }
            }.ifEmpty { listOf("今天没有课程") }

            items.forEach { item ->
                WidgetChip(item)
                Spacer(modifier = GlanceModifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun WidgetChip(
    text: String,
    backgroundColor: Color = Color(0xFF1A1F29),
) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ColorProvider(backgroundColor))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = TextStyle(color = ColorProvider(Color(0xFFE7EAF0))),
            maxLines = 2,
        )
    }
}

private fun widgetRuleTypeLabel(ruleType: DetectableRuleType): String {
    return when (ruleType) {
        DetectableRuleType.DAILY_LIMIT_MS -> "每日时长"
        DetectableRuleType.QUIET_HOURS_NO_OPEN -> "静默时段"
        DetectableRuleType.LAUNCH_COUNT_LIMIT -> "打开次数"
        DetectableRuleType.SESSION_LIMIT_MS -> "单次会话"
    }
}

private fun widgetStatusLabel(status: String): String {
    return when (status) {
        "violated" -> "已触发"
        "warning" -> "临近"
        "safe" -> "安全"
        else -> "待运行"
    }
}

private fun widgetStatusBackground(status: String): Color {
    return when (status) {
        "violated" -> Color(0xFF54252A)
        "warning" -> Color(0xFF5A4320)
        "safe" -> Color(0xFF1B4533)
        else -> Color(0xFF1A1F29)
    }
}

private fun formatWidgetTime(epochMs: Long): String {
    return java.time.Instant.ofEpochMilli(epochMs)
        .atZone(java.time.ZoneId.of("Asia/Shanghai"))
        .format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
}
