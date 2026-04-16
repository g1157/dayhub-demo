package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val RenderZoneId: ZoneId = ZoneId.of("Asia/Shanghai")

object PathTemplateRenderer {
    fun render(template: String, timestampEpochMs: Long): String {
        val time = Instant.ofEpochMilli(timestampEpochMs).atZone(RenderZoneId)
        val replacements = mapOf(
            "{yyyy}" to time.format(DateTimeFormatter.ofPattern("yyyy")),
            "{MM}" to time.format(DateTimeFormatter.ofPattern("MM")),
            "{yyyy-MM}" to time.format(DateTimeFormatter.ofPattern("yyyy-MM")),
            "{yyyy-MM-dd}" to time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
        )

        return replacements.entries.fold(template) { acc, (token, value) ->
            acc.replace(token, value)
        }
    }
}

/**
 * Extra context injected alongside DailyContext for AI analysis.
 * These are ephemeral per-request data that don't get stored in snapshots.
 */
@Serializable
data class AiExtraContext(
    val principles: List<String> = emptyList(),
    val bilibili: BilibiliSummaryForAi? = null,
    val journal: JournalForAi? = null,
    val sleep: SleepForAi? = null,
)

@Serializable
data class BilibiliSummaryForAi(
    val videoCount: Int = 0,
    val totalWatchMinutes: Int = 0,
    val videos: List<String> = emptyList(),
    val topAuthors: List<String> = emptyList(),
)

@Serializable
data class JournalForAi(
    val mood: Int = 0,
    val moodLabel: String = "",
    val text: String = "",
    val smallJoy: String = "",
    val thoughts: String = "",
)

@Serializable
data class SleepForAi(
    // Marked explicitly to avoid over-claiming: this is inferred from phone quiet hours, not a sensor-based sleep record.
    val inferredFromUsage: Boolean = false,
    val disclaimer: String = "",
    val durationHours: Int = 0,
    val durationMinutes: Int = 0,
    val sleepStartHour: Int = 0,
    val sleepStartMinute: Int = 0,
    val sleepEndHour: Int = 0,
    val sleepEndMinute: Int = 0,
    val interruptions: Int = 0,
    val beforeSleepApps: List<String> = emptyList(),
    val afterWakeApps: List<String> = emptyList(),
)

object PromptComposer {
    fun buildUserPrompt(
        settings: AppSettings,
        context: DailyContext,
        json: Json,
        extra: AiExtraContext = AiExtraContext(),
    ): String {
        // Build a combined JSON that includes DailyContext + extra fields
        val contextJson = json.encodeToString(context)

        // Merge: put extra fields at top level alongside the DailyContext
        val combined = buildString {
            // Remove trailing } from context, append extra fields
            val trimmedContext = contextJson.trimEnd().removeSuffix("}")
            append(trimmedContext)
            // Add extra fields
            if (extra.principles.isNotEmpty()) {
                append(""", "principles": ${json.encodeToString(extra.principles)}""")
            }
            if (extra.bilibili != null) {
                append(""", "bilibili": ${json.encodeToString(extra.bilibili)}""")
            }
            if (extra.journal != null) {
                append(""", "journal": ${json.encodeToString(extra.journal)}""")
            }
            if (extra.sleep != null) {
                append(""", "sleep": ${json.encodeToString(extra.sleep)}""")
            }
            append("}")
        }

        return settings.openAiPromptTemplate
            .replace("{{date}}", context.dateKey)
            .replace("{{context_json}}", combined)
    }
}

object MarkdownComposer {
    fun compose(snapshot: SyncSnapshot): String {
        val context = snapshot.context
        val summary = snapshot.summary

        return buildString {
            appendLine("---")
            appendLine("date: ${context.dateKey}")
            appendLine("source: mobile-hub-android")
            appendLine("focus_score: ${summary?.focusScore ?: -1}")
            appendLine("tags:")
            appendLine("  - mobile-review")
            appendLine("  - ai-summary")
            appendLine("---")
            appendLine()
            appendLine("# ${context.dateKey} Daily Review")
            appendLine()

            appendLine("## Goals")
            appendLine()
            if (context.goals.entries.isEmpty()) {
                appendLine("- Goals: N/A")
            } else {
                context.goals.entries.forEach { goal ->
                    appendLine("- $goal")
                }
            }
            appendLine("- Daily Note: ${context.goals.dailyNote.ifBlank { "N/A" }}")
            appendLine()

            appendLine("## Focus Score")
            appendLine()
            appendLine(summary?.focusScore?.toString() ?: "N/A")
            appendLine()

            renderBulletSection(this, "Summary Bullets", summary?.summaryBullets)
            renderBulletSection(this, "Today Conclusion", summary?.todayConclusion)
            renderBulletSection(this, "What Am I Doing", summary?.whatAmIDoing)
            renderBulletSection(this, "Goal Alignment", summary?.goalAlignment)
            renderBulletSection(this, "High Value Actions", summary?.highValueActions)
            renderBulletSection(this, "Low Value Actions", summary?.lowValueActions)
            renderBulletSection(this, "Learning Signals", summary?.learningSignals)
            renderBulletSection(this, "Tomorrow Plan", summary?.tomorrowPlan)
            renderBulletSection(this, "Action Checklist", summary?.actionChecklist)

            appendLine("## Usage Today")
            appendLine()
            appendLine("- Total Foreground Time: ${formatDuration(context.usageToday.totalForegroundTimeMs)}")
            appendLine("- Total Launches: ${context.usageToday.totalLaunchCount}")
            appendLine("- Focus Hours: ${context.usageToday.focusHourCount}")
            appendLine("- Fragmented Hours: ${context.usageToday.fragmentedHourCount}")
            appendLine("- Night Usage: ${formatDuration(context.usageToday.nightUsageMs)}")
            context.usageToday.entries.take(8).forEach { usage ->
                appendLine("- ${usage.appLabel} (${usage.packageName}): ${formatDuration(usage.foregroundTimeMs)}, launches=${usage.launchCount}")
            }
            appendLine()

            appendLine("### Hourly Pattern")
            appendLine()
            context.usageToday.hourlyBuckets
                .filter { it.foregroundTimeMs > 0L || it.launchCount > 0 }
                .forEach { bucket ->
                    val leader = bucket.topEntries.firstOrNull()?.appLabel ?: "N/A"
                    appendLine("- ${bucket.label}: ${formatDuration(bucket.foregroundTimeMs)}, opens=${bucket.launchCount}, top=${leader}")
                }
            appendLine()

            appendLine("### Weekly Comparison")
            appendLine()
            context.usageWeek.days.forEach { day ->
                appendLine("- ${day.dateKey}: ${formatDuration(day.totalForegroundTimeMs)}, opens=${day.totalLaunchCount}, focusHours=${day.focusHourCount}, fragmentedHours=${day.fragmentedHourCount}")
            }
            appendLine()

            appendLine("## Readwise")
            appendLine()
            appendLine("- Window Days: ${context.readwiseSnapshot.sourceWindowDays}")
            appendLine("- Total Highlights: ${context.readwiseSnapshot.stats.total}")
            appendLine("- Today Highlights: ${context.readwiseSnapshot.stats.todayTotal}")
            context.readwiseSnapshot.dailyCounts.forEach { day ->
                appendLine("- ${day.dateKey}: ${day.highlightCount} highlights")
            }
            appendLine()

            appendLine("## Maimemo")
            appendLine()
            appendLine("- Finished: ${context.maimemoSnapshot.progress.finished}/${context.maimemoSnapshot.progress.total}")
            appendLine("- Study Time: ${formatDuration(context.maimemoSnapshot.progress.studyTimeMs)}")
            appendLine("- Pending Today: ${context.maimemoSnapshot.stats.pendingToday}")
            appendLine("- Next 3 Days: ${context.maimemoSnapshot.stats.nextThreeDaysCount}")
            context.maimemoSnapshot.stats.dailyActivity.forEach { day ->
                appendLine("- ${day.dateKey}: ${day.reviewCount} reviews")
            }
            context.maimemoSnapshot.focusWords.take(6).forEach { word ->
                appendLine("- ${word.spelling} | score=${word.signalScore} | next=${word.daysUntilNextStudy ?: "N/A"} | response=${word.firstResponse ?: word.lastResponse ?: "N/A"}")
            }
            appendLine()

            appendLine("## CLIProxy Monitor")
            appendLine()
            appendLine("- State: ${context.cliproxyStatus.state}")
            appendLine("- Health HTTP: ${context.cliproxyStatus.healthCode ?: "N/A"}")
            appendLine("- Management HTTP: ${context.cliproxyStatus.managementCode ?: "N/A"}")
            appendLine("- Credentials: ${context.cliproxyStatus.credentialStats.available}/${context.cliproxyStatus.credentialStats.total} available")
            appendLine("- Unauthorized: ${context.cliproxyStatus.credentialStats.unauthorized}")
            appendLine("- Quota Exhausted: ${context.cliproxyStatus.credentialStats.quotaExhausted}")
            appendLine("- Disabled: ${context.cliproxyStatus.credentialStats.disabled}")
            appendLine("- Detail: ${context.cliproxyStatus.detail}")
            appendLine()

            snapshot.telegramResult?.let {
                appendLine("## Telegram")
                appendLine()
                appendLine("- Success: ${it.success}")
                appendLine("- Detail: ${it.detail}")
                appendLine()
            }

            snapshot.githubResult?.let {
                appendLine("## GitHub Sync")
                appendLine()
                appendLine("- Success: ${it.success}")
                appendLine("- Path: ${it.path}")
                appendLine("- Operation: ${it.operation.ifBlank { "N/A" }}")
                appendLine("- HTTP: ${it.httpCode ?: "N/A"}")
                appendLine("- Repo HTTP: ${it.repoHttpCode ?: "N/A"}")
                appendLine("- Branch HTTP: ${it.branchHttpCode ?: "N/A"}")
                appendLine("- Content HTTP: ${it.contentHttpCode ?: "N/A"}")
                appendLine("- Commit: ${it.commitSha ?: "N/A"}")
                appendLine("- Conclusion: ${it.conclusion.ifBlank { "N/A" }}")
                appendLine("- Detail: ${it.detail}")
                appendLine()
            }

            if (context.issues.isNotEmpty()) {
                appendLine("## Issues")
                appendLine()
                context.issues.forEach { issue ->
                    appendLine("- $issue")
                }
                appendLine()
            }
        }
    }

    private fun renderBulletSection(
        builder: StringBuilder,
        title: String,
        items: List<String>?,
    ) {
        if (items.isNullOrEmpty()) return
        builder.appendLine("## $title")
        builder.appendLine()
        items.forEach { item ->
            builder.appendLine("- $item")
        }
        builder.appendLine()
    }

    private fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0m"
        val totalMinutes = durationMs / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    }
}
