package com.a1157.mobilehub.core

import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private data class GithubInspection(
    val owner: String,
    val repo: String,
    val branch: String,
    val targetPath: String,
    val repoHttpCode: Int? = null,
    val branchHttpCode: Int? = null,
    val contentHttpCode: Int? = null,
    val existingSha: String? = null,
    val success: Boolean = false,
    val detail: String = "",
    val responseSnippet: String = "",
    val conclusion: String = "",
)

class TelegramRepository(
    private val client: JsonHttpClient,
) {
    suspend fun sendSummary(
        botToken: String,
        chatId: String,
        text: String,
    ): TelegramDeliveryResult {
        val root = client.postJson(
            url = "https://api.telegram.org/bot$botToken/sendMessage",
            body = buildJsonObject {
                put("chat_id", chatId)
                put("text", text.take(3800))
                put("disable_web_page_preview", true)
            },
        ).jsonObject

        val ok = root.bool("ok") ?: true
        val detail = root.string("description") ?: if (ok) "Telegram 推送成功" else "Telegram 推送失败"
        return TelegramDeliveryResult(success = ok, detail = detail)
    }
}

class GithubRepository(
    private val client: JsonHttpClient,
) {
    suspend fun testWriteAccess(
        settings: AppSettings,
        timestampEpochMs: Long,
    ): GithubProbeResult {
        val inspection = inspectTarget(settings, timestampEpochMs)
        return GithubProbeResult(
            success = inspection.success,
            owner = inspection.owner,
            repo = inspection.repo,
            branch = inspection.branch,
            targetPath = inspection.targetPath,
            repoHttpCode = inspection.repoHttpCode,
            branchHttpCode = inspection.branchHttpCode,
            contentHttpCode = inspection.contentHttpCode,
            detail = inspection.detail,
            responseSnippet = inspection.responseSnippet,
            conclusion = inspection.conclusion,
        )
    }

    suspend fun syncMarkdown(
        settings: AppSettings,
        markdown: String,
        timestampEpochMs: Long,
    ): GithubSyncResult {
        val inspection = inspectTarget(settings, timestampEpochMs)
        if (inspection.repoHttpCode !in 200..299 || inspection.branchHttpCode !in 200..299) {
            return GithubSyncResult(
                success = false,
                path = inspection.targetPath,
                detail = inspection.detail,
                httpCode = inspection.branchHttpCode ?: inspection.repoHttpCode,
                operation = "lookup",
                responseSnippet = inspection.responseSnippet,
                repoHttpCode = inspection.repoHttpCode,
                branchHttpCode = inspection.branchHttpCode,
                contentHttpCode = inspection.contentHttpCode,
                conclusion = inspection.conclusion,
            )
        }

        if (inspection.contentHttpCode != null && inspection.contentHttpCode !in listOf(200, 404)) {
            return GithubSyncResult(
                success = false,
                path = inspection.targetPath,
                detail = inspection.detail,
                httpCode = inspection.contentHttpCode,
                operation = "lookup",
                responseSnippet = inspection.responseSnippet,
                repoHttpCode = inspection.repoHttpCode,
                branchHttpCode = inspection.branchHttpCode,
                contentHttpCode = inspection.contentHttpCode,
                conclusion = inspection.conclusion,
            )
        }

        val encodedPath = encodePath(inspection.targetPath)
        val apiBase = "https://api.github.com/repos/${settings.githubOwner}/${settings.githubRepo}/contents/$encodedPath"
        val operation = if (inspection.existingSha == null) "create" else "update"
        val putResponse = client.requestRaw(
            method = "PUT",
            url = apiBase,
            body = buildJsonObject {
                put("message", PathTemplateRenderer.render(settings.githubCommitMessageTemplate, timestampEpochMs))
                put("content", Base64.encodeToString(markdown.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                put("branch", settings.githubBranch)
                inspection.existingSha?.let { put("sha", it) }
            }.toString(),
            headers = githubHeaders(settings.githubToken),
        )

        if (!putResponse.isSuccessful) {
            return GithubSyncResult(
                success = false,
                path = inspection.targetPath,
                detail = decodeHttpFailure(putResponse),
                httpCode = putResponse.code,
                operation = operation,
                responseSnippet = putResponse.body.take(240),
                repoHttpCode = inspection.repoHttpCode,
                branchHttpCode = inspection.branchHttpCode,
                contentHttpCode = inspection.contentHttpCode,
                conclusion = when {
                    putResponse.code == 403 -> "token 没有 Contents 写入权限"
                    putResponse.code == 404 -> "写入阶段返回 404，通常是 token 对目标仓库被隐藏或 branch/path 被服务器拒绝"
                    else -> "GitHub 写入失败"
                },
            )
        }

        val responseObject = Json.parseToJsonElement(putResponse.body).jsonObject
        return GithubSyncResult(
            success = true,
            path = inspection.targetPath,
            commitSha = responseObject["commit"]?.asObjectOrNull()?.string("sha"),
            detail = if (inspection.existingSha == null) "已创建新 Markdown 文件" else "已更新现有 Markdown 文件",
            httpCode = putResponse.code,
            operation = operation,
            responseSnippet = "",
            repoHttpCode = inspection.repoHttpCode,
            branchHttpCode = inspection.branchHttpCode,
            contentHttpCode = inspection.contentHttpCode,
            conclusion = if (inspection.existingSha == null) "路径原本不存在，本次已成功创建" else "路径存在，本次已成功更新",
        )
    }

    private suspend fun inspectTarget(
        settings: AppSettings,
        timestampEpochMs: Long,
    ): GithubInspection {
        val headers = githubHeaders(settings.githubToken)
        val owner = settings.githubOwner.trim()
        val repo = settings.githubRepo.trim()
        val branch = settings.githubBranch.trim()
        val targetPath = normalizeRelativePath(PathTemplateRenderer.render(settings.githubBasePathTemplate, timestampEpochMs))
        val baseApi = "https://api.github.com/repos/$owner/$repo"

        val repoResponse = client.requestRaw(
            method = "GET",
            url = baseApi,
            headers = headers,
        )
        if (!repoResponse.isSuccessful) {
            return GithubInspection(
                owner = owner,
                repo = repo,
                branch = branch,
                targetPath = targetPath,
                repoHttpCode = repoResponse.code,
                detail = decodeHttpFailure(repoResponse),
                responseSnippet = repoResponse.body.take(240),
                conclusion = when (repoResponse.code) {
                    401 -> "token 无效或未被 GitHub 接受"
                    403 -> "token 没有访问仓库元数据的权限"
                    404 -> "owner/repo 不存在，或 token 无法访问该仓库"
                    else -> "仓库检查失败"
                },
            )
        }

        val branchResponse = client.requestRaw(
            method = "GET",
            url = "$baseApi/branches/${URLEncoder.encode(branch, StandardCharsets.UTF_8.name())}",
            headers = headers,
        )
        if (!branchResponse.isSuccessful) {
            return GithubInspection(
                owner = owner,
                repo = repo,
                branch = branch,
                targetPath = targetPath,
                repoHttpCode = repoResponse.code,
                branchHttpCode = branchResponse.code,
                detail = decodeHttpFailure(branchResponse),
                responseSnippet = branchResponse.body.take(240),
                conclusion = when (branchResponse.code) {
                    401 -> "token 无效或未被 GitHub 接受"
                    403 -> "token 可以访问仓库，但不能读取该分支"
                    404 -> "分支不存在"
                    else -> "分支检查失败"
                },
            )
        }

        val encodedPath = encodePath(targetPath)
        val contentResponse = client.requestRaw(
            method = "GET",
            url = "$baseApi/contents/$encodedPath?ref=${URLEncoder.encode(branch, StandardCharsets.UTF_8.name())}",
            headers = headers,
        )

        return GithubInspection(
            owner = owner,
            repo = repo,
            branch = branch,
            targetPath = targetPath,
            repoHttpCode = repoResponse.code,
            branchHttpCode = branchResponse.code,
            contentHttpCode = contentResponse.code,
            existingSha = if (contentResponse.isSuccessful) {
                Json.parseToJsonElement(contentResponse.body).jsonObject.string("sha")
            } else {
                null
            },
            success = contentResponse.isSuccessful || contentResponse.code == 404,
            detail = when {
                contentResponse.code == 404 -> "仓库和分支可访问，目标路径当前不存在，首次同步会创建文件"
                contentResponse.isSuccessful -> "仓库、分支和目标路径检查通过"
                else -> decodeHttpFailure(contentResponse)
            },
            responseSnippet = contentResponse.body.take(240),
            conclusion = when {
                contentResponse.code == 404 -> "路径不存在，但 repo/branch 正常"
                contentResponse.code == 403 -> "token 没有 Contents 读取权限"
                contentResponse.code == 401 -> "token 无效或未被 GitHub 接受"
                contentResponse.isSuccessful -> "repo、branch、path 均可访问"
                else -> "目标路径检查失败"
            },
        )
    }

    private fun normalizeRelativePath(path: String): String {
        return path.replace('\\', '/').trim().trim('/')
    }

    private fun githubHeaders(token: String): Map<String, String> {
        return mapOf(
            "Accept" to "application/vnd.github+json",
            "Authorization" to "Bearer $token",
            "X-GitHub-Api-Version" to "2022-11-28",
        )
    }

    private fun encodePath(path: String): String {
        return path.split('/').filter { it.isNotBlank() }.joinToString("/") { part ->
            URLEncoder.encode(part, StandardCharsets.UTF_8.name()).replace("+", "%20")
        }
    }
}
