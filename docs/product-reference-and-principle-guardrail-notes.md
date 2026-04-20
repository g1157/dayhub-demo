# Life Hub 外部案例参考与 Principle / Guardrail 建模笔记

> 更新日期: 2026-04-20
> 目的: 记录可借鉴的外部产品思路，并澄清「人生方向上的原则」与「可执行规则/护栏」不是同一层。

## 1. 外部参考案例

下面的结论分三档证据:

- **官方/平台文档**: Android Developers / Google Help
- **研究证据**: 论文
- **产品官网**: 厂商自述，可用于看交互模式，但不应直接当作效果证明

### 1.1 Google Digital Wellbeing

**来源类型**: 官方

**确认到的能力**

- `App timers`: 到限额后 app 关闭、图标变暗，午夜重置。
- `Focus mode`: 选中的 app 会被暂停，且收不到通知；支持 schedule，也支持 `Take a break` 临时解锁。
- `Screen time widget`: 官方直接提供桌面 widget。
- `Bedtime mode`: 夜间流程与睡前习惯是一等公民。

**可借鉴点**

- 把「限制」定义成系统底线，而不是 AI 文案。
- 规则不止一种: `daily limit` / `quiet hours` / `schedule`.
- widget 适合承载 **状态总览**，不是完整日报。

**不建议照抄的点**

- 它几乎不做叙事与反思层。
- 更像系统工具，不像个人生活闭环。

**参考**

- Android Help: Digital Wellbeing, app timers, Focus mode, screen time widget  
  <https://support.google.com/android/answer/9346420?hl=en>
- Android 官方产品页  
  <https://www.android.com/digital-wellbeing/>

### 1.2 one sec

**来源类型**: 产品官网 + CHI 2024 论文

**确认到的能力**

- 核心不是纯封禁，而是 **打开前 friction**。
- 官网明确展示多种 interruption: `Take a deep breath`、`Mirror`、`Conversational Reflection`、`Rotate Phone`、`Type random text`、`4-7-8 breathing`。
- 官网还展示 `block distracting apps`、`set a time limit`、`intention tracking`、`journaling`。
- CHI 2024 论文给出了长期真实用户数据:
  - 默认 friction 常见为 **6 秒**
  - 最大行为变化大约出现在 **前 3 周**

**可借鉴点**

- 真正有效的不是“你违反了原则”，而是 **把冲动变成选择**。
- friction 应该默认很轻，不要一上来重惩罚。
- 可以把“反思”“意图输入”“呼吸”当成动作库，而不是只弹一个通知。

**不建议照抄的点**

- 官网中的“50% reduction”属于产品营销表达；应以论文和自己产品数据为准。
- 不要把所有原则都硬改造成打开前 friction。

**参考**

- 官网  
  <https://one-sec.app/>
- CHI 2024 论文  
  <https://www.mmi.ifi.lmu.de/pubdb/publications/pub/haliburton2024chi/haliburton2024chi.pdf>

### 1.3 StayFree

**来源类型**: 产品官网 + 官方用户文档

**确认到的能力**

- 官网明确给出四种限制方式: `Block Now`、`Schedule Blocks`、`Daily Limits`、`Session Limits`。
- 用户文档里的 `Limits on the Go` 不是固定额度，而是**进入时选择这次 session 可用时长**。
- 官网还有 `in-app blocking`，即不一定整 app 全封，可以只挡最容易失控的部分。

**可借鉴点**

- “会话预算”很适合 Life Hub，比硬日限额更贴近日常使用。
- `Session limit` 能做成一种温和但明确的自我协商。
- 规则的动作不一定只有“禁用”，还可以是“限时允许”。

**不建议照抄的点**

- 它的结构偏工具型，和你的原则/反思体系没有天然联动。
- `in-app blocking` 的技术复杂度高，不应做 P0。

**参考**

- 官网  
  <https://stayfreeapps.com/>
- Limits on the Go  
  <https://userguide.stayfreeapps.com/main-functions/limits-on-the-go>

### 1.4 Opal

**来源类型**: 产品官网

**确认到的能力**

- `Focus Score`
- 每周 progress report
- `Focus Blocks`
- `Snooze` 与 `Difficulty`
- `Daily usage limits`
- `App Lock` + limited daily unlocks
- `Deep Focus`

**可借鉴点**

- 限制系统需要一个持续可见的 **score / report / difficulty** 层。
- 同样是 block，也可以有“容易绕过 / 不容易绕过”的梯度。
- 周报不该只是 usage list，而该是“行为进展反馈”。

**不建议照抄的点**

- 它更像强运营的专注产品，不一定适合作为 Life Hub 默认语气。
- `Deep Focus` 这类最强阻断不适合一开始就做。

**参考**

- 官网  
  <https://opalapp.com/>

### 1.5 ScreenZen

**来源类型**: 产品官网

**确认到的能力**

- 官网直接给出五步: `Choose your apps`、`Limit your screen time`、`Schedule blocks to focus`、`Use your apps mindfully`、`Track your wins`。

**可借鉴点**

- 不只记录违规，也记录 **wins**。
- “mindful use” 这个 framing 很适合比“惩罚”更柔和的监督。

**不建议照抄的点**

- 官方站点更多是营销结构，效果证据较弱。
- 如果只借文案，不补事件证据层，会变成空话。

**参考**

- 官网  
  <https://screenzen.co/>

### 1.6 Android 官方 Widget 设计

**来源类型**: 官方

**确认到的约束**

- widget 应该提供 **clear and actionable view**
- 设计时应先选 **single primary user case**
- 要适配多尺寸

**可借鉴点**

- Life Hub widget 不应继续试图塞完整日报。
- 最适合的内容是:
  - 一个状态
  - 一个当前上下文
  - 一个最紧动作或最紧护栏

**参考**

- Android Developers Widgets guide  
  <https://developer.android.com/design/ui/mobile/guides/widgets>

## 2. 原则和规则不是同一层

这是当前建模里最需要澄清的一点。

### 2.1 Principle 是什么

`Principle` 应该是 **人生方向 / 行为信念 / 自我要求**。

例如:

- 多尝试新鲜事物
- 优先做长期有复利的事
- 晚上保护睡眠
- 学习优先于被动娱乐

它们的特征是:

- 抽象
- 长期
- 可解释生活方向
- 不一定能直接机器执行

### 2.2 Rule / Guardrail 是什么

`Rule` 或更准确地说 `Guardrail`，是 **可执行、可检测、可提醒、可统计的行为护栏**。

例如:

- 22:30 后不打开 B 站
- 小红书单次 session 不超过 10 分钟
- 工作日下午 14:00–18:00 屏蔽短视频

它们的特征是:

- 具体
- 可度量
- 可触发事件
- 可以被通知、widget、周报调用

### 2.3 结论

**原则不等于规则。**

更准确的关系是:

`Principle -> (可选) Experiment / Guardrail / Reminder`

也就是说:

- 有的 principle 会衍生出 guardrail
- 有的 principle 更适合衍生出 experiment
- 有的 principle 只需要被晨报/周报反复提醒，不需要规则

## 3. 三种建模方案比较

### 方案 A: 直接在现有 Principle 里加新 tag `guardrail`

例如把现有 `insight / behavior / goal` 扩成:

- `insight`
- `behavior`
- `goal`
- `guardrail`

**优点**

- 改动最小
- UI 复用现有 PrinciplesScreen

**缺点**

- 语义被污染
- “多尝试新鲜事物”和“22:30 后不开 B站”会被放在同一层
- 后续一旦要加 machine-executable schema，会越来越别扭

**结论**

- **不推荐** 作为长期方案
- 只适合临时原型

### 方案 B: Rule 作为 Principle 的子项

结构变成:

- Principle
  - child: Experiment
  - child: Guardrail

**优点**

- 保住你现在对 Principle 的满意实现
- 规则不会和原则混层
- 能表达“某条 guardrail 是为哪条 principle 服务的”

**缺点**

- 需要 parent-child 关系
- UI 复杂度略高于 flat list

**结论**

- **推荐**

### 方案 C: Principle 和 Guardrail 完全平行，互不挂钩

**优点**

- 规则引擎实现最简单

**缺点**

- 用户层会割裂
- 晨报/周报很难解释“这条规则为什么存在”

**结论**

- 只适合纯工具型产品
- **不适合 Life Hub**

## 4. 推荐模型: Principle 保持现状，Guardrail 作为子项

### 4.1 推荐的语义层

我建议把执行层拆成两个子类:

- `Experiment`：正向尝试
- `Guardrail`：约束性护栏

所以结构是:

`Principle -> Experiment / Guardrail`

#### 例子 1

**Principle**: 多尝试新鲜事物

可以派生出:

- `Experiment`: 本周尝试 1 个新地方 / 新内容 / 新活动
- `Reminder`: 若 7 天没有“新鲜事物”记录，晨报提醒

它**不一定**需要 guardrail。

#### 例子 2

**Principle**: 晚上保护睡眠

可以派生出:

- `Guardrail`: 22:30 后不打开 B 站
- `Guardrail`: 23:00 后不连续刷短视频超过 15 分钟

这个 principle 很适合 guardrail。

### 4.2 推荐的数据方向

#### 保持不动

- 现有 `PrincipleEntity`
- 现有分类 `insight / behavior / goal`

#### 新增

```kotlin
PrincipleChildEntity(
    id,
    principleId,
    kind,           // experiment | guardrail
    title,
    note,
    isActive,
    sortOrder,
    createdAtEpochMs,
    updatedAtEpochMs,
)
```

如果 `kind == guardrail`，再挂执行规则:

```kotlin
GuardrailRuleEntity(
    id,
    childId,
    targetPackageName,
    ruleType,
    thresholdMs,
    thresholdLaunchCount,
    windowStartMinuteOfDay,
    windowEndMinuteOfDay,
    actionType,
    cooldownMinutes,
    isEnabled,
)
```

事件层则单独存:

```kotlin
GuardrailEventEntity(
    id,
    childId,
    ruleId,
    status,
    observedMs,
    observedLaunchCount,
    message,
    createdAtEpochMs,
)
```

### 4.3 为什么推荐 `Guardrail` 这个词

因为它比 `Rule` 更贴近你的产品语义:

- `Rule` 像冷冰冰的规则引擎
- `Guardrail` 更像“为了保护某个更大的生活方向，而设下的护栏”

这和 Principle 的关系更自然。

## 5. 对当前仓库的落地建议

### 5.1 P0 不动现有 Principle 结构

当前仓库里 PrinciplesScreen 的三类:

- `insight`
- `behavior`
- `goal`

已经能承载方向性内容。这个层不要为规则系统让位。

### 5.2 P1 新增子项层，而不是新增同级 tag

在 Principle 详情页或展开卡片中新增:

- `Experiments`
- `Guardrails`

这样 UI 语义会清楚很多。

### 5.3 P1 的 guardrail engine 只服务 Guardrail，不服务 Principle

规则引擎的命名也建议改成:

- `GuardrailRule`
- `GuardrailEvent`
- `GuardrailWorker`

不要再叫 `PrincipleRule`

否则语义会重新混掉。

## 6. 一句话结论

**Life Hub 里的 Principle 应继续代表人生方向；规则系统应改名为 Guardrail，并作为 Principle 的子项而不是同级 Principle。**

这能同时满足三件事:

1. 保住你现在满意的 Principle 语义
2. 给后续监督/提醒/阻断留出执行层
3. 让晨报/周报能解释“这条 guardrail 是为哪条 principle 服务的”

## 7. 后续实施文档

若继续落地实现，详见：

- [phase-5-principle-child-and-guardrail.md](phase-5-principle-child-and-guardrail.md)
