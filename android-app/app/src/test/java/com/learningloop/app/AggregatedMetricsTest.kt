package com.learningloop.app

import com.learningloop.app.data.entity.AnchorState
import com.learningloop.app.data.entity.LearningRecord
import com.learningloop.app.engine.AggregatedMetricsEngine
import org.junit.Assert.assertEquals
import org.junit.Test

/** ??????:????????,???????? */
class AggregatedMetricsTest {

    private val day = 24L * 60 * 60 * 1000

    private fun record(
        questionId: Long,
        timestamp: Long,
        correct: Boolean,
        anchor: String = "g1-addsub-20",
        level: String = "MEMORY",
        signal: String = AnchorState.SIGNAL_NORMAL
    ) = LearningRecord(
        userId = 1L,
        questionId = questionId,
        isCorrect = correct,
        durationMs = 3000,
        timestamp = timestamp,
        anchorCode = anchor,
        cognitiveLevel = level,
        signalQuality = signal,
        selectedOption = "A"
    )

    @Test
    fun computesCountsAndAccuracies() {
        val records = listOf(
            record(1, 0, correct = true, signal = AnchorState.SIGNAL_HESITANT),
            // ??? 1 ????:??????,???????????
            record(1, day, correct = true),
            // ?????:???? + ??
            record(
                2, 2 * day, correct = true,
                level = "UNDERSTANDING", signal = AnchorState.SIGNAL_FAST_SUSPECT
            ),
            // ??? 8 ????:?????,????,?????
            record(2, 10 * day, correct = false, level = "UNDERSTANDING",
                signal = AnchorState.SIGNAL_HESITANT),
            record(3, 11 * day, correct = true, level = "UNDERSTANDING")
        )

        val m = AggregatedMetricsEngine.computeFrom(records)

        assertEquals(5, m.totalAnswers)
        assertEquals(2, m.anchorJumpAnswers)
        assertEquals(2, m.hesitantAnswers)
        assertEquals(1, m.hesitantCorrect)
        assertEquals(50, m.hesitantAccuracy)
        assertEquals(4, m.cooldownFirstAnswers)
        assertEquals(3, m.cooldownFirstCorrect)
        assertEquals(75, m.cooldownFirstAccuracy)
        assertEquals(1, m.fastSuspectAnswers)
        assertEquals(100, m.fastSuspectAccuracy)
    }

    @Test
    fun emptyRecordsGiveZero() {
        val m = AggregatedMetricsEngine.computeFrom(emptyList())
        assertEquals(0, m.totalAnswers)
        assertEquals(0, m.hesitantAccuracy)
        assertEquals(0, m.cooldownFirstAccuracy)
    }
}
