package com.diy.relgraph.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibilityRulesTest {

    private val timePoints = listOf(
        com.diy.relgraph.data.entity.TimePoint("t0", "g1", "蒙德篇", 0),
        com.diy.relgraph.data.entity.TimePoint("t1", "g1", "璃月篇", 1),
        com.diy.relgraph.data.entity.TimePoint("t2", "g1", "稻妻篇", 2),
    )

    @Test
    fun `R12 没有时间点时全部可见`() {
        val person = Fixtures.person("p1", startIndex = 5, endIndex = 5)

        assertTrue(VisibilityRules.isPersonVisible(person, 0, hasTimePoints = false))
        assertFalse(VisibilityRules.hasTimePoints(emptyList()))
    }

    @Test
    fun `R12 人物时间范围包含两端`() {
        val person = Fixtures.person("p1", startIndex = 1, endIndex = 2)

        assertFalse(VisibilityRules.isPersonVisible(person, 0, hasTimePoints = true))
        assertTrue(VisibilityRules.isPersonVisible(person, 1, hasTimePoints = true))
        assertTrue(VisibilityRules.isPersonVisible(person, 2, hasTimePoints = true))
        assertFalse(VisibilityRules.isPersonVisible(person, 3, hasTimePoints = true))
    }

    @Test
    fun `R12 只设起点或只设终点`() {
        assertTrue(VisibilityRules.isInRange(start = 1, end = null, t = 9))
        assertFalse(VisibilityRules.isInRange(start = 1, end = null, t = 0))
        assertTrue(VisibilityRules.isInRange(start = null, end = 1, t = 0))
        assertFalse(VisibilityRules.isInRange(start = null, end = 1, t = 2))
        assertTrue(VisibilityRules.isInRange(start = null, end = null, t = 7))
    }

    @Test
    fun `R12 连线可见要求两端人物都可见`() {
        val persons = listOf(
            Fixtures.person("a"),
            Fixtures.person("b", startIndex = 2, endIndex = 2),
        )
        val relations = listOf(
            // 两端都在 t=2 才可见
            Fixtures.relation("r1", "a", "b", startIndex = 2, endIndex = 2),
            // 连线在 t=0 可见，但 b 不在，仍不可见
            Fixtures.relation("r2", "a", "b", startIndex = 0, endIndex = 0),
            // 两端一直在，连线也一直在
            Fixtures.relation("r3", "a", "b"),
        )

        val atZero = VisibilityRules.visibleRelations(relations, 0, true, persons)
        assertTrue(atZero.isEmpty())

        val atTwo = VisibilityRules.visibleRelations(relations, 2, true, persons)
        assertEquals(setOf("r1", "r3"), atTwo.map { it.id }.toSet())
    }

    @Test
    fun `R12 连线自身时间范围生效`() {
        val persons = listOf(Fixtures.person("a"), Fixtures.person("b"))
        val relation = Fixtures.relation("r1", "a", "b", startIndex = 0, endIndex = 0)
        val visible = VisibilityRules.visiblePersonIds(persons, 1, true)

        assertTrue(VisibilityRules.isRelationVisible(relation, 0, true, visible))
        assertFalse(VisibilityRules.isRelationVisible(relation, 1, true, visible))
    }

    @Test
    fun `时间滑块序号被限制在合法范围`() {
        assertEquals(0, VisibilityRules.clampIndex(-3, timePoints.size))
        assertEquals(2, VisibilityRules.clampIndex(99, timePoints.size))
        assertEquals(0, VisibilityRules.clampIndex(1, 0))
        assertEquals(1, VisibilityRules.clampIndex(1, 3))
    }

    @Test
    fun `起止时间点必须有序`() {
        assertTrue(VisibilityRules.isRangeValid(1, 2))
        assertTrue(VisibilityRules.isRangeValid(2, 2))
        assertFalse(VisibilityRules.isRangeValid(2, 1))
        assertTrue(VisibilityRules.isRangeValid(null, 1))
    }
}
