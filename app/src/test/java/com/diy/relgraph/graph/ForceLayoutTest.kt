package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class ForceLayoutTest {

    @Test
    fun `跨聚拢组的连线弹簧被削弱到百分之三十`() {
        val strong = ForceLayout()
        val weak = ForceLayout()
        val positions = listOf("a" to Offset(0f, 0f), "b" to Offset(200f, 0f))
        strong.sync(positions)
        weak.sync(positions)

        strong.step(
            listOf(SpringEdge("a", "b", selected = false, crossGroup = false)),
            BubbleStructure.EMPTY,
            1f,
        )
        weak.step(
            listOf(SpringEdge("a", "b", selected = false, crossGroup = true)),
            BubbleStructure.EMPTY,
            1f,
        )

        val strongDistance = distance(strong)
        val weakDistance = distance(weak)
        assertTrue("strong=$strongDistance weak=$weakDistance", strongDistance < weakDistance)
    }

    private fun distance(layout: ForceLayout): Float {
        val a = layout.node("a")!!
        val b = layout.node("b")!!
        val dx = b.x - a.x
        val dy = b.y - a.y
        return sqrt(dx * dx + dy * dy)
    }
}
