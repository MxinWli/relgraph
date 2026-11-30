package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class ForceLayoutTest {

    @Test
    fun `连线不产生物理牵引`() {
        val withEdge = ForceLayout()
        val withoutEdge = ForceLayout()
        val positions = listOf("a" to Offset(0f, 0f), "b" to Offset(200f, 0f))
        withEdge.sync(positions)
        withoutEdge.sync(positions)

        withEdge.step(
            listOf(SpringEdge("a", "b", selected = true, crossGroup = false)),
            BubbleStructure.EMPTY,
            1f,
        )
        withoutEdge.step(emptyList(), BubbleStructure.EMPTY, 1f)

        val withEdgeDistance = distance(withEdge)
        val withoutEdgeDistance = distance(withoutEdge)
        assertTrue(
            "with=$withEdgeDistance without=$withoutEdgeDistance",
            kotlin.math.abs(withEdgeDistance - withoutEdgeDistance) < 0.01f,
        )
    }
    private fun distance(layout: ForceLayout): Float {
        val a = layout.node("a")!!
        val b = layout.node("b")!!
        val dx = b.x - a.x
        val dy = b.y - a.y
        return sqrt(dx * dx + dy * dy)
    }
}
