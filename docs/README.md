# Life Hub 功能演进路线图

> 生成日期: 2026-04-16
> 基于 commit: 1924a9b (feat: DayHub - personal life data digitization hub)
> 最后更新: 2026-04-16 (三方审查后微调)

## 文档索引

| Phase | 文件 | 内容 | 预估工作量 |
|-------|------|------|-----------|
| Phase 1 (P0) | [phase-1-quick-wins.md](phase-1-quick-wins.md) | 图片修复 + 睡眠文案 + Tab 性能 + 原则排序 + 小确幸 | ~5h |
| Phase 2 (P2) | [phase-2-core-enhancements.md](phase-2-core-enhancements.md) | 睡眠算法优化 + 日记 Markdown 支持 | ~8h |
| Phase 3 (P1+P4) | [phase-3-ai-chat-and-architecture.md](phase-3-ai-chat-and-architecture.md) | 目标迁移 + 想法架构重构 + 可配置卡片骨架 + AI 聊天小框 | ~20h |
| Phase 4 (P3+P5) | [phase-4-advanced-features.md](phase-4-advanced-features.md) | 课表 ICS 导入 + Widget + WebDAV 备份/恢复 (暂缓前台精灵) | ~26h |
| Phase 5 (P1.5) | [phase-5-principle-child-and-guardrail.md](phase-5-principle-child-and-guardrail.md) | Principle 子项层 + Guardrail 执行层 + Widget/晨报接线 | ~16h |

## 补充策略笔记

| 文件 | 内容 |
|------|------|
| [product-reference-and-principle-guardrail-notes.md](product-reference-and-principle-guardrail-notes.md) | 外部产品参考（Digital Wellbeing / one sec / StayFree / Opal / ScreenZen / Widget 指南）以及 Principle 与 Guardrail 的推荐建模 |
| [phase-5-principle-child-and-guardrail.md](phase-5-principle-child-and-guardrail.md) | Principle 不降级为规则的前提下，引入 `Experiment / Guardrail` 子项层与 Guardrail 执行引擎的详细实施方案 |

## 三方审查后的最终优先级

```
P0：先修基础可信度/体验
  → #8  图片 bug 修复 + 本地化 + EXIF 修正 + 压缩 + 缩略图
  → #2  睡眠从"假精确"改成"可信"(文案标注为推测)
  → #5  Tab 切换性能 (HorizontalPager + InsightsScreen LazyColumn)
  → #1  原则页默认顺序改成 想法 → 原则 → 目标

P1：做产品骨架
  → #10 明确"日记捕获 / 原则沉淀"
  → 目标从 Settings 迁移到 PrincipleStore (收口)
  → 可配置卡片骨架（组件块开关 + 自定义顺序）
  → 支持想法/目标的 Markdown 任务与进度

P2：做记录体验升级
  → #3  日记 Markdown (编辑/预览切换 + 工具栏)
  → #9  小确幸
  → #2  睡眠分钟级算法精度提升
  → 日记里支持"提炼为想法/原则/目标"

P3：做外部扩展
  → #4  先课表 (ICS 导入 + 今日课程卡片)
  → WebDAV 备份/恢复（journal / image / principle / guardrail 数据出站）

P4：做 AI 增强
  → #6  洞察页 AI 小问答 ("问问今天")

P5：暂缓
  → #7  前台精灵 → 推荐 Widget 替代
```

## 功能与 Phase 对照

| # | 功能 | Phase | 优先级 | 状态 |
|---|------|-------|--------|------|
| 8 | 日记图片修复 + EXIF 修正 + 压缩 + 缩略图 | Phase 1 | P0 | 待实施 |
| 2 | 睡眠文案修正 (标注为推测) | Phase 1 | P0 | 待实施 |
| 5 | Tab 切换性能 (HorizontalPager + LazyColumn) | Phase 1 | P0 | 待实施 |
| 1 | 原则页排序 (想法→原则→目标) | Phase 1 | P0 | 待实施 |
| 9 | 日记小确幸模块 | Phase 1 | P0 | 待实施 |
| 10 | 想法架构重构 (日记捕获 + 原则沉淀) | Phase 3 | P1 | 待实施 |
| — | 目标从 Settings 迁移到 Principles | Phase 3 | P1 | 待实施 |
| — | 可配置卡片骨架（组件块开关 + 自定义顺序） | Phase 3 | P1 | 待实施 |
| 3 | 日记 Markdown 支持 | Phase 2 | P2 | 待实施 |
| 2+ | 睡眠分钟级算法精度优化 | Phase 2 | P2 | 待实施 |
| 4 | 课表查询 (ICS 导入) | Phase 4 | P3 | 待实施 |
| — | WebDAV 备份 / 恢复配置 | Phase 4 | P3 | 待实施 |
| 6 | AI 聊天小框 ("问问今天") | Phase 3 | P4 | 待实施 |
| 7 | 常驻前台精灵 → Widget | Phase 4 | P5 | 暂缓 |

## 关键技术决策

| 决策 | 选择 | 理由 |
|------|------|------|
| Tab 切换方案 | HorizontalPager + InsightsScreen LazyColumn | Compose 标准做法 + 性能双重优化 |
| 图片存储 | 复制到 app 内部 + EXIF 修正 + JPEG 压缩 + 缩略图 | 永久可访问，方向正确，体积可控，列表加载快 |
| 睡眠标注 | 先改文案为"用机推测睡眠"，后升级算法 | 零成本修复可信度，渐进提升精度 |
| Markdown 库 | multiplatform-markdown-renderer-m3 | 纯 Compose，Material3 原生支持 |
| 睡眠推断 | 分钟级事件精确化 + 小时级兜底 | 渐进提升，向下兼容 |
| 想法归属 | 日记捕获 + 原则沉淀 | 时间序列 vs 长期知识，各司其职 |
| 目标数据归属 | 从 AppSettings 迁移到 PrincipleStore | 收口到单一数据源，消除重复 |
| 卡片配置模型 | stable `blockId` + 顺序列表 + hidden set | 先稳定页面骨架，再承接课程卡片、AI 入口等新增模块 |
| AI 聊天定位 | "问问今天" 聚焦问答，非通用聊天 | 洞察页解释器，不是另一个 AI App |
| 课表导入 | ICS 文件导入 | 通用格式，不依赖特定学校 API |
| 云端备份 | WebDAV（用户自持存储） | 适合 journal/image/config 的通用出站备份，不绑定 GitHub 内容仓库语义 |
| 前台精灵 | **Widget 优先**，富通知保底 | Widget 成本低、不被杀、用户自主控制 |

## 新增依赖一览

| Phase | 依赖 | 用途 |
|-------|------|------|
| Phase 1 | `androidx.exifinterface:exifinterface:1.3.7` | 图片 EXIF 旋转修正 |
| Phase 2 | `com.mikepenz:multiplatform-markdown-renderer-m3` | Markdown 渲染 |
| Phase 4 | `androidx.glance:glance-appwidget` | 桌面 Widget |
| Phase 4 | 无新增三方库（复用 `okhttp`） | WebDAV 的 `PROPFIND` / `MKCOL` / `PUT` / `GET` 可直接走现有 HTTP 层 |

## 数据库迁移路径

```
v2 (当前) → v3: +smallJoy 字段 (Phase 1)
           → v4: +thoughts 字段, thought→insight 迁移 (Phase 3)
```

**重要**: 当前使用 `fallbackToDestructiveMigration()`，Phase 1 必须首先替换为显式迁移，否则任何 schema 变更会清空数据库。

## 三方审查关键补充点

以下是多模型审查中提出的、已补充到对应 Phase 文档的要点:

| 补充点 | 来源 | 已纳入 |
|--------|------|--------|
| 睡眠先改文案标为"推测"，不伪装精确 | AI-2 | Phase 1 §1.2 |
| 图片额外生成缩略图，列表加载更快 | AI-1 | Phase 1 §1.1 |
| 修正 EXIF 方向，竖拍照片不歪 | AI-1 | Phase 1 §1.1 |
| InsightsScreen verticalScroll → LazyColumn | AI-1 | Phase 1 §1.3 |
| 目标从 Settings 迁移到 PrincipleStore 收口 | AI-2 | Phase 3 §3.0 |
| AI 聊天定位为"问问今天"而非通用聊天 | AI-2 | Phase 3 §3.2 |
| Widget 比前台精灵更适合 | AI-1+AI-2 | Phase 4 §4.1 |
