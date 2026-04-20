package com.a1157.mobilehub.core

import kotlinx.serialization.Serializable

@Serializable
data class ExperimentalWhuCurriculumEntry(
    val dayOfWeek: Int = 0,
    val title: String = "",
    val teacher: String = "",
    val location: String = "",
    val startClass: Int = 0,
    val endClass: Int = 0,
    val classCount: Int = 0,
    val startWeek: Int = 0,
    val endWeek: Int = 0,
    val sectionPlan: String = "",
    val courseType: String = "",
)

@Serializable
data class ExperimentalWhuPageCapture(
    val pageUrl: String = "",
    val pageTitle: String = "",
    val source: String = "",
    val semesterStartDate: String = "",
    val termName: String = "",
    val weekCount: Int = 0,
    val scannedWeeks: Int = 0,
    val curriculumEntries: List<ExperimentalWhuCurriculumEntry> = emptyList(),
    val errorMessage: String = "",
)

object ExperimentalWhuScheduleImporter {
    fun import(capture: ExperimentalWhuPageCapture): CourseSchedule {
        val courses = capture.curriculumEntries
            .distinctBy {
                listOf(
                    it.dayOfWeek,
                    normalizeSpace(it.title),
                    it.startClass,
                    it.endClass,
                    it.classCount,
                    it.startWeek,
                    it.endWeek,
                    normalizeSpace(it.location),
                    normalizeSpace(it.teacher),
                )
            }
            .mapIndexedNotNull { index, item -> item.toCourseEvent(index) }

        require(courses.isNotEmpty()) {
            capture.errorMessage.ifBlank {
                "当前页面还没有可导入的课表数据。请先在智慧珞珈完成统一认证，再点「重新识别」。"
            }
        }

        return CourseSchedule(
            courses = courses,
            importedAt = System.currentTimeMillis(),
            source = capture.source.ifBlank { "whu-zhlj" },
            inferredSemesterStart = capture.semesterStartDate,
        )
    }

    private fun ExperimentalWhuCurriculumEntry.toCourseEvent(index: Int): CourseEvent? {
        val normalizedTitle = normalizeSpace(title)
        if (normalizedTitle.isBlank()) return null
        if (dayOfWeek !in 1..7) return null

        val safeStartClass = startClass.takeIf { it > 0 } ?: return null
        val safeEndClass = when {
            endClass >= safeStartClass -> endClass
            classCount > 1 -> safeStartClass + classCount - 1
            else -> safeStartClass
        }
        val (startTime, endTime) = periodRange(safeStartClass, safeEndClass)
        val safeStartWeek = startWeek.takeIf { it > 0 } ?: 1
        val safeEndWeek = endWeek.takeIf { it >= safeStartWeek } ?: safeStartWeek
        val weekNumbers = (safeStartWeek..safeEndWeek).toList()

        return CourseEvent(
            id = "whu_zhlj_${index}_${normalizedTitle.hashCode().toUInt().toString(16)}",
            title = normalizedTitle,
            location = normalizeSpace(location),
            teacher = normalizeSpace(teacher),
            dayOfWeek = dayOfWeek,
            startTime = startTime,
            endTime = endTime,
            startWeek = safeStartWeek,
            endWeek = safeEndWeek,
            weekNumbers = weekNumbers,
            firstDate = "",
            color = index % 8,
        )
    }

    private fun periodRange(startClass: Int, endClass: Int): Pair<String, String> {
        val safeEndClass = endClass.coerceAtLeast(startClass)
        val startSlot = PeriodSlots[startClass]
        val endSlot = PeriodSlots[safeEndClass]
        return (startSlot?.first ?: "08:00") to (endSlot?.second ?: startSlot?.second ?: "08:45")
    }

    private fun normalizeSpace(value: String): String {
        return value
            .replace("\u00A0", " ")
            .replace(Regex("[\\t ]+"), " ")
            .replace(Regex("\\n+"), "\n")
            .trim()
    }

    // 武大 14 节制节次时间，由 zhlj getScheduleData 真实开始时刻反推核对。
    private val PeriodSlots = mapOf(
        1 to ("08:00" to "08:45"),
        2 to ("08:50" to "09:35"),
        3 to ("09:50" to "10:35"),
        4 to ("10:40" to "11:25"),
        5 to ("11:30" to "12:15"),
        6 to ("14:05" to "14:50"),
        7 to ("14:55" to "15:40"),
        8 to ("15:45" to "16:30"),
        9 to ("16:35" to "17:20"),
        10 to ("17:25" to "18:10"),
        11 to ("18:30" to "19:15"),
        12 to ("19:20" to "20:05"),
        13 to ("20:10" to "20:55"),
        14 to ("21:00" to "21:45"),
    )
}
