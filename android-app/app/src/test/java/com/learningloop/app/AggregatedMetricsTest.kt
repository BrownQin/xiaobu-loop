package com.learningloop.app

import com.learningloop.app.data.entity.AnchorState
import com.learningloop.app.data.entity.LearningRecord
import com.learningloop.app.engine.AggregatedMetricsEngine
import org.junit.Assert.assertEquals
import org.junit.Test

/** 聚合验证回路：统计口径必须稳定，且只产出统计值。 */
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
            // 同一题 1 天后重做：仍在冷却期内，不计入「冷却期后首答」
            record(1, day, correct = true),
            // 换到理解层：锚点跃迁 + 秒答
            record(
                2, 2 * day, correct = true,
                level = "UNDERSTANDING", signal = AnchorState.SIGNAL_FAST_SUSPECT
            ),
            // 同一题 8 天后重做：已过冷却期，计入首答，且犹豫答错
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
