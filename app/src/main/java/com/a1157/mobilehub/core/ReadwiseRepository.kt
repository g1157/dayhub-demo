package com.a1157.mobilehub.core

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val ReadwiseZoneId: ZoneId = ZoneId.of("Asia/Shanghai")
private const val ReadwiseBooksUrl = "https://readwise.io/api/v2/books/?page_size=100"

class ReadwiseRepository(
    private val client: JsonHttpClient,
) {
    suspend fun fetchSnapshot(
        token: String,
        pageSize: Int,
        windowDays: Int,
    ): ReadwiseSnapshot {
        val safeWindowDays = windowDays.coerceAtLeast(1)
        if (token.isBlank()) return ReadwiseSnapshot(sourceWindowDays = safeWindowDays)

        val safePageSize = pageSize.coerceIn(1, 1000)
        val since = LocalDate.now(ReadwiseZoneId)
            .minusDays(safeWindowDays.toLong())
            .toString() + "T00:00:00Z"
        val highlightsUrl = "https://readwise.io/api/v2/highlights/?" +
            "highlighted_at__gt=${URLEncoder.encode(since, StandardCharsets.UTF_8.name())}" +
            "&page_size=$safePageSize"

        val highlightRoot = client.getJson(
            url = highlightsUrl,
            headers = mapOf("Authorization" to "Token $token"),
        ).jsonObject

        val highlights = highlightRoot["results"]?.jsonArray.orEmpty().mapNotNull { item ->
            item.asObjectOrNull()?.let { json ->
                val highlightedAt = json.string("highlighted_at", "updated", "created")
                ReadwiseHighlight(
                    id = json.string("id") ?: return@let null,
                    text = json.string("text") ?: return@let null,
                    bookId = json.string("book_id"),
                    title = json.string("book_title", "title"),
                    author = json.string("author"),
                    category = json.string("category"),
                    sourceUrl = json.string("readwise_url", "source_url", "url"),
                    note = json.string("note"),
                    highlightedAt = highlightedAt,
                    highlightedDate = highlightedAt?.take(10),
                )
            }
        }

        val relatedBookIds = highlights.mapNotNull { it.bookId }.toSet()
        val books = runCatching {
            client.getJson(
                url = ReadwiseBooksUrl,
                headers = mapOf("Authorization" to "Token $token"),
            ).jsonObject["results"]?.jsonArray.orEmpty()
                .mapNotNull { item ->
                    item.asObjectOrNull()?.let { json ->
                        val id = json.string("id") ?: return@let null
                        if (relatedBookIds.isNotEmpty() && id !in relatedBookIds) {
                            return@let null
                        }
                        ReadwiseBook(
                            id = id,
                            title = json.string("title") ?: return@let null,
                            author = json.string("author"),
                            coverImageUrl = json.string("cover_image_url"),
                            category = json.string("category"),
                            source = json.string("source"),
                        )
                    }
                }
        }.getOrDefault(emptyList())

        val grouped = highlights
            .groupBy { it.highlightedDate ?: "unknown" }
            .toSortedMap(compareByDescending { it })
            .map { (dateKey, items) ->
                ReadwiseDayGroup(
                    dateKey = dateKey,
                    highlights = items.sortedByDescending { it.highlightedAt.orEmpty() },
                )
            }
        val dailyCounts = grouped
            .filter { it.dateKey != "unknown" }
            .map { group ->
                ReadwiseDailyCount(
                    dateKey = group.dateKey,
                    highlightCount = group.highlights.size,
                )
            }
        val todayKey = LocalDate.now(ReadwiseZoneId).toString()

        return ReadwiseSnapshot(
            lastUpdated = ZonedDateTime.now(ReadwiseZoneId).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            sourceWindowDays = safeWindowDays,
            highlights = highlights.sortedByDescending { it.highlightedAt.orEmpty() },
            groupedHighlights = grouped,
            books = books,
            dailyCounts = dailyCounts,
            stats = ReadwiseStats(
                total = highlights.size,
                days = grouped.count { it.dateKey != "unknown" },
                todayTotal = grouped.firstOrNull { it.dateKey == todayKey }?.highlights?.size ?: 0,
            ),
        )
    }
}
