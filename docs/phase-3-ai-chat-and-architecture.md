# Phase 3: Architecture Refactor + AI Chat (P1 → P4)

> 预估工作量: ~20h | 优先级: 中 | 前置: Phase 2 完成
>
> 包含: #10 想法架构重构 (P1) · #1 原则排序 (已在 Phase 1) · 目标从 Settings 迁移 · 可配置卡片骨架 · #6 AI 聊天小框 (P4)
>
> **执行顺序**: 3.0 目标迁移 → 3.1 想法架构重构 → 3.15 可配置卡片骨架 → 3.2 AI 聊天小框
>
> 理由：想法/原则/目标的模型和页面骨架必须先稳定，AI 聊天与后续扩展模块才能注入正确上下文并挂到稳定入口上。

---

## 3.0 前置: 目标从 Settings 迁移到 Principles

> **来自多模型审查的补充**: 当前"目标"数据存在两个位置——`AppSettings` 中的 `shortTermGoal/midTermGoal/longTermGoal/dailyNote` 和 `PrincipleEntity(category="goal")`，模型没有收口。这会导致 AI 上下文中目标重复或不一致。

### 现状

`AppSettings.kt:92-95`:
```kotlin
val shortTermGoal: String = "",
val midTermGoal: String = "",
val longTermGoal: String = "",
val dailyNote: String = "",
```

`GoalContext` 通过 `settings.goalContext()` 生成，被注入到 `DailyContext.goals` 中。同时 `PrincipleEntity(category="goal")` 的内容也通过 `buildAiExtraContext` 注入到 AI prompt 里。

### 迁移方案

**一次性迁移** (App 启动时执行):

```kotlin
// AppContainer.init 或 ViewModel 初始化中:
suspend fun migrateGoalsFromSettings() {
    val settings = settingsStore.current()
    val hasLegacyGoals = settings.shortTermGoal.isNotBlank() ||
        settings.midTermGoal.isNotBlank() ||
        settings.longTermGoal.isNotBlank()

    if (!hasLegacyGoals) return

    // 迁移到 PrincipleStore
    if (settings.shortTermGoal.isNotBlank()) {
        principleStore.add("goal", "短期目标: ${settings.shortTermGoal}")
    }
    if (settings.midTermGoal.isNotBlank()) {
        principleStore.add("goal", "中期目标: ${settings.midTermGoal}")
    }
    if (settings.longTermGoal.isNotBlank()) {
        principleStore.add("goal", "长期目标: ${settings.longTermGoal}")
    }

    // 清空 Settings 中的旧字段
    settingsStore.save(settings.copy(
        shortTermGoal = "",
        midTermGoal = "",
        longTermGoal = "",
    ))
}
```

**dailyNote 保留在 Settings** — 它是每日变化的临时备注，不属于长期目标。

**SyncCoordinator 调整**: `DailyContext.goals` 改为从 `PrincipleStore(category="goal")` 读取，不再依赖 `settings.goalContext()`。

### 设置页变更

- 移除 Settings 页中的 shortTermGoal / midTermGoal / longTermGoal 输入框
- 保留 dailyNote
- 在原来的位置显示提示: "目标管理已移至原则页 → 目标分类"

### 验收标准

- [ ] 旧 Settings 中的目标自动迁移为 `PrincipleEntity(category="goal")`
- [ ] 设置页不再显示目标输入框
- [ ] AI 上下文只从 PrincipleStore 读取目标（无重复）
- [ ] dailyNote 仍在设置页可编辑

---

## 3.15 可配置卡片骨架

> 本节是产品壳层能力建设——先让首页/洞察页的组件块拥有稳定的 `blockId`、可开关和可排序能力，后续课程卡片、AI 入口、实验性模块都直接复用这套骨架。

### 为什么放在 Phase 3

- 它不属于单一功能点，而是页面信息架构的一部分
- 它依赖 Phase 2 之后相对稳定的核心卡片集合
- 它应该先于 AI 入口和外部扩展落地，避免后续每新增一个卡片都要重新改页面结构

### 设计目标

- 用户可在 Settings 中控制某些组件块是否显示
- 已开启的组件块支持自定义顺序
- 默认布局仍然可用；首次升级不打乱现有页面
- 新增模块只需声明 `blockId`、默认位置和默认可见性，即可接入

### 配置模型

**文件**: `core/AppSettings.kt`

建议新增页面级 block 配置，而不是把顺序散落在各 screen 的局部 state 中：

```kotlin
data class DashboardBlockSettings(
    val insightsOrder: List<String> = emptyList(),
    val insightsHidden: Set<String> = emptySet(),
    val journalOrder: List<String> = emptyList(),
    val journalHidden: Set<String> = emptySet(),
)
```

约束：

- 每个 block 必须有稳定不变的 `blockId`，例如 `sleep_card`、`focus_score_card`、`journal_editor`
- 页面渲染时按 `savedOrder + missingDefaults` 合并，保证老版本升级后新卡片也能出现
- `hidden` 只表达可见性，不和排序数组混用

### UI 改动

#### Settings 页：组件管理入口

**文件**: `ui/HubScreenComponents.kt`

在设置页新增“组件布局”分组：

```kotlin
SettingsGroup(title = "组件布局") {
    SettingsNavRow(
        title = "洞察页组件",
        subtitle = "控制显示内容与顺序",
        onClick = { openBlockLayoutEditor(ScreenBlockScope.INSIGHTS) },
    )
    SettingsNavRow(
        title = "日记页组件",
        subtitle = "控制显示内容与顺序",
        onClick = { openBlockLayoutEditor(ScreenBlockScope.JOURNAL) },
    )
}
```

#### 组件布局编辑页

**新文件建议**: `ui/BlockLayoutEditorScreen.kt`

交互优先级建议：

1. **先做按钮排序版 MVP**：上移 / 下移 + 开关
2. 后续如果体验足够值得，再升级为拖拽排序

```kotlin
@Composable
fun BlockLayoutEditorScreen(
    title: String,
    items: List<BlockLayoutItem>,
    onToggle: (String, Boolean) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
) {
    LazyColumn {
        items(items, key = { it.blockId }) { item ->
            BlockLayoutRow(
                title = item.title,
                enabled = item.enabled,
                onEnabledChange = { onToggle(item.blockId, it) },
                onMoveUp = { onMoveUp(item.blockId) },
                onMoveDown = { onMoveDown(item.blockId) },
            )
        }
    }
}
```

#### 各页面按配置渲染

**文件**: `ui/HubScreens.kt`

当前硬编码顺序渲染的卡片区，改为：

```kotlin
val orderedBlocks = remember(settings.dashboardBlockSettings, defaultBlocks) {
    resolveBlockOrder(
        defaultBlocks = defaultBlocks,
        savedOrder = settings.dashboardBlockSettings.insightsOrder,
        hidden = settings.dashboardBlockSettings.insightsHidden,
    )
}

orderedBlocks.forEach { block ->
    when (block.blockId) {
        "sleep_card" -> SleepCard(...)
        "focus_score_card" -> FocusScoreCard(...)
        "usage_timeline_card" -> UsageTimelineCard(...)
    }
}
```

### 实施边界

首版建议只覆盖：

- 洞察页主要卡片
- 日记页编辑区块

暂不覆盖：

- 底部导航 Tab
- 原则页内部 category 排序
- 纯临时调试入口

### 验收标准

- [ ] 设置页有“组件布局”入口
- [ ] 用户可控制洞察页 block 显示/隐藏
- [ ] 用户可调整已启用 block 的顺序
- [ ] 未出现在旧配置中的新 block 能自动补到默认位置
- [ ] 关闭某 block 不会删除其业务数据，只影响展示
- [ ] AI 入口、课程卡片等后续模块可复用相同 block 配置机制

---

## 3.2 AI 聊天小框 ("问问今天")

> **来自多模型审查的定位调整**: 不做通用聊天，而是做洞察页的"解释器"——一个聚焦当天数据的问答小框。典型问题如："我今天最浪费时间的是啥？"、"按我的原则，今天哪里偏了？"、"为什么我晚上总失控？"
>
> 前置条件：想法/原则/目标模型与页面 block 骨架已在 3.0、3.1 和 3.15 中稳定，AI 才能注入正确的结构化上下文并挂在稳定的页面入口上。

### 需求概述

在应用中实现一个轻量级 AI 对话界面，自动注入当天的 DailyContext 作为上下文，让用户可以和 AI 讨论当天的数据、计划、反思等。

### 架构设计

```
┌─────────────────────────────────┐
│  洞察 / 日记 / 原则              │
│  ...正常内容...                  │
│                                 │
│                          [💬]   │  ← FAB 按钮
│                                 │
├─────────────────────────────────┤
│  ┌─ AI Chat BottomSheet ──────┐ │
│  │ [System] 你的 Life Hub 助手 │ │
│  │ [AI] 今天你的 Focus Score   │ │
│  │      是 72 分...            │ │
│  │ [User] 为什么我今天分数低？  │ │
│  │ [AI] 根据你的使用数据...     │ │
│  │                             │ │
│  │ ┌────────────────┐ [发送]   │ │
│  │ │ 输入消息...      │         │ │
│  │ └────────────────┘         │ │
│  └─────────────────────────────┘ │
└─────────────────────────────────┘
```

### 数据层

#### 聊天消息模型

**新文件**: `core/AiChat.kt`

```kotlin
package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable

@Serializable
enum class ChatRole {
    SYSTEM,
    USER,
    ASSISTANT,
}

@Serializable
data class ChatMessage(
    val role: ChatRole,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * 聊天会话——纯内存，不持久化。
 * 每天自动重置（或用户手动清除）。
 */
data class ChatSession(
    val dateKey: String,
    val messages: List<ChatMessage> = emptyList(),
) {
    fun withSystemPrompt(prompt: String): ChatSession {
        if (messages.any { it.role == ChatRole.SYSTEM }) return this
        return copy(messages = listOf(
            ChatMessage(ChatRole.SYSTEM, prompt)
        ) + messages)
    }

    fun addUserMessage(text: String): ChatSession {
        return copy(messages = messages + ChatMessage(ChatRole.USER, text))
    }

    fun addAssistantMessage(text: String): ChatSession {
        return copy(messages = messages + ChatMessage(ChatRole.ASSISTANT, text))
    }
}
```

#### OpenAI Chat Completion 接口

**文件**: `core/OpenAiCompatibleRepository.kt`

新增多轮对话方法:

```kotlin
/**
 * 多轮对话补全（流式）。
 *
 * @param settings AI 配置
 * @param messages 完整对话历史
 * @param onChunk 流式回调（每个 delta）
 * @return 完整的 assistant 回复
 */
suspend fun chatCompletion(
    settings: AppSettings,
    messages: List<ChatMessage>,
    onChunk: ((String) -> Unit)? = null,
): String {
    val url = "${settings.openAiBaseUrl.trimEnd('/')}/chat/completions"

    val messagesJson = messages.map { msg ->
        buildJsonObject {
            put("role", msg.role.name.lowercase())
            put("content", msg.content)
        }
    }

    val requestBody = buildJsonObject {
        put("model", settings.openAiModel)
        put("messages", JsonArray(messagesJson))
        put("stream", onChunk != null)
        put("temperature", 0.7)
        put("max_tokens", 2048)
    }

    if (onChunk != null) {
        // 流式处理
        return streamRequest(url, settings.openAiApiKey, requestBody, onChunk)
    } else {
        // 非流式
        return blockingRequest(url, settings.openAiApiKey, requestBody)
    }
}
```

### ViewModel 层

**文件**: `ui/HubViewModel.kt`

新增聊天相关 state 和方法:

```kotlin
// 新增 state
private val chatState = MutableStateFlow(ChatSession(dateKey = ""))

// 暴露给 UI
val chatMessages: StateFlow<List<ChatMessage>> = chatState
    .map { it.messages.filter { m -> m.role != ChatRole.SYSTEM } }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

private val _chatStreaming = MutableStateFlow(false)
val chatStreaming: StateFlow<Boolean> = _chatStreaming.asStateFlow()

/**
 * 构建 chat system prompt，注入当天上下文。
 */
private fun buildChatSystemPrompt(): String {
    val snapshot = uiState.value.latestSnapshot
    val context = snapshot?.context
    val summary = snapshot?.summary

    return buildString {
        appendLine("你是 Life Hub 的 AI 助手，帮助用户反思和规划每一天。")
        appendLine("使用中文回答。保持简洁、友好、有洞见。")
        appendLine()
        if (context != null) {
            appendLine("今日日期: ${context.dateKey}")
            appendLine("用机时间: ${context.usageToday.totalForegroundTimeMs / 60_000}分钟")
            appendLine("切换次数: ${context.usageToday.totalLaunchCount}")
            appendLine("焦点小时: ${context.usageToday.focusHourCount}h")
            appendLine("碎片小时: ${context.usageToday.fragmentedHourCount}h")
        }
        if (summary != null) {
            appendLine("Focus Score: ${summary.focusScore}")
            appendLine("关键摘要: ${summary.summaryBullets.joinToString("; ")}")
            appendLine("今日结论: ${summary.todayConclusion.joinToString("; ")}")
        }
        // 加入原则
        val principles = uiState.value.principles
            .filter { it.isActive }
            .joinToString("\n") { "- [${it.category}] ${it.content}" }
        if (principles.isNotBlank()) {
            appendLine("用户原则:\n$principles")
        }
    }
}

fun sendChatMessage(text: String) {
    if (text.isBlank() || _chatStreaming.value) return

    viewModelScope.launch {
        val settings = container.settingsStore.current()
        if (!settings.canRunAiSummary()) return@launch

        val dateKey = java.time.LocalDate.now().toString()

        // 初始化/重置会话（跨天时重置）
        if (chatState.value.dateKey != dateKey) {
            chatState.value = ChatSession(dateKey = dateKey)
        }

        // 注入 system prompt
        chatState.update {
            it.withSystemPrompt(buildChatSystemPrompt()).addUserMessage(text)
        }

        _chatStreaming.value = true
        val fullResponse = StringBuilder()

        runCatching {
            container.syncCoordinator.let { /* not used directly */ }
            // 直接调用 AI repository
            val aiRepo = /* access through container */
            aiRepo.chatCompletion(
                settings = settings,
                messages = chatState.value.messages,
                onChunk = { chunk ->
                    fullResponse.append(chunk)
                    // 实时更新最后一条 assistant 消息
                    chatState.update { session ->
                        val msgs = session.messages.toMutableList()
                        val lastIdx = msgs.indexOfLast { it.role == ChatRole.ASSISTANT }
                        if (lastIdx >= 0) {
                            msgs[lastIdx] = msgs[lastIdx].copy(content = fullResponse.toString())
                        } else {
                            msgs.add(ChatMessage(ChatRole.ASSISTANT, fullResponse.toString()))
                        }
                        session.copy(messages = msgs)
                    }
                },
            )
        }.onFailure { error ->
            chatState.update {
                it.addAssistantMessage("抱歉，AI 回复失败: ${error.message}")
            }
        }

        _chatStreaming.value = false
    }
}

fun clearChat() {
    chatState.value = ChatSession(dateKey = java.time.LocalDate.now().toString())
}
```

### UI 层

#### 聊天 BottomSheet 组件

**新文件**: `app/src/main/java/com/a1157/mobilehub/ui/AiChatSheet.kt`

```kotlin
package com.a1157.mobilehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.a1157.mobilehub.core.ChatMessage
import com.a1157.mobilehub.core.ChatRole

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatSheet(
    messages: List<ChatMessage>,
    streaming: Boolean,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }

    // 自动滚动到底部
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.7f)  // 占屏幕 70%
            .padding(16.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("AI 助手", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onClear) { Text("清除") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 消息列表
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "向 AI 提问关于你今天的数据、反思计划等...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(messages) { message ->
                ChatBubble(message)
            }
            if (streaming) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 输入栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("输入消息...") },
                maxLines = 4,
                singleLine = false,
            )
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        onSend(input.trim())
                        input = ""
                    }
                },
                enabled = input.isNotBlank() && !streaming,
            ) {
                Text("发送")
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == ChatRole.USER
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bgColor = if (isUser) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(bgColor, RoundedCornerShape(16.dp))
                .padding(12.dp),
        ) {
            if (isUser) {
                Text(message.content, style = MaterialTheme.typography.bodyLarge)
            } else {
                // AI 回复用 Markdown 渲染
                MarkdownViewer(content = message.content)
            }
        }
    }
}
```

#### 集成到主界面

**文件**: `ui/HubScreens.kt` — `MobileHubApp`

```kotlin
// 新增参数
onSendChat: (String) -> Unit,
onClearChat: () -> Unit,
chatMessages: List<ChatMessage>,
chatStreaming: Boolean,

// 在 Scaffold 中添加 FAB
Scaffold(
    floatingActionButton = {
        if (uiState.settings.canRunAiSummary()) {
            var showChat by rememberSaveable { mutableStateOf(false) }

            FloatingActionButton(
                onClick = { showChat = true },
            ) {
                Text("AI", style = MaterialTheme.typography.labelLarge)
            }

            if (showChat) {
                ModalBottomSheet(
                    onDismissRequest = { showChat = false },
                ) {
                    AiChatSheet(
                        messages = chatMessages,
                        streaming = chatStreaming,
                        onSend = onSendChat,
                        onClear = onClearChat,
                        onDismiss = { showChat = false },
                    )
                }
            }
        }
    },
    // ... 其他参数不变
)
```

### 聊天内容保存到日记

可选功能：在 ChatSheet 中添加"保存到日记"按钮，将对话摘要追加到当天日记文本:

```kotlin
TextButton(onClick = {
    val chatSummary = messages
        .filter { it.role != ChatRole.SYSTEM }
        .joinToString("\n") { msg ->
            val prefix = if (msg.role == ChatRole.USER) "**Q:**" else "**A:**"
            "$prefix ${msg.content}"
        }
    // 追加到当天日记
    onAppendToJournal("\n\n---\n### AI 对话\n$chatSummary")
}) {
    Text("保存到日记")
}
```

### 验收标准

- [ ] FAB 按钮仅在 AI 配置完成时显示
- [ ] 点击 FAB 打开半屏 BottomSheet
- [ ] AI 回复支持流式渲染
- [ ] 对话上下文包含当天 DailyContext 和 Focus Score
- [ ] 支持清除对话历史
- [ ] AI 回复使用 Markdown 渲染
- [ ] 跨天自动重置会话

---

## 3.1 想法架构重构

> 本节是产品骨架变更——日记负责"捕获"，原则页负责"沉淀"。

### 设计决策

经分析，推荐**按日记录 + 原则页聚合**的混合方案:

| 维度 | 日记页 → 想法 | 原则页 → 洞见 |
|------|-------------|-------------|
| 定位 | 时间序列，记录灵感 | 提炼精华，指导行动 |
| 形式 | 支持 Markdown (含 task list) | 纯文本 |
| 关联 | 和当天情境绑定 | 独立存在 |
| 操作 | 写/更新/完成任务 | 从日记提炼/手动添加 |

### 数据层改动

#### Journal 增加 thoughts 字段

**文件**: `core/Persistence.kt`

```kotlin
@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val dateKey: String,
    val mood: Int = 0,
    val text: String = "",
    val imageUri: String? = null,
    val smallJoy: String = "",
    val thoughts: String = "",       // 新增: 当日想法 (markdown 格式)
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

数据库迁移 (v3 → v4):
```kotlin
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN thoughts TEXT NOT NULL DEFAULT ''")
    }
}
```

#### 原则页 category 重命名

将 `"thought"` 改为 `"insight"` (洞见):

```kotlin
private val PrincipleCategories = listOf(
    "insight" to "洞见精选",     // 从 "thought"/"想法" 重命名
    "behavior" to "行为原则",
    "goal" to "目标",
)
```

数据库迁移同步:
```kotlin
db.execSQL("UPDATE principles SET category = 'insight' WHERE category = 'thought'")
```

### UI 改动

#### 日记页: 想法区块

**文件**: `ui/HubScreens.kt` — `JournalScreen`

在日记编辑卡片中，text 和 smallJoy 之后，添加"今日想法"编辑区:

```kotlin
// 想法区块
var thoughtsFieldValue by remember {
    mutableStateOf(TextFieldValue(editingEntry?.thoughts ?: ""))
}
var thoughtsPreview by rememberSaveable { mutableStateOf(false) }

GlassCard {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("今日想法", style = MaterialTheme.typography.titleLarge)
        SecondaryAction(if (thoughtsPreview) "编辑" else "预览") {
            thoughtsPreview = !thoughtsPreview
        }
    }

    Text(
        "记录灵感、待办、思考... 支持 Markdown 和任务列表",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (thoughtsPreview) {
        MarkdownViewer(content = thoughtsFieldValue.text)
    } else {
        OutlinedTextField(
            value = thoughtsFieldValue,
            onValueChange = { thoughtsFieldValue = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("- [ ] 第一个待办\n- 一个想法\n## 一个标题") },
            minLines = 3,
            singleLine = false,
        )
        MarkdownToolbar(
            textFieldValue = thoughtsFieldValue,
            onValueChange = { thoughtsFieldValue = it },
        )
    }
}
```

#### Task List Checkbox 交互

核心需求：在预览模式下，点击 `- [ ]` 可以 toggle 为 `- [x]`。

**文件**: `ui/MarkdownViewer.kt`

需要自定义 checkbox 渲染来支持 toggle:

```kotlin
@Composable
fun MarkdownViewerWithTasks(
    content: String,
    onContentChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 解析 task list 项
    val lines = content.split("\n")

    Column(modifier = modifier) {
        lines.forEachIndexed { index, line ->
            val uncheckedMatch = Regex("^(\\s*)- \\[ ] (.*)").matchEntire(line)
            val checkedMatch = Regex("^(\\s*)- \\[x] (.*)").matchEntire(line)

            when {
                uncheckedMatch != null -> {
                    TaskListItem(
                        checked = false,
                        text = uncheckedMatch.groupValues[2],
                        onToggle = {
                            val newLines = lines.toMutableList()
                            newLines[index] = line.replaceFirst("- [ ]", "- [x]")
                            onContentChange(newLines.joinToString("\n"))
                        },
                    )
                }
                checkedMatch != null -> {
                    TaskListItem(
                        checked = true,
                        text = checkedMatch.groupValues[2],
                        onToggle = {
                            val newLines = lines.toMutableList()
                            newLines[index] = line.replaceFirst("- [x]", "- [ ]")
                            onContentChange(newLines.joinToString("\n"))
                        },
                    )
                }
                else -> {
                    // 非 task 行用 Markdown 渲染
                    // 注意: 这里需要分段渲染，连续非 task 行合并渲染
                }
            }
        }
    }
}

@Composable
private fun TaskListItem(
    checked: Boolean,
    text: String,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            color = if (checked) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
```

#### 原则页: "从日记提炼"功能

在原则页添加一个按钮，让用户将日记想法中的某条提炼为"洞见":

```kotlin
// PrinciplesScreen 中，在"洞见精选"卡片底部:
SecondaryAction("从日记提炼") {
    // 打开 dialog，显示最近 7 天有 thoughts 的日记
    showThoughtPickerDialog = true
}
```

Thought Picker Dialog:
```kotlin
@Composable
private fun ThoughtPickerDialog(
    recentEntries: List<JournalEntryEntity>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择想法提炼为洞见") },
        text = {
            LazyColumn {
                val withThoughts = recentEntries.filter { it.thoughts.isNotBlank() }
                items(withThoughts) { entry ->
                    // 解析 thoughts 中的每一行，逐行展示供选择
                    entry.thoughts.split("\n")
                        .filter { it.isNotBlank() }
                        .forEach { line ->
                            Text(
                                "${entry.dateKey}: ${line.trimStart('-', ' ', '[', ']', 'x')}",
                                modifier = Modifier
                                    .clickable { onPick(line.trim()) }
                                    .padding(8.dp),
                            )
                        }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
```

### 回调链与数据流

```
日记保存流程:
  JournalScreen → onSave(dateKey, mood, text, imageUri, smallJoy, thoughts)
                     ↓
  MobileHubApp → onSaveJournal 回调
                     ↓
  HubViewModel.saveJournalEntry(dateKey, mood, text, imageUri, smallJoy, thoughts)
                     ↓
  JournalStore.save(...)
                     ↓
  Room → journal_entries 表

想法提炼流程:
  PrinciplesScreen → "从日记提炼" 按钮
                     ↓
  ThoughtPickerDialog → 选择一条 thought
                     ↓
  onAdd("insight", selectedContent)
                     ↓
  PrincipleStore.add(...)
```

### AI 上下文扩展

**文件**: `core/SyncCoordinator.kt` — `buildAiExtraContext`

将日记想法也传给 AI:

```kotlin
val journal = journalStore?.let { store ->
    runCatching {
        store.observeByDate(context.dateKey).firstOrNull()?.let { entry ->
            JournalForAi(
                mood = entry.mood,
                moodLabel = moodLabels.getOrElse(entry.mood) { "" },
                text = entry.text,
                smallJoy = entry.smallJoy,
                thoughts = entry.thoughts,  // 新增
            )
        }
    }.getOrNull()
}
```

### 验收标准

**AI 聊天:**
- [ ] FAB + BottomSheet 正常工作
- [ ] 流式回复正确渲染
- [ ] 上下文注入 DailyContext
- [ ] 可保存对话到日记

**想法架构:**
- [ ] 日记页有独立的"今日想法"编辑区
- [ ] 想法支持 Markdown 渲染
- [ ] 任务列表 `- [ ]`/`- [x]` 可点击 toggle
- [ ] 原则页"想法"分类变为"洞见精选"
- [ ] "从日记提炼"可将想法添加为洞见
- [ ] 旧数据 `category = "thought"` 自动迁移为 `"insight"`

---

## Phase 3 实施检查清单

```
Phase 3 总计改动文件:
  修改:
    - ui/HubScreens.kt                (按 block 配置渲染 + FAB + thoughts 区块 + 设置页目标迁移提示)
    - ui/HubViewModel.kt              (chat state + thoughts 参数 + goals migration + block settings 保存)
    - ui/HubScreenComponents.kt       (SettingsForm 移除目标字段 + 新增组件布局入口)
    - ui/MarkdownViewer.kt            (task list checkbox 交互)
    - core/Persistence.kt             (thoughts 字段 + 迁移)
    - core/AppContainer.kt            (迁移 v3→v4 + goals migration)
    - core/AppSettings.kt             (标注目标字段为 deprecated + block settings 模型)
    - core/OpenAiCompatibleRepository.kt (chatCompletion 方法)
    - core/SyncCoordinator.kt         (thoughts → AI 上下文 + goals 从 PrincipleStore 读取)
    - MainActivity.kt                 (回调签名适配)
  新增:
    - core/AiChat.kt                  (ChatMessage, ChatSession 模型)
    - ui/AiChatSheet.kt               (聊天 BottomSheet UI)
    - ui/BlockLayoutEditorScreen.kt   (组件布局编辑页)
  依赖:
    - 无新增（复用 Phase 2 的 markdown-renderer）
```

### 建议提交策略

```
1. refactor: migrate goals from AppSettings to PrincipleStore
2. refactor: add thoughts field to journal and rename thought→insight
3. feat: add configurable dashboard blocks with visibility and ordering
4. feat: add "extract from journal" to principles screen
5. feat: implement task list checkbox toggle in markdown viewer
6. feat: add AI chat data models and OpenAI chat completion
7. feat: add contextual AI chat "ask about today" bottom sheet
```
