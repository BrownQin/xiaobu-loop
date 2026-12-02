package com.learningloop.app.engine

import com.learningloop.app.data.AnchorCatalog
import com.learningloop.app.data.AnchorDef
import com.learningloop.app.data.AppDatabase
import com.learningloop.app.data.GradeLadder
import com.learningloop.app.data.Stage
import com.learningloop.app.data.entity.AnchorState
import com.learningloop.app.data.entity.Question

/**
 * 今日 Loop 计划：锁定一个知识板块里的一个锚点、一个最该补的认知层级、最多 3 道题。
 */
data class LoopPlan(
    val anchorCode: String,
    val anchorName: String,
    val topicName: String,
    val level: String,
    val levelLabel: String,
    val questions: List<Question>,
    val reason: String,
    /** 本轮目标难度档位 1-5，由最近作答证据自适应计算 */
    val targetDifficulty: Int = AdaptiveDifficulty.DEFAULT_TIER,
    /** 给家长看的一句话：为什么升档 / 降档 */
    val adaptiveNote: String = ""
)

/**
 * 生成器：决定「今天练哪个板块、哪个点、哪一层、给哪几道题」。
 *
 * 三步：
 *  1. 选板块：必修且还没稳固的板块优先，避免连续多天只在同一个点上打转
 *  2. 选锚点：前置达标 → 最近发展区（0.55–0.85）→ 概率最低的
 *  3. 选题：先排除冷却期内做过的题，再按「诊断 → 目标 → 迁移」三档难度组卷
 *
 * 判定「是否通过」不在这里，由 AnchorBktEngine 负责。
 */
object AnchorLoopEngine {

    private const val ZPD_LOW = 0.55f
    private const val ZPD_HIGH = 0.85f

    /** 冷却期：同一道题在这么多天内不重复出现 */
    private const val COOLDOWN_DAYS_KG = 3
    private const val COOLDOWN_DAYS_PRIMARY = 7

    suspend fun plan(
        db: AppDatabase,
        userId: Long,
        stage: String = Stage.PRIMARY_LOW,
        maxQuestions: Int = 3
    ): LoopPlan? {
        val states = db.anchorStateDao().listByUser(userId)
        val map = states.associateBy { it.anchorCode to it.cognitiveLevel }

        val cooldownDays = if (stage == Stage.KG) COOLDOWN_DAYS_KG else COOLDOWN_DAYS_PRIMARY
        val since = System.currentTimeMillis() - cooldownDays * 24L * 60 * 60 * 1000
        val recentIds = runCatching { db.learningRecordDao().questionIdsSince(userId, since) }
            .getOrDefault(emptyList())
            .toSet()

        val anchors = AnchorCatalog.forStage(stage)

        // 年级阶梯：一年级未达标只推一年级；达标后切到二年级，简单题靠 ZPD 与冷却自然跳过
        val ladder = GradeLadder.of(states, stage)
        val grade1Achieved = stage != Stage.KG &&
            ladder.grades.firstOrNull { it.grade == 1 }?.achieved == true
        val targetGrade = when {
            stage == Stage.KG -> 0
            grade1Achieved -> 2
            else -> 1
        }

        val topicHasSolid = anchors
            .filter { a -> AnchorCatalog.levels.all { l -> map[a.code to l]?.status == AnchorState.STATUS_SOLID } }
            .map { it.topic }
            .toSet()

        // 教学顺序：先年级，再板块顺序，再板块内锚点顺序；前置未达标的锚点会被过滤掉
        val topicOrder = AnchorCatalog.topicsOf(stage).associate { it.code to it.order }

        val scored = anchors
            .filter { it.grade <= targetGrade }
            .filter { prereqReady(it, map) }
            .mapNotNull { anchor ->
                val level = AnchorCatalog.levels.firstOrNull { lvl ->
                    map[anchor.code to lvl]?.status != AnchorState.STATUS_SOLID
                } ?: return@mapNotNull null
                val p = map[anchor.code to level]?.probability ?: anchor.bkt.init
                Candidate(
                    anchor = anchor,
                    level = level,
                    probability = p,
                    grade = anchor.grade,
                    topicOrder = topicOrder[anchor.topic] ?: 99,
                    anchorStage = anchor.stage,
                    topicSettled = anchor.topic in topicHasSolid
                )
            }
            .sortedWith(
                compareBy(
                    { if (it.grade == targetGrade) 0 else 1 },
                    { it.topicOrder },
                    { it.anchorStage },
                    { if (it.topicSettled) 1 else 0 },
                    { it.probability }
                )
            )

        val chosen = scored.firstOrNull { it.probability in ZPD_LOW..ZPD_HIGH }
            ?: scored.firstOrNull()
            ?: return null

        val anchor = chosen.anchor
        val level = chosen.level

        // 自适应难度：只看这个锚点最近的作答，连对升档、答错降档
        val evidence = AdaptiveDifficulty.fromRecords(
            db.learningRecordDao().recentByAnchor(userId, anchor.code, 12)
        )
        val questions = pickQuestions(
            db, anchor.code, level, stage, userId, recentIds, maxQuestions,
            targetDifficulty = evidence.targetTier
        )
        if (questions.isEmpty()) return null

        val state = map[anchor.code to level]
        val topicName = AnchorCatalog.topicOf(anchor.code)?.name ?: "综合"
        val reason = when {
            state == null || state.attempts == 0 -> "第一次接触「$topicName」，先看看你在哪一层"
            level == Question.LEVEL_UNDERSTANDING -> "记忆层已经过关，理解层还没通过"
            level == Question.LEVEL_APPLICATION -> "记忆和理解都过关了，试试在情境里用出来"
            else -> "这个点还没稳固，今天把它练熟"
        }

        return LoopPlan(
            anchorCode = anchor.code,
            anchorName = anchor.name,
            topicName = topicName,
            level = level,
            levelLabel = AnchorCatalog.levelLabel(level),
            questions = questions,
            reason = reason,
            targetDifficulty = evidence.targetTier,
            adaptiveNote = evidence.reason
        )
    }

    private data class Candidate(
        val anchor: AnchorDef,
        val level: String,
        val probability: Float,
        val grade: Int,
        val topicOrder: Int,
        val anchorStage: Int,
        val topicSettled: Boolean
    )

    /** 前置锚点达到 0.6 或已稳固才算可推进；前置未追踪时视为不阻塞 */
    private fun prereqReady(
        anchor: AnchorDef,
        map: Map<Pair<String, String>, AnchorState>
    ): Boolean = anchor.prerequisites.all { code ->
        val s = map[code to Question.LEVEL_MEMORY]
        s == null || s.status == AnchorState.STATUS_SOLID || s.probability >= 0.6f
    }

    /**
     * 组卷：诊断（易）→ 目标（中）→ 迁移（换表征）。
     *
     * 难度不再固定，而是围绕 [targetDifficulty] 展开：
     *  - 诊断题比目标难度低 1 档，先给孩子一个稳的起点；
     *  - 目标题正好落在目标档位；
     *  - 迁移题比目标难度高 1 档，验证能不能在换表征后仍然做对。
     *
     * 冷却期内的题优先排除；若题量不足导致凑不满 3 题，再逐步放宽。
     */
    private suspend fun pickQuestions(
        db: AppDatabase,
        anchorCode: String,
        level: String,
        stage: String,
        userId: Long,
        recentIds: Set<Long>,
        maxQuestions: Int,
        targetDifficulty: Int = AdaptiveDifficulty.DEFAULT_TIER
    ): List<Question> {
        var pool = db.questionDao().listByAnchorLevelStage(anchorCode, level, stage)
        if (pool.isEmpty()) pool = db.questionDao().listByAnchorStage(anchorCode, stage)
        if (pool.isEmpty()) {
            for (a in AnchorCatalog.forStage(stage)) {
                pool = db.questionDao().listByAnchorStage(a.code, stage)
                if (pool.isNotEmpty()) break
            }
        }
        if (pool.isEmpty()) return emptyList()

        val fresh = pool.filter { it.id !in recentIds }
        val source = if (fresh.size >= maxQuestions) fresh else pool

        val desired = listOf(
            (targetDifficulty - 1).coerceAtLeast(1),
            targetDifficulty.coerceIn(1, 5),
            (targetDifficulty + 1).coerceAtMost(5)
        )

        val picked = mutableListOf<Question>()
        val usedVariants = mutableSetOf<String>()

        desired.forEach { diff ->
            source
                .filter { q -> picked.none { it.id == q.id } }
                .sortedWith(
                    compareBy(
                        { kotlin.math.abs(it.difficulty - diff) },
                        { if (it.variantType.isNotEmpty() && it.variantType in usedVariants) 1 else 0 },
                        { it.difficulty }
                    )
                )
                .firstOrNull()
                ?.let {
                    picked += it
                    if (it.variantType.isNotEmpty()) usedVariants += it.variantType
                }
        }

        // 兜底补足
        for (q in source) {
            if (picked.size >= maxQuestions) break
            if (picked.none { it.id == q.id }) picked += q
        }
        return picked.take(maxQuestions)
    }
}
