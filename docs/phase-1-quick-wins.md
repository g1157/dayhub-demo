# Phase 1: Quick Wins (P0)

> 预估工作量: ~5h | 优先级: 最高 | 风险: 低
>
> 包含: #8 日记图片修复 & 压缩 · #2 睡眠文案修正 · #5 Tab 切换性能 · #1 原则页排序 · #9 小确幸模块
>
> **执行顺序**: 1.1 图片修复 → 1.2 睡眠文案 → 1.3 Tab 性能 → 1.4 原则排序 → 1.5 小确幸
>
> 理由：图片 bug 和睡眠文案是"可信度"问题，直接影响用户对 App 的信任；Tab 卡顿是后续所有功能的性能基础；排序和小确幸是增量功能。

---

## 1.1 日记图片 Bug 修复 & 图片压缩

> **三方共识**: 根因一致定位为 `content://` URI 临时权限问题。此条优先级最高——现有功能坏了必须先修。

## 1.4 原则页默认排序调整

### 现状分析
```kotlin
private val PrincipleCategories = listOf(
    "behavior" to "行为原则",
    "goal" to "目标",
    "thought" to "想法",
)
```

当前渲染顺序：行为原则 → 目标 → 想法。用户期望：**想法 → 行为原则 → 目标**。

### 改动方案

**文件**: `app/src/main/java/com/a1157/mobilehub/ui/HubScreens.kt`

将 `PrincipleCategories` 顺序改为:
```kotlin
private val PrincipleCategories = listOf(
    "thought" to "想法",
    "behavior" to "行为原则",
    "goal" to "目标",
)
```

**影响范围**:
- `PrinciplesScreen` 中的分类分组渲染 (line 1242)
- `PrincipleEditDialog` 中的分类选择器 (line 1361)
- 两处都 forEach 遍历此列表，改顺序即改全局

**无需改动**: 数据库查询 (`PrincipleDao.observeAll()`) 的排序是 `ORDER BY category, createdAtEpochMs`，这只影响同一 category 内部的排序，不影响 category 之间的展示顺序（UI 层控制）。

### 验收标准

- [x] 原则页从上到下显示：想法 → 行为原则 → 目标
- [x] 新增原则弹窗中，分类选择器也按此顺序
- [x] 已有数据不受影响

---

## 1.2 睡眠统计文案修正 (零成本可信度修复)

> **来自多模型审查的补充**: 当前 SleepCard 标题写"睡眠"并显示"约 Xh"，给用户过强的确定感。实际上这只是基于用机静默段的推断，不是真实睡眠数据。这会伤害 App 最核心的价值——行为审计的可信度。

### 现状

`ChartComponents.kt:476`:
```kotlin
Text("睡眠", style = MaterialTheme.typography.labelLarge, ...)
```

`ChartComponents.kt:479`:
```kotlin
Text(text = "约 ${sleep.durationHours}h", ...)
```

### 改动方案

**文件**: `ui/ChartComponents.kt` — `SleepCard`

```kotlin
// 标题改为:
Text("用机推测睡眠", style = MaterialTheme.typography.labelLarge, ...)

// 副标题增加说明:
Text(
    "基于手机静默时段推算，非真实睡眠监测",
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
```

同时修改 `HubScreens.kt:567` 区域的睡眠卡标题引用，确保一致。

### AI 上下文同步

**文件**: `core/SyncCoordinator.kt` — `buildAiExtraContext` 中 `SleepForAi` 的注释也明确标注:

```kotlin
// 注意: 这是基于用机静默段的推断，非真实睡眠数据
val sleep = sleepInference?.let { ... }
```

### 验收标准

- [x] SleepCard 标题显示"用机推测睡眠"而非"睡眠"
- [x] 标题下方有说明文字"基于手机静默时段推算，非真实睡眠监测"
- [x] AI prompt 中的 sleep 上下文也标注为推测数据

### 后续方向 (Phase 2+)

- Phase 2 做分钟级精度算法优化
- 未来接入 Health Connect 后，同时显示"真实睡眠"和"用机推测睡眠"，让两个数据源交叉验证

---

## 1.3 Tab 切换性能优化

### 现状分析

`HubScreens.kt:166-206` 使用 Box + `Modifier.size(0.dp)` 隐藏非活跃 tab:

```kotlin
Box(modifier = Modifier.then(if (insightsVisible) Modifier else Modifier.size(0.dp))) {
    InsightsScreen(...)
}
```

**问题**:
1. `size(0.dp)` 使子 Composable 仍然参与组合(composition)和测量(measurement)，只是最终绘制区域为 0
2. InsightsScreen 内有大量 `remember`/`rememberSaveable` + Canvas 图表，每次 recomposition 都有开销
3. 切换时可能触发 InsightsScreen 的重新布局

### 改动方案

**方案 A: 使用 Foundation HorizontalPager (推荐)**

```kotlin
// 需要: androidx.compose.foundation:foundation (已在 BOM 中)

val pagerState = rememberPagerState(pageCount = { LifeHubTab.entries.size })

// 同步 pager 和 bottom nav
LaunchedEffect(selectedTabIndex) {
    pagerState.animateScrollToPage(selectedTabIndex)
}
LaunchedEffect(pagerState.currentPage) {
    selectedTabIndex = pagerState.currentPage
}

HorizontalPager(
    state = pagerState,
    modifier = Modifier.fillMaxSize(),
    beyondViewportPageCount = 2,  // 预加载全部 3 个 tab，防止状态丢失
    userScrollEnabled = true,     // 可选：支持滑动切换
) { page ->
    when (LifeHubTab.entries[page]) {
        LifeHubTab.INSIGHTS -> InsightsScreen(...)
        LifeHubTab.JOURNAL -> JournalScreen(...)
        LifeHubTab.PRINCIPLES -> PrinciplesScreen(...)
    }
}
```

**优势**:
- 原生支持手势滑动切换
- `beyondViewportPageCount = 2` 保持所有页面存活（等效当前行为）
- 自带切换动画
- 内部使用 LazyLayout，非活跃页面不会触发不必要的 recomposition

**方案 B: 保留 Box 方案但优化隐藏策略（最小改动）**

```kotlin
// 替换 Modifier.size(0.dp) 为:
Box(
    modifier = Modifier
        .fillMaxSize()
        .then(if (insightsVisible) Modifier else Modifier
            .graphicsLayer { alpha = 0f }
            .pointerInput(Unit) { /* 消费触摸事件 */ }
        )
) {
    InsightsScreen(...)
}
```

改用 `graphicsLayer { alpha = 0f }` 跳过绘制但保留布局，避免切换时重新测量。

### 推荐方案

**方案 A (HorizontalPager)** + **各页 verticalScroll 改 LazyColumn**。

> **来自多模型审查的补充**: 除了 HorizontalPager 之外，三个页面都使用 `verticalScroll(Column)` 而非 `LazyColumn`。随着内容增多（Markdown、图表、课表卡片），这会成为越来越大的性能瓶颈。建议在换 Pager 的同时，至少将 InsightsScreen 改为 LazyColumn（内容最重），Journal 和 Principles 可后续跟进。

**InsightsScreen LazyColumn 改造要点**:
- 每个 GlassCard 作为一个 `item {}`
- `rememberSaveable` 的状态不受影响（LazyColumn 会缓存近期 item）
- Canvas 图表等自定义 Composable 保持不变，只是放在 `item {}` 块内

### 改动文件

| 文件 | 改动 |
|------|------|
| `ui/HubScreens.kt` | `MobileHubApp` composable 中替换 Box 方案为 HorizontalPager |

### 依赖变更

无新依赖。`HorizontalPager` 在 `androidx.compose.foundation` 中，已通过 Compose BOM 引入。

### 验收标准

- [ ] 点击底部 Tab 切换无肉眼可见延迟（已改 HorizontalPager，待真机手感验收）
- [ ] 左右滑动可切换 Tab（已启用 userScrollEnabled，待真机验收）
- [ ] 各 Tab 内部状态（滚动位置、表单输入）切换后保持（Pager beyondViewport=2，待真机验收）
- [ ] InsightsScreen 的同步按钮、AI Stream 预览等功能正常（待真机验收）

---

## 1.1 日记图片 Bug 修复 & 图片压缩

### Bug 现状分析

**根因**: `HubScreens.kt:828-830` 使用 `PickVisualMedia` 获取图片 URI:

```kotlin
val imagePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
) { uri ->
    if (uri != null) imageUri = uri.toString()
}
```

问题链路:
1. `PickVisualMedia` 返回 `content://` URI，仅在当前 Activity 生命周期内有临时读取权限
2. `JournalStore.save()` 直接存储 URI 字符串到 Room 数据库
3. App 重启后，该 `content://` URI 权限丢失
4. Coil (`rememberAsyncImagePainter`) 尝试加载时拿不到权限 → 图片无法显示

### 修复方案

#### Step 1: 创建图片存储工具类

**新文件**: `app/src/main/java/com/a1157/mobilehub/core/ImageStorage.kt`

```kotlin
package com.a1157.mobilehub.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.UUID

class ImageStorage(private val context: Context) {

    private val imageDir: File
        get() = File(context.filesDir, "journal_images").also { it.mkdirs() }

    private val thumbDir: File
        get() = File(context.filesDir, "journal_thumbs").also { it.mkdirs() }

    /**
     * 将 content:// URI 图片复制到 app 内部存储，同时执行压缩。
     * 返回内部文件的绝对路径。
     */
    suspend fun saveImage(
        sourceUri: Uri,
        quality: ImageQuality = ImageQuality.MEDIUM,
    ): String {
        val fileName = "journal_${UUID.randomUUID()}.jpg"
        val destFile = File(imageDir, fileName)
        val thumbFile = File(thumbDir, fileName)  // 缩略图

        // 1. 读取原始图片尺寸
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }

        // 2. 计算采样率
        val maxDim = quality.maxDimension
        val inSampleSize = calculateInSampleSize(options.outWidth, options.outHeight, maxDim)

        // 3. 解码 + 压缩
        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        val bitmap = context.contentResolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: throw IllegalStateException("无法读取图片")

        // 4. 修正 EXIF 旋转方向
        val corrected = correctExifOrientation(sourceUri, bitmap)

        // 5. 写入主图 JPEG
        destFile.outputStream().use { out ->
            corrected.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, out)
        }

        // 6. 生成缩略图 (列表用，固定 240px 长边)
        val thumbBitmap = scaleTo(corrected, 240)
        thumbFile.outputStream().use { out ->
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
        }
        thumbBitmap.recycle()
        corrected.recycle()

        return destFile.absolutePath
    }

    /**
     * 获取缩略图路径（列表加载用，更快更省内存）
     */
    fun thumbnailPath(imagePath: String): String {
        val name = File(imagePath).name
        val thumb = File(thumbDir, name)
        return if (thumb.exists()) thumb.absolutePath else imagePath
    }

    /**
     * 删除内部存储的图片文件
     */
    fun deleteImage(path: String) {
        val file = File(path)
        if (file.exists() && file.parentFile == imageDir) {
            file.delete()
        }
    }

    private fun calculateInSampleSize(
        width: Int, height: Int, maxDim: Int,
    ): Int {
        var inSampleSize = 1
        val larger = maxOf(width, height)
        if (larger > maxDim) {
            while (larger / inSampleSize > maxDim * 2) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    /**
     * 修正 EXIF 旋转方向。
     * 手机拍照时 JPEG 文件可能记录了旋转信息但像素本身未旋转，
     * BitmapFactory 解码后不会自动应用 EXIF rotation，导致图片显示方向错误。
     */
    private fun correctExifOrientation(sourceUri: Uri, bitmap: Bitmap): Bitmap {
        val exif = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use {
                androidx.exifinterface.media.ExifInterface(it)
            }
        }.getOrNull() ?: return bitmap

        val orientation = exif.getAttributeInt(
            androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
            androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
        )
        val matrix = android.graphics.Matrix()
        when (orientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    /**
     * 缩放 Bitmap，保持宽高比，长边 = targetSize。
     */
    private fun scaleTo(bitmap: Bitmap, targetSize: Int): Bitmap {
        val ratio = targetSize.toFloat() / maxOf(bitmap.width, bitmap.height)
        if (ratio >= 1f) return bitmap
        val w = (bitmap.width * ratio).toInt()
        val h = (bitmap.height * ratio).toInt()
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }
}

enum class ImageQuality(val maxDimension: Int, val jpegQuality: Int) {
    HIGH(2100, 90),
    MEDIUM(1600, 80),    // 默认档：平衡质量和体积
    LOW(1024, 75),
}
```

#### Step 2: 注册到 AppContainer

**文件**: `core/AppContainer.kt`

```kotlin
val imageStorage = ImageStorage(appContext)
```

#### Step 3: 修改 ViewModel 保存逻辑

**文件**: `ui/HubViewModel.kt`

修改 `saveJournalEntry` 方法，在保存前处理图片:

```kotlin
fun saveJournalEntry(dateKey: String, mood: Int, text: String, imageUri: String?) {
    viewModelScope.launch {
        // 如果是新的 content:// URI，复制到内部存储
        val finalImagePath = if (imageUri != null && imageUri.startsWith("content://")) {
            runCatching {
                container.imageStorage.saveImage(android.net.Uri.parse(imageUri))
            }.getOrElse {
                // 保存失败时保留原始 URI（降级）
                imageUri
            }
        } else {
            imageUri  // 已经是内部路径或 null
        }
        container.journalStore.save(dateKey, mood, text, finalImagePath)
    }
}
```

#### Step 4: 修改 UI 层图片加载

**文件**: `ui/HubScreens.kt`

图片加载部分需要兼容两种路径（旧的 content:// 和新的文件路径）:

```kotlin
// 在 JournalScreen 中，替换现有的 Image composable:
if (imageUri != null) {
    val imageModel = remember(imageUri) {
        if (imageUri.startsWith("/")) {
            // 内部文件路径
            java.io.File(imageUri)
        } else {
            // content:// URI (兼容旧数据)
            android.net.Uri.parse(imageUri)
        }
    }
    androidx.compose.foundation.Image(
        painter = coil.compose.rememberAsyncImagePainter(imageModel),
        ...
    )
}
```

同样修改 Recent entries 列表中的缩略图加载。

#### Step 5: 导出时处理图片路径

**文件**: `ui/HubViewModel.kt` → `exportJournalMarkdown()`

```kotlin
// 替换:
//   appendLine("![图片](${entry.imageUri})")
// 为:
if (entry.imageUri != null) {
    appendLine()
    appendLine("![图片](${java.io.File(entry.imageUri).name})")
}
```

### 数据迁移

旧条目的 `content://` URI 无法自动修复（权限已丢失）。可选策略:
- **不做自动迁移**：旧图片已丢失读取权限，显示占位图即可
- 在图片加载失败时显示 "图片已失效" 提示

### 验收标准

- [ ] 新选择的图片保存后，App 重启仍可正常显示（已实现内部存储拷贝，待真机验收）
- [ ] 图片文件存储在 `files/journal_images/` 目录下（已实现，待真机验收）
- [ ] 图片体积：典型手机照片从 3-8MB 压缩到 200-500KB (MEDIUM 档)（已实现压缩策略，待真机抽样确认）
- [ ] 旧的 content:// 条目显示占位图或优雅降级（已实现错误占位，待真机验收）
- [ ] 移除图片后对应文件也被清理（已实现，待真机验收）
- [ ] 竖拍照片方向正确（EXIF 旋转已修正）（已实现，待真机验收）
- [ ] 最近日记列表使用缩略图加载（已实现 thumb 路径优先，待真机验收）

### 依赖补充

`ExifInterface` 用于读取 EXIF 旋转信息：

```kotlin
// app/build.gradle.kts
implementation("androidx.exifinterface:exifinterface:1.3.7")
```

---

## 1.5 日记小确幸模块

### 设计理念

参考 Daily You 的 Reflection 模板理念，但做结构化设计：在每日日记条目中增加独立的"小确幸"字段，记录当天的微小幸福感。

### 数据层改动

#### Room Entity 变更

**文件**: `core/Persistence.kt`

```kotlin
@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey val dateKey: String,
    val mood: Int = 0,
    val text: String = "",
    val imageUri: String? = null,
    val smallJoy: String = "",           // 新增：小确幸
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)
```

#### 数据库迁移 (v2 → v3)

**文件**: `core/AppContainer.kt`

```kotlin
// 替换 fallbackToDestructiveMigration() 为显式迁移:
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN smallJoy TEXT NOT NULL DEFAULT ''")
    }
}

private val database = Room.databaseBuilder(
    appContext, HubDatabase::class.java, "mobile-hub.db",
)
    .addMigrations(MIGRATION_2_3)
    .build()
```

**注意**: 当前使用 `fallbackToDestructiveMigration()`，这意味着 schema 变更会清空数据库！必须替换为显式迁移。

同时更新 `HubDatabase` 版本:
```kotlin
@Database(version = 3, ...)
```

#### JournalStore 接口变更

**文件**: `core/Persistence.kt` — `JournalStore.save()`:

```kotlin
suspend fun save(dateKey: String, mood: Int, text: String, imageUri: String?, smallJoy: String) {
    val now = System.currentTimeMillis()
    val existing = dao.getByDate(dateKey)
    dao.upsert(
        JournalEntryEntity(
            dateKey = dateKey,
            mood = mood,
            text = text,
            imageUri = imageUri,
            smallJoy = smallJoy,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
        ),
    )
}
```

### UI 改动

**文件**: `ui/HubScreens.kt` — `JournalScreen`

在 mood 选择器和文本输入之间添加小确幸输入框:

```kotlin
// 新增 state
var smallJoy by rememberSaveable { mutableStateOf(editingEntry?.smallJoy ?: "") }

// LaunchedEffect 中同步
LaunchedEffect(editingDate, editingEntry) {
    smallJoy = editingEntry?.smallJoy ?: ""
    // ... 其他字段
}

// UI: 在 mood 选择器之后
OutlinedTextField(
    value = smallJoy,
    onValueChange = { smallJoy = it },
    modifier = Modifier.fillMaxWidth(),
    label = { Text("今日小确幸 ✨") },
    placeholder = { Text("记录一件让你开心的小事...") },
    minLines = 1,
    maxLines = 3,
    singleLine = false,
)

// Save 按钮 onClick 中:
onSave(editingDate, selectedMood, journalText, imageUri, smallJoy)
```

### 回调链调整

`onSaveJournal` 回调签名从 `(String, Int, String, String?) -> Unit` 变为 `(String, Int, String, String?, String) -> Unit`:

| 文件 | 改动 |
|------|------|
| `ui/HubScreens.kt` → `MobileHubApp` 参数声明 | 增加 `smallJoy: String` 参数 |
| `ui/HubScreens.kt` → `JournalScreen` 的 `onSave` 回调 | 增加 `smallJoy` 参数 |
| `MainActivity.kt` → 调用处 | 传入 `smallJoy` 参数 |
| `ui/HubViewModel.kt` → `saveJournalEntry` | 增加 `smallJoy` 参数 |

### AI 上下文集成

**文件**: `core/SyncCoordinator.kt` — `buildAiExtraContext`:

```kotlin
val journal = journalStore?.let { store ->
    runCatching {
        store.observeByDate(context.dateKey).firstOrNull()?.let { entry ->
            JournalForAi(
                mood = entry.mood,
                moodLabel = moodLabels.getOrElse(entry.mood) { "" },
                text = entry.text,
                smallJoy = entry.smallJoy,  // 传递小确幸给 AI
            )
        }
    }.getOrNull()
}
```

### 导出支持

**文件**: `ui/HubViewModel.kt` → `exportJournalMarkdown()`:

```kotlin
if (entry.smallJoy.isNotBlank()) {
    appendLine("小确幸: ${entry.smallJoy}")
}
```

### Recent Entries 展示

**文件**: `ui/HubScreens.kt` — Recent entries 列表

在条目预览中，如果有小确幸内容，显示 ✨ 标记:

```kotlin
val hasJoy = entry.smallJoy.isNotBlank()
Text(
    text = "${entry.dateKey}${if (hasJoy) " ✨" else ""}${if (isEditing) " ← 编辑中" else ""}",
    ...
)
```

### 验收标准

- [x] 日记编辑区有"今日小确幸"输入框
- [ ] 数据库迁移不丢失已有日记数据（已加 Migration 2→3，待真机升级路径验收）
- [ ] 保存后可正常回显（待真机验收）
- [ ] AI 总结可引用小确幸内容（已注入 AI 上下文，待实际一次同步验收）
- [x] 导出 Markdown 包含小确幸
- [x] 最近日记列表有 ✨ 标记

---

## Phase 1 实施检查清单

```
Phase 1 总计改动文件:
  修改:
    - ui/HubScreens.kt          (排序 + Tab + 图片加载 + 小确幸 UI)
    - ui/HubViewModel.kt         (图片保存 + 小确幸参数)
    - ui/ChartComponents.kt      (睡眠文案修正)
    - core/Persistence.kt        (Entity 字段 + Store 签名)
    - core/AppContainer.kt       (ImageStorage + 数据库迁移)
    - core/SyncCoordinator.kt    (睡眠推测标注)
    - MainActivity.kt            (回调签名适配)
  新增:
    - core/ImageStorage.kt       (图片复制 + EXIF 修正 + 压缩 + 缩略图)
  依赖:
    + androidx.exifinterface:exifinterface:1.3.7
```

### 建议提交策略

分 5 个 commit，按执行顺序:
1. `fix: copy journal images to internal storage with EXIF correction and compression`
2. `fix: relabel sleep card as usage-inferred estimate`
3. `perf: replace Box size(0.dp) with HorizontalPager for tab switching`
4. `fix: reorder principle categories to thought → behavior → goal`
5. `feat: add small joy field to journal entries`
