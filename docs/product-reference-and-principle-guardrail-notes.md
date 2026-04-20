# Life Hub 外部案例参考与 Principle -> Rule 建模笔记

> 更新日期: 2026-04-20
> 目的: 记录可借鉴的产品模式，并纠正“原则 = 手机控制规则”的误解。

## 1. 可借鉴的外部思路

### 1.1 Google Digital Wellbeing

可借鉴点：

- 把限制做成系统底线，而不是 AI 文案
- `daily limit / quiet hours / focus mode / widget` 是成熟组合
- widget 适合做**状态总览**，不适合塞完整日报

不直接照抄的点：

- 叙事层弱
- 几乎不处理“为什么我又打开了它”

参考：

- <https://support.google.com/android/answer/9346420?hl=en>
- <https://www.android.com/digital-wellbeing/>

### 1.2 one sec

可借鉴点：

- 打开前微摩擦
- 反思、呼吸、输入意图等都可以成为动作库
- 重点不是硬封，而是把冲动变成选择

不直接照抄的点：

- 不要把所有规则都做成数字摩擦
- 摩擦是执行手段，不是规则本身

参考：

- <https://one-sec.app/>
- <https://www.mmi.ifi.lmu.de/pubdb/publications/pub/haliburton2024chi/haliburton2024chi.pdf>

### 1.3 StayFree

可借鉴点：

- `daily limit`
- `session limit`
- `schedule block`
- `Limits on the Go` 这种“进入前先选预算”的机制

对 Life Hub 的启发：

- 规则动作不只有“禁用”
- 还可以是“这次给自己 10 分钟”

参考：

- <https://stayfreeapps.com/>
- <https://userguide.stayfreeapps.com/main-functions/limits-on-the-go>

### 1.4 Opal / ScreenZen

可借鉴点：

- `Focus Score`
- 周报
- `track wins`
- 难度梯度

对 Life Hub 的启发：

- 不只记违规，还要记恢复与胜利
- 周报应写行为进展，而不是使用时长流水账

参考：

- <https://opalapp.com/>
- <https://screenzen.co/>

### 1.5 Android Widget 指南

可借鉴点：

- `single primary use case`
- `clear and actionable`
- glanceable

对 Life Hub 的启发：

- widget 应显示一个状态、一个上下文、一个最紧动作
- 不要继续把 widget 做成小号日报页

参考：

- <https://developer.android.com/design/ui/mobile/guides/widgets>

---

## 2. 正确的语义边界

### 2.1 Principle

`Principle` 是人生方向、行为信念、长期倾向。

例如：

- 多尝试新鲜事物
- 选择更困难但更长期的路
- 晚上保护睡眠

它们通常：

- 抽象
- 长期
- 有解释力
- 不一定能被手机自动检测

### 2.2 Rule

`Rule` 是某条 Principle 在某个场景下的展开。

例如：

- 每天先做两件不喜欢但重要的事
- 迷茫时优先选更难但更长期的一边
- 22:30 后不打开 B 站

这里第三条是数字环境规则；前两条不是。

### 2.3 结论

**Rule 隶属于 Principle。**

不是：

- Principle 和 Rule 平级
- Principle 下面还有一层独立语义对象，Rule 再挂在那层下面

正确关系应是：

`Principle -> Rule`

---

## 3. Rule 需要按类型区分，但仍然是同一层

推荐类型：

- `practice`
- `decision`
- `reflection`
- `digital`
- `schedule`

这些都是 Rule，只是执行方式不同。

### 示例

#### Principle

`选择更困难但更长期的路`

#### Rules

- `practice`: 每天做两件不喜欢的事情
- `decision`: 迷茫时优先选更苦但更长期受益的一边
- `reflection`: 晚上回顾今天有没有又走了容易但短视的路

#### Principle

`晚上保护睡眠`

#### Rules

- `digital`: 22:30 后不打开 B 站
- `schedule`: 23:00 后短视频单次不超过 10 分钟

---

## 4. 运行态只属于 Rule 的一个子集

这点必须写死：

- 不是所有 Rule 都有手机运行态
- 不是所有 Principle 都能被手机监督

只有能自动取证的规则，才有：

- runtime
- event
- notification
- widget

因此，运行态卡片应该叫：

- `可检测规则运行态`

而不是：

- `原则运行态`
- `人生原则监督`
- `所有规则实时状态`

---

## 5. 对当前实现的约束

当前仓库已经落地的结构仍然保留旧命名：

- `PrincipleChildEntity`
- `GuardrailRuleEntity`
- `GuardrailRuntimeEntity`
- `GuardrailEventEntity`

这是实现上的过渡层，不是最终产品语义。

因此当前策略应该是：

1. **先改用户可见语言**
   - 原则页里统一讲“规则”
   - 内部再按“尝试型规则 / 护栏型规则”分组
2. **把运行态迁到系统状态区**
   - 放到 `Insights`
3. **先做代码表层语义收敛**
   - UI / ViewModel / Widget 优先改成 `PrincipleRule* / DetectableRule*`
4. **以后再做数据库语义收敛**
   - `PrincipleChild*` / `Guardrail*` 最终收口到 `PrincipleRule*`

---

## 6. 最终推荐模型

### 领域层

`Principle -> Rule`

### 展示层

`Rule` 可以按以下方式分组展示：

- 尝试型规则
- 护栏型规则

### 执行层

只有 Rule 中可检测的一部分进入：

- 运行态
- 通知
- widget
- 晨报 / 周报统计

---

## 7. 当前推荐落地

1. `Principles` 页只负责展示方向与规则
2. `Insights` 页承载“可检测规则运行态”
3. 文案上不再把 `Experiment / Guardrail` 说成 Rule 之上的独立层
4. 后续数据层逐步从旧表名迁到 `PrincipleRule*`

---

## 8. 一句话结论

**Life Hub 里的 Principle 应继续代表人生方向；Rule 是 Principle 在不同语境下的具体体现；手机控制只是其中少数可检测 Rule 的执行方式，不是 Rule 的全部。**
