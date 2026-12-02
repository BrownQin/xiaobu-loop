package com.learningloop.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.learningloop.app.data.AnchorCatalog
import com.learningloop.app.data.AppDatabase
import com.learningloop.app.data.Stage
import com.learningloop.app.data.entity.AnchorState
import com.learningloop.app.data.entity.LearningRecord
import com.learningloop.app.data.entity.Question
import com.learningloop.app.engine.AnchorBktEngine
import com.learningloop.app.engine.AnchorLoopEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * 引擎行为快照：固定虚拟学生序列，逐轮输出
 *  - 选中的锚点与认知层级；
 *  - 冷却期过滤掉了多少题；
 *  - 该锚点三层的状态与概率变化。
 *
 * 同一序列跑两遍必须得到完全相同的快照，验收「可复现」。
 * 运行：./gradlew :app:testDebugUnitTest --tests "com.learningloop.app.EngineSnapshotTest"
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class EngineSnapshotTest {

    private val stage = Stage.PRIMARY_LOW
    private val target = "g1-addsub-20"
    private val userId = 1L
    private val dayMs = 24L * 60 * 60 * 1000

    @Test
    fun fixedStudentSequence_isReproducible() {
        val first = runSequence()
        val second = runSequence()

        assertEquals("同一虚拟学生序列必须产出相同快照", first, second)
        assertTrue(first.contains("round 1 anchor=$target level=MEMORY"))
        assertTrue(first.contains("round 2 anchor=$target level=MEMORY"))
        assertTrue("第 2 轮应因冷却期跳过第 1 轮做过的 3 道题", first.contains("cooldownSkipped=3"))
        assertTrue(first.contains("round 3 anchor=$target level=UNDERSTANDING"))
        assertTrue(first.contains("round 4 anchor=$target level=APPLICATION"))
        assertTrue(first.contains("round 5 anchor=math-add-carry level=MEMORY"))
        assertTrue(first.contains("MEMORY=SOLID"))
        println(first)
    }

    /** 固定序列：第 1 轮全错 → 第 2 轮同层重练全对 → 第 3/4 轮逐层全对 → 第 5 轮推进到下一个锚点 */
    private fun runSequence(): String = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            seedQuestions(db)
            val anchor = AnchorCatalog.byCode(target)!!
            AnchorCatalog.levels.forEach { level ->
                db.anchorStateDao().upsert(
                    AnchorState(
                        userId = userId,
                        anchorCode = target,
                        cognitiveLevel = level,
                        probability = anchor.bkt.init
                    )
                )
            }

            val snapshot = StringBuilder()
            var clock = System.currentTimeMillis() - 30L * 60 * 1000
            val answersPerRound = listOf(3, 3, 3, 3, 1)
            val correctnessPerRound = listOf(
                listOf(false, false, false),
                listOf(true, true, true),
                listOf(true, true, true),
                listOf(true, true, true),
                listOf(true)
            )

            repeat(answersPerRound.size) { idx ->
                val round = idx + 1
                val plan = AnchorLoopEngine.plan(db, userId, stage, maxQuestions = 3)
                if (plan == null) {
                    snapshot.appendLine("round $round no-plan")
                    return@repeat
                }

                val pool = db.questionDao()
                    .listByAnchorLevelStage(plan.anchorCode, plan.level, stage)
                val since = System.currentTimeMillis() - 3 * dayMs
                val recent = db.learningRecordDao().questionIdsSince(userId, since).toSet()
                val skipped = pool.count { it.id in recent }

                snapshot.appendLine(
                    "round $round anchor=${plan.anchorCode} level=${plan.level} " +
                        "tier=${plan.targetDifficulty} " +
                        "questions=${plan.questions.map { it.id }} cooldownSkipped=$skipped"
                )

                val correctness = correctnessPerRound[idx]
                plan.questions.take(answersPerRound[idx]).forEachIndexed { i, q ->
                    val correct = correctness.getOrElse(i) { true }
                    db.learningRecordDao().insert(
                        LearningRecord(
                            userId = userId,
                            questionId = q.id,
                            isCorrect = correct,
                            durationMs = 3200,
                            timestamp = clock,
                            anchorCode = q.anchorCode,
                            cognitiveLevel = q.cognitiveLevel,
                            signalQuality = AnchorState.SIGNAL_NORMAL,
                            selectedOption = if (correct) q.answer else "A"
                        )
                    )
                    applyAnswer(db, q, correct, clock)
                    clock += 60_000
                }

                snapshot.appendLine("  answers=" + correctness.joinToString("") { if (it) "O" else "X" })
                snapshot.appendLine("  state " + stateLine(db))
            }
            snapshot.toString()
        } finally {
            db.close()
        }
    }

    private suspend fun applyAnswer(
        db: AppDatabase,
        question: Question,
        correct: Boolean,
        timestamp: Long
    ) {
        val anchor = AnchorCatalog.byCode(question.anchorCode) ?: return
        val prev = db.anchorStateDao().find(userId, question.anchorCode, question.cognitiveLevel)
            ?: AnchorState(
                userId = userId,
                anchorCode = question.anchorCode,
                cognitiveLevel = question.cognitiveLevel,
                probability = anchor.bkt.init
            )
        val p = AnchorBktEngine.update(prev.probability, correct, anchor.bkt)
        val attempts = prev.attempts + 1
        val correctCount = prev.correct + if (correct) 1 else 0
        val confidence = AnchorBktEngine.confidenceOf(
            correctCount, AnchorState.SIGNAL_NORMAL, correct
        )
        db.anchorStateDao().upsert(
            prev.copy(
                probability = p,
                confidence = confidence,
                status = AnchorBktEngine.statusOf(p, attempts, confidence),
                attempts = attempts,
                correct = correctCount,
                updatedAt = timestamp
            )
        )
    }

    private suspend fun stateLine(db: AppDatabase): String {
        val states = db.anchorStateDao().listByUser(userId)
        val anchor = AnchorCatalog.byCode(target)!!
        return AnchorCatalog.levels.joinToString(" | ") { level ->
            val s = states.firstOrNull { it.anchorCode == target && it.cognitiveLevel == level }
            "$level=${s?.status ?: AnchorState.STATUS_UNTOUCHED}(${fmt(s?.probability ?: anchor.bkt.init)})"
        }
    }

    private fun fmt(value: Float): String = String.format(Locale.US, "%.2f", value)

    private suspend fun seedQuestions(db: AppDatabase) {
        val rows = mutableListOf<Question>()
        var n = 0
        AnchorCatalog.levels.forEach { level ->
            repeat(6) {
                n++
                rows += Question(
                    subject = Question.SUBJECT_MATH,
                    knowledgePoint = "快照-$target",
                    difficulty = 2,
                    type = Question.TYPE_CHOICE,
                    content = "快照题 $n",
                    options = "{\"A\":\"1\",\"B\":\"2\",\"C\":\"3\"}",
                    answer = "A",
                    explanation = "",
                    anchorCode = target,
                    cognitiveLevel = level,
                    variantType = Question.VARIANT_TEXT,
                    stage = stage
                )
            }
        }
        // 其他锚点各留 1 道题，保证第 5 轮推进到下一个锚点时仍有题可选
        AnchorCatalog.forStage(stage)
            .filter { it.code != target }
            .forEach { a ->
                n++
                rows += Question(
                    subject = Question.SUBJECT_MATH,
                    knowledgePoint = "快照-${a.code}",
                    difficulty = 2,
                    type = Question.TYPE_CHOICE,
                    content = "快照题 $n",
                    options = "{\"A\":\"1\",\"B\":\"2\",\"C\":\"3\"}",
                    answer = "A",
                    explanation = "",
                    anchorCode = a.code,
                    cognitiveLevel = Question.LEVEL_MEMORY,
                    variantType = Question.VARIANT_TEXT,
                    stage = stage
                )
            }
        db.questionDao().insertAll(rows)
    }
}
