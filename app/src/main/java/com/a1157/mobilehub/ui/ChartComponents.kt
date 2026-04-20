package com.a1157.mobilehub.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.a1157.mobilehub.core.DAY_BOUNDARY_HOUR
import com.a1157.mobilehub.core.AppZoneId
import com.a1157.mobilehub.core.AppUsageEntry
import com.a1157.mobilehub.core.HourlyAppUsageEntry
import com.a1157.mobilehub.core.ScreenEvent
import com.a1157.mobilehub.core.UsageHourBucket
import com.a1157.mobilehub.core.UsageSnapshot

internal val AppColorPalette = listOf(
    Color(0xFF4285F4), // Blue
    Color(0xFF34A853), // Green
    Color(0xFFFB7299), // Pink (Bilibili)
    Color(0xFFFF9800), // Orange
    Color(0xFF9C27B0), // Purple
    Color(0xFF00BCD4), // Cyan
    Color(0xFFE91E63), // Rose
    Color(0xFF795548), // Brown
    Color(0xFFFF5722), // Deep Orange
    Color(0xFF607D8B), // Blue Grey
    Color(0xFF8BC34A), // Light Green
    Color(0xFF3F51B5), // Indigo
)

internal fun buildAppColorMap(entries: List<AppUsageEntry>): Map<String, Color> {
    return entries
        .sortedByDescending { it.foregroundTimeMs }
        .mapIndexed { index, entry ->
            entry.packageName to AppColorPalette[index % AppColorPalette.size]
        }
        .toMap()
}

/**
 * 24h App Timeline — inspired by 自律石头.
 * Each hour column shows stacked colored blocks representing app usage.
 *
 * When [selectedPackage] is non-null, only that app is drawn in full color;
 * all other apps fade to a translucent ghost so the selected app stands out.
 */
@Composable
internal fun AppTimelineChart(
    hourlyBuckets: List<UsageHourBucket>,
    appColorMap: Map<String, Color>,
    selectedPackage: String? = null,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val ghostColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val columnWidth = size.width / 24f
            val chartHeight = size.height
            val maxMinutes = 60f

            // Vertical grid lines at 6h intervals
            for (h in listOf(0, 6, 12, 18, 24)) {
                drawLine(
                    color = gridColor,
                    start = Offset(h * columnWidth, 0f),
                    end = Offset(h * columnWidth, chartHeight),
                    strokeWidth = 1f,
                )
            }

            // Horizontal grid at 30min
            drawLine(
                color = gridColor,
                start = Offset(0f, chartHeight * 0.5f),
                end = Offset(size.width, chartHeight * 0.5f),
                strokeWidth = 1f,
            )

            // Draw app blocks for each hour
            hourlyBuckets.forEach { bucket ->
                val x = bucket.hourOfDay * columnWidth
                var yOffset = chartHeight

                bucket.topEntries.forEach entryLoop@ { entry ->
                    val minutes = entry.foregroundTimeMs / 60_000f
                    val blockHeight = (minutes / maxMinutes) * chartHeight
                    if (blockHeight < 1f) return@entryLoop

                    val isTarget = selectedPackage == null || entry.packageName == selectedPackage
                    val baseColor = appColorMap[entry.packageName] ?: Color.Gray.copy(alpha = 0.4f)
                    val color = if (isTarget) baseColor else ghostColor

                    yOffset -= blockHeight
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x + 1.5f, yOffset),
                        size = Size(columnWidth - 3f, (blockHeight - 1.5f).coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            }
        }

        // Selected-app summary line
        if (selectedPackage != null) {
            val totalMs = hourlyBuckets.sumOf { bucket ->
                bucket.topEntries
                    .filter { it.packageName == selectedPackage }
                    .sumOf { it.foregroundTimeMs }
            }
            val appLabel = hourlyBuckets.flatMap { it.topEntries }
                .firstOrNull { it.packageName == selectedPackage }
                ?.appLabel ?: selectedPackage
            val color = appColorMap[selectedPackage] ?: Color.Gray

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .background(
                        color.copy(alpha = 0.08f),
                        RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(color, CircleShape),
                    )
                    Text(
                        text = appLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = color,
                    )
                }
                Text(
                    text = "共 ${formatDuration(totalMs)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                )
            }
        }

        // Hour labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.weight(5f))
            Text("6", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.weight(5f))
            Text("12", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.weight(5f))
            Text("18", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.weight(5f))
            Text("0", style = MaterialTheme.typography.labelSmall, color = labelColor, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Usage intensity heatmap — shows how intensely the phone was used each hour.
 */
@Composable
internal fun UsageIntensityHeatmap(
    hourlyBuckets: List<UsageHourBucket>,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
    val maxMs = hourlyBuckets.maxOfOrNull { it.foregroundTimeMs }?.takeIf { it > 0 } ?: 1L

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (hour in 0 until 24) {
                val bucket = hourlyBuckets.find { it.hourOfDay == hour }
                val ratio = (bucket?.foregroundTimeMs?.toFloat() ?: 0f) / maxMs.toFloat()
                val barHeight = (8 + (40 * ratio)).dp
                val alpha = (0.15f + 0.85f * ratio).coerceIn(0.15f, 1f)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (ratio > 0.01f) primaryColor.copy(alpha = alpha)
                            else surfaceColor,
                        ),
                )
            }
        }
    }
}

/**
 * App ranking list — colored bars showing top apps by usage time.
 * Tapping a row selects that app (highlights it in the timeline); tap again to deselect.
 */
@Composable
internal fun AppRankingList(
    entries: List<AppUsageEntry>,
    appColorMap: Map<String, Color>,
    selectedPackage: String? = null,
    onAppClick: (String) -> Unit = {},
    maxItems: Int = 5,
    modifier: Modifier = Modifier,
) {
    val maxMs = entries.maxOfOrNull { it.foregroundTimeMs }?.takeIf { it > 0 } ?: 1L
    val topEntries = entries
        .sortedByDescending { it.foregroundTimeMs }
        .take(maxItems)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        topEntries.forEach { entry ->
            val isSelected = entry.packageName == selectedPackage
            val dimmed = selectedPackage != null && !isSelected
            AppRankingRow(
                appLabel = entry.appLabel,
                durationMs = entry.foregroundTimeMs,
                maxMs = maxMs,
                color = appColorMap[entry.packageName] ?: Color.Gray,
                isSelected = isSelected,
                dimmed = dimmed,
                onClick = { onAppClick(entry.packageName) },
            )
        }
    }
}

@Composable
private fun AppRankingRow(
    appLabel: String,
    durationMs: Long,
    maxMs: Long,
    color: Color,
    isSelected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    val progress = (durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
    val contentAlpha = if (dimmed) 0.35f else 1f
    val bgColor = if (isSelected) color.copy(alpha = 0.08f) else Color.Transparent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color.copy(alpha = contentAlpha), CircleShape),
                )
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color.copy(alpha = contentAlpha),
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            strokeCap = StrokeCap.Round,
        )
    }
}

/**
 * Date navigation header with left/right arrows and "今天" label.
 */
@Composable
internal fun DateNavigationHeader(
    dateKey: String,
    isToday: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.TextButton(onClick = onPreviousDay) {
            Text("◀", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = if (isToday) "今天" else dateKey,
            style = MaterialTheme.typography.titleMedium,
        )
        androidx.compose.material3.TextButton(
            onClick = onNextDay,
            enabled = !isToday,
        ) {
            Text("▶", style = MaterialTheme.typography.titleMedium)
        }
    }
}

// ─── Sleep Inference ────────────────────────────────────────────────────────────

internal data class SleepInference(
    val sleepStartHour: Int,
    val sleepEndHour: Int,
    val durationHours: Int,
    val sleepStartMinute: Int = 0,
    val sleepEndMinute: Int = 0,
    val durationMinutes: Int = durationHours * 60,
    val interruptions: Int = 0,
    val beforeSleepApps: List<HourlyAppUsageEntry>,
    val afterWakeApps: List<HourlyAppUsageEntry>,
)

private data class ActivePeriod(
    val startMs: Long,
    val endMs: Long,
    val packageName: String?,
) {
    val durationMs: Long get() = endMs - startMs
}

/**
 * Infer sleep period from hourly usage buckets.
 * Finds the longest consecutive stretch of "quiet" hours (foreground < threshold)
 * wrapping around midnight.
 *
 * Clock/alarm apps are excluded from the foreground calculation so that a brief
 * alarm screen at 07:00 doesn't break an otherwise continuous sleep period.
 */
private val ALARM_PACKAGE_PATTERNS = listOf(
    "com.google.android.deskclock",
    "com.sec.android.app.clockpackage",
    "com.oneplus.deskclock",
    "com.coloros.alarmclock",
    "com.oppo.alarmclock",
    "com.android.deskclock",
    "com.miui.clock",
    "com.huawei.deskclock",
)

private const val SLEEP_START_PADDING_HOURS = 1L
private const val WAKE_SEARCH_PADDING_HOURS = 2L
private const val MINIMUM_CORE_SLEEP_MS = 3 * 60L * 60_000L

private fun isAlarmApp(packageName: String): Boolean {
    val lower = packageName.lowercase()
    return ALARM_PACKAGE_PATTERNS.any { lower == it }
}

private fun nighttimeOverlapHours(startHour: Int, length: Int): Int {
    var overlap = 0
    for (offset in 0 until length.coerceAtMost(24)) {
        val hour = (startHour + offset) % 24
        if (hour >= 21 || hour <= 8) {
            overlap++
        }
    }
    return overlap
}

private fun normalizedHour(hour: Int): Int = ((hour % 24) + 24) % 24

internal fun sleepTimelineFraction(hour: Int, startHour: Int): Float {
    return ((normalizedHour(hour) - normalizedHour(startHour) + 24) % 24) / 24f
}

internal fun sleepTimelineTicks(startHour: Int): List<Int> {
    val safeStartHour = normalizedHour(startHour)
    return List(5) { index -> (safeStartHour + index * 6) % 24 }
}

internal fun inferSleep(
    buckets: List<UsageHourBucket>,
    screenEvents: List<ScreenEvent>? = null,
    quietThresholdMs: Long = 120_000L,
    interruptionToleranceMs: Long = 5 * 60_000L,
): SleepInference? {
    val hourly = inferSleepHourly(buckets, quietThresholdMs) ?: return null
    if (screenEvents.isNullOrEmpty()) return hourly
    return refineSleepWithEvents(hourly, screenEvents, interruptionToleranceMs, buckets)
}

private fun inferSleepHourly(
    buckets: List<UsageHourBucket>,
    quietThresholdMs: Long,
): SleepInference? {
    val usage = LongArray(24)
    buckets.forEach { bucket ->
        val nonAlarmMs = bucket.topEntries
            .filter { !isAlarmApp(it.packageName) }
            .sumOf { it.foregroundTimeMs }
        usage[bucket.hourOfDay] = nonAlarmMs
    }

    val quiet = BooleanArray(24) { usage[it] < quietThresholdMs }

    var bestStart = -1
    var bestLen = 0
    var bestNightOverlap = -1
    var runStart = -1
    var runLen = 0
    for (i in 0 until 48) {
        if (quiet[i % 24]) {
            if (runLen == 0) runStart = i
            runLen++
            if (runLen <= 24) {
                val candidateStart = runStart % 24
                val candidateNightOverlap = nighttimeOverlapHours(candidateStart, runLen)
                if (
                    candidateNightOverlap > bestNightOverlap ||
                    (candidateNightOverlap == bestNightOverlap && runLen > bestLen)
                ) {
                    bestLen = runLen
                    bestStart = runStart
                    bestNightOverlap = candidateNightOverlap
                }
            }
        } else {
            runLen = 0
        }
    }

    if (bestLen < 3 || bestStart < 0) return null

    val startHour = bestStart % 24
    val endHour = (bestStart + bestLen) % 24
    val beforeHour = (startHour - 1 + 24) % 24
    val beforeApps = buckets.find { it.hourOfDay == beforeHour }?.topEntries ?: emptyList()
    val afterApps = buckets.find { it.hourOfDay == endHour }?.topEntries ?: emptyList()

    return SleepInference(
        sleepStartHour = startHour,
        sleepEndHour = endHour,
        durationHours = bestLen,
        sleepStartMinute = 0,
        sleepEndMinute = 0,
        durationMinutes = bestLen * 60,
        interruptions = 0,
        beforeSleepApps = beforeApps,
        afterWakeApps = afterApps,
    )
}

private fun refineSleepWithEvents(
    hourly: SleepInference,
    events: List<ScreenEvent>,
    toleranceMs: Long,
    buckets: List<UsageHourBucket>,
): SleepInference {
    val activePeriods = buildActivePeriods(events)
    if (activePeriods.isEmpty()) return hourly

    val zone = AppZoneId
    val now = java.time.ZonedDateTime.now(zone)
    val anchorDate = now.toLocalDate()
    val startDateTime = resolveSleepDateTime(anchorDate, hourly.sleepStartHour, hourly.sleepEndHour, isEnd = false)
    val endDateTime = resolveSleepDateTime(anchorDate, hourly.sleepStartHour, hourly.sleepEndHour, isEnd = true)

    val coarseSleepStart = startDateTime.toInstant().toEpochMilli()
    val coarseSleepEnd = endDateTime.toInstant().toEpochMilli()
    val sleepSearchStart = startDateTime.minusHours(SLEEP_START_PADDING_HOURS).toInstant().toEpochMilli()
    val latestSleepStartCandidate = coarseSleepEnd - MINIMUM_CORE_SLEEP_MS

    val significantPeriods = activePeriods.filter { it.durationMs > toleranceMs }
    val lastSignificantActivity = significantPeriods
        .filter { it.endMs in sleepSearchStart..latestSleepStartCandidate }
        .maxByOrNull { it.endMs }

    val exactSleepStart = lastSignificantActivity?.endMs ?: coarseSleepStart
    val wakeSearchStart = maxOf(
        endDateTime.minusHours(WAKE_SEARCH_PADDING_HOURS).toInstant().toEpochMilli(),
        exactSleepStart + MINIMUM_CORE_SLEEP_MS,
    )
    val wakeSearchEnd = endDateTime.plusHours(WAKE_SEARCH_PADDING_HOURS).toInstant().toEpochMilli()
    val firstSignificantActivity = significantPeriods
        .filter { it.startMs in wakeSearchStart..wakeSearchEnd }
        .minByOrNull { it.startMs }
    val exactSleepEnd = firstSignificantActivity?.startMs ?: coarseSleepEnd
    if (exactSleepEnd <= exactSleepStart) return hourly

    val sleepTime = java.time.Instant.ofEpochMilli(exactSleepStart).atZone(zone).toLocalTime()
    val wakeTime = java.time.Instant.ofEpochMilli(exactSleepEnd).atZone(zone).toLocalTime()

    val interruptions = activePeriods.count {
        it.startMs >= exactSleepStart &&
            it.endMs <= exactSleepEnd &&
            it.durationMs in 1..toleranceMs
    }

    val exactDurationMinutes = ((exactSleepEnd - exactSleepStart) / 60_000L).toInt().coerceAtLeast(1)
    val beforeHour = sleepTime.hour
    val afterHour = wakeTime.hour

    return hourly.copy(
        sleepStartHour = sleepTime.hour,
        sleepStartMinute = sleepTime.minute,
        sleepEndHour = wakeTime.hour,
        sleepEndMinute = wakeTime.minute,
        durationHours = exactDurationMinutes / 60,
        durationMinutes = exactDurationMinutes,
        interruptions = interruptions,
        beforeSleepApps = buckets.find { it.hourOfDay == beforeHour }?.topEntries ?: hourly.beforeSleepApps,
        afterWakeApps = buckets.find { it.hourOfDay == afterHour }?.topEntries ?: hourly.afterWakeApps,
    )
}

private fun buildActivePeriods(events: List<ScreenEvent>): List<ActivePeriod> {
    if (events.isEmpty()) return emptyList()
    val periods = mutableListOf<ActivePeriod>()
    var activeStart: ScreenEvent? = null

    events.sortedBy { it.timestampMs }.forEach { event ->
        if (event.isScreenOn) {
            if (activeStart == null) activeStart = event
        } else {
            val start = activeStart
            if (start != null && event.timestampMs > start.timestampMs) {
                periods.add(
                    ActivePeriod(
                        startMs = start.timestampMs,
                        endMs = event.timestampMs,
                        packageName = start.packageName,
                    ),
                )
            }
            activeStart = null
        }
    }

    return periods
}

private fun resolveSleepDateTime(
    anchorDate: java.time.LocalDate,
    startHour: Int,
    endHour: Int,
    isEnd: Boolean,
): java.time.ZonedDateTime {
    val zone = AppZoneId
    val wrapsMidnight = startHour > endHour || (startHour == endHour && isEnd)
    val date = when {
        !isEnd && startHour >= 12 -> anchorDate.minusDays(1)
        !isEnd -> anchorDate
        wrapsMidnight -> anchorDate
        else -> anchorDate
    }
    val hour = if (isEnd) endHour else startHour
    return date.atTime(hour, 0).atZone(zone)
}

/**
 * Sleep card — horizontal 24h bar showing sleep block + before/after apps.
 * Style inspired by 自律石头 sleep section.
 */
@Composable
internal fun SleepCard(
    sleep: SleepInference,
    displayStartHour: Int = DAY_BOUNDARY_HOUR,
    modifier: Modifier = Modifier,
) {
    val sleepColor = Color(0xFF3D5A80)
    val beforeColor = Color(0xFF4285F4)
    val afterColor = Color(0xFFFFC107)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("用机推测睡眠", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Text(
            text = "基于手机静默时段推算，非真实睡眠监测",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val hours = sleep.durationMinutes / 60
        val minutes = sleep.durationMinutes % 60
        Text(
            text = if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${"%02d".format(sleep.sleepStartHour)}:${"%02d".format(sleep.sleepStartMinute)} – ${"%02d".format(sleep.sleepEndHour)}:${"%02d".format(sleep.sleepEndMinute)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sleep.interruptions > 0) {
            Text(
                text = "夜间亮屏 ${sleep.interruptions} 次",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 24h horizontal bar aligned to logical-day start (default 04:00 → 04:00).
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            val w = size.width
            val h = size.height

            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(h / 2, h / 2),
            )

            val s = sleepTimelineFraction(sleep.sleepStartHour, displayStartHour)
            val e = sleepTimelineFraction(sleep.sleepEndHour, displayStartHour)

            if (s < e) {
                drawRoundRect(sleepColor, Offset(s * w, 0f), Size((e - s) * w, h), CornerRadius(h / 2, h / 2))
            } else {
                drawRoundRect(sleepColor, Offset(s * w, 0f), Size((1f - s) * w, h), CornerRadius(h / 2, h / 2))
                drawRoundRect(sleepColor, Offset(0f, 0f), Size(e * w, h), CornerRadius(h / 2, h / 2))
            }

            drawCircle(beforeColor, h / 2.5f, Offset(s * w, h / 2))
            drawCircle(afterColor, h / 2.5f, Offset(e * w, h / 2))
        }

        // 6-hour tick labels aligned to the configured display start hour.
        Row(modifier = Modifier.fillMaxWidth()) {
            val lc = MaterialTheme.colorScheme.onSurfaceVariant
            sleepTimelineTicks(displayStartHour).forEachIndexed { index, hour ->
                Text(
                    "%d".format(hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = lc,
                    modifier = Modifier.weight(1f),
                )
                if (index < 4) {
                    Box(modifier = Modifier.weight(5f))
                }
            }
        }

        // Before sleep / After wake apps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SleepAppColumn("睡前 1 小时", sleep.beforeSleepApps, beforeColor, Modifier.weight(1f))
            SleepAppColumn("醒后 1 小时", sleep.afterWakeApps, afterColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SleepAppColumn(
    title: String,
    apps: List<HourlyAppUsageEntry>,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (apps.isEmpty()) {
            Text("无活跃 App", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            apps.take(2).forEach { app ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(6.dp).background(dotColor, CircleShape))
                    Text(app.appLabel, style = MaterialTheme.typography.bodyMedium)
                    Text(formatDuration(app.foregroundTimeMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
