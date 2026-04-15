package com.a1157.mobilehub.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private val QuotaKeywords = listOf(
    "quota exhausted",
    "insufficient_quota",
    "quota_exceeded",
    "usage_limit_reached",
    "free allocated quota exceeded",
    "resource_exhausted",
    "model_cooldown",
    "额度已用完",
    "配额已用完",
    "配额不足",
)

private val UnauthorizedKeywords = listOf(
    "unauthorized",
    "forbidden",
    "access denied",
    "permission denied",
    "invalid api key",
    "invalid token",
    "auth failed",
)

object CliProxyPayloadParser {
    fun parseCredentialCount(payload: String): Int? {
        return parseCredentialStats(payload)?.total
    }

    fun parseCredentialStats(payload: String): CliProxyCredentialStats? {
        if (payload.isBlank()) return null
        val json = runCatching { Json.parseToJsonElement(payload) }.getOrNull() ?: return null
        val items = extractItems(json)
        if (items == null) {
            val root = json as? JsonObject ?: return null
            val total = root.int("count") ?: root.int("total") ?: return null
            return CliProxyCredentialStats(total = total, unknown = total)
        }

        var available = 0
        var unauthorized = 0
        var quotaExhausted = 0
        var disabled = 0
        var unknown = 0
        val sampleIssues = mutableListOf<String>()

        items.forEach { item ->
            val objectItem = item.asObjectOrNull() ?: return@forEach
            val statusBlob = buildString {
                append(objectItem.string("status").orEmpty()).append(' ')
                append(objectItem.string("status_message").orEmpty()).append(' ')
                append(objectItem.string("detail").orEmpty()).append(' ')
                append(objectItem.string("error").orEmpty())
            }.trim().lowercase()

            val name = objectItem.string("name", "id", "account", "email").orEmpty().ifBlank { "unknown" }
            val isDisabled = objectItem.bool("disabled") == true
            val isUnavailable = objectItem.bool("unavailable") == true
            val isQuota = matchesAny(statusBlob, QuotaKeywords)
            val isUnauthorized = !isQuota && matchesAny(statusBlob, UnauthorizedKeywords)
            val isHealthyText = statusBlob.contains("ok") || statusBlob.contains("ready") || statusBlob.contains("active")
            val isErrorText = statusBlob.contains("error") || statusBlob.contains("fail")

            when {
                isDisabled -> {
                    disabled += 1
                    if (sampleIssues.size < 3) sampleIssues += "$name: disabled"
                }

                isQuota -> {
                    quotaExhausted += 1
                    if (sampleIssues.size < 3) sampleIssues += "$name: quota exhausted"
                }

                isUnauthorized -> {
                    unauthorized += 1
                    if (sampleIssues.size < 3) sampleIssues += "$name: unauthorized"
                }

                isUnavailable || isErrorText -> {
                    unknown += 1
                    if (sampleIssues.size < 3) {
                        val detail = statusBlob.ifBlank { "unknown error" }.take(64)
                        sampleIssues += "$name: $detail"
                    }
                }

                isHealthyText || statusBlob.isBlank() -> {
                    available += 1
                }

                else -> {
                    unknown += 1
                    if (sampleIssues.size < 3) sampleIssues += "$name: ${statusBlob.take(64)}"
                }
            }
        }

        return CliProxyCredentialStats(
            total = items.size,
            available = available,
            unauthorized = unauthorized,
            quotaExhausted = quotaExhausted,
            disabled = disabled,
            unknown = unknown,
            sampleIssues = sampleIssues,
        )
    }

    private fun extractItems(element: JsonElement): List<JsonElement>? {
        return when (element) {
            is JsonArray -> element
            is JsonObject -> {
                element["files"] as? JsonArray
                    ?: element["auth_files"] as? JsonArray
                    ?: element["items"] as? JsonArray
                    ?: element["data"] as? JsonArray
                    ?: element["results"] as? JsonArray
            }

            else -> null
        }?.toList()
    }

    private fun matchesAny(text: String, keywords: List<String>): Boolean {
        if (text.isBlank()) return false
        return keywords.any { keyword -> text.contains(keyword, ignoreCase = true) }
    }
}

class CliProxyMonitorRepository(
    private val client: JsonHttpClient,
) {
    suspend fun fetchStatus(settings: AppSettings): CliProxyStatus {
        if (settings.cliproxyBaseUrl.isBlank()) {
            return CliProxyStatus(
                state = CliProxyState.NOT_CONFIGURED,
                detail = "未配置 CLIProxyAPI Base URL",
            )
        }

        val baseUrl = settings.cliproxyBaseUrl.trimEnd('/')
        val healthResponse = runCatching {
            client.requestRaw(
                method = "GET",
                url = joinUrl(baseUrl, settings.cliproxyHealthPath.ifBlank { Defaults.CliProxyHealthPath }),
            )
        }.getOrElse {
            return CliProxyStatus(
                state = CliProxyState.UNHEALTHY,
                baseUrl = baseUrl,
                detail = it.message ?: "健康检查失败",
            )
        }

        if (settings.cliproxyManagementKey.isBlank()) {
            return CliProxyStatus(
                state = if (healthResponse.code in 200..399) CliProxyState.PARTIAL else CliProxyState.UNHEALTHY,
                baseUrl = baseUrl,
                healthCode = healthResponse.code,
                detail = "缺少管理口令，无法读取 auth-files",
            )
        }

        val authHeaders = mapOf("Authorization" to "Bearer ${settings.cliproxyManagementKey}")
        var managementResponse = client.requestRaw(
            method = "GET",
            url = joinUrl(baseUrl, settings.cliproxyAuthFilesPath.ifBlank { Defaults.CliProxyAuthFilesPath }),
            headers = authHeaders,
        )

        if (managementResponse.code == 405) {
            managementResponse = client.requestRaw(
                method = "OPTIONS",
                url = joinUrl(baseUrl, settings.cliproxyAuthFilesPath.ifBlank { Defaults.CliProxyAuthFilesPath }),
                headers = authHeaders,
            )
        }

        val credentialStats = CliProxyPayloadParser.parseCredentialStats(managementResponse.body) ?: CliProxyCredentialStats()
        val state = when {
            managementResponse.code == 401 || managementResponse.code == 403 -> CliProxyState.AUTH_FAILED
            healthResponse.code !in 200..399 -> CliProxyState.UNHEALTHY
            managementResponse.code in 200..299 -> CliProxyState.HEALTHY
            else -> CliProxyState.PARTIAL
        }

        val detail = when (state) {
            CliProxyState.AUTH_FAILED -> "管理口令无效或权限不足"
            CliProxyState.HEALTHY -> {
                when {
                    credentialStats.total == 0 -> "服务可达，管理接口可访问，但当前没有凭证"
                    credentialStats.sampleIssues.isNotEmpty() -> {
                        "服务可达，可用 ${credentialStats.available}/${credentialStats.total}，异常示例: ${
                            credentialStats.sampleIssues.joinToString("; ")
                        }"
                    }

                    else -> "服务可达，管理接口可访问"
                }
            }

            CliProxyState.UNHEALTHY -> "健康检查失败"
            CliProxyState.PARTIAL -> "服务可达，但管理接口返回 ${managementResponse.code}"
            CliProxyState.NOT_CONFIGURED -> "未配置"
        }

        return CliProxyStatus(
            state = state,
            baseUrl = baseUrl,
            healthCode = healthResponse.code,
            managementCode = managementResponse.code,
            credentialCount = credentialStats.total,
            credentialStats = credentialStats,
            detail = detail,
        )
    }
}

internal fun joinUrl(baseUrl: String, path: String): String {
    val trimmedPath = path.trim()
    if (trimmedPath.startsWith("http://") || trimmedPath.startsWith("https://")) {
        return trimmedPath
    }
    return "${baseUrl.trimEnd('/')}/${trimmedPath.trimStart('/')}"
}
