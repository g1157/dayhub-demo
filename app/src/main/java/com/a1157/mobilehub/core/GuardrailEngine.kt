package com.a1157.mobilehub.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.a1157.mobilehub.MainActivity
import kotlin.math.roundToInt

data class GuardrailRunSummary(
    val evaluatedRules: Int = 0,
    val violatedRules: Int = 0,
    val notifiedRules: Int = 0,
    val skippedRules: Int = 0,
)

data class GuardrailEvaluationInput(
    val principle: PrincipleEntity,
    val child: PrincipleChildEntity,
    val rule: GuardrailRuleEntity,
    val todayUsage: UsageSnapshot,
    val screenEvents: List<ScreenEvent>,
    val logicalDateKey: String,
    val nowEpochMs: Long,
)

data class GuardrailEvaluationResult(
    val status: GuardrailStatus,
    val observedMs: Long = 0L,
    val observedLaunchCount: Int = 0,
    val windowStartEpochMs: Long,
    val windowEndEpochMs: Long,
    val message: String,
    val triggeredAtEpochMs: Long? = null,
    val dedupeKey: String,
)

class GuardrailEvaluator {

    fun evaluate(input: GuardrailEvaluationInput): GuardrailEvaluationResult? {
        val ruleType = parseRuleType(input.rule.ruleType) ?: return null
        return when (ruleType) {
            GuardrailRuleType.DAILY_LIMIT_MS -> evaluateDailyLimit(input)
            GuardrailRuleType.QUIET_HOURS_NO_OPEN -> evaluateQuietHours(input)
            GuardrailRuleType.LAUNCH_COUNT_LIMIT -> evaluateLaunchLimit(input)
            GuardrailRuleType.SESSION_LIMIT_MS -> null
        }
    }

    private fun evaluateDailyLimit(input: GuardrailEvaluationInput): GuardrailEvaluationResult? {
        val thresholdMs = input.rule.thresholdMs ?: return null
        val entry = input.todayUsage.entries.firstOrNull { it.packageName == input.rule.targetPackageName }
        val appLabel = entry?.appLabel ?: input.rule.targetPackageName
        val observedMs = entry?.foregroundTimeMs ?: 0L
        val observedLaunchCount = entry?.launchCount ?: 0
        val status = when {
            observedMs >= thresholdMs -> GuardrailStatus.VIOLATED
            observedMs >= (thresholdMs * WARNING_RATIO).roundToInt().toLong() -> GuardrailStatus.WARNING
            else -> GuardrailStatus.SAFE
        }
        val percent = if (thresholdMs > 0L) ((observedMs.toDouble() / thresholdMs.toDouble()) * 100).roundToInt() else 0
        val message = when (status) {
            GuardrailStatus.VIOLATED -> buildString {
                append("护栏已触发：")
                append(appLabel)
                append(" 今日已使用 ")
                append(formatDuration(observedMs))
                append("，超过上限 ")
                append(formatDuration(thresholdMs))
            }

            GuardrailStatus.WARNING -> buildString {
                append("护栏接近阈值：")
                append(appLabel)
                append(" 已使用 ")
                append(formatDuration(observedMs))
                append("，达到上限的 ")
                append(percent)
                append("%")
            }

            GuardrailStatus.SAFE -> buildString {
                append(appLabel)
                append(" 今日使用 ")
                append(formatDuration(observedMs))
                append("，仍低于上限 ")
                append(formatDuration(thresholdMs))
            }
        }
        return GuardrailEvaluationResult(
            status = status,
            observedMs = observedMs,
            observedLaunchCount = observedLaunchCount,
            windowStartEpochMs = logicalDayStartEpochMs(logicalDateAt(input.nowEpochMs)),
            windowEndEpochMs = input.nowEpochMs,
            message = message,
            triggeredAtEpochMs = if (status == GuardrailStatus.VIOLATED) input.nowEpochMs else null,
            dedupeKey = "${input.logicalDateKey}:${status.storageValue}:${observedMs / DEDUPE_MS_BUCKET}",
        )
    }

    private fun evaluateLaunchLimit(input: GuardrailEvaluationInput): GuardrailEvaluationResult? {
        val thresholdLaunchCount = input.rule.thresholdLaunchCount ?: return null
        val entry = input.todayUsage.entries.firstOrNull { it.packageName == input.rule.targetPackageName }
        val appLabel = entry?.appLabel ?: input.rule.targetPackageName
        val observedMs = entry?.foregroundTimeMs ?: 0L
        val observedLaunchCount = entry?.launchCount ?: 0
        val status = when {
            observedLaunchCount >= thresholdLaunchCount -> GuardrailStatus.VIOLATED
            observedLaunchCount >= maxOf(1, (thresholdLaunchCount * WARNING_RATIO).roundToInt()) -> GuardrailStatus.WARNING
            else -> GuardrailStatus.SAFE
        }
        val message = when (status) {
            GuardrailStatus.VIOLATED ->
                "护栏已触发：$appLabel 今日已打开 $observedLaunchCount 次，超过上限 $thresholdLaunchCount 次"
            GuardrailStatus.WARNING ->
                "护栏接近阈值：$appLabel 今日已打开 $observedLaunchCount 次"
            GuardrailStatus.SAFE ->
                "$appLabel 今日已打开 $observedLaunchCount 次，仍低于上限 $thresholdLaunchCount 次"
        }
        return GuardrailEvaluationResult(
            status = status,
            observedMs = observedMs,
            observedLaunchCount = observedLaunchCount,
            windowStartEpochMs = logicalDayStartEpochMs(logicalDateAt(input.nowEpochMs)),
            windowEndEpochMs = input.nowEpochMs,
            message = message,
            triggeredAtEpochMs = if (status == GuardrailStatus.VIOLATED) input.nowEpochMs else null,
            dedupeKey = "${input.logicalDateKey}:${status.storageValue}:launches:$observedLaunchCount",
        )
    }

    private fun evaluateQuietHours(input: GuardrailEvaluationInput): GuardrailEvaluationResult? {
        val window = resolveWindow(input) ?: return null
        val appLabel = input.todayUsage.entries.firstOrNull { it.packageName == input.rule.targetPackageName }?.appLabel
            ?: input.rule.targetPackageName
        val relevantEvents = input.screenEvents
            .filter {
                it.isScreenOn &&
                    it.packageName == input.rule.targetPackageName &&
                    it.timestampMs in window.first..minOf(input.nowEpochMs, window.second)
            }
        val status = when {
            relevantEvents.isNotEmpty() -> GuardrailStatus.VIOLATED
            input.nowEpochMs in (window.first - QUIET_WARNING_WINDOW_MS) until window.first -> GuardrailStatus.WARNING
            else -> GuardrailStatus.SAFE
        }
        val message = when (status) {
            GuardrailStatus.VIOLATED -> {
                val firstTrigger = relevantEvents.first().timestampMs
                "护栏已触发：$appLabel 在 ${formatClock(firstTrigger)} 后进入了禁用时段"
            }

            GuardrailStatus.WARNING -> {
                val remainingMinutes = ((window.first - input.nowEpochMs) / 60_000L).coerceAtLeast(1L)
                "护栏即将生效：$appLabel 将在 $remainingMinutes 分钟后进入禁用时段"
            }

            GuardrailStatus.SAFE -> "当前未检测到 $appLabel 在护栏时段内被打开"
        }
        return GuardrailEvaluationResult(
            status = status,
            observedLaunchCount = relevantEvents.size,
            windowStartEpochMs = window.first,
            windowEndEpochMs = window.second,
            message = message,
            triggeredAtEpochMs = relevantEvents.firstOrNull()?.timestampMs,
            dedupeKey = "${input.logicalDateKey}:${status.storageValue}:quiet:${relevantEvents.firstOrNull()?.timestampMs ?: window.first}",
        )
    }

    private fun resolveWindow(input: GuardrailEvaluationInput): Pair<Long, Long>? {
        val startMinute = input.rule.windowStartMinuteOfDay ?: return null
        val endMinute = input.rule.windowEndMinuteOfDay ?: return null
        val logicalDate = logicalDateAt(input.nowEpochMs)
        val start = logicalDate.atTime(startMinute / 60, startMinute % 60).atZone(AppZoneId)
        var end = logicalDate.atTime(endMinute / 60, endMinute % 60).atZone(AppZoneId)
        if (!end.isAfter(start)) {
            end = end.plusDays(1)
        }
        return start.toInstant().toEpochMilli() to end.toInstant().toEpochMilli()
    }

    private fun parseRuleType(value: String): GuardrailRuleType? {
        return GuardrailRuleType.entries.firstOrNull { it.storageValue == value }
    }

    companion object {
        private const val WARNING_RATIO = 0.8
        private const val QUIET_WARNING_WINDOW_MS = 30 * 60_000L
        private const val DEDUPE_MS_BUCKET = 5 * 60_000L
    }
}

class GuardrailNotifier(
    private val context: Context,
) {
    fun notifyViolation(principle: PrincipleEntity, child: PrincipleChildEntity, result: GuardrailEvaluationResult) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Life Hub Guardrails",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Life Hub 的护栏提醒通知"
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            child.id.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(principle.content)
            .setContentText(result.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(result.message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(child.id.toInt(), notification)
    }

    companion object {
        private const val CHANNEL_ID = "life_hub_guardrails"
    }
}

class GuardrailEngine(
    private val usageStatsRepository: UsageStatsRepository,
    private val principleStore: PrincipleStore,
    private val principleRuleStore: PrincipleRuleStore,
    private val detectableRuleConditionStore: DetectableRuleConditionStore,
    private val detectableRuleRuntimeStore: DetectableRuleRuntimeStore,
    private val detectableRuleEventStore: DetectableRuleEventStore,
    private val notifier: GuardrailNotifier,
    private val onStateChanged: suspend () -> Unit = {},
) {
    private val evaluator = GuardrailEvaluator()

    suspend fun runOnce(triggerSource: GuardrailTriggerSource): GuardrailRunSummary {
        if (!usageStatsRepository.hasUsageAccess()) {
            return GuardrailRunSummary()
        }

        val activeRules = detectableRuleConditionStore.getActiveConditions()
        if (activeRules.isEmpty()) {
            return GuardrailRunSummary()
        }

        val now = System.currentTimeMillis()
        val logicalDate = logicalDateAt(now)
        val todayUsage = usageStatsRepository.queryTodayUsage(256)
        val screenEvents = usageStatsRepository.queryScreenEvents(logicalDayStartEpochMs(logicalDate), now)

        var evaluated = 0
        var violated = 0
        var notified = 0
        var skipped = 0

        for (rule in activeRules) {
            val child = principleRuleStore.getById(rule.principleRuleId)
            if (child == null || !child.isActive || child.kind != PrincipleChildKind.GUARDRAIL.storageValue) {
                skipped++
                continue
            }
            val principle = principleStore.getById(child.principleId)
            if (principle == null || !principle.isActive) {
                skipped++
                continue
            }

            val evaluationInput = GuardrailEvaluationInput(
                principle = principle,
                child = child,
                rule = rule,
                todayUsage = todayUsage,
                screenEvents = screenEvents,
                logicalDateKey = logicalDate.toString(),
                nowEpochMs = now,
            )
            val result = evaluator.evaluate(evaluationInput)
            if (result == null) {
                skipped++
                continue
            }
            evaluated++

            val previousRuntime = detectableRuleRuntimeStore.getByCondition(rule.id)
            val shouldNotify = result.status == GuardrailStatus.VIOLATED &&
                shouldNotify(previousRuntime?.lastNotifiedAtEpochMs, rule.cooldownMinutes, now)

            detectableRuleRuntimeStore.upsert(
                GuardrailRuntimeEntity(
                    conditionId = rule.id,
                    currentStatus = result.status.storageValue,
                    currentDateKey = logicalDate.toString(),
                    currentObservedMs = result.observedMs,
                    currentObservedLaunchCount = result.observedLaunchCount,
                    currentMessage = result.message,
                    lastEvaluatedAtEpochMs = now,
                    lastTriggeredAtEpochMs = result.triggeredAtEpochMs ?: previousRuntime?.lastTriggeredAtEpochMs,
                    lastNotifiedAtEpochMs = if (shouldNotify) now else previousRuntime?.lastNotifiedAtEpochMs,
                ),
            )

            if (result.status == GuardrailStatus.VIOLATED) {
                violated++
                detectableRuleEventStore.insertIfNew(
                    GuardrailEventEntity(
                        principleRuleId = child.id,
                        conditionId = rule.id,
                        status = result.status.storageValue,
                        triggerSource = triggerSource.storageValue,
                        packageName = rule.targetPackageName,
                        dateKey = logicalDate.toString(),
                        windowStartEpochMs = result.windowStartEpochMs,
                        windowEndEpochMs = result.windowEndEpochMs,
                        observedMs = result.observedMs,
                        observedLaunchCount = result.observedLaunchCount,
                        thresholdMs = rule.thresholdMs,
                        thresholdLaunchCount = rule.thresholdLaunchCount,
                        message = result.message,
                        dedupeKey = result.dedupeKey,
                        createdAtEpochMs = result.triggeredAtEpochMs ?: now,
                    ),
                )
                if (shouldNotify) {
                    notifier.notifyViolation(principle, child, result)
                    notified++
                }
            }
        }

        if (evaluated > 0) {
            onStateChanged()
        }

        return GuardrailRunSummary(
            evaluatedRules = evaluated,
            violatedRules = violated,
            notifiedRules = notified,
            skippedRules = skipped,
        )
    }

    private fun shouldNotify(lastNotifiedAtEpochMs: Long?, cooldownMinutes: Int, nowEpochMs: Long): Boolean {
        val cooldownMs = cooldownMinutes.coerceAtLeast(1) * 60_000L
        return lastNotifiedAtEpochMs == null || nowEpochMs - lastNotifiedAtEpochMs >= cooldownMs
    }
}

private val GuardrailRuleType.storageValue: String
    get() = name.lowercase()

private val PrincipleChildKind.storageValue: String
    get() = name.lowercase()

private val GuardrailStatus.storageValue: String
    get() = name.lowercase()

private val GuardrailTriggerSource.storageValue: String
    get() = name.lowercase()

private fun formatDuration(durationMs: Long): String {
    val totalMinutes = (durationMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

private fun formatClock(epochMs: Long): String {
    return java.time.Instant.ofEpochMilli(epochMs)
        .atZone(AppZoneId)
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
}
