package com.a1157.mobilehub.core

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private const val MaimemoBaseUrl = "https://open.maimemo.com/open/api/v1"

private data class MaimemoEnrichment(
    val interpretationPreview: List<String> = emptyList(),
    val notePreview: List<String> = emptyList(),
    val phrasePreview: List<MaimemoPhrasePreview> = emptyList(),
)

class MaimemoRepository(
    private val client: JsonHttpClient,
) {
    suspend fun fetchSnapshot(
        token: String,
        todayLimit: Int,
        recordLimit: Int,
        focusLimit: Int,
        enrichLimit: Int,
        windowDays: Int,
    ): MaimemoSnapshot = coroutineScope {
        val safeWindowDays = windowDays.coerceAtLeast(1)
        if (token.isBlank()) {
            return@coroutineScope MaimemoSnapshot(sourceWindowDays = safeWindowDays)
        }

        val headers = mapOf(
            "Authorization" to "Bearer $token",
            "Accept" to "application/json",
            "Content-Type" to "application/json",
        )

        val progressDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.postJson(
                        url = "$MaimemoBaseUrl/study/get_study_progress",
                        headers = headers,
                    ),
                )
            }
        }
        val todayDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.postJson(
                        url = "$MaimemoBaseUrl/study/get_today_items",
                        body = buildJsonObject {
                            put("limit", todayLimit.coerceIn(1, 500))
                        },
                        headers = headers,
                    ),
                )
            }
        }
        val recordsDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.postJson(
                        url = "$MaimemoBaseUrl/study/query_study_records",
                        body = buildJsonObject {
                            put("limit", recordLimit.coerceIn(1, 500))
                        },
                        headers = headers,
                    ),
                )
            }
        }
        val nextCountDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.postJson(
                        url = "$MaimemoBaseUrl/study/query_study_records",
                        body = buildNextThreeDaysQuery(),
                        headers = headers,
                    ),
                )
            }
        }

        val progressRoot = progressDeferred.await().getOrNull()
        val todayRoot = todayDeferred.await().getOrNull()
        val recordsRoot = recordsDeferred.await().getOrNull()
        val nextCountRoot = nextCountDeferred.await().getOrNull()

        if (progressRoot == null && todayRoot == null && recordsRoot == null && nextCountRoot == null) {
            throw IllegalStateException("墨墨接口全部请求失败")
        }

        val progress = progressRoot?.get("progress")?.asObjectOrNull()?.let(::normalizeProgress) ?: MaimemoProgress()
        val todayItems = normalizeTodayItems(todayRoot?.get("today_items") as? JsonArray)
        val records = normalizeStudyRecords(recordsRoot?.get("records") as? JsonArray)
        val nextThreeDaysCount = nextCountRoot?.int("count") ?: 0

        val preliminaryFocusWords = selectFocusWords(
            todayItems = todayItems,
            records = records,
            enrichmentMap = emptyMap(),
            focusLimit = focusLimit.coerceAtLeast(1),
            windowDays = safeWindowDays,
        )

        val enrichmentVocIds = preliminaryFocusWords.take(enrichLimit.coerceAtLeast(1)).map { it.vocId }
        val enrichmentMap = fetchEnrichmentMap(headers, enrichmentVocIds)

        val focusWords = selectFocusWords(
            todayItems = todayItems,
            records = records,
            enrichmentMap = enrichmentMap,
            focusLimit = focusLimit.coerceAtLeast(1),
            windowDays = safeWindowDays,
        )

        MaimemoSnapshot(
            lastUpdated = ZonedDateTime.now(AppZoneId).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            sourceWindowDays = safeWindowDays,
            progress = progress,
            todayItems = todayItems,
            records = records,
            focusWords = focusWords,
            stats = buildStudyStats(
                todayItems = todayItems,
                records = records,
                nextThreeDaysCount = nextThreeDaysCount,
                focusWords = focusWords,
            ),
        )
    }

    private suspend fun fetchEnrichmentMap(
        headers: Map<String, String>,
        vocIds: List<String>,
    ): Map<String, MaimemoEnrichment> = coroutineScope {
        vocIds.distinct().map { vocId ->
            async {
                vocId to fetchEnrichment(headers, vocId)
            }
        }.awaitAll().toMap()
    }

    private suspend fun fetchEnrichment(
        headers: Map<String, String>,
        vocId: String,
    ): MaimemoEnrichment = coroutineScope {
        val encodedVocId = URLEncoder.encode(vocId, StandardCharsets.UTF_8.name())
        val interpretationsDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.getJson(
                        url = "$MaimemoBaseUrl/interpretations?voc_id=$encodedVocId",
                        headers = headers,
                    ),
                )
            }
        }
        val notesDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.getJson(
                        url = "$MaimemoBaseUrl/notes?voc_id=$encodedVocId",
                        headers = headers,
                    ),
                )
            }
        }
        val phrasesDeferred = async {
            runCatching {
                unwrapApiObject(
                    client.getJson(
                        url = "$MaimemoBaseUrl/phrases?voc_id=$encodedVocId",
                        headers = headers,
                    ),
                )
            }
        }

        MaimemoEnrichment(
            interpretationPreview = normalizeInterpretations(
                interpretationsDeferred.await().getOrNull()?.get("interpretations") as? JsonArray,
            ),
            notePreview = normalizeNotes(
                notesDeferred.await().getOrNull()?.get("notes") as? JsonArray,
            ),
            phrasePreview = normalizePhrases(
                phrasesDeferred.await().getOrNull()?.get("phrases") as? JsonArray,
            ),
        )
    }
}

private fun unwrapApiObject(element: JsonElement): JsonObject {
    val root = element.asObjectOrNull() ?: JsonObject(emptyMap())
    return root["data"]?.asObjectOrNull() ?: root
}

private fun normalizeProgress(progress: JsonObject): MaimemoProgress {
    return MaimemoProgress(
        finished = progress.int("finished") ?: 0,
        total = progress.int("total") ?: 0,
        studyTimeMs = progress.long("study_time") ?: 0L,
    )
}

private fun normalizeTodayItems(todayItems: JsonArray?): List<MaimemoTodayItem> {
    return todayItems.orEmpty().mapNotNull { item ->
        item.asObjectOrNull()?.let { json ->
            MaimemoTodayItem(
                vocId = json.string("voc_id") ?: return@let null,
                spelling = json.string("voc_spelling") ?: return@let null,
                order = json.int("order") ?: 0,
                firstResponse = json.string("first_response"),
                isNew = json.bool("is_new") ?: false,
                isFinished = json.bool("is_finished") ?: false,
            )
        }
    }.sortedBy { it.order }
}

private fun normalizeStudyRecords(records: JsonArray?): List<MaimemoStudyRecord> {
    return records.orEmpty().mapNotNull { item ->
        item.asObjectOrNull()?.let { json ->
            MaimemoStudyRecord(
                vocId = json.string("voc_id") ?: return@let null,
                spelling = json.string("voc_spelling") ?: return@let null,
                addDate = normalizeIsoDate(json.string("add_date")),
                firstStudyDate = normalizeIsoDate(json.string("first_study_date")),
                lastStudyDate = normalizeIsoDate(json.string("last_study_date")),
                nextStudyDate = normalizeIsoDate(json.string("next_study_date")),
                lastResponse = json.string("last_response"),
                studyCount = json.int("study_count") ?: 0,
                tags = normalizeTagList(json["tags"]),
            )
        }
    }.sortedWith(
        compareBy<MaimemoStudyRecord> { it.nextStudyDate ?: "9999-99-99" }
            .thenByDescending { it.studyCount },
    )
}

private fun normalizeInterpretations(items: JsonArray?): List<String> {
    return items.orEmpty().mapNotNull { item ->
        item.asObjectOrNull()?.takeIf { !it.string("status").equals("DELETED", ignoreCase = true) }?.string("interpretation")
    }.map { trimText(it, 80) }
        .filter { it.isNotBlank() }
        .take(3)
}

private fun normalizeNotes(items: JsonArray?): List<String> {
    return items.orEmpty().mapNotNull { item ->
        item.asObjectOrNull()?.takeIf { !it.string("status").equals("DELETED", ignoreCase = true) }?.let { json ->
            listOf(json.string("note_type"), json.string("note"))
                .filterNotNull()
                .joinToString(" ")
                .trim()
        }
    }.map { trimText(it, 90) }
        .filter { it.isNotBlank() }
        .take(3)
}

private fun normalizePhrases(items: JsonArray?): List<MaimemoPhrasePreview> {
    return items.orEmpty().mapNotNull { item ->
        item.asObjectOrNull()?.takeIf { !it.string("status").equals("DELETED", ignoreCase = true) }?.let { json ->
            val phrase = trimText(json.string("phrase").orEmpty(), 120)
            if (phrase.isBlank()) return@let null
            MaimemoPhrasePreview(
                phrase = phrase,
                interpretation = trimText(json.string("interpretation").orEmpty(), 80).ifBlank { null },
                origin = json.string("origin"),
            )
        }
    }.take(2)
}

private fun selectFocusWords(
    todayItems: List<MaimemoTodayItem>,
    records: List<MaimemoStudyRecord>,
    enrichmentMap: Map<String, MaimemoEnrichment>,
    focusLimit: Int,
    windowDays: Int,
): List<MaimemoFocusWord> {
    val now = ZonedDateTime.now(AppZoneId)
    val todayByVocId = todayItems.associateBy { it.vocId }
    val recordByVocId = records.associateBy { it.vocId }
    val vocIds = (todayByVocId.keys + recordByVocId.keys).toSet()

    return vocIds.mapNotNull { vocId ->
        val todayItem = todayByVocId[vocId]
        val record = recordByVocId[vocId]
        if (!isFocusRelevant(todayItem, record, windowDays, now)) return@mapNotNull null
        val enrichment = enrichmentMap[vocId] ?: MaimemoEnrichment()

        MaimemoFocusWord(
            vocId = vocId,
            spelling = todayItem?.spelling ?: record?.spelling ?: return@mapNotNull null,
            order = todayItem?.order,
            fromToday = todayItem != null,
            firstResponse = todayItem?.firstResponse,
            isNew = todayItem?.isNew ?: false,
            isFinished = todayItem?.isFinished ?: false,
            addDate = record?.addDate,
            firstStudyDate = record?.firstStudyDate,
            lastStudyDate = record?.lastStudyDate,
            nextStudyDate = record?.nextStudyDate,
            daysUntilNextStudy = record?.nextStudyDate?.let { daysUntil(it, now) },
            lastResponse = record?.lastResponse,
            studyCount = record?.studyCount ?: 0,
            tags = record?.tags ?: emptyList(),
            notePreview = enrichment.notePreview,
            interpretationPreview = enrichment.interpretationPreview,
            phrasePreview = enrichment.phrasePreview,
            signalScore = scoreFocusWord(todayItem, record, now),
        )
    }.sortedWith(
        compareByDescending<MaimemoFocusWord> { it.signalScore }
            .thenBy { it.daysUntilNextStudy ?: Int.MAX_VALUE }
            .thenByDescending { it.studyCount },
    ).take(focusLimit)
}

private fun isFocusRelevant(
    todayItem: MaimemoTodayItem?,
    record: MaimemoStudyRecord?,
    windowDays: Int,
    now: ZonedDateTime,
): Boolean {
    if (todayItem != null) return true
    if (record == null) return false
    if (record.lastStudyDate != null && isWithinRecentWindow(record.lastStudyDate, now, windowDays)) return true
    val daysUntil = record.nextStudyDate?.let { daysUntil(it, now) }
    if (daysUntil != null && daysUntil <= windowDays) return true
    return record.studyCount > 1
}

private fun scoreFocusWord(
    todayItem: MaimemoTodayItem?,
    record: MaimemoStudyRecord?,
    now: ZonedDateTime,
): Int {
    var score = 0
    if (todayItem != null) score += 50
    if (todayItem != null && !todayItem.isFinished) score += 20
    if (todayItem?.isNew == true) score += 12
    when (todayItem?.firstResponse ?: record?.lastResponse) {
        "FORGET" -> score += 24
        "VAGUE" -> score += 14
        "FAMILIAR" -> score += 4
    }
    if (record != null) {
        score += minOf(record.studyCount, 12)
        if (record.tags.any { it.equals("STICKING", ignoreCase = true) }) score += 12
        if (record.tags.any { it.equals("WELL_FAMILIAR", ignoreCase = true) }) score -= 6
        when (record.nextStudyDate?.let { daysUntil(it, now) }) {
            null -> Unit
            in Int.MIN_VALUE..0 -> score += 28
            in 1..3 -> score += 18
            in 4..7 -> score += 10
        }
    }
    return score
}

private fun buildStudyStats(
    todayItems: List<MaimemoTodayItem>,
    records: List<MaimemoStudyRecord>,
    nextThreeDaysCount: Int,
    focusWords: List<MaimemoFocusWord>,
): MaimemoStats {
    val dailyActivity = buildDailyActivity(records)
    return MaimemoStats(
        totalRecords = records.size,
        newToday = todayItems.count { it.isNew },
        finishedToday = todayItems.count { it.isFinished },
        pendingToday = todayItems.count { !it.isFinished },
        nextThreeDaysCount = nextThreeDaysCount.coerceAtLeast(0),
        repeatedWordCount = records.count { it.studyCount > 1 },
        sevenDayVolume = dailyActivity.map { it.reviewCount },
        dailyActivity = dailyActivity,
        availableFocusWords = focusWords.size,
    )
}

private fun buildDailyActivity(records: List<MaimemoStudyRecord>): List<MaimemoDailyActivity> {
    val now = logicalDateNow()
    val counts = MutableList(7) { 0 }
    val keyToIndex = (0..6).associate { offset ->
        now.minusDays((6 - offset).toLong()).toString() to offset
    }
    records.forEach { record ->
        val key = record.lastStudyDate?.let(::logicalDateKeyFromIso) ?: return@forEach
        val index = keyToIndex[key] ?: return@forEach
        counts[index] = counts[index] + 1
    }
    return counts.mapIndexed { index, count ->
        MaimemoDailyActivity(
            dateKey = now.minusDays((6 - index).toLong()).toString(),
            reviewCount = count,
        )
    }
}

private fun buildNextThreeDaysQuery(): JsonObject {
    val end = logicalDayStart(logicalDateNow().plusDays(4))
    return buildJsonObject {
        put("as_count", true)
        putJsonObject("next_study_date") {
            put("end", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(end))
        }
    }
}

private fun normalizeIsoDate(value: String?): String? {
    val normalized = value?.trim().orEmpty()
    if (normalized.isBlank()) return null
    return runCatching {
        ZonedDateTime.parse(normalized).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    }.recoverCatching {
        ZonedDateTime.ofInstant(
            java.time.Instant.parse(normalized),
            AppZoneId,
        ).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    }.getOrNull()
}

private fun normalizeTagList(element: JsonElement?): List<String> {
    return when (element) {
        is JsonArray -> element.mapNotNull { item ->
            item.asObjectOrNull()?.string("name", "tag") ?: item.toString().trim('"')
        }
        null -> emptyList()
        else -> listOf(element.toString().trim('"'))
    }.map { it.trim() }.filter { it.isNotBlank() }
}

private fun isWithinRecentWindow(
    dateValue: String,
    now: ZonedDateTime,
    windowDays: Int,
): Boolean {
    val parsed = runCatching { ZonedDateTime.parse(dateValue) }.getOrNull() ?: return false
    val diff = ChronoUnit.DAYS.between(
        logicalDateAt(parsed.toInstant(), AppZoneId),
        logicalDateAt(now.toInstant(), AppZoneId),
    ).toInt()
    return diff in 0..windowDays
}

private fun daysUntil(
    dateValue: String,
    now: ZonedDateTime,
): Int? {
    val parsed = runCatching { ZonedDateTime.parse(dateValue) }.getOrNull() ?: return null
    return ChronoUnit.DAYS.between(
        logicalDateAt(now.toInstant(), AppZoneId),
        logicalDateAt(parsed.toInstant(), AppZoneId),
    ).toInt()
}

private fun trimText(value: String, maxLength: Int): String {
    val normalized = value.replace("\\s+".toRegex(), " ").trim()
    if (normalized.length <= maxLength) return normalized
    return normalized.take(maxLength - 3).trimEnd() + "..."
}
