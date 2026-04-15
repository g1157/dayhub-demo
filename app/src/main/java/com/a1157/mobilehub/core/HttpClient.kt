package com.a1157.mobilehub.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()

data class RawHttpResponse(
    val code: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
) {
    val isSuccessful: Boolean
        get() = code in 200..299

    fun header(name: String): String? {
        return headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }
}

class JsonHttpClient(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    suspend fun getJson(
        url: String,
        headers: Map<String, String> = emptyMap(),
        timeoutSeconds: Int? = null,
    ): JsonElement {
        val response = requestRaw("GET", url, null, headers, timeoutSeconds)
        if (!response.isSuccessful) {
            throw IllegalStateException("GET $url failed with HTTP ${response.code}: ${response.body.take(200)}")
        }
        return parseJson(response.body)
    }

    suspend fun postJson(
        url: String,
        body: JsonElement = JsonObject(emptyMap()),
        headers: Map<String, String> = emptyMap(),
        timeoutSeconds: Int? = null,
    ): JsonElement {
        val response = requestRaw("POST", url, body.toString(), headers, timeoutSeconds)
        if (!response.isSuccessful) {
            throw IllegalStateException("POST $url failed with HTTP ${response.code}: ${response.body.take(200)}")
        }
        return parseJson(response.body)
    }

    suspend fun putJson(
        url: String,
        body: JsonElement,
        headers: Map<String, String> = emptyMap(),
        timeoutSeconds: Int? = null,
    ): JsonElement {
        val response = requestRaw("PUT", url, body.toString(), headers, timeoutSeconds)
        if (!response.isSuccessful) {
            throw IllegalStateException("PUT $url failed with HTTP ${response.code}: ${response.body.take(200)}")
        }
        return parseJson(response.body)
    }

    suspend fun requestRaw(
        method: String,
        url: String,
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
        timeoutSeconds: Int? = null,
    ): RawHttpResponse = withContext(Dispatchers.IO) {
        val effectiveClient = effectiveClient(timeoutSeconds)
        effectiveClient.newCall(buildRequest(method, url, body, headers)).execute().use { response ->
            RawHttpResponse(
                code = response.code,
                body = response.body?.string().orEmpty(),
                headers = response.headers.toMultimap().mapValues { (_, values) -> values.joinToString(",") },
            )
        }
    }

    suspend fun streamSse(
        url: String,
        body: JsonElement,
        headers: Map<String, String> = emptyMap(),
        timeoutSeconds: Int? = null,
        onData: (String) -> Unit,
    ): RawHttpResponse = withContext(Dispatchers.IO) {
        val effectiveClient = effectiveClient(timeoutSeconds)
        effectiveClient.newCall(buildRequest("POST", url, body.toString(), headers)).execute().use { response ->
            val responseHeaders = response.headers.toMultimap().mapValues { (_, values) -> values.joinToString(",") }
            val contentType = response.header("Content-Type").orEmpty()
            val responseBody = response.body ?: return@use RawHttpResponse(
                code = response.code,
                body = "",
                headers = responseHeaders,
            )

            if (!contentType.contains("text/event-stream", ignoreCase = true)) {
                return@use RawHttpResponse(
                    code = response.code,
                    body = responseBody.string(),
                    headers = responseHeaders,
                )
            }

            val rawBuffer = StringBuilder()
            val source = responseBody.source()
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                rawBuffer.appendLine(line)
                if (line.startsWith("data:")) {
                    onData(line.removePrefix("data:").trim())
                }
            }

            RawHttpResponse(
                code = response.code,
                body = rawBuffer.toString(),
                headers = responseHeaders,
            )
        }
    }

    private fun buildRequest(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String>,
    ): Request {
        val requestBody = when {
            method == "GET" || method == "HEAD" || method == "OPTIONS" -> null
            body == null -> "{}".toRequestBody(JsonMediaType)
            else -> body.toRequestBody(JsonMediaType)
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .method(method, requestBody)

        headers.forEach { (key, value) ->
            if (value.isNotBlank()) {
                requestBuilder.addHeader(key, value)
            }
        }

        return requestBuilder.build()
    }

    private fun effectiveClient(timeoutSeconds: Int?): OkHttpClient {
        val safeTimeout = timeoutSeconds?.coerceAtLeast(5) ?: return okHttpClient
        return okHttpClient.newBuilder()
            .connectTimeout(safeTimeout.toLong(), TimeUnit.SECONDS)
            .readTimeout(safeTimeout.toLong(), TimeUnit.SECONDS)
            .writeTimeout(safeTimeout.toLong(), TimeUnit.SECONDS)
            .callTimeout(safeTimeout.toLong(), TimeUnit.SECONDS)
            .build()
    }

    private fun parseJson(body: String): JsonElement {
        if (body.isBlank()) {
            return JsonNull
        }
        return json.parseToJsonElement(body)
    }
}
