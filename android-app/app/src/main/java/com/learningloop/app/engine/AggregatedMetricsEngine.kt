package com.learningloop.app.engine

import com.learningloop.app.data.AppDatabase
import com.learningloop.app.data.entity.AnchorState
import com.learningloop.app.data.entity.LearningRecord

/**
 * 端侧聚合统计量。
 *
 * 只包含计数与正确率，不含单条作答、时间戳、题目/选项内容或设备标识。
 * 即使家长显式开启验证回路，离开设备的也只有下面这些整数。
 */
data class AggregatedMetrics(
    val totalAnswers: Int,
    /** 与上一题不同的「锚点 × 层级」作答数，用来观察引擎是否在推进 */
    val anchorJumpAnswers: Int,
    /** 犹豫信号（HESITANT）作答数 */
    val hesitantAnswers: Int,
    val hesitantCorrect: Int,
    /** 同一道题冷却期结束后的首答数 */
    val cooldownFirstAnswers: Int,
    val cooldownFirstCorrect: Int,
    /** 秒答疑似猜对的数量与其中答对数 */
    val fastSuspectAnswers: Int,
    val fastSuspectCorrect: Int
) {
    val hesitantAccuracy: Int
        get() = percent(hesitantCorrect, hesitantAnswers)

    val cooldownFirstAccuracy: Int
        get() = percent(cooldownFirstCorrect, cooldownFirstAnswers)

    val fastSuspectAccuracy: Int
        get() = percent(fastSuspectCorrect, fastSuspectAnswers)

    companion object {
        fun percent(part: Int, total: Int): Int =
            if (total <= 0) 0 else Math.round(part * 100f / total)
    }
}

/**
 * 聚合验证回路：在端侧把作答流水压成少量统计量。
 *
 * 全部计算都在本机完成；上传由 [TelemetryReporter] 负责，且必须家长显式开启。
 */
object AggregatedMetricsEngine {

    /** 与组卷冷却期保持一致：幼儿园 3 天，小学 7 天；统计取更短口径，保守一些 */
    const val COOLDOWN_DAYS = 3
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** 纯函数，便于单测；输入需按时间升序 */
    fun computeFrom(records: List<LearningRecord>): AggregatedMetrics {
        var anchorJump = 0
        var hesitant = 0
        var hesitantCorrect = 0
        var cooldownFirst = 0
        var cooldownFirstCorrect = 0
        var fastSuspect = 0
        var fastSuspectCorrect = 0

        var prevAnchor = ""
        var prevLevel = ""
        val lastAnsweredAt = HashMap<Long, Long>()
        val cooldownMs = COOLDOWN_DAYS * DAY_MS

        records.sortedBy { it.timestamp }.forEach { r ->
            if (r.anchorCode.isNotEmpty() &&
                (r.anchorCode != prevAnchor || r.cognitiveLevel != prevLevel)
            ) {
                anchorJump++
            }
            prevAnchor = r.anchorCode
            prevLevel = r.cognitiveLevel

            val last = lastAnsweredAt[r.questionId]
            if (last == null || r.timestamp - last >= cooldownMs) {
                cooldownFirst++
                if (r.isCorrect) cooldownFirstCorrect++
            }
            lastAnsweredAt[r.questionId] = r.timestamp

            when (r.signalQuality) {
                AnchorState.SIGNAL_HESITANT -> {
                    hesitant++
                    if (r.isCorrect) hesitantCorrect++
                }
                AnchorState.SIGNAL_FAST_SUSPECT -> {
                    fastSuspect++
                    if (r.isCorrect) fastSuspectCorrect++
                }
            }
        }

        return AggregatedMetrics(
            totalAnswers = records.size,
            anchorJumpAnswers = anchorJump,
            hesitantAnswers = hesitant,
            hesitantCorrect = hesitantCorrect,
            cooldownFirstAnswers = cooldownFirst,
            cooldownFirstCorrect = cooldownFirstCorrect,
            fastSuspectAnswers = fastSuspect,
            fastSuspectCorrect = fastSuspectCorrect
        )
    }

    suspend fun compute(db: AppDatabase, userId: Long): AggregatedMetrics =
        computeFrom(db.learningRecordDao().listByUser(userId))
}
