package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable

object Defaults {
    const val OpenAiBaseUrl = "https://api.openai.com/v1"
    const val OpenAiModel = "gpt-4o-mini"
    const val OpenAiTimeoutSeconds = 90
    const val GithubPathTemplate = "DailyReviews/{yyyy}/{MM}/{yyyy-MM-dd}-daily-review.md"
    const val GithubCommitTemplate = "docs: add mobile review for {yyyy-MM-dd}"
    const val CliProxyHealthPath = "/"
    const val CliProxyAuthFilesPath = "/v0/management/auth-files"
    const val ReadwiseWindowDays = 7
    const val MaimemoWindowDays = 7
    const val MaimemoRecordLimit = 300
    const val MaimemoFocusLimit = 8
    const val MaimemoEnrichLimit = 8
    const val WebDavBasePath = "life-hub"
    const val WebDavBackupRetentionCount = 14
    const val PromptTemplate = """
You are a strict personal behavior auditor. Analyze the user's day from the perspective of "what am I actually doing?"
Return JSON only with this exact schema:
{
  "focusScore": 0,
  "focusReasons": ["string"],
  "summaryBullets": ["string"],
  "todayConclusion": ["string"],
  "whatAmIDoing": ["string"],
  "goalAlignment": ["string"],
  "highValueActions": ["string"],
  "lowValueActions": ["string"],
  "learningSignals": ["string"],
  "tomorrowPlan": ["string"],
  "actionChecklist": ["string"],
  "principleViolations": ["string"],
  "principleAlignments": ["string"],
  "contentQuality": ["string"],
  "blindSpots": ["string"],
  "telegramText": "string"
}

Date: {{date}}

Rules:
- Write in Chinese.
- Every array item must be short and readable. Prefer bullet-like sentences, not long paragraphs.
- Analyze phone usage primarily from usageToday.hourlyBuckets and usageWeek.days.
- Explicitly call out which hours were focused, fragmented, reopened frequently, or late-night.
- Use launch counts as context-switching evidence.
- Incorporate goals when explaining "what am I doing" and goal alignment.
- Compare today with the recent 7-day pattern before giving tomorrow's plan.
- Readwise and Maimemo are learning evidence and should be connected to behavior.
- Tomorrow plan should be concrete and actionable.

Additional analysis dimensions:
- PRINCIPLES: If "principles" is provided, compare the user's actual behavior against each principle. Report violations in "principleViolations" (e.g., "原则'B站每天不超过1小时'，实际使用1h20m，超出20分钟") and alignments in "principleAlignments".
- BILIBILI: If "bilibili" is provided, assess content quality in "contentQuality" — distinguish educational/productive content from pure entertainment. Note time spent and whether it aligns with goals.
- JOURNAL: If "journal" is provided, incorporate the user's subjective mood and notes into your analysis.
- SLEEP: If "sleep" is provided, comment on sleep duration and pre-sleep/post-wake phone usage habits.
- BLIND SPOTS: In "blindSpots", identify things the user might be overlooking — patterns they're not aware of, habits forming silently, areas where they think they're fine but data says otherwise.

Context:
{{context_json}}
"""
}

@Serializable
data class AppSettings(
    val readwiseToken: String = "",
    val readwiseWindowDays: Int = Defaults.ReadwiseWindowDays,
    val maimemoToken: String = "",
    val maimemoWindowDays: Int = Defaults.MaimemoWindowDays,
    val maimemoRecordLimit: Int = Defaults.MaimemoRecordLimit,
    val maimemoFocusLimit: Int = Defaults.MaimemoFocusLimit,
    val maimemoEnrichLimit: Int = Defaults.MaimemoEnrichLimit,
    val openAiBaseUrl: String = Defaults.OpenAiBaseUrl,
    val openAiApiKey: String = "",
    val openAiModel: String = Defaults.OpenAiModel,
    val openAiTimeoutSeconds: Int = Defaults.OpenAiTimeoutSeconds,
    val openAiPromptTemplate: String = Defaults.PromptTemplate.trimIndent(),
    val openAiPreferStream: Boolean = true,
    val githubToken: String = "",
    val githubOwner: String = "",
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubBasePathTemplate: String = Defaults.GithubPathTemplate,
    val githubCommitMessageTemplate: String = Defaults.GithubCommitTemplate,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val cliproxyBaseUrl: String = "",
    val cliproxyManagementKey: String = "",
    val cliproxyHealthPath: String = Defaults.CliProxyHealthPath,
    val cliproxyAuthFilesPath: String = Defaults.CliProxyAuthFilesPath,
    val shortTermGoal: String = "",
    val midTermGoal: String = "",
    val longTermGoal: String = "",
    val insightBlockOrder: List<String> = emptyList(),
    val hiddenInsightBlocks: List<String> = emptyList(),
    val semesterStartDate: String = "",
    val syncIntervalHours: Int = 6,
    val periodicSyncEnabled: Boolean = true,
    val retentionDays: Int = 3,
    val readwisePageSize: Int = 20,
    val maimemoTodayLimit: Int = 50,
    val usageStatsTopPackages: Int = 8,
    val sleepTimelineStartHour: Int = DAY_BOUNDARY_HOUR,
    val webdavEnabled: Boolean = false,
    val webdavBaseUrl: String = "",
    val webdavUsername: String = "",
    val webdavPassword: String = "",
    val webdavBasePath: String = Defaults.WebDavBasePath,
    val webdavAutoBackupEnabled: Boolean = false,
    val webdavBackupImages: Boolean = true,
    val webdavBackupRetentionCount: Int = Defaults.WebDavBackupRetentionCount,
    val bilibiliSessdata: String = "",
) {
    fun canRunAiSummary(): Boolean {
        return openAiApiKey.isNotBlank() && openAiBaseUrl.isNotBlank() && openAiModel.isNotBlank()
    }

    fun hasAnySignalSource(usageAccessGranted: Boolean): Boolean {
        return usageAccessGranted || readwiseToken.isNotBlank() || maimemoToken.isNotBlank() || cliproxyBaseUrl.isNotBlank()
    }

    fun canSyncToGithub(): Boolean {
        return githubToken.isNotBlank() &&
            githubOwner.isNotBlank() &&
            githubRepo.isNotBlank() &&
            githubBranch.isNotBlank()
    }

    fun canSendTelegram(): Boolean {
        return telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()
    }

    fun canUseWebDav(): Boolean {
        return webdavBaseUrl.isNotBlank() && webdavBasePath.isNotBlank()
    }

    fun canScheduleWebDavAutoBackup(): Boolean {
        return webdavEnabled && webdavAutoBackupEnabled && canUseWebDav()
    }

    fun goalContext(goalEntries: List<String> = emptyList()): GoalContext {
        return GoalContext(
            entries = goalEntries.map { it.trim() }.filter { it.isNotBlank() },
        )
    }
}
