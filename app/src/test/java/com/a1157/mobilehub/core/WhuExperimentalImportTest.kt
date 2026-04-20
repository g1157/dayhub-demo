package com.a1157.mobilehub.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WhuExperimentalImportTest {
    @Test
    fun importsZhljCurriculumEntries() {
        val capture = ExperimentalWhuPageCapture(
            source = "whu-zhlj",
            curriculumEntries = listOf(
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 2,
                    title = "电子设计自动化",
                    teacher = "常胜",
                    location = "1区5-201",
                    startClass = 8,
                    endClass = 9,
                    startWeek = 1,
                    endWeek = 16,
                ),
            ),
        )

        val schedule = ExperimentalWhuScheduleImporter.import(capture)

        assertEquals("whu-zhlj", schedule.source)
        assertEquals(1, schedule.courses.size)
        val course = schedule.courses.first()
        assertEquals("电子设计自动化", course.title)
        assertEquals("常胜", course.teacher)
        assertEquals("1区5-201", course.location)
        assertEquals(2, course.dayOfWeek)
        assertEquals("15:45", course.startTime)
        assertEquals("17:20", course.endTime)
        assertEquals((1..16).toList(), course.weekNumbers)
    }

    @Test
    fun importsFullZhljWeekFromRealPayload() {
        // 采自 2026-04-19 zhlj /whdxIndex/getCurriculum?date= 真实返回，涵盖 3 门正课 + 1 门机动实验
        val capture = ExperimentalWhuPageCapture(
            source = "whu-zhlj",
            curriculumEntries = listOf(
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 2, title = "电子设计自动化", teacher = "常胜", location = "1区5-201",
                    startClass = 8, endClass = 9, classCount = 2, startWeek = 1, endWeek = 16,
                ),
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 4, title = "数字集成电路设计", teacher = "江先阳", location = "1区5-313",
                    startClass = 3, endClass = 5, classCount = 3, startWeek = 1, endWeek = 16,
                ),
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 5, title = "模拟集成电路设计", teacher = "何进", location = "1区5-101",
                    startClass = 6, endClass = 8, classCount = 3, startWeek = 1, endWeek = 16,
                ),
                // 机动实验课（zhlj 用 day=8 表示），保留主课忽略机动
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 8, title = "电子设计自动化实验", teacher = "常胜",
                ),
            ),
        )

        val schedule = ExperimentalWhuScheduleImporter.import(capture)
        assertEquals(3, schedule.courses.size)

        val byTitle = schedule.courses.associateBy { it.title }
        val eda = byTitle.getValue("电子设计自动化")
        assertEquals(2, eda.dayOfWeek)
        assertEquals("15:45", eda.startTime)
        assertEquals("17:20", eda.endTime)

        val digital = byTitle.getValue("数字集成电路设计")
        assertEquals(4, digital.dayOfWeek)
        assertEquals("09:50", digital.startTime)
        assertEquals("12:15", digital.endTime)

        val analog = byTitle.getValue("模拟集成电路设计")
        assertEquals(5, analog.dayOfWeek)
        assertEquals("14:05", analog.startTime)
        assertEquals("16:30", analog.endTime)
    }

    @Test
    fun propagatesSemesterStartDateFromCapture() {
        val capture = ExperimentalWhuPageCapture(
            source = "whu-zhlj",
            semesterStartDate = "2026-03-01",
            termName = "2025-2026第二学期",
            weekCount = 18,
            scannedWeeks = 18,
            curriculumEntries = listOf(
                ExperimentalWhuCurriculumEntry(
                    dayOfWeek = 2, title = "电子设计自动化", teacher = "常胜", location = "1区5-201",
                    startClass = 8, endClass = 9, startWeek = 1, endWeek = 16,
                ),
            ),
        )

        val schedule = ExperimentalWhuScheduleImporter.import(capture)

        assertEquals("2026-03-01", schedule.inferredSemesterStart)
        assertTrue(schedule.source.isNotBlank())
    }

    @Test
    fun mergesDuplicateEntriesAcrossWeeks() {
        // 同一门课在多周扫描中重复出现，应只保留一份
        val duplicated = ExperimentalWhuCurriculumEntry(
            dayOfWeek = 4, title = "数字集成电路设计", teacher = "江先阳", location = "1区5-313",
            startClass = 3, endClass = 5, classCount = 3, startWeek = 1, endWeek = 16,
        )
        val capture = ExperimentalWhuPageCapture(
            source = "whu-zhlj",
            curriculumEntries = listOf(duplicated, duplicated.copy(), duplicated.copy()),
        )

        val schedule = ExperimentalWhuScheduleImporter.import(capture)

        assertEquals(1, schedule.courses.size)
    }

    @Test
    fun rejectsCaptureWithNoCourses() {
        val capture = ExperimentalWhuPageCapture(
            source = "whu-zhlj",
            errorMessage = "已登录但当前学期读到 0 门课。",
            curriculumEntries = emptyList(),
        )

        val ex = assertThrows(IllegalArgumentException::class.java) {
            ExperimentalWhuScheduleImporter.import(capture)
        }
        assertEquals("已登录但当前学期读到 0 门课。", ex.message)
    }
}
