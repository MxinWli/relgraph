package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class BubblePhysicsTest {

    private fun group(
        key: String,
        level: Int,
        parentKey: String? = null,
        members: List<String>,
    ) = BubbleGroup(
        key = key,
        level = level,
        parentKey = parentKey,
        label = key,
        isUnclassified = false,
        memberIds = members,
    )

    private fun bubble(
        key: String,
        level: Int,
        parentKey: String?,
        members: List<String>,
        center: Offset,
        radius: Float,
    ) = BubbleCircle(
        group = group(key, level, parentKey, members),
        center = center,
        radius = radius,
    )

    @Test
    fun `泡泡半径只由人数决定`() {
        assertEquals(72f, BubblePhysics.radiusFor(1), 0.01f)
        assertEquals(30f + 42f * sqrt(2f), BubblePhysics.radiusFor(2), 0.01f)
        assertEquals(30f + 42f * sqrt(4f), BubblePhysics.radiusFor(4), 0.01f)
        assertEquals(30f + 42f * sqrt(9f), BubblePhysics.radiusFor(9), 0.01f)
    }

    @Test
    fun `成员跑出泡泡会被拉回到半径内`() {
        val structure = BubbleStructure(
            groups = listOf(group("g", 1, members = listOf("a", "b"))),
            memberParent = mapOf("a" to "g", "b" to "g"),
            memberChild = mapOf("a" to null, "b" to null),
        )
        val positions = mutableMapOf(
            "a" to Offset(0f, 0f),
            "b" to Offset(200f, 0f),
        )

        BubblePhysics.containMembers(structure, positions)

        val center = Offset(100f, 0f)
        val distance = (positions.getValue("b") - center).getDistance()
        // 圆心仍是两人重心；成员最大允许距离 = r - 节点半径
        assertEquals(BubblePhysics.radiusFor(2) - 26f, distance, 0.1f)
    }

    @Test
    fun `不属于该组的人会被推出泡泡边缘外`() {
        val structure = BubbleStructure(
            groups = listOf(group("g", 1, members = listOf("a", "b"))),
            memberParent = mapOf("a" to "g", "b" to "g"),
            memberChild = mapOf("a" to null, "b" to null),
        )
        val positions = mutableMapOf(
            "a" to Offset(0f, 0f),
            "b" to Offset(0f, 0f),
            "outsider" to Offset(0f, 0f),
        )

        BubblePhysics.pushOutsiders(structure, positions)

        val distance = positions.getValue("outsider").getDistance()
        assertEquals(BubblePhysics.radiusFor(2) + 26f, distance, 0.1f)
        assertEquals(0f, positions.getValue("a").x, 0.01f)
    }

    @Test
    fun `只选父选项的成员被推出子泡泡，但仍留在父泡泡内`() {
        val parent = group("parent", 1, members = listOf("p1", "p2"))
        val child = group("child", 2, parentKey = "parent", members = listOf("p2"))
        val structure = BubbleStructure(
            groups = listOf(parent, child),
            memberParent = mapOf("p1" to "parent", "p2" to "parent"),
            memberChild = mapOf("p1" to null, "p2" to "child"),
        )
        val positions = mutableMapOf(
            "p1" to Offset(0f, 0f),
            "p2" to Offset(0f, 0f),
        )

        BubblePhysics.pushOutsiders(structure, positions)

        val childDistance = positions.getValue("p1").getDistance()
        assertEquals(BubblePhysics.radiusFor(1) + 26f, childDistance, 0.1f)
        // 父泡泡半径要能容纳「子泡泡外沿 + 节点直径 + 12dp」
        val parentCircle = BubbleLayout.circles(structure, positions)
            .first { it.group.key == "parent" }
        assertTrue(parentCircle.radius >= childDistance + 12f)
    }

    @Test
    fun `同层泡泡目标距离为 rA 加 rB 减百分之十较小半径`() {
        val a = bubble("a", 1, null, listOf("a1", "a2"), Offset(0f, 0f), 100f)
        val b = bubble("b", 1, null, listOf("b1"), Offset(50f, 0f), 100f)
        val positions = mutableMapOf(
            "a1" to Offset(0f, 0f),
            "a2" to Offset(0f, 10f),
            "b1" to Offset(50f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(a, b), positions)

        val aCenter = Offset(
            (positions.getValue("a1").x + positions.getValue("a2").x) / 2f,
            (positions.getValue("a1").y + positions.getValue("a2").y) / 2f,
        )
        val bCenter = positions.getValue("b1")
        val distance = (bCenter - aCenter).getDistance()
        assertEquals(190f, distance, 0.5f)
        assertTrue(distance >= 100f)
    }

    @Test
    fun `成员多的泡泡动得少，成员少的被挤开得多`() {
        val a = bubble("a", 1, null, listOf("a1", "a2", "a3"), Offset(0f, 0f), 100f)
        val b = bubble("b", 1, null, listOf("b1"), Offset(50f, 0f), 100f)
        val positions = mutableMapOf(
            "a1" to Offset(0f, 0f),
            "a2" to Offset(0f, 0f),
            "a3" to Offset(0f, 0f),
            "b1" to Offset(50f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(a, b), positions)

        val movedA = abs(positions.getValue("a1").x - 0f)
        val movedB = abs(positions.getValue("b1").x - 50f)
        assertEquals(3f, movedB / movedA, 0.05f)
        assertTrue(movedB > movedA)
    }

    @Test
    fun `圆心距不小于较大半径，不会互相包含`() {
        val small = bubble("small", 1, null, listOf("s"), Offset(0f, 0f), 50f)
        val big = bubble("big", 1, null, listOf("b"), Offset(10f, 0f), 200f)
        val positions = mutableMapOf(
            "s" to Offset(0f, 0f),
            "b" to Offset(10f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(small, big), positions)

        val distance = (positions.getValue("b") - positions.getValue("s")).getDistance()
        assertTrue("distance=$distance", distance >= 200f)
    }

    @Test
    fun `父泡与子泡之间不适用同层规则`() {
        val parent = bubble("parent", 1, null, listOf("p1", "p2"), Offset(0f, 0f), 100f)
        val child = bubble("child", 2, "parent", listOf("p2"), Offset(10f, 0f), 50f)
        val positions = mutableMapOf(
            "p1" to Offset(0f, 0f),
            "p2" to Offset(10f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(parent, child), positions)

        assertEquals(0f, positions.getValue("p1").x, 0.001f)
        assertEquals(10f, positions.getValue("p2").x, 0.001f)
    }

    @Test
    fun `兄弟子组之间仍要遵守同层规则`() {
        val a = bubble("a", 2, "parent", listOf("a1"), Offset(0f, 0f), 60f)
        val b = bubble("b", 2, "parent", listOf("b1"), Offset(20f, 0f), 60f)
        val positions = mutableMapOf(
            "a1" to Offset(0f, 0f),
            "b1" to Offset(20f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(a, b), positions)

        val distance = (positions.getValue("b1") - positions.getValue("a1")).getDistance()
        assertEquals(114f, distance, 0.5f)
    }

    @Test
    fun `被拖动的节点不被约束或推出`() {
        val structure = BubbleStructure(
            groups = listOf(group("g", 1, members = listOf("a", "b"))),
            memberParent = mapOf("a" to "g", "b" to "g"),
            memberChild = mapOf("a" to null, "b" to null),
        )
        val positions = mutableMapOf(
            "a" to Offset(0f, 0f),
            "b" to Offset(200f, 0f),
        )
        val pinned = setOf("b")

        BubblePhysics.containMembers(structure, positions, pinned)
        BubblePhysics.pushOutsiders(structure, positions, setOf("a", "b"))

        assertEquals(200f, positions.getValue("b").x, 0.001f)
    }
}
