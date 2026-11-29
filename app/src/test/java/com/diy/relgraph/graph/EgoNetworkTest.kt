package com.diy.relgraph.graph

import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EgoNetworkTest {

    private val persons = listOf(
        Fixtures.person("p1", name = "温迪"),
        Fixtures.person("p2", name = "迪卢克"),
        Fixtures.person("p3", name = "钟离"),
    )
    private val relations = listOf(
        Fixtures.relation("r1", "p1", "p2", label = "宿敌"),
        Fixtures.relation("r2", "p2", "p1", label = "互相嫌弃"),
        Fixtures.relation("r3", "p1", "p3", label = "老友"),
        Fixtures.relation("r4", "p2", "p3", label = "同僚"),
    )

    private fun data() = GraphData(
        graph = Fixtures.graph(),
        persons = persons,
        relations = relations,
    )

    @Test
    fun `一跳邻居按人物合并并标出双向`() {
        val ego = EgoNetworkLayout.build(data(), "p1", 0)!!
        assertEquals(2, ego.neighbors.size)
        assertEquals(3, ego.relationCount)
        val diluc = ego.neighbors.first { it.personId == "p2" }
        assertEquals(2, diluc.relations.size)
        assertEquals(EgoDirection.BOTH, diluc.direction)
        assertEquals(EgoDirection.OUT, ego.neighbors.first { it.personId == "p3" }.direction)
    }

    @Test
    fun `关系类型过滤和中心不存在`() {
        val filtered = EgoNetworkLayout.build(data(), "p1", 0, setOf("老友"))!!
        assertEquals(listOf("p3"), filtered.neighbors.map { it.personId })
        assertEquals(1, filtered.relationCount)
        assertNull(EgoNetworkLayout.build(data(), "missing", 0))
    }

    @Test
    fun `双向箭头样式被识别`() {
        val both = listOf(
            Fixtures.relation("r5", "p1", "p2", direction = RelationDirection.BOTH),
        )
        val data = GraphData(graph = Fixtures.graph(), persons = persons, relations = both)
        val ego = EgoNetworkLayout.build(data, "p1", 0)!!
        assertEquals(EgoDirection.BOTH, ego.neighbors.single().direction)
    }
}
