package com.a1157.mobilehub.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

@Serializable
data class CourseEvent(
    val id: String,
    val title: String,
    val location: String = "",
    val teacher: String = "",
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val startWeek: Int = 1,
    val endWeek: Int = 18,
    val weekNumbers: List<Int> = emptyList(),
    val firstDate: String = "",
    val color: Int = 0,
) {
    fun matchesWeek(week: Int): Boolean {
        if (weekNumbers.isNotEmpty()) return week in weekNumbers
        return week in startWeek..endWeek
    }
}

@Serializable
data class CourseSchedule(
    val courses: List<CourseEvent> = emptyList(),
    val importedAt: Long = 0L,
    val source: String = "",
    val inferredSemesterStart: String = "",
)

data class TodayCoursesSummary(
    val currentWeek: Int? = null,
    val courses: List<CourseEvent> = emptyList(),
    val semesterConfigured: Boolean = false,
)

data class WeekCourseDay(
    val date: LocalDate,
    val courses: List<CourseEvent> = emptyList(),
    val isToday: Boolean = false,
)

data class WeekCoursesSummary(
    val currentWeek: Int? = null,
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val days: List<WeekCourseDay> = emptyList(),
    val semesterConfigured: Boolean = false,
)

fun resolveTodayCourses(
    schedule: CourseSchedule,
    semesterStartDate: String,
    date: LocalDate = logicalDateNow(),
): TodayCoursesSummary {
    val currentWeek = calculateAcademicWeek(semesterStartDate, date)
    val todayCourses = schedule.courses
        .filter { course ->
            course.dayOfWeek == date.dayOfWeek.value &&
                (currentWeek == null || course.matchesWeek(currentWeek))
        }
        .sortedBy { it.startTime }

    return TodayCoursesSummary(
        currentWeek = currentWeek,
        courses = todayCourses,
        semesterConfigured = semesterStartDate.isNotBlank(),
    )
}

fun resolveWeekCourses(
    schedule: CourseSchedule,
    semesterStartDate: String,
    date: LocalDate = logicalDateNow(),
): WeekCoursesSummary {
    val currentWeek = calculateAcademicWeek(semesterStartDate, date)
    val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = (0..6).map { offset ->
        val currentDate = weekStart.plusDays(offset.toLong())
        val courses = schedule.courses
            .filter { course ->
                course.dayOfWeek == currentDate.dayOfWeek.value &&
                    (currentWeek == null || course.matchesWeek(currentWeek))
            }
            .sortedBy { it.startTime }
        WeekCourseDay(
            date = currentDate,
            courses = courses,
            isToday = currentDate == date,
        )
    }

    return WeekCoursesSummary(
        currentWeek = currentWeek,
        weekStart = weekStart,
        weekEnd = weekStart.plusDays(6),
        days = days,
        semesterConfigured = semesterStartDate.isNotBlank(),
    )
}

fun calculateAcademicWeek(
    semesterStartDate: String,
    date: LocalDate = logicalDateNow(),
): Int? {
    val start = parseLocalDateOrNull(semesterStartDate) ?: return null
    if (date.isBefore(start)) return 1
    return ChronoUnit.WEEKS.between(start, date).toInt() + 1
}

class CourseStore(
    context: Context,
    private val json: Json,
) {
    private val file = File(context.filesDir, "course_schedule.json")
    private val _scheduleFlow = MutableStateFlow(load())
    val scheduleFlow: StateFlow<CourseSchedule> = _scheduleFlow

    fun current(): CourseSchedule = _scheduleFlow.value

    suspend fun save(schedule: CourseSchedule) {
        withContext(Dispatchers.IO) {
            file.writeText(json.encodeToString(schedule))
            _scheduleFlow.value = schedule
        }
    }

    suspend fun clear() {
        withContext(Dispatchers.IO) {
            if (file.exists()) {
                file.delete()
            }
            _scheduleFlow.value = CourseSchedule()
        }
    }

    suspend fun importFromIcs(icsContent: String): CourseSchedule {
        val schedule = IcsParser.parse(icsContent)
        require(schedule.courses.isNotEmpty()) { "未解析到任何课程，请检查 ICS 文件内容。" }
        save(schedule)
        return schedule
    }

    private fun load(): CourseSchedule {
        if (!file.exists()) return CourseSchedule()
        return runCatching {
            json.decodeFromString(CourseSchedule.serializer(), file.readText())
        }.getOrDefault(CourseSchedule())
    }
}

private data class CourseOccurrence(
    val title: String,
    val location: String,
    val teacher: String,
    val date: LocalDate,
    val startTime: String,
    val endTime: String,
    val dayOfWeek: Int,
)

object IcsParser {
    fun parse(icsContent: String): CourseSchedule {
        val occurrences = mutableListOf<CourseOccurrence>()
        val vevents = icsContent
            .replace("\r\n", "\n")
            .split("BEGIN:VEVENT")
            .drop(1)
            .map { it.substringBefore("END:VEVENT") }

        vevents.forEach { block ->
            val props = parseProperties(block)
            val title = props["SUMMARY"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val start = props["DTSTART"]?.let(::parseIcsDateTime) ?: return@forEach
            val end = props["DTEND"]?.let(::parseIcsDateTime)
                ?: start.plusMinutes(95)
            val rrule = props["RRULE"].orEmpty()
            val location = props["LOCATION"].orEmpty()
            val description = props["DESCRIPTION"].orEmpty().replace("\\n", "\n")
            val teacher = extractTeacher(description)

            expandOccurrences(start, rrule).forEach { date ->
                occurrences += CourseOccurrence(
                    title = title,
                    location = location,
                    teacher = teacher,
                    date = date,
                    startTime = formatTime(start),
                    endTime = formatTime(end),
                    dayOfWeek = date.dayOfWeek.value,
                )
            }
        }

        val firstDate = occurrences.minOfOrNull { it.date } ?: return CourseSchedule()
        val grouped = occurrences
            .groupBy { occurrence ->
                listOf(
                    occurrence.title,
                    occurrence.location,
                    occurrence.teacher,
                    occurrence.dayOfWeek.toString(),
                    occurrence.startTime,
                    occurrence.endTime,
                ).joinToString("|")
            }
            .values
            .sortedBy { group -> group.minOf { it.date } }

        val courses = grouped.mapIndexed { index, group ->
            val sortedDates = group.map { it.date }.distinct().sorted()
            val weekNumbers = sortedDates
                .map { date -> ChronoUnit.WEEKS.between(firstDate, date).toInt() + 1 }
                .distinct()
                .sorted()
            val first = group.first()
            CourseEvent(
                id = "course_${index}_${first.title.hashCode().toUInt().toString(16)}",
                title = first.title,
                location = first.location,
                teacher = first.teacher,
                dayOfWeek = first.dayOfWeek,
                startTime = first.startTime,
                endTime = first.endTime,
                startWeek = weekNumbers.firstOrNull() ?: 1,
                endWeek = weekNumbers.lastOrNull() ?: 1,
                weekNumbers = weekNumbers,
                firstDate = sortedDates.firstOrNull()?.toString().orEmpty(),
                color = index % 8,
            )
        }

        return CourseSchedule(
            courses = courses,
            importedAt = System.currentTimeMillis(),
            source = "ics",
            inferredSemesterStart = firstDate.toString(),
        )
    }

    private fun parseProperties(block: String): Map<String, String> {
        val unfolded = block.replace(Regex("\n[ \t]"), "")
        return buildMap {
            unfolded.lines().forEach { line ->
                val colonIndex = line.indexOf(':')
                if (colonIndex <= 0) return@forEach
                val key = line.substring(0, colonIndex)
                    .substringBefore(';')
                    .trim()
                    .uppercase()
                val value = line.substring(colonIndex + 1).trim()
                put(key, value)
            }
        }
    }

    private fun expandOccurrences(
        start: LocalDateTime,
        rrule: String,
    ): List<LocalDate> {
        if (!rrule.contains("FREQ=WEEKLY")) return listOf(start.toLocalDate())

        val interval = Regex("INTERVAL=(\\d+)").find(rrule)?.groupValues?.get(1)?.toLongOrNull() ?: 1L
        val count = Regex("COUNT=(\\d+)").find(rrule)?.groupValues?.get(1)?.toIntOrNull()
        val until = Regex("UNTIL=([^;]+)").find(rrule)?.groupValues?.get(1)?.let(::parseIcsDateTime)

        return when {
            count != null -> (0 until count).map { index ->
                start.toLocalDate().plusWeeks(index.toLong() * interval)
            }
            until != null -> buildList {
                var current = start.toLocalDate()
                while (!current.isAfter(until.toLocalDate())) {
                    add(current)
                    current = current.plusWeeks(interval)
                }
            }
            else -> listOf(start.toLocalDate())
        }
    }

    private fun parseIcsDateTime(raw: String): LocalDateTime? {
        val value = raw.trim().removeSuffix("Z")
        return runCatching {
            when {
                value.contains('T') && value.length >= 15 -> LocalDateTime.parse(
                    value.take(15),
                    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"),
                )
                value.contains('T') && value.length >= 13 -> LocalDateTime.parse(
                    value.take(13),
                    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmm"),
                )
                else -> LocalDate.parse(value.take(8), DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay()
            }
        }.getOrNull()
    }

    private fun extractTeacher(description: String): String {
        val line = description.lineSequence().firstOrNull { line ->
            line.contains("教师") || line.contains("老师")
        } ?: return ""
        return line.substringAfter(':', line.substringAfter('：', "")).trim()
    }

    private fun formatTime(dateTime: LocalDateTime): String {
        return "%02d:%02d".format(dateTime.hour, dateTime.minute)
    }
}

private fun parseLocalDateOrNull(value: String): LocalDate? {
    return runCatching { LocalDate.parse(value) }.getOrNull()
}
