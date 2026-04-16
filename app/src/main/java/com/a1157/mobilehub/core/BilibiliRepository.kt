package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable
data class BilibiliHistoryItem(
    val title: String,
    val authorName: String,
    val authorFace: String? = null,
    val viewAt: Long,               // unix seconds
    val coverUrl: String? = null,
    val duration: Int = 0,          // total seconds
    val progress: Int = 0,          // seconds watched, -1 = finished
    val watchedSeconds: Int = 0,    // resolved: if progress=-1, use duration
    val tagName: String? = null,
    val bvid: String = "",
    val badge: String = "",         // "archive" / "pgc" / "live" / "article"
)

@Serializable
data class BilibiliSnapshot(
    val lastUpdated: String? = null,
    val todayItems: List<BilibiliHistoryItem> = emptyList(),
    val totalWatchSeconds: Long = 0L,
    val videoCount: Int = 0,
    val topAuthors: List<BilibiliAuthorStat> = emptyList(),
)

@Serializable
data class BilibiliAuthorStat(
    val name: String,
    val count: Int,
    val totalSeconds: Long,
)

class BilibiliRepository(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    companion object {
        private const val HISTORY_URL = "https://api.bilibili.com/x/web-interface/history/cursor"
        private val ZONE_ID = ZoneId.of("Asia/Shanghai")
    }

    /**
     * Fetch viewing history for a date range.
     * @param sessdata SESSDATA cookie
     * @param startDateKey earliest date to include (yyyy-MM-dd), inclusive
     * @param endDateKey latest date to include (yyyy-MM-dd), inclusive (usually today)
     */
    suspend fun fetchHistory(sessdata: String, startDateKey: String, endDateKey: String): BilibiliSnapshot {
        if (sessdata.isBlank()) {
            return BilibiliSnapshot(lastUpdated = endDateKey)
        }

        val items = mutableListOf<BilibiliHistoryItem>()
        var maxId = 0L
        var viewAt = 0L
        var hasMore = true
        var pageCount = 0

        while (hasMore && pageCount < 30) {
            pageCount++
            val url = buildString {
                append(HISTORY_URL)
                append("?ps=20")
                if (maxId > 0) {
                    append("&max=$maxId&view_at=$viewAt")
                }
            }

            val request = Request.Builder()
                .url(url)
                .header("Cookie", "SESSDATA=$sessdata")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36")
                .header("Referer", "https://www.bilibili.com")
                .get()
                .build()

            val responseBody = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw RuntimeException("Bilibili API error: ${response.code}")
                    }
                    response.body?.string() ?: throw RuntimeException("Empty response")
                }
            }

            val root = json.parseToJsonElement(responseBody).jsonObject
            val code = root["code"]?.jsonPrimitive?.int ?: -1
            if (code != 0) {
                val message = root["message"]?.jsonPrimitive?.content ?: "Unknown error"
                throw RuntimeException("Bilibili API: $message (code=$code)")
            }

            val data = root["data"]?.jsonObject ?: break
            val cursor = data["cursor"]?.jsonObject
            val list = data["list"]?.jsonArray ?: break

            if (list.isEmpty()) {
                break
            }

            for (item in list) {
                val obj = item.jsonObject
                val itemViewAt = obj["view_at"]?.jsonPrimitive?.long ?: continue
                val itemDateKey = Instant.ofEpochSecond(itemViewAt)
                    .atZone(ZONE_ID)
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))

                if (itemDateKey < startDateKey) {
                    hasMore = false
                    break
                }

                if (itemDateKey in startDateKey..endDateKey) {
                    val history = obj["history"]?.jsonObject
                    val business = history?.get("business")?.jsonPrimitive?.content ?: "archive"
                    val duration = obj["duration"]?.jsonPrimitive?.int ?: 0
                    val progress = obj["progress"]?.jsonPrimitive?.int ?: 0
                    val watchedSeconds = when {
                        progress < 0 -> duration
                        progress > 0 -> progress
                        else -> 0
                    }

                    val cover = obj["cover"]?.jsonPrimitive?.content
                        ?: obj["covers"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content

                    val showTitle = obj["show_title"]?.jsonPrimitive?.content ?: ""
                    val title = obj["title"]?.jsonPrimitive?.content ?: showTitle.ifBlank { "Unknown" }
                    val displayTitle = if (showTitle.isNotBlank() && showTitle != title) "$title · $showTitle" else title

                    items.add(
                        BilibiliHistoryItem(
                            title = displayTitle,
                            authorName = obj["author_name"]?.jsonPrimitive?.content ?: "Unknown",
                            authorFace = obj["author_face"]?.jsonPrimitive?.content,
                            viewAt = itemViewAt,
                            coverUrl = cover,
                            duration = duration,
                            progress = progress,
                            watchedSeconds = watchedSeconds,
                            tagName = obj["tag_name"]?.jsonPrimitive?.content,
                            bvid = history?.get("bvid")?.jsonPrimitive?.content ?: "",
                            badge = business,
                        ),
                    )
                }
            }

            maxId = cursor?.get("max")?.jsonPrimitive?.long ?: 0L
            viewAt = cursor?.get("view_at")?.jsonPrimitive?.long ?: 0L

            if (maxId == 0L) hasMore = false
        }

        // Aggregate author stats
        val authorStats = items
            .groupBy { it.authorName }
            .map { (name, group) ->
                BilibiliAuthorStat(
                    name = name,
                    count = group.size,
                    totalSeconds = group.sumOf { it.watchedSeconds.toLong() },
                )
            }
            .sortedByDescending { it.totalSeconds }

        return BilibiliSnapshot(
            lastUpdated = endDateKey,
            todayItems = items.sortedByDescending { it.viewAt },
            totalWatchSeconds = items.sumOf { it.watchedSeconds.toLong() },
            videoCount = items.size,
            topAuthors = authorStats.take(5),
        )
    }

    /** Convenience: fetch today only. */
    suspend fun fetchTodayHistory(sessdata: String, todayDateKey: String): BilibiliSnapshot {
        return fetchHistory(sessdata, todayDateKey, todayDateKey)
    }
}
