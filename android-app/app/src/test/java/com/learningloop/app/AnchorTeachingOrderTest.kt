package com.learningloop.app

import com.learningloop.app.data.AnchorCatalog
import com.learningloop.app.data.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 教学顺序：5 以内必须先于 10 以内，时分秒与元角分归入二年级。 */
class AnchorTeachingOrderTest {

    @Test
    fun kgAddSubStartsWithinFiveThenTen() {
        val codes = AnchorCatalog.forStage(Stage.KG)
            .filter { it.topic == "kg-addsub" }
            .map { it.code }
        assertEquals(
            listOf("kg-add-sub-5", "kg-add-10", "kg-sub-10", "kg-add-sub-10"),
            codes
        )
    }

    @Test
    fun tenWithinAnchorRequiresFiveWithinAnchor() {
        val addTen = AnchorCatalog.byCode("kg-add-10")!!
        assertTrue(addTen.prerequisites.contains("kg-add-sub-5"))
    }

    @Test
    fun measureUnitsBelongToGradeTwo() {
        assertEquals(2, AnchorCatalog.gradeOf("g2-length-unit"))
        assertEquals(2, AnchorCatalog.gradeOf("g2-time-clock"))
        assertEquals(2, AnchorCatalog.gradeOf("g2-time-second"))
        assertEquals(2, AnchorCatalog.gradeOf("g2-money"))
    }

    @Test
    fun timeSecondComesAfterTimeClockAndNeedsIt() {
        val measure = AnchorCatalog.forStage(Stage.PRIMARY_LOW)
            .filter { it.topic == "g2-measure" }
            .map { it.code }
        assertTrue(measure.indexOf("g2-time-clock") < measure.indexOf("g2-time-second"))
        assertTrue(AnchorCatalog.byCode("g2-time-second")!!.prerequisites.contains("g2-time-clock"))
    }
}
