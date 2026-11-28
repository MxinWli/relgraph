package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import com.diy.relgraph.domain.Fixtures
import org.junit.Assert.assertEquals
import kotlin.math.sqrt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BubbleLayoutTest {

    private val options = Fixtures.countryField()
    private val field = Fixtures.field("country", name = "国家")
    private val persons = listOf(
        Fixtures.person("p1"), // 只选父选项 璃月
        Fixtures.person("p2"), // 选子选项 璃月港
        Fixtures.person("p3"), // 蒙德
        Fixtures.person("p4"), // 没有取值 → 未分类
    )
    private val values = listOf(
        Fixtures.value("p1", "country", "c_li"),
        Fixtures.value("p2", "country", "c_li_port"),
        Fixtures.value("p3", "country", "c_md"),
    )

    @Test
    fun `结构按父选项分组，子选项同时属于父组`() {
        val structure = BubbleLayout.structure(field, options, persons, values)

        assertEquals("c_li", structure.memberParent["p1"])
        assertEquals("c_li", structure.memberParent["p2"])
        assertEquals("c_md", structure.memberParent["p3"])
        assertEquals("c_un", structure.memberParent["p4"])
        assertEquals("c_li_port", structure.memberChild["p2"])
        assertNullChild(structure, "p1")

        val li = structure.groups.first { it.key == "c_li" && it.level == 1 }
        assertEquals(setOf("p1", "p2"), li.memberIds.toSet())
        val port = structure.groups.first { it.key == "c_li_port" && it.level == 2 }
        assertEquals(listOf("p2"), port.memberIds)
        assertEquals("c_li", port.parentKey)
    }

    @Test
    fun `只选父选项的成员集合正确`() {
        val structure = BubbleLayout.structure(field, options, persons, values)
        assertEquals(setOf("p1", "p3", "p4"), structure.parentOnlyMembers)
        assertFalse("p2" in structure.parentOnlyMembers)
    }

    @Test
    fun `父锚点在半径 165 的圆上，子锚点靠近父锚点`() {
        val structure = BubbleLayout.structure(field, options, persons, values)
        assertEquals(3, structure.parentAnchors.size)
        structure.parentAnchors.values.forEach { anchor ->
            assertEquals(165f, anchor.getDistance(), 0.01f)
        }
        val parent = structure.parentAnchors.getValue("c_li")
        val child = structure.childAnchors.getValue("c_li_port")
        assertEquals(70f, (child - parent).getDistance(), 0.01f)
    }

    @Test
    fun `气泡圆心是成员重心，半径由人数决定，父圆包住子圆`() {
        val structure = BubbleLayout.structure(field, options, persons, values)
        val positions = mapOf(
            "p1" to Offset(0f, 0f),
            "p2" to Offset(100f, 0f),
            "p3" to Offset(-200f, 300f),
            "p4" to Offset(500f, 500f),
        )
        val circles = BubbleLayout.circles(structure, positions)
        val li = circles.first { it.group.key == "c_li" && it.group.level == 1 }
        assertEquals(50f, li.center.x, 0.01f)
        assertEquals(0f, li.center.y, 0.01f)
        // 父圆半径取「公式值」和「子圆外沿 + 12dp」中较大者
        assertEquals(50f + 72f + 12f, li.radius, 0.01f)

        val port = circles.first { it.group.key == "c_li_port" }
        assertEquals(100f, port.center.x, 0.01f)
        assertEquals(72f, port.radius, 0.01f)

        val onlyMember = circles.first { it.group.key == "c_un" }
        assertEquals(72f, onlyMember.radius, 0.01f)
    }

    @Test
    fun `半径公式是 30 加 42 乘根号人数`() {
        assertEquals(72f, BubbleLayout.radiusFor(1), 0.01f)
        assertEquals(114f, BubbleLayout.radiusFor(4), 0.01f)
        assertEquals(156f, BubbleLayout.radiusFor(9), 0.01f)
    }

    @Test
    fun `父组永远排在子组之前，便于先画大圈再画小圈`() {
        val structure = BubbleLayout.structure(field, options, persons, values)
        val circles = BubbleLayout.circles(
            structure,
            persons.associate { it.id to Offset.Zero },
        )
        val levels = circles.map { it.group.level }
        assertEquals(levels.sorted(), levels)
        assertNotNull(circles.firstOrNull { it.group.level == 1 })
        assertTrue(circles.any { it.group.level == 2 })
    }

    @Test
    fun `没有聚拢字段时结构为空`() {
        val structure = BubbleLayout.structure(null, options, persons, values)
        assertTrue(structure.groups.isEmpty())
        assertTrue(structure.parentAnchors.isEmpty())
    }

    private fun assertNullChild(structure: BubbleStructure, personId: String) {
        org.junit.Assert.assertNull(structure.memberChild[personId])
    }
}
