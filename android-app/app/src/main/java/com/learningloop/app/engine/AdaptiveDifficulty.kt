package com.learningloop.app.engine

import com.learningloop.app.data.entity.LearningRecord

/**
 * 端侧自适应难度阶梯。
 *
 * 只看「最近作答」这一条证据链，不引入新的模型参数：
 *  - 连对 3 题升到 3 档，连对 6 题升到 4 档，连对 9 题升到 5 档；
 *  - 最近 3 题里只要有 1 题没做对，下一轮降回 1 档；
 *  - 没有作答记录时从 2 档（中等）起步。
 *
 * 难度档位与题目的 difficulty（1-5）一一对应，由组卷器换算成
 * 「诊断题 → 目标题 → 迁移题」的三档难度。
 */
object AdaptiveDifficulty {

    const val MIN_TIER = 1
    const val MAX_TIER = 5
    const val DEFAULT_TIER = 2

    data class Evidence(
        val targetTier: Int,
        val correctStreak: Int,
        /** 本轮是否因最近答错而降档 */
        val lowered: Boolean,
        /** 给家长/孩子看的一句话解释 */
        val reason: String
    )

    /**
     * @param recentNewestFirst 最近作答是否正确，按时间从新到旧
     */
    fun targetTier(recentNewestFirst: List<Boolean>): Evidence {
        if (recentNewestFirst.isEmpty()) {
            return Evidence(DEFAULT_TIER, 0, false, "先从中等难度开始")
        }

        val streak = recentNewestFirst.takeWhile { it }.size
        val anyWrongInWindow = recentNewestFirst.take(3).any { !it }
        val tier = when {
            streak >= 9 -> 5
            streak >= 6 -> 4
            streak >= 3 -> 3
            anyWrongInWindow -> 1
            else -> DEFAULT_TIER
        }.coerceIn(MIN_TIER, MAX_TIER)

        val reason = when {
            tier == 1 -> "最近有题没做对，这一轮先降一点难度"
            streak >= 9 -> "最近连对 $streak 题，这一轮升到最高难度"
            streak >= 6 -> "最近连对 $streak 题，这一轮再升一档"
            streak >= 3 -> "最近连对 $streak 题，这一轮提高一点难度"
            else -> "先按当前难度稳稳练"
        }
        return Evidence(tier, streak, tier < DEFAULT_TIER, reason)
    }

    fun fromRecords(recentNewestFirst: List<LearningRecord>): Evidence =
        targetTier(
            recentNewestFirst
                .sortedByDescending { it.timestamp }
                .map { it.isCorrect }
        )
}
