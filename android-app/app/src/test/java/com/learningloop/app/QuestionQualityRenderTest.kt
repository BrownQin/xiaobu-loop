package com.learningloop.app

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.learningloop.app.data.AppDatabase
import com.learningloop.app.data.Stage
import com.learningloop.app.data.entity.LearningRecord
import com.learningloop.app.data.entity.Question
import com.learningloop.app.ui.parent.QuestionQualityScreen
import com.learningloop.app.ui.theme.LearningLoopTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ??????????????:????????????,
 * ?? Room ???? + ???????
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class QuestionQualityRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private var db: AppDatabase? = null

    @After
    fun tearDown() {
        db?.close()
    }

    @Test
    fun rendersWithEvidence() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = database

        runBlocking {
            val id = database.questionDao().insert(
                Question(
                    subject = Question.SUBJECT_MATH,
                    knowledgePoint = "??-10????",
                    difficulty = 2,
                    type = Question.TYPE_CHOICE,
                    content = "1 ? 1 ????",
                    options = "{\"A\":\"1\",\"B\":\"2\",\"C\":\"3\"}",
                    answer = "B",
                    explanation = "1 ? 1 ?? 2?",
                    anchorCode = "kg-add-10",
                    cognitiveLevel = Question.LEVEL_MEMORY,
                    variantType = Question.VARIANT_TEXT,
                    stage = Stage.KG
                )
            )
            repeat(15) {
                database.learningRecordDao().insert(
                    LearningRecord(
                        userId = 1L,
                        questionId = id,
                        isCorrect = true,
                        durationMs = 2000
                    )
                )
            }
        }

        compose.setContent {
            LearningLoopTheme {
                QuestionQualityScreen(userId = 1L, db = database, onBack = {})
            }
        }

        compose.waitUntil(timeoutMillis = 5000) {
            compose.onAllNodesWithText("???").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
