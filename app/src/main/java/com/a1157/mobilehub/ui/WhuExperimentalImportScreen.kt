package com.a1157.mobilehub.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.a1157.mobilehub.core.ExperimentalWhuPageCapture
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

private const val WhuZhljUrl = "https://zhlj.whu.edu.cn/pc/index"
private const val WhuPortalUrl = "https://jwgl.whu.edu.cn"

@OptIn(ExperimentalSerializationApi::class)
private val CaptureJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WhuExperimentalImportScreen(
    onImportCapture: (ExperimentalWhuPageCapture) -> Unit,
    onDismiss: () -> Unit,
) {
    var currentUrl by remember { mutableStateOf(WhuZhljUrl) }
    var capture by remember { mutableStateOf<ExperimentalWhuPageCapture?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var detectionMessage by remember {
        mutableStateOf("首次打开页面时会自动扫一次。请先在下方完成统一认证，再点「重新识别」按整学期抓取。")
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun refreshCapture() {
        val webView = webViewRef ?: return
        if (isScanning) return
        isScanning = true
        detectionMessage = "正在按周扫描智慧珞珈课表接口，首次大约需要 3-6 秒……"
        extractWhuCapture(webView) { result, error ->
            isScanning = false
            if (result != null) {
                capture = result
                currentUrl = result.pageUrl.ifBlank { webView.url.orEmpty() }
                val courseCount = result.curriculumEntries.size
                detectionMessage = when {
                    result.errorMessage.isNotBlank() -> result.errorMessage
                    courseCount > 0 -> buildString {
                        append("已从智慧珞珈读取 $courseCount 条课程")
                        if (result.termName.isNotBlank()) append("｜${result.termName}")
                        if (result.semesterStartDate.isNotBlank()) append("｜首周 ${result.semesterStartDate}")
                        if (result.scannedWeeks > 0) append("｜扫 ${result.scannedWeeks} 周")
                    }
                    else -> "已登录但当前学期读到 0 门课。可能还没到出课时间，或账号暂无课程。"
                }
            } else if (!error.isNullOrBlank()) {
                detectionMessage = error
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("武大实验性导入", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            },
            actions = {
                TextButton(
                    onClick = { capture?.let(onImportCapture) },
                    enabled = !isScanning && (capture?.curriculumEntries?.isNotEmpty() == true),
                ) {
                    Text("导入整学期")
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassCard {
                SectionHeader(
                    "WHU EXPERIMENTAL",
                    "登录后直读智慧珞珈接口",
                    "通过 getNearSchoolTerm 取当前学期，再按周遍历 getCurriculum 合并去重。不再解析 DOM 表格。",
                )
                Text(
                    text = "步骤：1）在页面完成统一认证；2）停留在智慧珞珈任意页面；3）点「重新识别」整学期抓取。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MetricsRow(
                    "课程数" to (capture?.curriculumEntries?.size ?: 0).toString(),
                    "学期" to (capture?.termName?.take(10)?.ifBlank { "-" } ?: "-"),
                    "首周" to (capture?.semesterStartDate?.ifBlank { "-" } ?: "-"),
                )
                Text(
                    text = detectionMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isScanning -> MaterialTheme.colorScheme.onSurfaceVariant
                        (capture?.curriculumEntries?.isNotEmpty() == true) -> MaterialTheme.colorScheme.primary
                        capture?.errorMessage?.isNotBlank() == true -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = currentUrl,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                androidx.compose.foundation.layout.Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecondaryAction("智慧珞珈首页") {
                        webViewRef?.loadUrl(WhuZhljUrl)
                    }
                    SecondaryAction("教务首页") {
                        webViewRef?.loadUrl(WhuPortalUrl)
                    }
                    SecondaryAction(if (isScanning) "扫描中…" else "重新识别") {
                        refreshCapture()
                    }
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
        }

        AndroidView(
            factory = { context ->
                WebView(context).also { webView ->
                    webViewRef = webView
                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    webView.settings.loadsImagesAutomatically = true
                    webView.settings.userAgentString = webView.settings.userAgentString.replace("; wv", "")

                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webView, true)
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            currentUrl = url.orEmpty()
                            // 页面加载完成后不自动大扫描，避免每次跳转都阻塞 WebView；用户主动点按钮。
                            if (capture == null && url.orEmpty().contains("zhlj.whu.edu.cn")) {
                                refreshCapture()
                            }
                        }
                    }

                    webView.loadUrl(WhuZhljUrl)
                }
            },
            update = { webViewRef = it },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

private fun extractWhuCapture(
    webView: WebView,
    onResult: (ExperimentalWhuPageCapture?, String?) -> Unit,
) {
    webView.evaluateJavascript(WhuCaptureScript) { rawValue ->
        val capture = runCatching {
            val jsonPayload = CaptureJson.decodeFromString<String>(rawValue)
            CaptureJson.decodeFromString<ExperimentalWhuPageCapture>(jsonPayload)
        }.getOrNull()

        if (capture != null) {
            onResult(capture, null)
        } else {
            onResult(null, "脚本未返回有效响应。请确认已经登录智慧珞珈后再点「重新识别」。")
        }
    }
}

// JS 执行策略：同步 XHR 依次拉取当前学期每周的 curriculum，合并去重。
// 18 周 ≈ 18 次请求，整体 3-6s。期间 WebView UI 会轻微卡顿，仅为一次性导入场景。
private val WhuCaptureScript = """
(function () {
  const normalize = (v) => (v || '')
    .replace(/\u00a0/g, ' ')
    .replace(/[ \t]+/g, ' ')
    .replace(/\n+/g, '\n')
    .trim();

  const meta = {
    pageUrl: location.href || '',
    pageTitle: document.title || '',
    source: 'whu-zhlj'
  };

  if (!location.hostname.includes('zhlj.whu.edu.cn')) {
    return JSON.stringify({
      ...meta,
      source: '',
      curriculumEntries: [],
      errorMessage: '当前不是智慧珞珈域名（' + location.hostname + '），请先切到“智慧珞珈首页”完成登录。'
    });
  }

  const syncGet = (url) => {
    try {
      const xhr = new XMLHttpRequest();
      xhr.open('GET', url, false);
      xhr.withCredentials = true;
      xhr.send(null);
      if (xhr.status < 200 || xhr.status >= 300) return null;
      return JSON.parse(xhr.responseText);
    } catch (e) {
      return null;
    }
  };

  const termJson = syncGet('/whdxSchedule/getNearSchoolTerm');
  if (!termJson || !Array.isArray(termJson.data)) {
    return JSON.stringify({
      ...meta,
      curriculumEntries: [],
      errorMessage: '无法读到学期信息（getNearSchoolTerm）。通常是尚未完成统一认证，请登录后再试。'
    });
  }

  const currentTerm = termJson.data.find(function (t) { return Number(t.nowTerm) === 1; });
  if (!currentTerm) {
    return JSON.stringify({
      ...meta,
      curriculumEntries: [],
      errorMessage: '当前日期不在任何有课学期内（可能在寒/暑假）。'
    });
  }

  const startStr = String(currentTerm.termStartTime || '').slice(0, 10);
  const parts = startStr.split('-').map(Number);
  if (parts.length !== 3 || parts.some(isNaN)) {
    return JSON.stringify({
      ...meta,
      curriculumEntries: [],
      errorMessage: '学期开始日解析失败：' + startStr
    });
  }

  const termName = currentTerm.yearTermName || currentTerm.termName || '';
  const weekCount = Math.max(1, Math.min(30, Number(currentTerm.termWeekCount) || 18));
  const startDate = new Date(parts[0], parts[1] - 1, parts[2]);

  const toIso = (d) => {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return y + '-' + m + '-' + day;
  };

  const entriesMap = new Map();
  let scanned = 0;
  for (let w = 0; w < weekCount; w++) {
    const d = new Date(startDate);
    d.setDate(d.getDate() + w * 7);
    const iso = toIso(d);
    const weekJson = syncGet('/whdxIndex/getCurriculum?date=' + iso);
    if (!weekJson || !Array.isArray(weekJson.data)) continue;
    scanned++;
    weekJson.data.forEach(function (dayItem) {
      const dow = Number(dayItem.day || 0);
      if (dow < 1 || dow > 7) return;
      (dayItem.curriculumList || []).forEach(function (c) {
        if (!c || !c.hasClass) return;
        const title = normalize(c.name);
        if (!title) return;
        const entry = {
          dayOfWeek: dow,
          title: title,
          teacher: normalize(c.teacher),
          location: normalize(c.classroom),
          startClass: Number(c.fromClass || 0),
          endClass: Number(c.endClass || 0),
          classCount: Number(c.classCount || 0),
          startWeek: Number(c.fromWeek || 0),
          endWeek: Number(c.endWeek || 0),
          sectionPlan: normalize(c.sectionPlan),
          courseType: normalize(c.courseTypes)
        };
        const key = [entry.dayOfWeek, entry.title, entry.startClass, entry.endClass,
                     entry.startWeek, entry.endWeek, entry.location, entry.teacher].join('|');
        if (!entriesMap.has(key)) entriesMap.set(key, entry);
      });
    });
  }

  const entries = Array.from(entriesMap.values());
  return JSON.stringify({
    ...meta,
    semesterStartDate: startStr,
    termName: termName,
    weekCount: weekCount,
    scannedWeeks: scanned,
    curriculumEntries: entries,
    errorMessage: entries.length === 0
      ? ('已登录，' + termName + ' 读到 0 门课。若刚开学可能还没出课，否则请确认账号归属。')
      : ''
  });
})();
""".trimIndent()
