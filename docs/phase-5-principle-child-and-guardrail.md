# Phase 5: Principle 子项与 Guardrail 执行层 (P1.5)

> 预估工作量: ~16h | 优先级: 中高 | 前置: Phase 3 的 Principle / Goal 收口完成
>
> 包含: Principle 继续代表人生方向 · 新增 Principle 子项层 (`Experiment` / `Guardrail`) · Guardrail 执行规则 / 运行态 / 事件表 · Worker + 通知 + Widget 接线
>
> **核心前提**: 不把 Principle 退化成机器规则；机器执行层只服务于 Principle 的子项。

---

## 5.0 为什么要单独做这一层

当前仓库的 Principle 语义是成立的，不该为监督功能让位。

### 现状事实

- Principle 当前只有三类：`insight / behavior / goal`  
  见 `ui/HubScreens.kt:2102-2106`
- Principle 持久层只有 `category / content / isActive / timestamps`，没有子项、规则或事件结构  
  见 `core/Persistence.kt:115-146`
- `SyncCoordinator` 目前只会把 `behavior` 和 `insight` 内容作为文本喂给 AI  
  见 `core/SyncCoordinator.kt:595-605`
- 数据库当前仍是 `version = 4`，最近一次迁移是 `migration3To4`  
  见 `core/Persistence.kt:155`、`core/AppContainer.kt:40-52`

### 结论

如果直接把“22:30 后不开 B站”这种约束项塞进现有 Principle，同层会混掉两种完全不同的对象：

- **Principle**：人生方向 / 长期倾向 / 价值排序
- **Guardrail**：具体、可检测、可提醒的行为护栏

所以本 Phase 的目标不是“把 Principle 做成规则系统”，而是：

`Principle -> PrincipleChild -> GuardrailRule / GuardrailEvent`

---

## 5.1 语义模型

### 第一层：Principle

保持现状，不改语义：

- `insight`：从日记中提炼出的长期洞见
- `behavior`：行为原则 / 行为倾向
- `goal`：目标

**它们是方向，不是机器执行条件。**

### 第二层：PrincipleChild

新增“子项”层，避免和 Principle 同层污染。

建议支持两种：

- `experiment`
- `guardrail`

#### `experiment`

用于正向尝试，不是限制。

例子：

- 本周尝试 1 个新地方
- 本周接触 1 个陌生主题
- 本周主动发起 1 次新连接

#### `guardrail`

用于保护某个 Principle 不被日常冲动侵蚀。

例子：

- 22:30 后不打开 B站
- 工作日下午不连续刷短视频
- 小红书单次会话不超过 10 分钟

### 不把 Reminder 独立成实体

`Reminder` 在 P1.5 不做独立持久层类型。

原因：

- 它更像渲染/生成策略，不是稳定领域对象
- 它可以由 `experiment` 进展缺口和 `guardrail` 事件统计动态生成

---

## 5.2 推荐数据模型

### 5.2.1 `PrincipleEntity`

**保持不变**。

这是本 Phase 的关键设计约束。

```kotlin
@Entity(tableName = "principles")
data class PrincipleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,   // "behavior" | "goal" | "insight"
    val content: String,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

### 5.2.2 新增 `PrincipleChildEntity`

```kotlin
enum class PrincipleChildKind {
    EXPERIMENT,
    GUARDRAIL,
}

@Entity(
    tableName = "principle_children",
    indices = [
        Index("principleId"),
        Index("kind"),
        Index("isActive"),
    ],
)
data class PrincipleChildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val principleId: Long,
    val kind: String,                 // "experiment" | "guardrail"
    val title: String,
    val note: String = "",
    val sortOrder: Int = 0,
    val isActive: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

#### 设计理由

- `title` 用于用户可读语义
- `note` 用于解释“为什么有这个子项”
- `sortOrder` 让一个 Principle 下的子项可控排序

### 5.2.3 新增 `GuardrailRuleEntity`

只有 `kind == guardrail` 的子项才会挂执行规则。

```kotlin
enum class GuardrailRuleType {
    DAILY_LIMIT_MS,
    QUIET_HOURS_NO_OPEN,
    LAUNCH_COUNT_LIMIT,
    SESSION_LIMIT_MS,
}

enum class GuardrailActionType {
    RECORD_ONLY,
    NOTIFY,
    FRICTION,
}

@Entity(
    tableName = "guardrail_rules",
    indices = [
        Index("childId"),
        Index("isEnabled"),
        Index("targetPackageName"),
    ],
)
data class GuardrailRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val targetPackageName: String,
    val ruleType: String,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val windowStartMinuteOfDay: Int? = null,
    val windowEndMinuteOfDay: Int? = null,
    val actionType: String = "notify",
    val cooldownMinutes: Int = 30,
    val isEnabled: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

#### v1 先支持的 rule type

- `DAILY_LIMIT_MS`
- `QUIET_HOURS_NO_OPEN`
- `LAUNCH_COUNT_LIMIT`
- `SESSION_LIMIT_MS`

#### v1 不支持

- 多 app 聚合分类规则
- 地理位置上下文规则
- 真正强制阻断级规则

### 5.2.4 新增 `GuardrailRuntimeEntity`

运行态是 widget / 通知 / 今日页最需要的“当前状态表”。

```kotlin
enum class GuardrailStatus {
    SAFE,
    WARNING,
    VIOLATED,
}

@Entity(tableName = "guardrail_runtime")
data class GuardrailRuntimeEntity(
    @PrimaryKey val ruleId: Long,
    val currentStatus: String = "safe",
    val currentDateKey: String = "",
    val currentObservedMs: Long = 0L,
    val currentObservedLaunchCount: Int = 0,
    val currentMessage: String = "",
    val lastEvaluatedAtEpochMs: Long = 0L,
    val lastTriggeredAtEpochMs: Long? = null,
    val lastNotifiedAtEpochMs: Long? = null,
)
```

#### 为什么不能只用事件表

因为 UI 最常问的是：

- 当前哪条 guardrail 最紧？
- 现在是不是已经违规？
- 上一次提醒是不是刚发过？

这些都更适合放在 runtime，而不是每次从事件表聚合。

### 5.2.5 新增 `GuardrailEventEntity`

```kotlin
enum class GuardrailTriggerSource {
    WORKER,
    MANUAL_SYNC,
    ACCESSIBILITY,
}

@Entity(
    tableName = "guardrail_events",
    indices = [
        Index("childId"),
        Index("ruleId"),
        Index("createdAtEpochMs"),
        Index(value = ["ruleId", "dedupeKey"], unique = true),
    ],
)
data class GuardrailEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val childId: Long,
    val ruleId: Long,
    val status: String,
    val triggerSource: String,
    val packageName: String,
    val dateKey: String,
    val windowStartEpochMs: Long,
    val windowEndEpochMs: Long,
    val observedMs: Long = 0L,
    val observedLaunchCount: Int = 0,
    val thresholdMs: Long? = null,
    val thresholdLaunchCount: Int? = null,
    val message: String,
    val dedupeKey: String,
    val createdAtEpochMs: Long,
)
```

#### 设计理由

事件表必须保存“当时观测值”，不能只记“违反了”。

否则后面当规则阈值调整时：

- 周报会失去可解释性
- 历史事件无法复盘

---

## 5.3 DAO / Store 组织方式

沿用当前仓库已有模式：

- `JournalDao + JournalStore`
- `PrincipleDao + PrincipleStore`

所以本 Phase 也按同样结构扩：

- `PrincipleChildDao + PrincipleChildStore`
- `GuardrailRuleDao + GuardrailRuleStore`
- `GuardrailRuntimeDao + GuardrailRuntimeStore`
- `GuardrailEventDao + GuardrailEventStore`

### 最小接口建议

#### `PrincipleChildStore`

- `observeByPrinciple(principleId)`
- `addExperiment(...)`
- `addGuardrail(...)`
- `update(...)`
- `toggleActive(id)`
- `delete(id)`

#### `GuardrailRuleStore`

- `getActiveRules()`
- `getRulesByChild(childId)`
- `upsertRule(...)`
- `setEnabled(ruleId, enabled)`

#### `GuardrailEventStore`

- `getByDate(dateKey)`
- `getRange(startMs, endMs)`
- `latestByRule(ruleId)`
- `insertIfNotDuplicate(event)`

#### `GuardrailRuntimeStore`

- `upsert(runtime)`
- `observeTopUrgent()`
- `observeByRule(ruleId)`

---

## 5.4 数据库迁移

### 当前状态

- 当前 DB 版本是 `4`
- 当前 migration 到 `3 -> 4`

### 新目标

把数据库升级到 `version = 5`

### `migration4To5` 建议

新增 4 张表：

- `principle_children`
- `guardrail_rules`
- `guardrail_runtime`
- `guardrail_events`

并在 `AppContainer` 中增加：

```kotlin
private val migration4To5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(...)
        db.execSQL(...)
        db.execSQL(...)
        db.execSQL(...)
    }
}
```

然后：

```kotlin
.addMigrations(migration2To3, migration3To4, migration4To5)
```

### 不做旧 Principle 自动下推子项

本 Phase 不做“把旧的 behavior principle 自动翻译成 guardrail”。

原因：

- 语义不可靠
- 容易把方向性 principle 错判成机器规则

因此：

- 旧 Principle 原样保留
- 用户只在需要时手动新增 `Experiment` / `Guardrail`

---

## 5.5 UI 设计

## 5.5.1 Principles 列表页

现有 PrinciplesScreen 继续维持三组：

- `洞见精选`
- `行为原则`
- `目标`

不新增第四个同级分组。

### 修改方向

- Principle 条目点击后，进入 **详情弹层 / 详情页**
- 在详情中展示两个子区块：
  - `Experiments`
  - `Guardrails`

## 5.5.2 Principle 详情

建议结构：

```text
Principle 内容
  ├─ Why it matters
  ├─ Experiments
  │    ├─ 本周尝试 1 次新活动
  │    └─ 记录完成情况
  └─ Guardrails
       ├─ 22:30 后不开 B站
       ├─ 工作日下午不刷短视频
       └─ 查看最近触发
```

### 为什么不直接在列表里展开

因为 Principle 本身是长期语义对象，子项越来越多后：

- 列表会过长
- guardrail event 摘要会把 Principle 内容淹掉

所以详情页更合理。

## 5.5.3 Widget

widget 不直接展示 Principle 原文，而展示：

- `最紧 Guardrail`
- 当前状态
- 简要说明

例如：

- `睡眠护栏`
- `22:30 后 B站已触发`

这样 widget 是执行层入口，不是原则墙。

---

## 5.6 Guardrail 引擎

## 5.6.1 现有可复用基础

- `UsageStatsRepository.queryScreenEvents(...)` 已存在  
  见 `core/UsageStatsRepository.kt:92`
- `SyncScheduler` 已存在，可作为后台调度范式  
  见 `core/SyncWorker.kt:44-61`
- `HubViewModel` 已经有多路 Flow 合并模式，可继续塞 runtime / event 状态  
  见 `ui/HubViewModel.kt:134-205`

## 5.6.2 推荐新类

- `GuardrailWorker`
- `GuardrailScheduler`
- `GuardrailEngine`
- `GuardrailEvaluator`
- `GuardrailNotifier`

### 职责边界

#### `GuardrailWorker`

只负责触发执行，不承担业务逻辑。

#### `GuardrailEngine`

流程编排：

1. 读取 active guardrail rules
2. 拉 usage evidence
3. 调 evaluator
4. 更新 runtime
5. 写 event
6. 发通知
7. 刷 widget

#### `GuardrailEvaluator`

纯函数化判断，便于单测。

输入：

- rule
- usage evidence
- now

输出：

- status
- observed metrics
- message
- shouldNotify

#### `GuardrailNotifier`

封装通知频率和文案，不和 evaluator 混在一起。

## 5.6.3 调度频率

### P1.5 默认

- 周期调度：每 15 或 30 分钟

### 不做的事

- P1.5 不追求“打开瞬间”硬拦截
- `FRICTION` 动作只预留 schema，不落地强实现

因为只靠 `WorkManager + UsageStats`，更适合：

- 准实时提醒
- 事件记录
- 次日召回

而不适合：

- 打开前瞬时拦截

---

## 5.7 `Experiment` 的实现边界

本 Phase 的重点是 Guardrail，但子项层必须一开始就把 `experiment` 留出来。

### P1.5 的 Experiment 只做轻量版

支持：

- title
- note
- active / inactive
- 简单完成记录（可选）

不支持：

- 自动完成判定
- 复杂指标型目标

### 为什么还要先把 Experiment 建出来

因为有些 Principle 天生不适合 Guardrail，只适合 Experiment。

例如：

- 多尝试新鲜事物
- 更主动接触人
- 提高对新领域的感受能力

如果没有 Experiment，这类 Principle 会被错误地往 Guardrail 上压。

---

## 5.8 Morning Brief / Weekly Narrative 怎么接

### Morning Brief

从昨天的 `guardrail_events` 聚合：

- 哪条 guardrail 昨天最常触发
- 第一次触发发生在什么时候
- 是否有连续触发
- 有没有恢复

输出示例：

- 昨晚 22:47 第一次触发“睡眠护栏”
- B 站相关护栏共触发 2 次
- 今天建议在 22:20 前切进睡前模式

### Weekly Narrative

从 7 天 `guardrail_events` + `experiment` 完成情况聚合：

- 哪个 Principle 下面的子项最稳定
- 哪个 Principle 下面的 guardrail 最容易失守
- 哪些 experiment 真正在推进

### 关键原则

周报要围绕 Principle 解释，而不是围绕 rule 自说自话。

正确表达是：

- “为了保护‘晚上保护睡眠’，你设置的 2 条护栏本周触发了 5 次”

而不是：

- “22:30 后不开 B站触发了 5 次”

后者没有上位语义。

---

## 5.9 文件改动计划

### 修改

- `core/Persistence.kt`
  - 新增 4 张表、DAO、Store
  - DB version `4 -> 5`
- `core/AppContainer.kt`
  - 新增 `migration4To5`
  - 初始化新 Store / Engine / Scheduler
- `ui/HubViewModel.kt`
  - 合并 PrincipleChild / GuardrailRuntime / GuardrailEvent 的 Flow
- `ui/HubScreens.kt`
  - 新增 Principle 详情区的 `Experiments / Guardrails`
- `widget/HubWidget.kt`
  - 从 runtime 读取“最紧 guardrail”

### 新增

- `core/GuardrailEngine.kt`
- `core/GuardrailEvaluator.kt`
- `core/GuardrailNotifier.kt`
- `core/GuardrailWorker.kt`
- `core/MorningBriefBuilder.kt`

---

## 5.10 实施顺序

### Step 1

先做数据层：

- `PrincipleChildEntity`
- `GuardrailRuleEntity`
- `GuardrailRuntimeEntity`
- `GuardrailEventEntity`

### Step 2

只做 1 条 demo：

- Principle: `晚上保护睡眠`
- Guardrail: `22:30 后不开 B站`

### Step 3

接执行层：

- Worker
- runtime
- notification
- widget

### Step 4

接晨报和周报：

- morning brief
- weekly narrative

### Step 5

最后再考虑 `FRICTION`

---

## 5.11 验收标准

- [ ] Principle 继续保持 `insight / behavior / goal` 三类，不新增同级 `guardrail`
- [ ] 一个 Principle 下可挂 `experiment` / `guardrail` 子项
- [ ] `guardrail` 有独立 rule / runtime / event 结构
- [ ] widget 能读取“最紧 guardrail”
- [ ] morning brief 能召回昨日 guardrail 触发
- [ ] weekly narrative 能围绕 Principle 聚合子项表现
- [ ] 不把旧 Principle 自动错误翻译成 guardrail

---

## 5.12 一句话结论

**Life Hub 中 Principle 是方向层，Guardrail 是执行层；实现上最合理的结构不是新增同级 tag，而是新增 Principle 子项层，再让 Guardrail 作为其中一种子项接到规则引擎。**
