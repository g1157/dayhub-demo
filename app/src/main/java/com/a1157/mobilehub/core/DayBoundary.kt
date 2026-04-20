package com.a1157.mobilehub.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

const val DAY_BOUNDARY_HOUR = 4
val AppZoneId: ZoneId = ZoneId.of("Asia/Shanghai")
private val DayKeyFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun logicalDateNow(zoneId: ZoneId = AppZoneId): LocalDate {
    return logicalDateAt(ZonedDateTime.now(zoneId))
}

fun logicalDateAt(epochMs: Long, zoneId: ZoneId = AppZoneId): LocalDate {
    return logicalDateAt(Instant.ofEpochMilli(epochMs), zoneId)
}

fun logicalDateAt(instant: Instant, zoneId: ZoneId = AppZoneId): LocalDate {
    return instant.atZone(zoneId)
        .minusHours(DAY_BOUNDARY_HOUR.toLong())
        .toLocalDate()
}

fun logicalDateAt(dateTime: ZonedDateTime): LocalDate {
    return dateTime.minusHours(DAY_BOUNDARY_HOUR.toLong()).toLocalDate()
}

fun logicalDateKeyNow(zoneId: ZoneId = AppZoneId): String {
    return logicalDateNow(zoneId).format(DayKeyFormatter)
}

fun logicalDateKeyAt(epochMs: Long, zoneId: ZoneId = AppZoneId): String {
    return logicalDateAt(epochMs, zoneId).format(DayKeyFormatter)
}

fun logicalDateKeyAt(instant: Instant, zoneId: ZoneId = AppZoneId): String {
    return logicalDateAt(instant, zoneId).format(DayKeyFormatter)
}

fun logicalDateKeyFromIso(value: String, zoneId: ZoneId = AppZoneId): String? {
    val normalized = value.trim()
    if (normalized.isBlank()) return null

    return runCatching {
        logicalDateAt(ZonedDateTime.parse(normalized).toInstant(), zoneId)
    }.recoverCatching {
        logicalDateAt(Instant.parse(normalized), zoneId)
    }.getOrNull()?.format(DayKeyFormatter)
}

fun logicalDayStart(date: LocalDate, zoneId: ZoneId = AppZoneId): ZonedDateTime {
    return date.atTime(DAY_BOUNDARY_HOUR, 0).atZone(zoneId)
}

fun logicalDayStartEpochMs(date: LocalDate, zoneId: ZoneId = AppZoneId): Long {
    return logicalDayStart(date, zoneId).toInstant().toEpochMilli()
}
