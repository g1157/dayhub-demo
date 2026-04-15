package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable

@Serializable
data class GoalContext(
    val shortTermGoal: String = "",
    val midTermGoal: String = "",
    val longTermGoal: String = "",
    val dailyNote: String = "",
)

@Serializable
data class ReadwiseBook(
    val id: String,
    val title: String,
    val author: String? = null,
    val coverImageUrl: String? = null,
    val category: String? = null,
    val source: String? = null,
)

@Serializable
data class ReadwiseHighlight(
    val id: String,
    val text: String,
    val bookId: String? = null,
    val title: String? = null,
    val author: String? = null,
    val category: String? = null,
    val sourceUrl: String? = null,
    val note: String? = null,
    val highlightedAt: String? = null,
    val highlightedDate: String? = null,
)

@Serializable
data class ReadwiseDayGroup(
    val dateKey: String,
    val highlights: List<ReadwiseHighlight> = emptyList(),
)

@Serializable
data class ReadwiseDailyCount(
    val dateKey: String,
    val highlightCount: Int = 0,
)

@Serializable
data class ReadwiseStats(
    val total: Int = 0,
    val days: Int = 0,
    val todayTotal: Int = 0,
)

@Serializable
data class ReadwiseSnapshot(
    val lastUpdated: String? = null,
    val sourceWindowDays: Int = 7,
    val highlights: List<ReadwiseHighlight> = emptyList(),
    val groupedHighlights: List<ReadwiseDayGroup> = emptyList(),
    val books: List<ReadwiseBook> = emptyList(),
    val dailyCounts: List<ReadwiseDailyCount> = emptyList(),
    val stats: ReadwiseStats = ReadwiseStats(),
)

@Serializable
data class MaimemoProgress(
    val finished: Int = 0,
    val total: Int = 0,
    val studyTimeMs: Long = 0L,
)

@Serializable
data class MaimemoTodayItem(
    val vocId: String,
    val spelling: String,
    val order: Int,
    val firstResponse: String? = null,
    val isNew: Boolean = false,
    val isFinished: Boolean = false,
)

@Serializable
data class MaimemoStudyRecord(
    val vocId: String,
    val spelling: String,
    val addDate: String? = null,
    val firstStudyDate: String? = null,
    val lastStudyDate: String? = null,
    val nextStudyDate: String? = null,
    val lastResponse: String? = null,
    val studyCount: Int = 0,
    val tags: List<String> = emptyList(),
)

@Serializable
data class MaimemoPhrasePreview(
    val phrase: String,
    val interpretation: String? = null,
    val origin: String? = null,
)

@Serializable
data class MaimemoFocusWord(
    val vocId: String,
    val spelling: String,
    val order: Int? = null,
    val fromToday: Boolean = false,
    val firstResponse: String? = null,
    val isNew: Boolean = false,
    val isFinished: Boolean = false,
    val addDate: String? = null,
    val firstStudyDate: String? = null,
    val lastStudyDate: String? = null,
    val nextStudyDate: String? = null,
    val daysUntilNextStudy: Int? = null,
    val lastResponse: String? = null,
    val studyCount: Int = 0,
    val tags: List<String> = emptyList(),
    val notePreview: List<String> = emptyList(),
    val interpretationPreview: List<String> = emptyList(),
    val phrasePreview: List<MaimemoPhrasePreview> = emptyList(),
    val signalScore: Int = 0,
)

@Serializable
data class MaimemoDailyActivity(
    val dateKey: String,
    val reviewCount: Int = 0,
)

@Serializable
data class MaimemoStats(
    val totalRecords: Int = 0,
    val newToday: Int = 0,
    val finishedToday: Int = 0,
    val pendingToday: Int = 0,
    val nextThreeDaysCount: Int = 0,
    val repeatedWordCount: Int = 0,
    val sevenDayVolume: List<Int> = List(7) { 0 },
    val dailyActivity: List<MaimemoDailyActivity> = emptyList(),
    val availableFocusWords: Int = 0,
)

@Serializable
data class MaimemoSnapshot(
    val lastUpdated: String? = null,
    val sourceWindowDays: Int = 7,
    val progress: MaimemoProgress = MaimemoProgress(),
    val todayItems: List<MaimemoTodayItem> = emptyList(),
    val records: List<MaimemoStudyRecord> = emptyList(),
    val focusWords: List<MaimemoFocusWord> = emptyList(),
    val stats: MaimemoStats = MaimemoStats(),
)

@Serializable
data class AppUsageEntry(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long = 0L,
    val launchCount: Int = 0,
)

@Serializable
data class HourlyAppUsageEntry(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long = 0L,
    val launchCount: Int = 0,
)

@Serializable
data class UsageHourBucket(
    val hourOfDay: Int,
    val label: String,
    val foregroundTimeMs: Long = 0L,
    val launchCount: Int = 0,
    val topEntries: List<HourlyAppUsageEntry> = emptyList(),
)

@Serializable
data class UsageSnapshot(
    val dateKey: String = "",
    val totalForegroundTimeMs: Long = 0L,
    val totalLaunchCount: Int = 0,
    val entries: List<AppUsageEntry> = emptyList(),
    val hourlyBuckets: List<UsageHourBucket> = emptyList(),
    val focusHourCount: Int = 0,
    val fragmentedHourCount: Int = 0,
    val nightUsageMs: Long = 0L,
)

@Serializable
data class UsageWeekSnapshot(
    val selectedDateKey: String = "",
    val days: List<UsageSnapshot> = emptyList(),
)

@Serializable
enum class CliProxyState {
    NOT_CONFIGURED,
    HEALTHY,
    AUTH_FAILED,
    UNHEALTHY,
    PARTIAL,
}

@Serializable
data class CliProxyCredentialStats(
    val total: Int = 0,
    val available: Int = 0,
    val unauthorized: Int = 0,
    val quotaExhausted: Int = 0,
    val disabled: Int = 0,
    val unknown: Int = 0,
    val sampleIssues: List<String> = emptyList(),
)

@Serializable
data class CliProxyStatus(
    val state: CliProxyState = CliProxyState.NOT_CONFIGURED,
    val baseUrl: String = "",
    val healthCode: Int? = null,
    val managementCode: Int? = null,
    val credentialCount: Int? = null,
    val credentialStats: CliProxyCredentialStats = CliProxyCredentialStats(),
    val detail: String = "",
)

@Serializable
data class AiScorePoint(
    val dateKey: String,
    val focusScore: Int,
)

@Serializable
data class DailyContext(
    val dateKey: String = "",
    val capturedAtEpochMs: Long = 0L,
    val goals: GoalContext = GoalContext(),
    val readwiseSnapshot: ReadwiseSnapshot = ReadwiseSnapshot(),
    val maimemoSnapshot: MaimemoSnapshot = MaimemoSnapshot(),
    val usageToday: UsageSnapshot = UsageSnapshot(),
    val usageWeek: UsageWeekSnapshot = UsageWeekSnapshot(),
    val cliproxyStatus: CliProxyStatus = CliProxyStatus(),
    val aiScoreHistory: List<AiScorePoint> = emptyList(),
    val issues: List<String> = emptyList(),
)

@Serializable
data class AiSummary(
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
    // Phase 4: new analysis dimensions
    val principleViolations: List<String> = emptyList(),
    val principleAlignments: List<String> = emptyList(),
    val contentQuality: List<String> = emptyList(),
    val blindSpots: List<String> = emptyList(),
)

@Serializable
data class TelegramDeliveryResult(
    val success: Boolean,
    val detail: String,
    val deliveredAtEpochMs: Long = System.currentTimeMillis(),
)

@Serializable
data class GithubSyncResult(
    val success: Boolean,
    val path: String,
    val commitSha: String? = null,
    val detail: String = "",
    val httpCode: Int? = null,
    val operation: String = "",
    val responseSnippet: String = "",
    val repoHttpCode: Int? = null,
    val branchHttpCode: Int? = null,
    val contentHttpCode: Int? = null,
    val conclusion: String = "",
)

@Serializable
data class AiConnectivityResult(
    val success: Boolean,
    val resolvedUrl: String,
    val model: String,
    val latencyMs: Long,
    val httpCode: Int? = null,
    val detail: String = "",
)

@Serializable
data class GithubProbeResult(
    val success: Boolean,
    val owner: String,
    val repo: String,
    val branch: String,
    val targetPath: String,
    val repoHttpCode: Int? = null,
    val branchHttpCode: Int? = null,
    val contentHttpCode: Int? = null,
    val detail: String = "",
    val responseSnippet: String = "",
    val conclusion: String = "",
)

data class AiStreamPreview(
    val rawText: String = "",
    val todayConclusion: List<String> = emptyList(),
    val goalAlignment: List<String> = emptyList(),
    val tomorrowPlan: List<String> = emptyList(),
    val actionChecklist: List<String> = emptyList(),
    val focusScore: Int? = null,
    val usingStream: Boolean = false,
    val fallbackMode: Boolean = false,
    val status: String = "",
)

@Serializable
enum class SyncTrigger {
    MANUAL,
    PERIODIC,
    MODULE,
}

@Serializable
enum class HubModule {
    USAGE,
    READWISE,
    MAIMEMO,
    CLIPROXY,
    AI,
    TELEGRAM,
    GITHUB,
}

@Serializable
data class SyncSnapshot(
    val trigger: SyncTrigger,
    val createdAtEpochMs: Long,
    val context: DailyContext,
    val summary: AiSummary? = null,
    val summaryStale: Boolean = false,
    val telegramResult: TelegramDeliveryResult? = null,
    val githubResult: GithubSyncResult? = null,
    val errorMessage: String? = null,
) {
    val isSuccessful: Boolean
        get() = errorMessage == null
}

@Serializable
data class SyncLogRecord(
    val createdAtEpochMs: Long,
    val stage: String,
    val success: Boolean,
    val message: String,
)
