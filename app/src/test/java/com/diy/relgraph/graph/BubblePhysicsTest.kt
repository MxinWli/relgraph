package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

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
    fun `同层泡泡推到目标距离，重叠不超过较小半径的百分之十五`() {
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
        val target = 100f + 100f - 0.15f * 100f
        assertEquals(target, distance, 0.5f)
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
        // 权重 1:3
        assertEquals(movedB / movedA, 3f, 0.05f)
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
        assertTrue("distance=$distance", distance >= 200f - 0.01f)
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
        assertEquals(60f + 60f - 0.15f * 60f, distance, 0.5f)
    }

    @Test
    fun `只选父选项的成员被推出子组泡泡，强度为 0_02`() {
        val child = bubble("child", 2, "parent", listOf("childPerson"), Offset(0f, 0f), 50f)
        val structure = BubbleStructure(
            groups = listOf(child.group),
            memberParent = mapOf("parentOnly" to "parent", "childPerson" to "parent"),
            memberChild = mapOf("parentOnly" to null, "childPerson" to "child"),
        )
        val positions = mutableMapOf(
            "parentOnly" to Offset(10f, 0f),
            "childPerson" to Offset(0f, 0f),
        )

        BubblePhysics.pushParentOnlyOut(structure, listOf(child), positions)

        // (50 - 10) * 0.02 = 0.8
        assertEquals(10.8f, positions.getValue("parentOnly").x, 0.001f)
        assertEquals(0f, positions.getValue("childPerson").x, 0.001f)
    }

    @Test
    fun `在子组外面或已固定时不被推动`() {
        val child = bubble("child", 2, "parent", listOf("childPerson"), Offset(0f, 0f), 50f)
        val structure = BubbleStructure(
            groups = listOf(child.group),
            memberParent = mapOf("outside" to "parent", "pinned" to "parent"),
            memberChild = mapOf("outside" to null, "pinned" to null),
        )
        val positions = mutableMapOf(
            "outside" to Offset(100f, 0f),
            "pinned" to Offset(10f, 0f),
        )

        BubblePhysics.pushParentOnlyOut(
            structure,
            listOf(child),
            positions,
            pinned = setOf("pinned"),
        )

        assertEquals(100f, positions.getValue("outside").x, 0.001f)
        assertEquals(10f, positions.getValue("pinned").x, 0.001f)
    }

    @Test
    fun `被拖动的节点不参与泡泡碰撞位移`() {
        val a = bubble("a", 1, null, listOf("a1", "a2"), Offset(0f, 0f), 100f)
        val b = bubble("b", 1, null, listOf("b1"), Offset(50f, 0f), 100f)
        val positions = mutableMapOf(
            "a1" to Offset(0f, 0f),
            "a2" to Offset(0f, 0f),
            "b1" to Offset(50f, 0f),
        )

        BubblePhysics.resolveSameLevel(listOf(a, b), positions, pinned = setOf("a1"))

        assertEquals(0f, positions.getValue("a1").x, 0.001f)
        assertTrue(positions.getValue("a2").x != 0f)
    }
}
