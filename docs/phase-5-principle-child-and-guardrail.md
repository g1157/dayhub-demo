# Phase 5: Principle -> Rule 模型与可检测执行层 (P1.5)

> 预估工作量: ~16h | 优先级: 中高 | 前置: Principle / Goal 已完成持久化收口
>
> 本文档替代旧的“Experiment / Guardrail 子项层”叙述。文件名暂时沿用旧路径，便于继续索引；语义目标已经改为 **`Principle -> Rule`**。

---

## 5.0 修正后的前提

Life Hub 里的 `Principle` 继续表示人生方向，而不是手机控制规则。

例如：

- `多尝试新鲜事物`
- `选择更困难但更长期的路`
- `晚上保护睡眠`

这些对象共同特征是：

- 长期
- 抽象
- 可解释生活方向
- 不一定能被手机自动检测

因此，正确的领域关系不是：

`Principle -> Experiment / Guardrail -> Rule`

而是：

`Principle -> Rule`

其中只有一部分 `Rule` 恰好能被系统自动取证，并进入运行态。

---

## 5.1 推荐领域模型

### 第一层：`Principle`

保持当前三类不变：

- `insight`
- `behavior`
- `goal`

它回答的是：**我想成为什么样的人 / 我希望生活长期朝哪边倾斜。**

### 第二层：`Rule`

`Rule` 是某条 Principle 在具体语境下的展开。

它回答的是：**当我处在某种场景时，这条原则应该如何落地。**

同一条 Principle 可以派生多条 Rule。

例子：

#### Principle

`选择更困难但更长期的路`

#### 对应 Rule

- 每天先做两件不喜欢但重要的事
- 迷茫时，优先选更难但更长期受益的一边
- 逃避时，先做最不想做的任务 20 分钟

这些都是 Rule，但只有最后一类中的少数数字环境规则可能进入自动运行态。

---

## 5.2 Rule 不止一种

为了避免把 Rule 误解成“手机控制”，应直接给 Rule 标类型，而不是再造一层通用子项。

建议的 `Rule.type`：

- `practice`：实践型  
  例：每天做两件不喜欢的事
- `decision`：决策型  
  例：迷茫时优先选更难但更长期的一边
- `reflection`：反思型  
  例：每晚回想今天是否又走了容易但短视的路
- `digital`：数字环境型  
  例：22:30 后不打开 B 站
- `schedule`：时段型  
  例：工作日下午不刷短视频

这五类都属于 `Rule`，不是五种不同层级的对象。

---

## 5.3 可检测运行态只是 Rule 的一个子集

只有 `digital / schedule` 这类可取证规则，才应该进入运行态、通知和 widget。

也就是说：

- `迷茫时选更难的一边` 是 Rule  
  但它没有手机运行态
- `22:30 后不打开 B 站` 也是 Rule  
  它可以有手机运行态

因此运行态 UI 应解释为：

`可检测规则运行态`

而不是：

- “Principle 运行态”
- “所有规则运行态”
- “人生原则都可以自动监督”

---

## 5.4 当前代码的过渡状态

当前仓库已经落地的实现仍使用旧命名：

- `PrincipleChildEntity`
- `GuardrailRuleEntity`
- `GuardrailRuntimeEntity`
- `GuardrailEventEntity`

这是**兼容现有数据库与 UI 的过渡实现**，不是最终语义。

因此需要区分两件事：

### 领域语义

推荐语义已经改为：

`Principle -> Rule`

### 当前存储实现

短期仍允许代码里保留：

- “尝试型规则” 映射旧的 `experiment`
- “护栏型规则” 映射旧的 `guardrail`

但用户可见文案不应再把它说成“规则和原则之间还有一层独立对象”。

### 当前代码表层

本轮已经先把 UI / ViewModel / Widget 的表层语义收口到：

- `PrincipleRule*`
- `DetectableRule*`

Room 表名和底层 store 仍然保留旧命名，以避免立刻引入一次高风险 migration。

---

## 5.5 UI 调整原则

### Principles 页

`Principles` 页负责：

- 展示人生方向
- 展示该方向下的规则
- 按“尝试型 / 护栏型”对规则做**展示分组**

这里的“尝试型 / 护栏型”只是分组视图，不是比 Rule 更高一层的领域对象。

### Insights 页

运行态卡片应迁到 `Insights` 页，因为它属于：

- 系统取证状态
- 最近触发
- 后台扫描结果
- 可检测规则的即时风险

它不属于 Principle 的语义定义本身。

卡片标题应明确写成：

- `可检测规则运行态`

并明确说明：

- 这里只显示能自动取证的规则
- 反思型 / 决策型规则不会出现在这里

---

## 5.6 推荐数据模型

目标语义模型：

```kotlin
@Entity(tableName = "principles")
data class PrincipleEntity(
    val id: Long,
    val category: String,
    val content: String,
    val isActive: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

enum class PrincipleRuleType {
    PRACTICE,
    DECISION,
    REFLECTION,
    DIGITAL,
    SCHEDULE,
}

@Entity(tableName = "principle_rules")
data class PrincipleRuleEntity(
    val id: Long,
    val principleId: Long,
    val type: String,
    val title: String,
    val note: String,
    val isActive: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

只有在 `DIGITAL / SCHEDULE` 需要自动执行时，才挂下面这些可选层：

- `PrincipleRuleExecutionEntity`
- `PrincipleRuleRuntimeEntity`
- `PrincipleRuleEventEntity`

---

## 5.7 从现状迁到目标模型的路径

### P1：先改文案与信息架构

- UI 对外文案统一改成“规则”
- `Principles` 页里改成“尝试型规则 / 护栏型规则”
- 运行态卡片迁到 `Insights`

### P2：补语义说明

- 文档统一改成 `Principle -> Rule`
- 明确“可检测运行态只是 Rule 子集”

### P3：再做真正的数据层重构

把旧的：

- `PrincipleChildEntity`
- `GuardrailRuleEntity`

逐步收敛成：

- `PrincipleRuleEntity`

运行态与事件再视需要重命名为：

- `PrincipleRuleRuntimeEntity`
- `PrincipleRuleEventEntity`

这一步需要显式 Room migration，不能直接 destructive migration。

---

## 5.8 验收标准

满足以下条件才算本 Phase 语义纠偏完成：

1. 用户可见文案中，`Principle` 不再被解释成手机限制规则。
2. 用户可见文案中，规则被描述为 Principle 的直接展开。
3. 运行态卡片不再停留在 `Principles` 页，而出现在 `Insights` 或其他系统状态区。
4. 运行态卡片明确注明“这里只显示可检测规则”。
5. 文档中不再把 `Experiment / Guardrail` 写成 Rule 之上的独立语义层。

---

## 5.9 当前结论

**Life Hub 的正确语义是：`Principle` 代表人生方向，`Rule` 代表该方向在不同语境下的具体体现；手机监督、通知、widget 只是其中可检测子集的执行层，而不是 Rule 的全部。**
