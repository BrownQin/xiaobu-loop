package com.learningloop.app

import com.learningloop.app.data.KnowledgeBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 知识库 JSON 解析：错题辅导卡能正确读成结构化字段。 */
class KnowledgeBaseTest {

    @Test
    fun parsesCoachingEntry() {
        val json = """
            {"version":1,"entries":[
              {"anchorCode":"kg-add-sub-5","title":"5 以内加减",
               "concept":"加法是合起来。",
               "steps":["先看变多还是变少","用实物摆一摆"],
               "pitfalls":["把加号看成减号"],
               "parentTip":"用 5 颗糖练一练。"}
            ]}
        """.trimIndent()

        val entry = KnowledgeBase.parse(json)["kg-add-sub-5"]!!
        assertEquals("5 以内加减", entry.title)
        assertEquals(2, entry.steps.size)
        assertEquals(1, entry.pitfalls.size)
        assertTrue(entry.speechText().contains("第1步"))
    }

    @Test
    fun blankOrInvalidReturnsEmpty() {
        assertTrue(KnowledgeBase.parse("").isEmpty())
        assertTrue(KnowledgeBase.parse("not json").isEmpty())
    }
}
