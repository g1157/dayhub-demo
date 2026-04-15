package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Serializable
private data class AiStructuredPayload(
    val focusScore: Int = 0,
    val focusReasons: List<String> = emptyList(),
    val summaryBullets: List<String> = emptyList(),
    val todayConclusion: List<String> = emptyList(),
    val whatAmIDoing: List<String> = emptyList(),
    val goalAlignment: List<String> = emptyList(),
    val highValueActions: List<String> = emptyList(),
    val lowValueActions: List<String> = emptyList(),
    val learningSignals: List<String> = emptyList(),
    val tomorrowPlan: List<String> = emptyList(),
    val actionChecklist: List<String> = emptyList(),
    val telegramText: String = "",
    val principleViolations: List<String> = emptyList(),
    val principleAlignments: List<String> = emptyList(),
    val contentQuality: List<String> = emptyList(),
    val blindSpots: List<String> = emptyList(),
)

class OpenAiCompatibleRepository(
    private val client: JsonHttpClient,
    private val json: Json,
) {
    suspend fun testConnection(settings: AppSettings): AiConnectivityResult {
        val resolvedUrl = resolveChatCompletionsUrl(settings.openAiBaseUrl)
        val startedAt = System.currentTimeMillis()
        val response = requestCompatibleChatCompletion(settings) { includeJsonResponseFormat ->
            buildConnectionProbeBody(settings, includeJsonResponseFormat)
        }
        val latency = System.currentTimeMillis() - startedAt

        return if (response.isSuccessful) {
            val content = runCatching { extractMessageContent(response.body).take(120) }.getOrDefault("连接成功")
            AiConnectivityResult(
                success = true,
                resolvedUrl = resolvedUrl,
                model = settings.openAiModel,
                latencyMs = latency,
                httpCode = response.code,
                detail = content.ifBlank { "连接成功" },
            )
        } else {
            AiConnectivityResult(
                success = false,
                resolvedUrl = resolvedUrl,
                model = settings.openAiModel,
                latencyMs = latency,
                httpCode = response.code,
                detail = decodeHttpFailure(response),
            )
        }
    }

    suspend fun generateSummary(
        settings: AppSettings,
        context: DailyContext,
        extra: AiExtraContext = AiExtraContext(),
    ): AiSummary {
        val prompt = PromptComposer.buildUserPrompt(settings, context, json, extra)
        val response = requestCompatibleChatCompletion(settings) { includeJsonResponseFormat ->
            buildChatCompletionBody(
                settings = settings,
                prompt = prompt,
                stream = false,
                includeJsonResponseFormat = includeJsonResponseFormat,
            )
        }
        if (!response.isSuccessful) {
            throw IllegalStateException(decodeHttpFailure(response))
        }
        return parsePayloadFromChatBody(response.body).toSummary(context)
    }

    suspend fun generateSummaryStreaming(
        settings: AppSettings,
        context: DailyContext,
        onPreview: (AiStreamPreview) -> Unit,
        extra: AiExtraContext = AiExtraContext(),
    ): AiSummary {
        val requestBody = buildChatCompletionBody(
            settings = settings,
            prompt = PromptComposer.buildUserPrompt(settings, context, json, extra),
            stream = true,
            includeJsonResponseFormat = false,
        )

        val accumulated = StringBuilder()
        val response = client.streamSse(
            url = resolveChatCompletionsUrl(settings.openAiBaseUrl),
            body = requestBody,
            headers = mapOf("Authorization" to "Bearer ${settings.openAiApiKey}"),
            timeoutSeconds = maxOf(settings.openAiTimeoutSeconds, 120),
        ) { data ->
            if (data == "[DONE]") return@streamSse
            val delta = runCatching {
                val choice = json.parseToJsonElement(data).jsonObject["choices"]?.jsonArray.orEmpty()
                    .firstOrNull()
                    ?.asObjectOrNull()
                extractTextContent(choice?.get("delta")?.asObjectOrNull()?.get("content"))
                    ?: extractTextContent(choice?.get("text"))
            }.getOrNull()?.takeIf { it.isNotBlank() }
            if (delta != null) {
                accumulated.append(delta)
                onPreview(
                    buildStreamPreview(
                        rawText = accumulated.toString(),
                        usingStream = true,
                        fallbackMode = false,
                        status = "streaming",
                    ),
                )
            }
        }

        val isSse = response.header("Content-Type").orEmpty().contains("text/event-stream", ignoreCase = true)
        if (!response.isSuccessful) {
            throw IllegalStateException(decodeHttpFailure(response))
        }

        if (!isSse) {
            val payload = parsePayloadFromChatBody(response.body)
            onPreview(
                buildStreamPreview(
                    rawText = json.encodeToString(payload),
                    usingStream = false,
                    fallbackMode = true,
                    status = "fallback",
                ),
            )
            return payload.toSummary(context)
        }

        val payload = json.decodeFromString<AiStructuredPayload>(extractJsonObject(accumulated.toString()))
        onPreview(
            buildStreamPreview(
                rawText = accumulated.toString(),
                usingStream = true,
                fallbackMode = false,
                status = "complete",
            ),
        )
        return payload.toSummary(context)
    }

    internal fun resolveChatCompletionsUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim()
        return when {
            trimmed.endsWith("/chat/completions") -> trimmed
            trimmed.endsWith("/v1") -> "$trimmed/chat/completions"
            trimmed.endsWith("/v1/") -> "${trimmed}chat/completions"
            else -> "${trimmed.trimEnd('/')}/chat/completions"
        }
    }

    private fun buildChatCompletionBody(
        settings: AppSettings,
        prompt: String,
        stream: Boolean,
        includeJsonResponseFormat: Boolean,
    ): JsonObject = buildJsonObject {
        put("model", settings.openAiModel)
        put("temperature", 0.3)
        put("stream", stream)
        putJsonArray("messages") {
            add(
                buildJsonObject {
                    put("role", "system")
                    put("content", "You are a precise analyst. Output JSON only.")
                },
            )
            add(
                buildJsonObject {
                    put("role", "user")
                    put("content", prompt)
                },
            )
        }
        if (!stream && includeJsonResponseFormat) {
            putJsonObject("response_format") {
                put("type", "json_object")
            }
        }
    }

    private fun buildConnectionProbeBody(
        settings: AppSettings,
        includeJsonResponseFormat: Boolean,
    ): JsonObject = buildJsonObject {
        put("model", settings.openAiModel)
        putJsonArray("messages") {
            add(
                buildJsonObject {
                    put("role", "system")
                    put("content", "Return a JSON object only.")
                },
            )
            add(
                buildJsonObject {
                    put("role", "user")
                    put("content", """{"status":"ok"}""")
                },
            )
        }
        put("temperature", 0)
        put("max_tokens", 64)
        if (includeJsonResponseFormat) {
            putJsonObject("response_format") {
                put("type", "json_object")
            }
        }
    }

    private suspend fun requestCompatibleChatCompletion(
        settings: AppSettings,
        buildBody: (includeJsonResponseFormat: Boolean) -> JsonObject,
    ): RawHttpResponse {
        val url = resolveChatCompletionsUrl(settings.openAiBaseUrl)
        val firstResponse = client.requestRaw(
            method = "POST",
            url = url,
            body = buildBody(true).toString(),
            headers = mapOf("Authorization" to "Bearer ${settings.openAiApiKey}"),
            timeoutSeconds = settings.openAiTimeoutSeconds,
        )
        if (!shouldRetryWithoutResponseFormat(firstResponse)) {
            return firstResponse
        }
        return client.requestRaw(
            method = "POST",
            url = url,
            body = buildBody(false).toString(),
            headers = mapOf("Authorization" to "Bearer ${settings.openAiApiKey}"),
            timeoutSeconds = settings.openAiTimeoutSeconds,
        )
    }

    private fun parsePayloadFromChatBody(body: String): AiStructuredPayload {
        return json.decodeFromString(extractJsonObject(extractMessageContent(body)))
    }

    private fun extractMessageContent(body: String): String {
        val root = json.parseToJsonElement(body).jsonObject
        val choice = root["choices"]?.jsonArray.orEmpty().firstOrNull()?.asObjectOrNull()
        return extractTextContent(choice?.get("message")?.asObjectOrNull()?.get("content"))
            ?: extractTextContent(choice?.get("delta")?.asObjectOrNull()?.get("content"))
            ?: extractTextContent(choice?.get("text"))
            ?: extractTextContent(root["output_text"])
            ?: throw IllegalStateException("模型返回中没有可解析的文本内容")
    }

    private fun extractJsonObject(content: String): String {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw IllegalStateException("模型返回内容不是 JSON 对象: ${content.take(200)}")
        }
        return content.substring(start, end + 1)
    }

    private fun buildStreamPreview(
        rawText: String,
        usingStream: Boolean,
        fallbackMode: Boolean,
        status: String,
    ): AiStreamPreview {
        return AiStreamPreview(
            rawText = rawText,
            todayConclusion = extractPartialJsonArray(rawText, "todayConclusion"),
            goalAlignment = extractPartialJsonArray(rawText, "goalAlignment"),
            tomorrowPlan = extractPartialJsonArray(rawText, "tomorrowPlan"),
            actionChecklist = extractPartialJsonArray(rawText, "actionChecklist"),
            focusScore = extractPartialJsonInt(rawText, "focusScore"),
            usingStream = usingStream,
            fallbackMode = fallbackMode,
            status = status,
        )
    }

    private fun extractPartialJsonInt(content: String, key: String): Int? {
        val regex = Regex(""""$key"\s*:\s*(\d{1,3})""")
        return regex.find(content)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun extractTextContent(element: JsonElement?): String? {
        return when (element) {
            null -> null
            is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            is JsonArray -> {
                element.mapNotNull(::extractTextContent)
                    .joinToString(separator = "")
                    .trim()
                    .takeIf { it.isNotBlank() }
            }
            is JsonObject -> {
                element.string("text", "content", "value")?.trim()?.takeIf { it.isNotBlank() }
                    ?: extractTextContent(element["text"])
                    ?: extractTextContent(element["content"])
            }
            else -> null
        }
    }

    private fun extractPartialJsonArray(content: String, key: String): List<String> {
        val keyIndex = content.indexOf("\"$key\"")
        if (keyIndex < 0) return emptyList()
        val arrayStart = content.indexOf('[', keyIndex)
        if (arrayStart < 0) return emptyList()
        val results = mutableListOf<String>()
        val builder = StringBuilder()
        var inString = false
        var escaped = false
        for (index in (arrayStart + 1) until content.length) {
            val char = content[index]
            if (!inString) {
                if (char == ']') break
                if (char == '"') {
                    inString = true
                    builder.clear()
                }
                continue
            }
            if (escaped) {
                builder.append(
                    when (char) {
                        'n' -> '\n'
                        't' -> '\t'
                        'r' -> '\r'
                        else -> char
                    },
                )
                escaped = false
                continue
            }
            when (char) {
                '\\' -> escaped = true
                '"' -> {
                    results += builder.toString().trim()
                    inString = false
                }
                else -> builder.append(char)
            }
        }
        return results.filter { it.isNotBlank() }.take(5)
    }
}

private fun AiStructuredPayload.toSummary(context: DailyContext): AiSummary {
    val fallbackBullets = buildList {
        addAll(todayConclusion)
        addAll(goalAlignment)
        addAll(tomorrowPlan)
    }.map { it.trim() }.filter { it.isNotBlank() }.take(6)

    return AiSummary(
        focusScore = focusScore.coerceIn(0, 100),
        focusReasons = focusReasons.map { it.trim() }.filter { it.isNotBlank() },
        summaryBullets = summaryBullets.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { fallbackBullets },
        todayConclusion = todayConclusion.map { it.trim() }.filter { it.isNotBlank() },
        whatAmIDoing = whatAmIDoing.map { it.trim() }.filter { it.isNotBlank() },
        goalAlignment = goalAlignment.map { it.trim() }.filter { it.isNotBlank() },
        highValueActions = highValueActions.map { it.trim() }.filter { it.isNotBlank() },
        lowValueActions = lowValueActions.map { it.trim() }.filter { it.isNotBlank() },
        learningSignals = learningSignals.map { it.trim() }.filter { it.isNotBlank() },
        tomorrowPlan = tomorrowPlan.map { it.trim() }.filter { it.isNotBlank() },
        actionChecklist = actionChecklist.map { it.trim() }.filter { it.isNotBlank() },
        principleViolations = principleViolations.map { it.trim() }.filter { it.isNotBlank() },
        principleAlignments = principleAlignments.map { it.trim() }.filter { it.isNotBlank() },
        contentQuality = contentQuality.map { it.trim() }.filter { it.isNotBlank() },
        blindSpots = blindSpots.map { it.trim() }.filter { it.isNotBlank() },
        telegramText = telegramText.ifBlank {
            buildString {
                append("【").append(context.dateKey).append("】\n")
                append("Focus Score: ").append(focusScore.coerceIn(0, 100)).append('\n')
                fallbackBullets.take(4).forEach { item ->
                    append("• ").append(item).append('\n')
                }
            }.trim()
        },
    )
}

internal fun shouldRetryWithoutResponseFormat(response: RawHttpResponse): Boolean {
    if (response.isSuccessful || response.code !in setOf(400, 415, 422)) {
        return false
    }
    val body = response.body.lowercase()
    return listOf(
        "response_format",
        "json_object",
        "json schema",
        "unsupported",
        "not support",
        "unknown parameter",
        "extra inputs",
        "additional properties",
    ).any(body::contains)
}

internal fun decodeHttpFailure(response: RawHttpResponse): String {
    val jsonObject = runCatching { Json.parseToJsonElement(response.body).jsonObject }.getOrNull()
    val nestedError = jsonObject?.get("error")?.asObjectOrNull()
    val message = jsonObject?.string("message", "detail", "description")
        ?: nestedError?.string("message", "detail", "type", "code")
    return buildString {
        append("HTTP ").append(response.code)
        if (!message.isNullOrBlank()) {
            append(": ").append(message)
        } else if (response.body.isNotBlank()) {
            append(": ").append(response.body.take(200))
        }
    }
}
