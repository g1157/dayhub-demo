# Life Hub 功能演进路线图

> 生成日期: 2026-04-16
> 状态基线: 2026-04-21 live repo audit + build/test verification
> 最后更新: 2026-04-21

## 文档索引

| Phase | 文件 | 内容 | 预估工作量 |
|-------|------|------|-----------|
| Phase 1 (P0) | [phase-1-quick-wins.md](phase-1-quick-wins.md) | 图片修复 + 睡眠文案 + Tab 性能 + 原则排序 + 小确幸 | ~5h |
| Phase 2 (P2) | [phase-2-core-enhancements.md](phase-2-core-enhancements.md) | 睡眠算法优化 + 日记 Markdown 支持 | ~8h |
| Phase 3 (P1+P4) | [phase-3-ai-chat-and-architecture.md](phase-3-ai-chat-and-architecture.md) | 目标迁移 + 想法架构重构 + 可配置卡片骨架 + AI 聊天小框 | ~20h |
| Phase 4 (P3+P5) | [phase-4-advanced-features.md](phase-4-advanced-features.md) | 课表 ICS 导入 + Widget + WebDAV 备份/恢复 (暂缓前台精灵) | ~26h |
| Phase 5 (P1.5) | [phase-5-principle-child-and-guardrail.md](phase-5-principle-child-and-guardrail.md) | Principle -> Rule 模型纠偏 + 可检测执行层 + 运行态卡片迁移 | ~16h |

## 当前 live 状态概览

- **已完成主线**: Phase 1、Phase 5 已基本落地；Phase 2/3/4 中也已有大量实现进入 live 代码。
- **当前仍待做**:
  - AI chat / "问问今天"
  - WebDAV 真机连通回归
  - 真机回归（图片迁移、journal 回显、一次真实同步链路）
- **本页用途**: 这份文档现在既保留原始路线图，也同步标注当前 live repo 完成度，避免再把已落地项误判成 backlog。

## 补充策略笔记

| 文件 | 内容 |
|------|------|
| [product-reference-and-principle-guardrail-notes.md](product-reference-and-principle-guardrail-notes.md) | 外部产品参考（Digital Wellbeing / one sec / StayFree / Opal / ScreenZen / Widget 指南）以及 `Principle -> Rule` 的推荐建模 |
| [phase-5-principle-child-and-guardrail.md](phase-5-principle-child-and-guardrail.md) | `Principle -> Rule` 领域模型、可检测规则运行态边界，以及从旧 `PrincipleChild / Guardrail` 命名迁移的实施说明 |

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
| 8 | 日记图片修复 + EXIF 修正 + 压缩 + 缩略图 | Phase 1 | P0 | 代码完成，待真机回归 |
| 2 | 睡眠文案修正 (标注为推测) | Phase 1 | P0 | 已完成 |
| 5 | Tab 切换性能 (HorizontalPager + LazyColumn) | Phase 1 | P0 | 已完成 |
| 1 | 原则页排序 (想法→原则→目标) | Phase 1 | P0 | 已完成 |
| 9 | 日记小确幸模块 | Phase 1 | P0 | 代码完成，待真机回归 |
| 10 | 想法架构重构 (日记捕获 + 原则沉淀) | Phase 3 | P1 | 部分完成 |
| — | 目标从 Settings 迁移到 Principles | Phase 3 | P1 | 已完成（保留兼容字段） |
| — | 可配置卡片骨架（组件块开关 + 自定义顺序） | Phase 3 | P1 | 已完成 |
| 3 | 日记 Markdown 支持 | Phase 2 | P2 | 已完成 |
| 2+ | 睡眠分钟级算法精度优化 | Phase 2 | P2 | 已完成 |
| 4 | 课表查询 (ICS 导入) | Phase 4 | P3 | 已完成 |
| — | WebDAV 备份 / 恢复配置 | Phase 4 | P3 | 手动/后台备份/恢复代码已完成；待真机联调 |
| 6 | AI 聊天小框 ("问问今天") | Phase 3 | P4 | 未开始 |
| 7 | 常驻前台精灵 → Widget | Phase 4 | P5 | Widget 已完成，前台精灵暂缓 |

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
v6 (当前): 已收口到 `PrincipleRule*` / `DetectableRule*`
后续若继续裁掉旧兼容命名，再补增量迁移
```

**重要**: live 数据库已经完成 `v5 -> v6` 显式迁移，真实 schema 不再是 `PrincipleChild* / Guardrail*`。当前代码里保留的旧命名主要用于兼容中间调用链与 typealias，不应再当作持久层真相。

## 当前建议开发顺序

1. WebDAV 真机连通回归
2. 真机回归与旧兼容字段清理
3. AI chat / "问问今天"（当前轮次暂不优先）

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
