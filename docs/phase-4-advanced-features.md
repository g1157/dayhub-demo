# Phase 4: Advanced Features (P3 + P5)

> 预估工作量: ~26h | 优先级: 中低 | 前置: Phase 2 完成（Phase 3 非必须）
>
> 包含: #4 课表导入 (P3) · WebDAV 备份/恢复 (P3) · #7 常驻前台精灵 (P5, 暂缓)
>
> **来自多模型审查的共识**: 前台精灵（悬浮球/overlay）ROI 明显不如课表接入和 Widget。三方一致建议：
> - 课表先做，和洞察页自然融合
> - 前台精灵暂缓，用 **桌面 Widget** 替代（成本更低、侵入性更小、不会被系统杀进程）
> - 如果一定要做常驻入口，富通知是最小可行方案

---

## 4.1 常驻前台精灵 (P5 — 暂缓，推荐 Widget 替代)

> **三方审查共识**: Android 上前台精灵（overlay/悬浮球）意味着 overlay 权限、机型兼容、被系统杀进程、交互噪音等问题，ROI 明显低于其他功能。**桌面 Widget 是更好的替代方案**——更低成本、更好的系统集成、不需要 SYSTEM_ALERT_WINDOW 权限。

### 需求分析

用户想要一个"常驻"的入口，可以在不打开 App 的情况下快速查看关键数据或触发操作。

### 方案对比

| 方案 | 工作量 | 侵入性 | 兼容性 | 推荐度 |
|------|--------|--------|--------|--------|
| **A: 富通知** | ~4h | 低 | 全版本 | 如果一定要做的保底方案 |
| B: 悬浮球 Overlay | ~12h | 高 | 需 SYSTEM_ALERT_WINDOW 权限 | 暂缓 |
| C: Bubble API | ~8h | 中 | Android 11+ | 暂缓 |
| **D: 桌面 Widget** | ~6h | 低 | 全版本 | **推荐优先做** |

### 方案 A: 富通知 (Foreground Service) — MVP

#### 架构设计

```
┌─────────────────────────────────────┐
│ Life Hub 常驻通知                     │
│ ┌─────────┐ ┌──────┐ ┌──────┐      │
│ │Focus: 72│ │用机3h │ │切换42│      │
│ └─────────┘ └──────┘ └──────┘      │
│ 最近: Readwise 12条 · 墨墨 完成 45  │
│                                     │
│ [同步]  [AI 总结]  [打开 App]       │
└─────────────────────────────────────┘
```

#### 实现步骤

##### Step 1: 创建 Foreground Service

**新文件**: `app/src/main/java/com/a1157/mobilehub/service/HubForegroundService.kt`

```kotlin
package com.a1157.mobilehub.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.a1157.mobilehub.HubApplication
import com.a1157.mobilehub.MainActivity
import com.a1157.mobilehub.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

class HubForegroundService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val channelId = "hub_foreground"
    private val notificationId = 1001

    companion object {
        const val ACTION_SYNC = "com.a1157.mobilehub.ACTION_SYNC"
        const val ACTION_STOP = "com.a1157.mobilehub.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, HubForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HubForegroundService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(notificationId, buildNotification(null))

        // 监听数据变化更新通知
        val container = (application as HubApplication).container
        scope.launch {
            container.snapshotStore.observeLatestSnapshot().collectLatest { snapshot ->
                val notification = buildNotification(snapshot)
                val nm = getSystemService(NotificationManager::class.java)
                nm.notify(notificationId, notification)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SYNC -> {
                // 触发同步
                scope.launch {
                    val container = (application as HubApplication).container
                    container.syncCoordinator.runSync(
                        trigger = com.a1157.mobilehub.core.SyncTrigger.MANUAL,
                    )
                }
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            channelId,
            "Life Hub 实时状态",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "显示今日关键数据和快捷操作"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(
        snapshot: com.a1157.mobilehub.core.SyncSnapshot?,
    ): Notification {
        val context = snapshot?.context
        val summary = snapshot?.summary

        // 打开 App intent
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // 同步 action
        val syncIntent = PendingIntent.getService(
            this, 1,
            Intent(this, HubForegroundService::class.java).apply { action = ACTION_SYNC },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (summary != null) {
            "Focus ${summary.focusScore} · ${context?.dateKey?.takeLast(5) ?: ""}"
        } else {
            "Life Hub 运行中"
        }

        val body = buildString {
            if (context != null) {
                append("用机 ${formatNotifDuration(context.usageToday.totalForegroundTimeMs)}")
                append(" · 切换 ${context.usageToday.totalLaunchCount} 次")
                append(" · 焦点 ${context.usageToday.focusHourCount}h")
            }
            if (summary?.summaryBullets?.isNotEmpty() == true) {
                append("\n${summary.summaryBullets.first()}")
            }
        }

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)  // 需要合适的图标
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent)
            .addAction(0, "同步", syncIntent)
            .setOngoing(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun formatNotifDuration(ms: Long): String {
        val totalMin = ms / 60_000
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}h${m}m" else "${m}m"
    }
}
```

##### Step 2: AndroidManifest 注册

**文件**: `app/src/main/AndroidManifest.xml`

```xml
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
<!-- 或更具体的 foreground service type -->

<application ...>
    <service
        android:name=".service.HubForegroundService"
        android:foregroundServiceType="specialUse"
        android:exported="false" />
</application>
```

##### Step 3: 设置页添加开关

**文件**: `ui/HubScreens.kt` — `SettingsScreen`

在 POLICY 区域添加:

```kotlin
ToggleRow(
    title = "常驻通知",
    summary = "在通知栏显示今日数据和快捷操作。",
    checked = form.foregroundServiceEnabled,
    onCheckedChange = { form = form.copy(foregroundServiceEnabled = it) },
)
```

**文件**: `core/AppSettings.kt`

```kotlin
val foregroundServiceEnabled: Boolean = false,
```

##### Step 4: ViewModel 控制 Service 生命周期

**文件**: `ui/HubViewModel.kt`

```kotlin
fun toggleForegroundService(enabled: Boolean) {
    viewModelScope.launch {
        if (enabled) {
            HubForegroundService.start(getApplication())
        } else {
            HubForegroundService.stop(getApplication())
        }
    }
}
```

在 `saveSettings` 中同步:
```kotlin
fun saveSettings(settings: AppSettings) {
    viewModelScope.launch {
        val old = container.settingsStore.current()
        container.settingsStore.save(settings)
        container.syncScheduler.schedule(settings)

        // 同步前台服务状态
        if (settings.foregroundServiceEnabled != old.foregroundServiceEnabled) {
            toggleForegroundService(settings.foregroundServiceEnabled)
        }
    }
}
```

### 方案 D: 桌面 Widget (推荐优先实现)

> **推荐作为"常驻入口"的首选方案**。Widget 不需要前台服务、不会被系统杀进程、用户自由控制是否添加到桌面。

#### 核心文件

**新文件**: `app/src/main/java/com/a1157/mobilehub/widget/HubWidget.kt`

使用 Glance (Jetpack Compose for Widgets):

```kotlin
// 依赖: implementation("androidx.glance:glance-appwidget:1.1.0")
// 依赖: implementation("androidx.glance:glance-material3:1.1.0")

class HubWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as HubApplication).container
        val snapshot = container.snapshotStore.latestSnapshot()

        provideContent {
            HubWidgetContent(snapshot)
        }
    }
}

@Composable
private fun HubWidgetContent(snapshot: SyncSnapshot?) {
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(12.dp),
    ) {
        Text("Life Hub", style = TextStyle(fontWeight = FontWeight.Bold))
        if (snapshot?.summary != null) {
            Text("Focus: ${snapshot.summary.focusScore}")
            Text(snapshot.summary.summaryBullets.firstOrNull() ?: "")
        }
    }
}
```

### 验收标准

**富通知 (方案 A):**
- [ ] 设置页有"常驻通知"开关
- [ ] 开启后通知栏显示 Focus Score + 用机数据
- [ ] 通知中"同步"按钮触发手动同步
- [ ] 同步完成后通知内容自动更新
- [ ] 关闭开关后通知消失

---

## 4.2 课表导入

### 需求重评估

whu-ham 调研结论:
- 所有 API 需要 WHU CAS 认证（学号+密码），**非公开接口**
- 核心认证代码**未开源**
- **空教室查询功能 whu-ham 本身也没有**

### 替代方案: ICS 文件导入

大多数教务系统支持导出 .ics (iCalendar) 格式的课表。这是一个通用方案，不限于特定学校。

#### 数据模型

**新文件**: `core/CourseSchedule.kt`

```kotlin
package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable

@Serializable
data class CourseEvent(
    val id: String,
    val title: String,                    // 课程名
    val location: String = "",            // 教室
    val teacher: String = "",             // 教师
    val dayOfWeek: Int,                   // 1=周一, 7=周日
    val startTime: String,                // "08:00"
    val endTime: String,                  // "09:35"
    val weekRange: IntRange = 1..18,      // 上课周次
    val color: Int = 0,                   // 显示颜色索引
)

@Serializable
data class CourseSchedule(
    val courses: List<CourseEvent> = emptyList(),
    val semesterStart: String = "",       // 学期开始日期 "2026-02-24"
    val totalWeeks: Int = 18,
    val importedAt: Long = 0,
    val source: String = "",              // "ics" | "manual"
)

/**
 * 解析 .ics 文件中的课程事件。
 *
 * ICS VEVENT 示例:
 * BEGIN:VEVENT
 * SUMMARY:高等数学
 * DTSTART:20260224T080000
 * DTEND:20260224T093500
 * LOCATION:教三-301
 * RRULE:FREQ=WEEKLY;COUNT=18
 * END:VEVENT
 */
object IcsParser {

    fun parse(icsContent: String): List<CourseEvent> {
        val events = mutableListOf<CourseEvent>()
        val vevents = icsContent.split("BEGIN:VEVENT")
            .drop(1)  // 第一段是 VCALENDAR header
            .map { it.substringBefore("END:VEVENT") }

        vevents.forEachIndexed { index, block ->
            val props = parseProperties(block)

            val summary = props["SUMMARY"] ?: return@forEachIndexed
            val dtStart = props["DTSTART"] ?: return@forEachIndexed
            val dtEnd = props["DTEND"]
            val location = props["LOCATION"] ?: ""

            // 解析日期时间
            val startDateTime = parseIcsDateTime(dtStart) ?: return@forEachIndexed
            val endDateTime = dtEnd?.let { parseIcsDateTime(it) }

            // 解析重复规则
            val rrule = props["RRULE"]
            val weekCount = parseWeekCount(rrule)

            events.add(
                CourseEvent(
                    id = "ics_$index",
                    title = summary,
                    location = location,
                    dayOfWeek = startDateTime.dayOfWeek.value,
                    startTime = "%02d:%02d".format(startDateTime.hour, startDateTime.minute),
                    endTime = if (endDateTime != null) {
                        "%02d:%02d".format(endDateTime.hour, endDateTime.minute)
                    } else {
                        "%02d:%02d".format(startDateTime.hour + 1, startDateTime.minute + 35)
                    },
                    weekRange = 1..weekCount,
                    color = index % 8,
                ),
            )
        }

        return events
    }

    private fun parseProperties(block: String): Map<String, String> {
        val props = mutableMapOf<String, String>()
        // 处理折行 (RFC 5545: 以空格或 tab 开头的行是续行)
        val unfolded = block.replace(Regex("\r?\n[ \t]"), "")
        unfolded.lines().forEach { line ->
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0) {
                val key = line.substring(0, colonIdx)
                    .substringBefore(';')  // 去除参数如 DTSTART;TZID=...
                    .trim()
                    .uppercase()
                val value = line.substring(colonIdx + 1).trim()
                props[key] = value
            }
        }
        return props
    }

    private fun parseIcsDateTime(value: String): java.time.LocalDateTime? {
        return runCatching {
            // 格式: 20260224T080000 或 20260224T080000Z
            val clean = value.trimEnd('Z')
            java.time.LocalDateTime.parse(
                clean,
                java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"),
            )
        }.getOrNull()
    }

    private fun parseWeekCount(rrule: String?): Int {
        if (rrule == null) return 1
        // RRULE:FREQ=WEEKLY;COUNT=18
        val countMatch = Regex("COUNT=(\\d+)").find(rrule)
        return countMatch?.groupValues?.get(1)?.toIntOrNull() ?: 18
    }
}
```

#### 持久化

使用 DataStore 或简单的 JSON 文件存储课表（非 Room，因为课表是低频更新的独立数据）:

**文件**: `core/AppContainer.kt`

```kotlin
val courseStore = CourseStore(appContext)

// CourseStore 用文件存储:
class CourseStore(private val context: Context) {
    private val file = File(context.filesDir, "course_schedule.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun load(): CourseSchedule {
        if (!file.exists()) return CourseSchedule()
        return runCatching {
            json.decodeFromString<CourseSchedule>(file.readText())
        }.getOrDefault(CourseSchedule())
    }

    fun save(schedule: CourseSchedule) {
        file.writeText(json.encodeToString(schedule))
    }

    fun importFromIcs(icsContent: String): CourseSchedule {
        val courses = IcsParser.parse(icsContent)
        val schedule = CourseSchedule(
            courses = courses,
            importedAt = System.currentTimeMillis(),
            source = "ics",
        )
        save(schedule)
        return schedule
    }
}
```

#### UI: 课表展示页

考虑到 Tab 数量，有两种方案:
- **A: 新增第四个 Tab "课表"** — 直觉但底部栏会拥挤
- **B: 在洞察页添加"今日课程"卡片 + 独立课表全屏页** (推荐)

##### 洞察页: 今日课程卡片

**文件**: `ui/HubScreens.kt` — `InsightsScreen`

```kotlin
// 在 AI 总览卡之后
val todayCourses = remember(uiState.courseSchedule) {
    val today = java.time.LocalDate.now()
    val dow = today.dayOfWeek.value
    val weekNum = /* 计算当前是第几周 */
    uiState.courseSchedule.courses.filter { course ->
        course.dayOfWeek == dow && weekNum in course.weekRange
    }.sortedBy { it.startTime }
}

if (todayCourses.isNotEmpty()) {
    GlassCard {
        SectionHeader("SCHEDULE", "今日课程", "${todayCourses.size} 节课")
        todayCourses.forEach { course ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${course.startTime}-${course.endTime}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column {
                    Text(course.title, style = MaterialTheme.typography.bodyMedium)
                    if (course.location.isNotBlank()) {
                        Text(course.location, style = MaterialTheme.typography.bodySmall,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        SecondaryAction("查看完整课表") { /* 导航到课表全屏页 */ }
    }
}
```

##### 设置页: 导入入口

**文件**: `ui/HubScreens.kt` — `SettingsScreen`

```kotlin
// 新增课表设置区
GlassCard {
    SectionHeader("SCHEDULE", "课表", "导入 .ics 文件")

    val icsPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            // 读取文件内容并解析
            onImportIcs(uri)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryAction("导入 .ics 文件") {
            icsPickerLauncher.launch(arrayOf("text/calendar", "*/*"))
        }
        if (uiState.courseSchedule.courses.isNotEmpty()) {
            SecondaryAction("清除课表") { onClearSchedule() }
        }
    }

    if (uiState.courseSchedule.courses.isNotEmpty()) {
        Text(
            "已导入 ${uiState.courseSchedule.courses.size} 门课程",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    // 学期起始日设置
    SettingField(
        "学期开始日期",
        form.semesterStartDate,
        "2026-02-24",
    ) { form = form.copy(semesterStartDate = it) }
}
```

### 空教室查询

**可行性分析**: 空教室查询需要**全校所有教室的课程安排数据**，仅靠个人课表无法实现。

**替代方案**:
1. 如果用户能获取到学校的完整课表数据（如爬虫或公开 API），可以本地计算空教室
2. 更现实的方案：用户手动标记"常用教室"，结合自己的课表显示这些教室的空闲时段

**建议**: 暂不实现空教室查询，作为后续可选功能。

### 验收标准

**前台精灵:**
- [ ] 通知栏显示 Focus Score、用机时间、切换次数
- [ ] "同步"按钮触发后台同步
- [ ] 同步完成后通知内容更新
- [ ] 设置页有开关控制

**课表:**
- [ ] 可从设置页导入 .ics 文件
- [ ] 正确解析 VEVENT（课程名、时间、教室）
- [ ] 洞察页显示今日课程卡片
- [ ] 正确计算当前周次
- [ ] 支持清除已导入课表

---

## Phase 4 实施检查清单

```
Phase 4 总计改动文件:
  修改:
    - ui/HubScreens.kt            (今日课程卡 + 设置导入 + 服务开关)
    - ui/HubViewModel.kt          (课表 state + 服务控制)
    - core/AppSettings.kt         (foregroundServiceEnabled + semesterStartDate)
    - core/AppContainer.kt        (CourseStore)
    - AndroidManifest.xml         (Service 注册 + 权限)
    - app/build.gradle.kts        (可选: Glance widget 依赖)
  新增:
    - service/HubForegroundService.kt  (前台服务)
    - core/CourseSchedule.kt           (课程模型 + ICS 解析器)
    - widget/HubWidget.kt             (可选: 桌面 Widget)
  依赖:
    + (可选) androidx.glance:glance-appwidget:1.1.0
    + (可选) androidx.glance:glance-material3:1.1.0
```

### 建议提交策略

```
1. feat: add foreground service with rich notification
2. feat: add foreground service toggle in settings
3. feat: add ICS parser for course schedule import
4. feat: add course schedule storage and settings import UI
5. feat: add today's courses card in insights screen
6. (optional) feat: add Glance home screen widget
```

---

## 4.3 WebDAV 备份 / 恢复

> 定位：**用户自持存储的结构化备份通道**。它和 GitHub 每日总结不是同一件事。GitHub 继续承担“可读日报/周报输出”，WebDAV 负责“App 状态与资产备份/恢复”。

### 为什么值得加入计划

当前项目已经有多类本地资产：

- `journal_entries`
- `principles`
- 后续新增的 `principle_children / guardrail_*`
- 本地图片文件
- `sync_snapshots / sync_logs`（可选）

现有 GitHub 同步更适合：

- 可读 Markdown
- 对外展示 / 自己回看

它不适合直接承担：

- 图片与内部 JSON/DB 资产的冷备份
- 配置迁移
- 恢复到新设备

所以 WebDAV 的职责应明确为：

1. **备份**
2. **恢复**
3. **设备迁移**

而不是替代 GitHub 输出。

### 优先级判断

我建议把它放在 **P3 外部扩展**，和课表同层，但顺序排在课表之后。

原因：

- 它不是闭环的第一优先级
- 但一旦 Journal / Guardrail / 图片都开始变多，备份价值会快速上升
- 它比“更多 AI 花样”更接近长期可持续使用

### 设计目标

- 用户可配置 WebDAV 服务器
- 手动触发一次完整备份
- 可选定时备份
- 可恢复到本机
- 支持“只备份结构化数据”或“连图片一起备份”

### 配置字段

建议在 `AppSettings` 中新增：

```kotlin
val webdavEnabled: Boolean = false
val webdavBaseUrl: String = ""
val webdavUsername: String = ""
val webdavPassword: String = ""
val webdavBasePath: String = "life-hub"
val webdavAutoBackupEnabled: Boolean = false
val webdavBackupImages: Boolean = true
val webdavBackupRetentionCount: Int = 14
```

#### 字段说明

- `webdavBaseUrl`: 例如 `https://dav.example.com/remote.php/dav/files/name/`
- `webdavBasePath`: Life Hub 在该 WebDAV 根目录下的子路径
- `webdavAutoBackupEnabled`: 是否允许后台周期备份
- `webdavBackupImages`: 是否把日记图片一起打包上传
- `webdavBackupRetentionCount`: 保留最近 N 份备份

### 备份内容设计

#### 必备

- `journal_entries.json`
- `principles.json`
- `principle_children.json`
- `guardrail_rules.json`
- `guardrail_runtime.json`
- `guardrail_events.json`
- `settings_redacted.json`（只保留非敏感偏好）
- `manifest.json`

#### 可选

- `images/`
- `sync_snapshots.json`
- `sync_logs.json`

### 目录建议

```text
life-hub/
  backups/
    2026-04-20T22-30-00+08-00/
      manifest.json
      journal_entries.json
      principles.json
      principle_rules.json
      detectable_rule_conditions.json
      detectable_rule_runtime.json
      detectable_rule_events.json
      settings_redacted.json
      images/
        2026-04-18-xxx.jpg
```

### `manifest.json` 建议字段

```json
{
  "appVersion": "0.2.0",
  "schemaVersion": 6,
  "exportedAt": "2026-04-20T22:30:00+08:00",
  "includesImages": true,
  "counts": {
    "journalEntries": 120,
    "principles": 18,
    "principleRules": 9,
    "detectableRuleConditions": 4,
    "detectableRuleEvents": 62
  }
}
```

### 技术方案

#### HTTP 方法

复用现有 `okhttp` 即可，不需要额外引库：

- `PROPFIND`: 检查目录/列目录（可选）
- `MKCOL`: 创建目录
- `PUT`: 上传 JSON 和图片
- `GET`: 下载恢复
- `DELETE`: 清理旧备份（可选）

#### 新增组件

- `WebDavRepository`
- `BackupComposer`
- `RestoreCoordinator`
- `WebDavBackupWorker`

### 恢复策略

#### P3 第一版只做“整包恢复”

- 先下载某个备份目录
- 解析 `manifest.json`
- 校验 schemaVersion
- 覆盖本地数据库与图片

#### 暂不做

- 细粒度合并恢复
- 单条 journal 级 diff merge
- 多设备并发冲突解决

### 设置页入口

建议在 Settings 中新增一个 `BACKUP` 分组：

```kotlin
SectionHeader("BACKUP", "备份", "WebDAV 云端备份/恢复")

ToggleRow(
    title = "启用 WebDAV",
    summary = "把 Life Hub 数据备份到你自己的 WebDAV 存储。",
    ...
)
```

至少需要的按钮：

- `测试连接`
- `立即备份`
- `查看最近备份`
- `从备份恢复`

### 与 GitHub 输出的边界

#### GitHub 继续负责

- 每日总结 Markdown
- 周叙事
- 可读产物

#### WebDAV 负责

- 结构化状态冷备份
- 图片
- 设备迁移
- 崩溃后恢复

### 验收标准

- [x] Settings 可配置 WebDAV 基本参数
- [x] 可测试连接并给出 HTTP 级错误信息
- [x] 可手动上传一份完整备份
- [x] 可选是否包含图片
- [x] 可从最近一份备份恢复
- [x] 保留最近 N 份备份
- [x] GitHub 每日总结与 WebDAV 备份职责不混淆
- [x] 已接入后台周期 WebDAV 备份 Worker（复用 Sync Interval Hours）

### 建议提交拆分

1. feat: add webdav backup settings and connection test
2. feat: export structured life-hub backup to webdav
3. feat: add webdav restore flow
4. feat: add periodic webdav backup worker
