package com.learningloop.app

import com.learningloop.app.data.KnowledgeBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ??? JSON ??:???????????????? */
class KnowledgeBaseTest {

    @Test
    fun parsesCoachingEntry() {
        val json = """
            {"version":1,"entries":[
              {"anchorCode":"kg-add-sub-5","title":"5 ????",
               "concept":"???????",
               "steps":["????????","??????"],
               "pitfalls":["???????"],
               "parentTip":"? 5 ??????"}
            ]}
        """.trimIndent()

        val entry = KnowledgeBase.parse(json)["kg-add-sub-5"]!!
        assertEquals("5 ????", entry.title)
        assertEquals(2, entry.steps.size)
        assertEquals(1, entry.pitfalls.size)
        assertTrue(entry.speechText().contains("?1?"))
    }

    @Test
    fun blankOrInvalidReturnsEmpty() {
        assertTrue(KnowledgeBase.parse("").isEmpty())
        assertTrue(KnowledgeBase.parse("not json").isEmpty())
    }
}
