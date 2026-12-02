package com.learningloop.app

import com.learningloop.app.data.entity.LearningRecord
import com.learningloop.app.engine.GrowthCurveAnalyzer.WeakKpItem
import com.learningloop.app.engine.WeeklyBriefCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** ?????????????:???(???)???????????? */
class WeeklyBriefTest {

    private val zone = TimeZone.getTimeZone("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private fun record(id: Long, timestamp: Long, correct: Boolean) = LearningRecord(
        userId = 1L,
        questionId = id,
        isCorrect = correct,
        durationMs = 3000,
        timestamp = timestamp,
        anchorCode = "g1-addsub-20",
        cognitiveLevel = "MEMORY",
        signalQuality = "NORMAL",
        selectedOption = "A"
    )

    @Test
    fun countsThisWeekAndComparesWithLastWeek() {
        // 2026-11-27 ???,???? 2026-11-23
        val now = at(2026, 11, 27)
        val records = listOf(
            record(1, at(2026, 11, 16, 9), true),   // ???
            record(2, at(2026, 11, 23, 9), false),  // ???
            record(3, at(2026, 11, 23, 10), true),  // ???,???
            record(4, at(2026, 11, 26, 9), true)    // ???
        )

        val brief = WeeklyBriefCalculator.compute(records, emptyList(), now, zone)

        assertEquals("2026-11-23", brief.weekStartDay)
        assertEquals("2026-11-27", brief.weekEndDay)
        assertEquals(3, brief.questionCount)
        assertEquals(2, brief.correctCount)
        assertEquals(67, brief.accuracyPercent)
        assertEquals(2, brief.activeDays)
        assertEquals(1, brief.prevQuestionCount)
        assertEquals(100, brief.prevAccuracyPercent)
        assertTrue(WeeklyBriefCalculator.compareLine(brief).contains("+2 ?"))
    }

    @Test
    fun emptyWeekGivesGuidanceAndReadableText() {
        val brief = WeeklyBriefCalculator.compute(emptyList(), emptyList(), at(2026, 11, 25), zone)

        assertEquals(0, brief.questionCount)
        assertEquals(0, brief.accuracyPercent)
        assertEquals(0, brief.activeDays)
        assertTrue(brief.suggestion.contains("???????"))

        val text = WeeklyBriefCalculator.toText("???", brief)
        assertTrue(text.contains("??????"))
        assertTrue(text.contains("????????"))
        assertTrue(text.contains("?????:??"))
    }

    @Test
    fun weakPointDrivesSuggestionAndDisplayName() {
        val weak = listOf(WeakKpItem(kp = "math-20?????", mastery = 32, subject = "??"))
        val brief = WeeklyBriefCalculator.compute(
            listOf(record(1, at(2026, 11, 24, 9), false)),
            weak,
            at(2026, 11, 27),
            zone
        )

        assertTrue(brief.suggestion.contains("20?????"))
        assertTrue(brief.suggestion.contains("32%"))
        assertTrue(WeeklyBriefCalculator.toText("???", brief).contains("20?????(32%)"))
    }
}
