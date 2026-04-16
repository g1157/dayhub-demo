# Phase 2: Core Enhancements (P2)

> 预估工作量: ~8h | 优先级: 高 | 前置: Phase 1 完成
>
> 包含: #2 睡眠统计算法优化 · #3 日记 Markdown 支持 · #9 小确幸 (已在 Phase 1)
>
> **注意**: 睡眠文案修正（"用机推测睡眠"）已在 Phase 1 完成，本 Phase 聚焦**算法精度提升**。

---

## 2.1 睡眠统计精度优化（算法层）

> Phase 1 已完成文案修正（标注为推测数据），本节聚焦分钟级精度提升。

### 现状问题

`ChartComponents.kt:407-456` 的 `inferSleep()`:

```kotlin
internal fun inferSleep(
    buckets: List<UsageHourBucket>,
    quietThresholdMs: Long = 120_000L,
): SleepInference?
```

**精度缺陷**:
1. **小时粒度**: 以 `UsageHourBucket` (整点 bucket) 为最小单位，无法识别 23:30 睡觉 vs 00:00 睡觉
2. **硬阈值**: `quietThresholdMs = 120_000` (2 分钟) 固定值。如果 23:00-23:59 之间用了 3 分钟手机然后睡觉，该小时被标记为"非安静"，入睡时间被推后 1 小时
3. **无中断容忍**: 半夜看一眼手机（如看时间）即切断安静连续段
4. **结果只到整点**: `sleepStartHour: Int, sleepEndHour: Int` 丢失了分钟级信息

### 改动方案: 分钟级睡眠推断 (方案 B+)

在保持现有 `UsageHourBucket` 数据源的基础上，结合 **分钟级事件查询** 优化精度。

#### Step 1: UsageStatsRepository 增加事件级查询

**文件**: `core/UsageStatsRepository.kt`

新增方法，查询指定时间段的 Activity 前后台事件:

```kotlin
data class ScreenEvent(
    val timestampMs: Long,
    val isScreenOn: Boolean,  // true = 亮屏/前台, false = 息屏/后台
    val packageName: String?,
)

/**
 * 查询指定时间段内的屏幕活动事件。
 * 用于精确推断入睡/起床时间。
 */
fun queryScreenEvents(startMs: Long, endMs: Long): List<ScreenEvent> {
    if (!hasUsageAccess()) return emptyList()

    val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
        as android.app.usage.UsageStatsManager

    val events = usageStatsManager.queryEvents(
        startMs,
        endMs,
    )

    val result = mutableListOf<ScreenEvent>()
    val event = android.app.usage.UsageEvents.Event()

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        when (event.eventType) {
            // ACTIVITY_RESUMED = 用户进入前台
            android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED -> {
                result.add(ScreenEvent(event.timeStamp, true, event.packageName))
            }
            // ACTIVITY_PAUSED = 用户离开前台
            android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED -> {
                result.add(ScreenEvent(event.timeStamp, false, event.packageName))
            }
            // SCREEN_NON_INTERACTIVE = 息屏 (API 30+)
            // SCREEN_INTERACTIVE = 亮屏 (API 30+)
        }
    }

    return result.sortedBy { it.timestampMs }
}
```

#### Step 2: 增强 SleepInference 数据模型

**文件**: `ui/ChartComponents.kt`

```kotlin
internal data class SleepInference(
    val sleepStartHour: Int,
    val sleepEndHour: Int,
    val durationHours: Int,
    // 新增: 精确时间（分钟级）
    val sleepStartMinute: Int = 0,       // 0-59
    val sleepEndMinute: Int = 0,         // 0-59
    val durationMinutes: Int = durationHours * 60,
    val interruptions: Int = 0,           // 中断次数（半夜短暂亮屏）
    val beforeSleepApps: List<HourlyAppUsageEntry>,
    val afterWakeApps: List<HourlyAppUsageEntry>,
)
```

#### Step 3: 重写 inferSleep 算法

**文件**: `ui/ChartComponents.kt`

```kotlin
/**
 * 增强版睡眠推断算法。
 *
 * 策略:
 * 1. 先用小时级 bucket 粗略定位睡眠区间（现有逻辑）
 * 2. 如果提供了 screenEvents，用分钟级事件精确定位入睡/起床时间点
 * 3. 支持"中断容忍"：连续静默中最多允许 N 分钟的短暂亮屏
 *
 * @param buckets 24h 分时使用数据
 * @param screenEvents 可选的分钟级屏幕事件（来自 queryScreenEvents）
 * @param quietThresholdMs 每小时安静阈值
 * @param interruptionToleranceMs 中断容忍时长（默认 5 分钟）
 */
internal fun inferSleep(
    buckets: List<UsageHourBucket>,
    screenEvents: List<ScreenEvent>? = null,
    quietThresholdMs: Long = 120_000L,
    interruptionToleranceMs: Long = 5 * 60_000L,
): SleepInference? {
    // Phase 1: 小时级粗定位（保留现有逻辑）
    val hourly = inferSleepHourly(buckets, quietThresholdMs)
        ?: return null

    // Phase 2: 如果没有分钟级事件，返回小时级结果
    if (screenEvents.isNullOrEmpty()) return hourly

    // Phase 3: 用事件精确定位
    return refineSleepWithEvents(hourly, screenEvents, interruptionToleranceMs, buckets)
}

/**
 * 保留原有的小时级推断作为粗定位。
 */
private fun inferSleepHourly(
    buckets: List<UsageHourBucket>,
    quietThresholdMs: Long,
): SleepInference? {
    // ... 现有 inferSleep 逻辑不变，移到这里
}

/**
 * 用分钟级事件精确化睡眠时间。
 *
 * 核心逻辑:
 * - 在粗定位的睡眠区间内，找到最后一个 ACTIVITY_PAUSED 事件 → 入睡时间
 * - 在粗定位的起床区间内，找到第一个 ACTIVITY_RESUMED 事件 → 起床时间
 * - 忽略持续时间 < interruptionToleranceMs 的短暂亮屏（如看时间）
 */
private fun refineSleepWithEvents(
    hourly: SleepInference,
    events: List<ScreenEvent>,
    toleranceMs: Long,
    buckets: List<UsageHourBucket>,
): SleepInference {
    // 构建"活跃段"列表: 每对 RESUMED..PAUSED 为一个活跃段
    val activePeriods = buildActivePeriods(events)

    // 在入睡时间附近找最后一次超过 tolerance 的活跃段结束时间
    // 在起床时间附近找第一次超过 tolerance 的活跃段开始时间
    // ... (详细实现)

    val zone = java.time.ZoneId.of("Asia/Shanghai")

    // 找到精确的入睡点: 粗定位区间前 1 小时内，最后一个持久活跃段的结束时间
    val sleepWindowStart = /* hourly.sleepStartHour 前 1 小时对应的 epochMs */
    val sleepWindowEnd = /* hourly.sleepStartHour + 1 小时 */
    val lastSignificantActivity = activePeriods
        .filter { it.endMs in sleepWindowStart..sleepWindowEnd }
        .filter { it.durationMs > toleranceMs }
        .maxByOrNull { it.endMs }

    // 找到精确的起床点: 粗定位区间后 1 小时内，第一个持久活跃段的开始时间
    val wakeWindowStart = /* hourly.sleepEndHour 前 1 小时 */
    val wakeWindowEnd = /* hourly.sleepEndHour + 1 小时 */
    val firstSignificantActivity = activePeriods
        .filter { it.startMs in wakeWindowStart..wakeWindowEnd }
        .filter { it.durationMs > toleranceMs }
        .minByOrNull { it.startMs }

    // 统计中断次数
    val interruptionCount = activePeriods
        .filter { /* 在睡眠区间内 */ }
        .filter { it.durationMs <= toleranceMs }
        .size

    val sleepTime = lastSignificantActivity?.endMs?.let {
        java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime()
    }
    val wakeTime = firstSignificantActivity?.startMs?.let {
        java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime()
    }

    return hourly.copy(
        sleepStartMinute = sleepTime?.minute ?: 0,
        sleepEndMinute = wakeTime?.minute ?: 0,
        durationMinutes = /* 精确计算 */,
        interruptions = interruptionCount,
    )
}

private data class ActivePeriod(
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long = endMs - startMs,
    val packageName: String?,
)
```

#### Step 4: 数据采集集成

**文件**: `core/SyncCoordinator.kt`

在 `collectContext` 或 `refreshModule(USAGE)` 中采集事件数据:

```kotlin
// 在 usageWeek 采集后，追加分钟级事件
val todayDateKey = currentDateKey(createdAt)
val todayStart = java.time.LocalDate.parse(todayDateKey)
    .atStartOfDay(SyncZoneId)
    .toInstant().toEpochMilli()
val screenEvents = usageStatsRepository.queryScreenEvents(
    startMs = todayStart - 12 * 3600_000,  // 前一天中午开始（覆盖入睡时间）
    endMs = createdAt,
)
```

需要在 `UsageSnapshot` 或 `DailyContext` 中添加字段传递，或在 UI 层直接调用。

**推荐**: 在 UI 层的 `InsightsScreen` 中，由 ViewModel 提供 screenEvents，传给 `inferSleep()`。避免修改 DailyContext 的序列化 schema。

#### Step 5: UI 展示精度提升

**文件**: `ui/ChartComponents.kt` — `SleepCard`

```kotlin
// 替换:
Text(
    text = "约 ${sleep.durationHours}h",
    ...
)
// 为:
val hours = sleep.durationMinutes / 60
val minutes = sleep.durationMinutes % 60
Text(
    text = "${hours}h${if (minutes > 0) " ${minutes}m" else ""}",
    ...
)

// 替换:
Text(
    text = "${"%02d".format(sleep.sleepStartHour)}:00 – ${"%02d".format(sleep.sleepEndHour)}:00",
    ...
)
// 为:
Text(
    text = "${"%02d".format(sleep.sleepStartHour)}:${"%02d".format(sleep.sleepStartMinute)} – " +
           "${"%02d".format(sleep.sleepEndHour)}:${"%02d".format(sleep.sleepEndMinute)}",
    ...
)

// 新增中断提示:
if (sleep.interruptions > 0) {
    Text(
        "夜间亮屏 ${sleep.interruptions} 次",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
```

### 验收标准

- [ ] 睡眠时间精确到分钟（如 23:42 – 07:15）
- [ ] 半夜短暂看手机（< 5 分钟）不切断睡眠段
- [ ] 中断次数正确统计并显示
- [ ] 无分钟级事件时降级到小时级（兼容旧数据）
- [ ] AI 总结中的睡眠信息也使用精确时间

---

## 2.2 日记 Markdown 支持

### 技术选型

| 方案 | 库 | 优势 | 劣势 |
|------|-----|------|------|
| **A (推荐)** | `com.mikepenz:multiplatform-markdown-renderer` | 纯 Compose、GFM 支持、活跃维护(1.3k star)、支持自定义 theme | 需要适配 Material3 |
| B | `com.halilibo.compose-richtext:richtext-markdown` | 轻量 | 更新不够活跃 |
| C | WebView + markdown-it | 渲染效果最好 | 性能差、不符合 Compose 理念 |

**推荐方案 A**: `multiplatform-markdown-renderer`

### 依赖添加

**文件**: `app/build.gradle.kts`

```kotlin
// Markdown 渲染
implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.28.0")
implementation("com.mikepenz:multiplatform-markdown-renderer-coil3:0.28.0")  // 图片支持
```

### 架构设计: 编辑/查看分离

参考 Daily You 的模式:

```
┌──────────────────────────────────┐
│  [编辑]  [预览]          ← 切换  │
├──────────────────────────────────┤
│                                  │
│  编辑模式: OutlinedTextField     │
│  + 底部 Markdown 工具栏          │
│                                  │
│  预览模式: MarkdownRenderer      │
│                                  │
└──────────────────────────────────┘
```

### 实现步骤

#### Step 1: Markdown 工具栏组件

**新文件**: `app/src/main/java/com/a1157/mobilehub/ui/MarkdownToolbar.kt`

```kotlin
package com.a1157.mobilehub.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/**
 * Markdown 编辑工具栏。
 *
 * 每个按钮操作 TextFieldValue，在光标处插入对应的 Markdown 语法。
 */
@Composable
fun MarkdownToolbar(
    textFieldValue: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ToolbarButton("H") {
            onValueChange(insertPrefix(textFieldValue, "## "))
        }
        ToolbarButton("B") {
            onValueChange(wrapSelection(textFieldValue, "**", "**"))
        }
        ToolbarButton("I") {
            onValueChange(wrapSelection(textFieldValue, "_", "_"))
        }
        ToolbarButton("~") {
            onValueChange(wrapSelection(textFieldValue, "~~", "~~"))
        }
        ToolbarButton("•") {
            onValueChange(insertPrefix(textFieldValue, "- "))
        }
        ToolbarButton("☐") {
            onValueChange(insertPrefix(textFieldValue, "- [ ] "))
        }
        ToolbarButton("☑") {
            onValueChange(insertPrefix(textFieldValue, "- [x] "))
        }
        ToolbarButton(">") {
            onValueChange(insertPrefix(textFieldValue, "> "))
        }
        ToolbarButton("`") {
            onValueChange(wrapSelection(textFieldValue, "`", "`"))
        }
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * 在行首插入前缀（如 "- ", "## "）
 */
private fun insertPrefix(
    value: TextFieldValue,
    prefix: String,
): TextFieldValue {
    val text = value.text
    val cursor = value.selection.start

    // 找到当前行的起始位置
    val lineStart = text.lastIndexOf('\n', cursor - 1) + 1

    val newText = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    val newCursor = cursor + prefix.length

    return value.copy(
        text = newText,
        selection = TextRange(newCursor),
    )
}

/**
 * 用前后标记包裹选中文本（如 **bold**）
 */
private fun wrapSelection(
    value: TextFieldValue,
    before: String,
    after: String,
): TextFieldValue {
    val text = value.text
    val start = value.selection.start
    val end = value.selection.end

    return if (start == end) {
        // 无选中：插入标记并把光标放在中间
        val newText = text.substring(0, start) + before + after + text.substring(start)
        value.copy(
            text = newText,
            selection = TextRange(start + before.length),
        )
    } else {
        // 有选中：包裹
        val selected = text.substring(start, end)
        val newText = text.substring(0, start) + before + selected + after + text.substring(end)
        value.copy(
            text = newText,
            selection = TextRange(start + before.length, end + before.length),
        )
    }
}
```

#### Step 2: Markdown 查看器组件

**新文件**: `app/src/main/java/com/a1157/mobilehub/ui/MarkdownViewer.kt`

```kotlin
package com.a1157.mobilehub.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography

/**
 * Markdown 渲染查看器，使用 Material3 主题。
 */
@Composable
fun MarkdownViewer(
    content: String,
    modifier: Modifier = Modifier,
) {
    if (content.isBlank()) return

    Markdown(
        content = content,
        modifier = modifier.fillMaxWidth(),
        colors = markdownColor(
            text = MaterialTheme.colorScheme.onSurface,
            codeBackground = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            dividerColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        typography = markdownTypography(
            h1 = MaterialTheme.typography.headlineMedium,
            h2 = MaterialTheme.typography.headlineSmall,
            h3 = MaterialTheme.typography.titleLarge,
            body1 = MaterialTheme.typography.bodyLarge,
            body2 = MaterialTheme.typography.bodyMedium,
        ),
    )
}
```

#### Step 3: 改造 JournalScreen 编辑器

**文件**: `ui/HubScreens.kt` — `JournalScreen`

核心变更: 将纯文本输入升级为 编辑/预览 切换模式。

```kotlin
// 新增 state
var isPreviewMode by rememberSaveable { mutableStateOf(false) }
// 将 journalText 改为 TextFieldValue（支持光标操作）
var journalTextFieldValue by remember {
    mutableStateOf(TextFieldValue(editingEntry?.text ?: ""))
}
// 保持 journalText String 同步用于保存
val journalText = journalTextFieldValue.text

// 编辑/预览切换按钮
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = if (isToday) "今日记录" else "编辑 $editingDate",
        style = MaterialTheme.typography.titleLarge,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SecondaryAction(if (isPreviewMode) "编辑" else "预览") {
            isPreviewMode = !isPreviewMode
        }
    }
}

// 内容区
if (isPreviewMode) {
    // 渲染 Markdown
    MarkdownViewer(
        content = journalText,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp),
    )
} else {
    // 编辑器
    OutlinedTextField(
        value = journalTextFieldValue,
        onValueChange = { journalTextFieldValue = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("想法... (支持 Markdown)") },
        minLines = 4,
        singleLine = false,
    )
    // Markdown 工具栏
    MarkdownToolbar(
        textFieldValue = journalTextFieldValue,
        onValueChange = { journalTextFieldValue = it },
    )
}
```

#### Step 4: Recent Entries 列表使用 Markdown 渲染

**文件**: `ui/HubScreens.kt`

最近日记列表的预览文本，长文用纯文本截断（不渲染），只在点击详情时渲染:

```kotlin
// 预览仍用纯文本（去除 markdown 标记）
Text(
    entry.text
        .replace(Regex("[*_~`#>\\[\\]]"), "")  // 粗略去除标记
        .take(80) + if (entry.text.length > 80) "..." else "",
    style = MaterialTheme.typography.bodyMedium,
)
```

### Task List (Checkbox) 交互支持

对于想法中的 `- [ ]` 和 `- [x]` 任务列表，在预览模式下需要支持点击 toggle:

```kotlin
// MarkdownViewer 中可以通过自定义 AnnotatedHandler 实现
// multiplatform-markdown-renderer 支持自定义组件渲染
// 在 checkbox 点击时更新文本中的 [ ] <-> [x]
```

这是 Phase 3 (#10 想法支持 markdown 任务) 的进阶需求，Phase 2 先实现基础渲染。

### 验收标准

- [ ] 日记编辑器有"编辑"/"预览"切换
- [ ] 预览模式正确渲染 Markdown（标题、粗体、列表、代码块、引用）
- [ ] 工具栏按钮正确插入 Markdown 语法
- [ ] 现有纯文本日记在预览模式下正常显示
- [ ] 导出的 Markdown 保持原始格式
- [ ] 性能：长文本（>1000 字）渲染不卡顿

---

## Phase 2 实施检查清单

```
Phase 2 总计改动文件:
  修改:
    - ui/HubScreens.kt             (JournalScreen 编辑/预览模式)
    - ui/ChartComponents.kt         (SleepInference 模型 + inferSleep 算法)
    - core/UsageStatsRepository.kt  (新增 queryScreenEvents)
    - core/SyncCoordinator.kt       (睡眠精确时间传递到 AI)
    - ui/HubViewModel.kt            (提供 screenEvents 数据)
    - app/build.gradle.kts          (添加 markdown-renderer 依赖)
  新增:
    - ui/MarkdownToolbar.kt          (Markdown 编辑工具栏)
    - ui/MarkdownViewer.kt           (Markdown 渲染组件)
  依赖:
    + com.mikepenz:multiplatform-markdown-renderer-m3:0.28.0
    + com.mikepenz:multiplatform-markdown-renderer-coil3:0.28.0
```

### 建议提交策略

```
1. feat: add minute-level screen event query for sleep inference
2. feat: enhance sleep inference with minute precision and interruption tolerance
3. feat: add markdown toolbar and viewer components
4. feat: upgrade journal editor to markdown with edit/preview toggle
```
