package com.a1157.mobilehub.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Full-screen WebView login for Bilibili.
 * After the user logs in, automatically extracts SESSDATA from cookies.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BilibiliLoginScreen(
    onSessionObtained: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var sessdata by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("登录B站", style = MaterialTheme.typography.titleMedium) },
            navigationIcon = {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            },
            actions = {
                if (sessdata != null) {
                    TextButton(onClick = { onSessionObtained(sessdata!!) }) {
                        Text("已获取，点击保存")
                    }
                }
            },
        )

        if (sessdata != null) {
            Text(
                text = "已成功获取 SESSDATA，点击右上角「保存」",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = settings.userAgentString
                        .replace("; wv", "")  // Pretend to be a real browser

                    // Allow cookies
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(this, true)

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            currentUrl = url ?: ""

                            // After each page load, check for SESSDATA cookie
                            val cookies = CookieManager.getInstance()
                                .getCookie("https://bilibili.com")
                            if (cookies != null) {
                                val extracted = extractSessdata(cookies)
                                if (extracted != null && sessdata == null) {
                                    sessdata = extracted
                                }
                            }

                            // Also check .bilibili.com
                            val cookies2 = CookieManager.getInstance()
                                .getCookie("https://www.bilibili.com")
                            if (cookies2 != null) {
                                val extracted = extractSessdata(cookies2)
                                if (extracted != null && sessdata == null) {
                                    sessdata = extracted
                                }
                            }
                        }
                    }

                    loadUrl("https://passport.bilibili.com/login")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

/**
 * Extract SESSDATA value from a cookie string like:
 * "sid=abc123; SESSDATA=xxx; bili_jct=yyy; ..."
 */
private fun extractSessdata(cookieString: String): String? {
    return cookieString
        .split(";")
        .map { it.trim() }
        .find { it.startsWith("SESSDATA=", ignoreCase = true) }
        ?.substringAfter("=")
        ?.takeIf { it.isNotBlank() }
}
