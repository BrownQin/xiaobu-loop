package com.learningloop.app.engine

import com.learningloop.app.data.entity.LearningRecord
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * 家长本周学习简报。
 *
 * 把散落的作答记录压成家长能直接读、也能直接转发给家人的几行结论：
 * 本周做了多少题、正确率、坚持了几天、和上周比变化如何、最该补哪个知识点。
 */
data class WeeklyBrief(
    /** 本周一 yyyy-MM-dd */
    val weekStartDay: String,
    /** 统计截止日（今天）yyyy-MM-dd */
    val weekEndDay: String,
    val questionCount: Int,
    val correctCount: Int,
    /** 0 ~ 100 */
    val accuracyPercent: Int,
    /** 本周有作答的天数 */
    val activeDays: Int,
    val prevQuestionCount: Int,
    val prevAccuracyPercent: Int,
    val weakPoints: List<GrowthCurveAnalyzer.WeakKpItem>,
    val suggestion: String
)

/**
 * 纯本地规则计算，不依赖 Android 与数据库，便于单测固定时间口径。
 */
object WeeklyBriefCalculator {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun compute(
        records: List<LearningRecord>,
        weakPoints: List<GrowthCurveAnalyzer.WeakKpItem>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): WeeklyBrief {
        // 本周一 00:00（按自然周，周一是起点，不跟随系统「一周第一天」设置）
        val monday = Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Calendar 的 DAY_OF_WEEK：周日=1 … 周六=7，换算成距周一的天数
        val daysSinceMonday = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7
        monday.add(Calendar.DAY_OF_YEAR, -daysSinceMonday)

        val weekStart = monday.timeInMillis
        val prevWeekStart = weekStart - 7 * DAY_MS

        val thisWeek = records.filter { it.timestamp in weekStart..nowMillis }
        val prevWeek = records.filter { it.timestamp >= prevWeekStart && it.timestamp < weekStart }

        val correct = thisWeek.count { it.isCorrect }
        val prevCorrect = prevWeek.count { it.isCorrect }
        val accuracy = percent(correct, thisWeek.size)

        return WeeklyBrief(
            weekStartDay = dayString(weekStart, zone),
            weekEndDay = dayString(nowMillis, zone),
            questionCount = thisWeek.size,
            correctCount = correct,
            accuracyPercent = accuracy,
            activeDays = thisWeek.map { dayString(it.timestamp, zone) }.distinct().size,
            prevQuestionCount = prevWeek.size,
            prevAccuracyPercent = percent(prevCorrect, prevWeek.size),
            weakPoints = weakPoints,
            suggestion = suggestionOf(thisWeek.size, accuracy, weakPoints)
        )
    }

    /** 与上周的对比结论，页面和复制文本共用一套口径 */
    fun compareLine(brief: WeeklyBrief): String {
        if (brief.prevQuestionCount == 0) return "与上周相比：上周没有练习记录"
        val countText = when {
            brief.questionCount == brief.prevQuestionCount -> "持平"
            brief.questionCount > brief.prevQuestionCount ->
                "+${brief.questionCount - brief.prevQuestionCount} 道"
            else -> "${brief.questionCount - brief.prevQuestionCount} 道"
        }
        val diff = brief.accuracyPercent - brief.prevAccuracyPercent
        val accuracyText = when {
            diff == 0 -> "持平"
            diff > 0 -> "+$diff%"
            else -> "$diff%"
        }
        return "与上周相比：做题 $countText · 正确率 $accuracyText"
    }

    /** 可直接复制到聊天里的纯文本 */
    fun toText(childName: String, brief: WeeklyBrief): String = buildString {
        appendLine("【$childName · 本周学习简报】")
        appendLine("统计周期：${brief.weekStartDay} 至 ${brief.weekEndDay}")
        appendLine(
            "做题 ${brief.questionCount} 道 · 正确率 ${brief.accuracyPercent}% · " +
                "学习 ${brief.activeDays} 天"
        )
        appendLine(compareLine(brief))
        if (brief.weakPoints.isEmpty()) {
            appendLine("薄弱知识点：暂无")
        } else {
            appendLine(
                "薄弱知识点：" + brief.weakPoints.joinToString("、") {
                    "${displayName(it.kp)}（${it.mastery}%）"
                }
            )
        }
        append("建议：${brief.suggestion}")
    }

    fun displayName(kp: String): String = kp.substringAfter("-").ifBlank { kp }

    private fun percent(correct: Int, total: Int): Int =
        if (total <= 0) 0 else Math.round(correct * 100.0 / total).toInt()

    private fun dayString(millis: Long, zone: TimeZone): String {
        val c = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return String.format(
            Locale.CHINA,
            "%04d-%02d-%02d",
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun suggestionOf(
        questionCount: Int,
        accuracyPercent: Int,
        weakPoints: List<GrowthCurveAnalyzer.WeakKpItem>
    ): String {
        if (questionCount == 0) {
            return "本周还没有练习记录，先陪孩子做 3 道记忆层的题找回手感。"
        }
        val low = weakPoints.firstOrNull { it.mastery < 40 }
        if (low != null) {
            return "「${displayName(low.kp)}」掌握度只有 ${low.mastery}%，" +
                "建议今天花 10 分钟练 3-5 道同知识点题目。"
        }
        if (accuracyPercent < 60) {
            return "本周正确率偏低，优先陪孩子重做错题本里的题，把错因说清楚再刷新题。"
        }
        return "保持当前节奏，每周 2-3 次短练习，重点看薄弱知识点的掌握度有没有回升。"
    }
}
