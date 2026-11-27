package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.FieldRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldRulesTest {

    private val edge = Fixtures.field("edge", name = "元素", role = FieldRole.EDGE_COLOR, sortOrder = 0)
    private val cluster = Fixtures.field("cluster", name = "国家", role = FieldRole.CLUSTER, sortOrder = 1)
    private val plain = Fixtures.field("plain", name = "备注分类", role = FieldRole.NONE, sortOrder = 2)
    private val fields = listOf(edge, cluster, plain)

    @Test
    fun `R1 功能字段各最多一个，NONE 不限`() {
        assertTrue(FieldRules.canAssign(fields, "plain", FieldRole.BADGE))
        assertFalse(FieldRules.canAssign(fields, "plain", FieldRole.CLUSTER))
        assertTrue(FieldRules.canAssign(fields, "plain", FieldRole.NONE))

        val none1 = Fixtures.field("n1", role = FieldRole.NONE)
        val none2 = Fixtures.field("n2", role = FieldRole.NONE)
        assertTrue(FieldRules.canAssign(listOf(none1, none2), "n2", FieldRole.NONE))
    }

    @Test
    fun `R1 占用冲突指向具体字段`() {
        val conflict = FieldRules.conflictingField(fields, FieldRole.EDGE_COLOR, exceptFieldId = "plain")

        assertEquals("edge", conflict?.id)
        assertEquals("元素", conflict?.name)
        assertNull(FieldRules.conflictingField(fields, FieldRole.EDGE_COLOR, exceptFieldId = "edge"))
        assertNull(FieldRules.conflictingField(fields, FieldRole.NONE, exceptFieldId = null))
    }

    @Test
    fun `R9 确认替换后原字段功能变为无`() {
        val result = FieldRules.withRole(fields, fieldId = "plain", role = FieldRole.CLUSTER)

        assertEquals(FieldRole.CLUSTER, result.first { it.id == "plain" }.role)
        assertEquals(FieldRole.NONE, result.first { it.id == "cluster" }.role)
        assertEquals(FieldRole.EDGE_COLOR, result.first { it.id == "edge" }.role)
    }

    @Test
    fun `R9 取消替换时字段保持原状`() {
        assertEquals(fields, FieldRules.withRole(fields, fieldId = "plain", role = FieldRole.NONE))
    }

    @Test
    fun `字段拖动排序后 sortOrder 连续`() {
        val reordered = FieldRules.reordered(fields, listOf("plain", "cluster", "edge"))

        assertEquals(listOf("plain", "cluster", "edge"), reordered.map { it.id })
        assertEquals(listOf(0, 1, 2), reordered.map { it.sortOrder })
        assertEquals(3, FieldRules.nextSortOrder(fields))
    }

    @Test
    fun `重排时缺失的字段追加在末尾`() {
        val reordered = FieldRules.reordered(fields, listOf("cluster"))

        assertEquals(listOf("cluster", "edge", "plain"), reordered.map { it.id })
    }
}
