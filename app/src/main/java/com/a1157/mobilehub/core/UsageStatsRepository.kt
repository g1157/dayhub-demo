package com.a1157.mobilehub.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZonedDateTime

private data class BucketAccumulator(
    val durationsByPackage: MutableMap<String, Long> = mutableMapOf(),
    val launchesByPackage: MutableMap<String, Int> = mutableMapOf(),
)

data class ScreenEvent(
    val timestampMs: Long,
    val isScreenOn: Boolean,
    val packageName: String?,
)

internal fun mergeForegroundDurations(
    usageTotals: Map<String, Long>,
    durationByEvents: Map<String, Long>,
): Map<String, Long> {
    return (usageTotals.keys + durationByEvents.keys)
        .toSet()
        .associateWith { packageName ->
            maxOf(
                usageTotals[packageName] ?: 0L,
                durationByEvents[packageName] ?: 0L,
            )
        }
}

class UsageStatsRepository(
    private val context: Context,
) {
    private val labelCache = mutableMapOf<String, String>()

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun createUsageSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun queryTodayUsage(limit: Int): UsageSnapshot = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext UsageSnapshot()

        val now = ZonedDateTime.now(AppZoneId)
        val logicalToday = logicalDateAt(now)
        val start = logicalDayStartEpochMs(logicalToday)
        queryRangeUsage(
            manager = usageStatsManager(),
            startEpochMs = start,
            endEpochMs = System.currentTimeMillis(),
            dateKey = logicalToday.toString(),
            limit = limit,
        )
    }

    suspend fun queryUsageWeek(
        limit: Int,
        days: Int = 7,
    ): UsageWeekSnapshot = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext UsageWeekSnapshot()

        val manager = usageStatsManager()
        val now = ZonedDateTime.now(AppZoneId)
        val logicalToday = logicalDateAt(now)
        val safeDays = days.coerceAtLeast(1)
        val daySnapshots = (safeDays - 1 downTo 0).map { offset ->
            val day = logicalToday.minusDays(offset.toLong())
            val start = logicalDayStartEpochMs(day)
            val end = if (offset == 0) {
                System.currentTimeMillis()
            } else {
                logicalDayStartEpochMs(day.plusDays(1))
            }
            queryRangeUsage(
                manager = manager,
                startEpochMs = start,
                endEpochMs = end,
                dateKey = day.toString(),
                limit = limit,
            )
        }

        UsageWeekSnapshot(
            selectedDateKey = logicalToday.toString(),
            days = daySnapshots,
        )
    }

    suspend fun queryScreenEvents(startMs: Long, endMs: Long): List<ScreenEvent> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext emptyList()

        val manager = usageStatsManager()
        val events = manager.queryEvents(startMs, endMs)
        val event = UsageEvents.Event()
        val result = mutableListOf<ScreenEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val timestamp = event.timeStamp.coerceIn(startMs, endMs)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.SCREEN_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    result.add(
                        ScreenEvent(
                            timestampMs = timestamp,
                            isScreenOn = true,
                            packageName = event.packageName,
                        ),
                    )
                }

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.MOVE_TO_BACKGROUND,
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN -> {
                    result.add(
                        ScreenEvent(
                            timestampMs = timestamp,
                            isScreenOn = false,
                            packageName = event.packageName,
                        ),
                    )
                }
            }
        }

        result
            .sortedBy { it.timestampMs }
            .fold(mutableListOf<ScreenEvent>()) { acc, screenEvent ->
                val last = acc.lastOrNull()
                if (last != null && last.timestampMs == screenEvent.timestampMs && last.isScreenOn == screenEvent.isScreenOn) {
                    acc
                } else {
                    acc.add(screenEvent)
                    acc
                }
            }
    }

    private fun queryRangeUsage(
        manager: UsageStatsManager,
        startEpochMs: Long,
        endEpochMs: Long,
        dateKey: String,
        limit: Int,
    ): UsageSnapshot {
        val usageStats = manager.queryAndAggregateUsageStats(startEpochMs, endEpochMs) ?: emptyMap()
        val durationByEvents = mutableMapOf<String, Long>()
        val launchCounts = mutableMapOf<String, Int>()
        val hourlyAccumulators = (0..23).associateWith { BucketAccumulator() }.toMutableMap()

        val events = manager.queryEvents(startEpochMs, endEpochMs)
        val event = UsageEvents.Event()
        var activePackage: String? = null
        var activeStart = startEpochMs

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val packageName = event.packageName
                ?.takeIf { it.isNotBlank() && it != context.packageName }
                ?: continue
            val timestamp = event.timeStamp.coerceIn(startEpochMs, endEpochMs)

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    if (activePackage != null && activePackage != packageName) {
                        addSegment(
                            packageName = activePackage,
                            startEpochMs = activeStart,
                            endEpochMs = timestamp,
                            totalDurations = durationByEvents,
                            hourlyAccumulators = hourlyAccumulators,
                        )
                    }

                    if (activePackage != packageName) {
                        launchCounts[packageName] = (launchCounts[packageName] ?: 0) + 1
                        hourlyAccumulators[hourOf(timestamp)]
                            ?.launchesByPackage
                            ?.merge(packageName, 1, Int::plus)
                    }

                    activePackage = packageName
                    activeStart = timestamp
                }

                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (activePackage == packageName) {
                        addSegment(
                            packageName = packageName,
                            startEpochMs = activeStart,
                            endEpochMs = timestamp,
                            totalDurations = durationByEvents,
                            hourlyAccumulators = hourlyAccumulators,
                        )
                        activePackage = null
                        activeStart = timestamp
                    }
                }
            }
        }

        if (activePackage != null) {
            addSegment(
                packageName = activePackage,
                startEpochMs = activeStart,
                endEpochMs = endEpochMs,
                totalDurations = durationByEvents,
                hourlyAccumulators = hourlyAccumulators,
            )
        }

        val labels = mutableMapOf<String, String>()
        val usageTotals = usageStats
            .filterKeys { it != context.packageName }
            .mapValues { (packageName, stat) ->
                labels[packageName] = appLabelFor(packageName)
                stat.totalTimeInForeground
            }
        val mergedDurations = mergeForegroundDurations(usageTotals, durationByEvents)

        val allPackages = (mergedDurations.keys + launchCounts.keys).toSet()
        allPackages.forEach { packageName ->
            labels.putIfAbsent(packageName, appLabelFor(packageName))
        }

        val entries = allPackages
            .map { packageName ->
                AppUsageEntry(
                    packageName = packageName,
                    appLabel = labels[packageName].orEmpty().ifBlank { packageName },
                    foregroundTimeMs = mergedDurations[packageName] ?: 0L,
                    launchCount = launchCounts[packageName] ?: 0,
                )
            }
            .filter { it.foregroundTimeMs > 0L || it.launchCount > 0 }
            .sortedWith(
                compareByDescending<AppUsageEntry> { it.foregroundTimeMs }
                    .thenByDescending { it.launchCount }
                    .thenBy { it.appLabel.lowercase() },
            )
            .take(limit.coerceAtLeast(1))

        val hourlyBuckets = (0..23).map { hour ->
            val bucket = hourlyAccumulators[hour] ?: BucketAccumulator()
            val topEntries = bucket.durationsByPackage.keys
                .union(bucket.launchesByPackage.keys)
                .map { packageName ->
                    HourlyAppUsageEntry(
                        packageName = packageName,
                        appLabel = labels[packageName].orEmpty().ifBlank { packageName },
                        foregroundTimeMs = bucket.durationsByPackage[packageName] ?: 0L,
                        launchCount = bucket.launchesByPackage[packageName] ?: 0,
                    )
                }
                .filter { it.foregroundTimeMs > 0L || it.launchCount > 0 }
                .sortedWith(
                    compareByDescending<HourlyAppUsageEntry> { it.foregroundTimeMs }
                        .thenByDescending { it.launchCount }
                        .thenBy { it.appLabel.lowercase() },
                )
                .take(4)

            UsageHourBucket(
                hourOfDay = hour,
                label = "%02d:00".format(hour),
                foregroundTimeMs = bucket.durationsByPackage.values.sum(),
                launchCount = bucket.launchesByPackage.values.sum(),
                topEntries = topEntries,
            )
        }

        return UsageSnapshot(
            dateKey = dateKey,
            totalForegroundTimeMs = mergedDurations.values.sum(),
            totalLaunchCount = launchCounts.values.sum(),
            entries = entries,
            hourlyBuckets = hourlyBuckets,
            focusHourCount = hourlyBuckets.count { it.foregroundTimeMs >= 45L * 60L * 1000L && it.launchCount <= 3 },
            fragmentedHourCount = hourlyBuckets.count { it.launchCount >= 6 || (it.launchCount >= 3 && it.foregroundTimeMs in 1 until 15L * 60L * 1000L) },
            nightUsageMs = hourlyBuckets
                .filter { it.hourOfDay <= 5 || it.hourOfDay >= 23 }
                .sumOf { it.foregroundTimeMs },
        )
    }

    private fun addSegment(
        packageName: String,
        startEpochMs: Long,
        endEpochMs: Long,
        totalDurations: MutableMap<String, Long>,
        hourlyAccumulators: Map<Int, BucketAccumulator>,
    ) {
        if (endEpochMs <= startEpochMs) return
        totalDurations[packageName] = (totalDurations[packageName] ?: 0L) + (endEpochMs - startEpochMs)

        var cursor = startEpochMs
        while (cursor < endEpochMs) {
            val cursorTime = Instant.ofEpochMilli(cursor).atZone(AppZoneId)
            val bucketEnd = cursorTime.plusHours(1).withMinute(0).withSecond(0).withNano(0)
                .toInstant()
                .toEpochMilli()
            val segmentEnd = minOf(endEpochMs, bucketEnd)
            val duration = segmentEnd - cursor
            val hour = cursorTime.hour
            hourlyAccumulators[hour]?.let { bucket ->
                bucket.durationsByPackage[packageName] = (bucket.durationsByPackage[packageName] ?: 0L) + duration
            }
            cursor = segmentEnd
        }
    }

    private fun usageStatsManager(): UsageStatsManager {
        return context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    }

    private fun hourOf(epochMs: Long): Int {
        return Instant.ofEpochMilli(epochMs).atZone(AppZoneId).hour
    }

    private fun appLabelFor(packageName: String): String {
        return labelCache.getOrPut(packageName) {
            runCatching {
                val info = context.packageManager.getApplicationInfo(packageName, 0)
                context.packageManager.getApplicationLabel(info).toString()
            }.getOrDefault(packageName)
        }
    }
}
