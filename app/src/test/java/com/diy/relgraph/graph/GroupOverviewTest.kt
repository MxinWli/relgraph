package com.diy.relgraph.graph

import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupOverviewTest {

    private val field = Fixtures.field("country", name = "国家", role = FieldRole.CLUSTER)
    private val options = Fixtures.countryField()
    private val persons = listOf(
        Fixtures.person("p1", name = "琴"),
        Fixtures.person("p2", name = "温迪"),
        Fixtures.person("p3", name = "钟离"),
        Fixtures.person("p4", name = "胡桃"),
        Fixtures.person("p5", name = "未知"),
    )
    private val values = listOf(
        Fixtures.value("p1", "country", "c_li"), // 璃月
        Fixtures.value("p2", "country", "c_li"),
        Fixtures.value("p3", "country", "c_md"), // 蒙德
        Fixtures.value("p4", "country", "c_md"),
        // p5 未分类
    )
    private val relations = listOf(
        Fixtures.relation("r1", "p1", "p3"),
        Fixtures.relation("r2", "p2", "p3"),
        Fixtures.relation("r3", "p1", "p2"),
        Fixtures.relation("r4", "p3", "p4"),
    )

    private fun data() = GraphData(
        graph = Fixtures.graph(),
        fields = listOf(field),
        options = options,
        persons = persons,
        values = values,
        relations = relations,
    )

    @Test
    fun `总览按父选项聚合人物`() {
        val overview = GroupOverviewLayout.build(data(), 0)!!
        val byId = overview.groups.associateBy { it.optionId }
        assertEquals(listOf("p1", "p2").toSet(), byId.getValue("c_li").memberIds.toSet())
        assertEquals(listOf("p3", "p4").toSet(), byId.getValue("c_md").memberIds.toSet())
        assertEquals(listOf("p5"), byId.getValue("c_un").memberIds)
        assertEquals(5, overview.personCount)
    }

    @Test
    fun `同一对组的多条关系合并计数，组内关系不计`() {
        val overview = GroupOverviewLayout.build(data(), 0)!!
        assertEquals(1, overview.links.size)
        val link = overview.links.first()
        assertEquals(2, link.count) // r1 + r2
        assertTrue(setOf("c_li", "c_md").contains(link.fromId))
        assertTrue(setOf("c_li", "c_md").contains(link.toId))
        assertEquals(2, overview.relationCount)
    }

    @Test
    fun `没有聚拢字段或只可见一个人时没有总览`() {
        assertNull(GroupOverviewLayout.build(GraphData(graph = Fixtures.graph()), 0))
        val one = GraphData(
            graph = Fixtures.graph(),
            fields = listOf(field),
            options = options,
            persons = listOf(Fixtures.person("p1")),
            values = listOf(Fixtures.value("p1", "country", "c_li")),
        )
        assertNull(GroupOverviewLayout.build(one, 0))
    }
}
