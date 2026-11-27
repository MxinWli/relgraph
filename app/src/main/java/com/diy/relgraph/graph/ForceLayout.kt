package com.diy.relgraph.graph

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 一个可参与物理模拟的节点。坐标是世界坐标（dp）。 */
class ForceNode(
    val id: String,
    var x: Float,
    var y: Float,
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var pinned: Boolean = false

    val position: Offset get() = Offset(x, y)
}

data class SpringEdge(
    val fromId: String,
    val toId: String,
    val selected: Boolean = false,
)

/**
 * 自写的力导向布局（节点 ≤ 300，O(n²)）。
 * 参数见 ForceConstants，规则见开发说明 4.4。
 */
class ForceLayout {

    private val nodes = LinkedHashMap<String, ForceNode>()

    /** 温度：拖动、选中、数据变化时重置为 1，每帧乘 0.994，下限 0.03。 */
    var alpha: Float = 1f
        private set

    /** 供 Canvas 在绘制阶段读取，用来触发重绘而不触发整页重组。 */
    var frame by mutableIntStateOf(0)
        private set

    fun node(id: String): ForceNode? = nodes[id]

    fun nodes(): Collection<ForceNode> = nodes.values

    fun size(): Int = nodes.size

    /** 数据同步：补齐新节点、移除已删除节点，保留已有节点的位置和速度。 */
    fun sync(entries: List<Pair<String, Offset>>) {
        val ids = entries.map { it.first }.toSet()
        nodes.keys.retainAll { it in ids }
        entries.forEach { (id, position) ->
            // 已有节点保留当前布局位置：数据变化只重置温度，不把用户眼睛看到的节点拽回旧坐标
            if (nodes[id] == null) {
                nodes[id] = ForceNode(id, position.x, position.y)
            }
        }
        frame++
    }

    fun resetAlpha() {
        alpha = 1f
        frame++
    }

    fun beginDrag(id: String) {
        nodes[id]?.pinned = true
        resetAlpha()
    }

    fun dragTo(id: String, x: Float, y: Float) {
        val node = nodes[id] ?: return
        node.x = x
        node.y = y
        node.vx = 0f
        node.vy = 0f
        frame++
    }

    fun endDrag(id: String) {
        nodes[id]?.pinned = false
        resetAlpha()
    }

    /** 一帧物理模拟。dtFrames 是以 60fps 为 1 的帧数。 */
    fun step(edges: List<SpringEdge>, anchors: Map<String, Offset>, dtFrames: Float) {
        val list = nodes.values.toList()
        if (list.size < 2) {
            alpha = max(alpha * ForceConstants.ALPHA_DECAY, ForceConstants.MIN_ALPHA)
            frame++
            return
        }
        val dt = dtFrames.coerceIn(0.25f, 2.5f)

        // 1. 节点间斥力：2600 / d²
        for (i in list.indices) {
            val a = list[i]
            for (j in i + 1 until list.size) {
                val b = list[j]
                var dx = b.x - a.x
                var dy = b.y - a.y
                var d2 = dx * dx + dy * dy
                if (d2 < 1f) {
                    // 完全重合时给一个确定性的微小偏移，避免除零和抖动
                    dx = (i - j).toFloat()
                    dy = ((i + j) % 7 - 3).toFloat()
                    d2 = dx * dx + dy * dy + 1f
                }
                val dist = sqrt(d2)
                val force = ForceConstants.REPULSION / d2 * alpha
                val fx = dx / dist * force
                val fy = dy / dist * force
                a.vx -= fx * dt
                a.vy -= fy * dt
                b.vx += fx * dt
                b.vy += fy * dt
            }
        }

        // 2. 连线弹簧：默认 125 / 0.025，选中时 80 / 0.06
        edges.forEach { edge ->
            val a = nodes[edge.fromId] ?: return@forEach
            val b = nodes[edge.toId] ?: return@forEach
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
            val target = if (edge.selected) {
                ForceConstants.SELECTED_SPRING_LENGTH
            } else {
                ForceConstants.SPRING_LENGTH
            }
            val strength = if (edge.selected) {
                ForceConstants.SELECTED_SPRING_STRENGTH
            } else {
                ForceConstants.SPRING_STRENGTH
            }
            val force = (dist - target) * strength * alpha * dt
            val fx = dx / dist * force
            val fy = dy / dist * force
            a.vx += fx
            a.vy += fy
            b.vx -= fx
            b.vy -= fy
        }

        // 3. 聚拢吸引：向所属选项锚点，强度 0.012
        anchors.forEach { (id, anchor) ->
            val node = nodes[id] ?: return@forEach
            node.vx += (anchor.x - node.x) * ForceConstants.CLUSTER_STRENGTH * alpha * dt
            node.vy += (anchor.y - node.y) * ForceConstants.CLUSTER_STRENGTH * alpha * dt
        }

        // 4. 阻尼与积分
        list.forEach { node ->
            if (node.pinned) {
                node.vx = 0f
                node.vy = 0f
                return@forEach
            }
            node.vx = (node.vx * ForceConstants.DAMPING)
                .coerceIn(-ForceConstants.MAX_VELOCITY, ForceConstants.MAX_VELOCITY)
            node.vy = (node.vy * ForceConstants.DAMPING)
                .coerceIn(-ForceConstants.MAX_VELOCITY, ForceConstants.MAX_VELOCITY)
            node.x += node.vx * dt
            node.y += node.vy * dt
        }

        // 5. 碰撞消解：保证 26dp 的节点圆不重叠，名字和头像才看得清。
        //    （文档只给了力参数，没有规定碰撞；这里用最轻的位置修正实现。）
        val minDistance = GraphMetrics.NODE_RADIUS * 2f + 24f
        for (i in list.indices) {
            val a = list[i]
            for (j in i + 1 until list.size) {
                val b = list[j]
                var dx = b.x - a.x
                var dy = b.y - a.y
                var distance = sqrt(dx * dx + dy * dy)
                if (distance >= minDistance) continue
                if (distance < 0.01f) {
                    dx = 1f
                    dy = 0f
                    distance = 1f
                }
                val overlap = minDistance - distance
                val ux = dx / distance
                val uy = dy / distance
                when {
                    a.pinned && !b.pinned -> {
                        b.x += ux * overlap
                        b.y += uy * overlap
                    }
                    b.pinned && !a.pinned -> {
                        a.x -= ux * overlap
                        a.y -= uy * overlap
                    }
                    !a.pinned && !b.pinned -> {
                        a.x -= ux * overlap * 0.5f
                        a.y -= uy * overlap * 0.5f
                        b.x += ux * overlap * 0.5f
                        b.y += uy * overlap * 0.5f
                    }
                }
            }
        }

        alpha = max(alpha * ForceConstants.ALPHA_DECAY, ForceConstants.MIN_ALPHA)
        frame++
    }

    /** 是否还在明显运动，用于决定是否需要持续刷新。 */
    fun isSettled(): Boolean {
        if (nodes.isEmpty()) return true
        if (alpha > ForceConstants.MIN_ALPHA + 0.002f) return false
        return nodes.values.all { node ->
            square(node.vx) + square(node.vy) < 0.01f
        }
    }

    fun movingNodeCount(): Int = nodes.values.count { it.pinned || it.vx != 0f || it.vy != 0f }

    private fun square(value: Float): Float = value * value

    /** 所有节点的世界坐标包围盒，用于初次进入画布时自动适配。 */
    fun bounds(): RectF? {
        if (nodes.isEmpty()) return null
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        nodes.values.forEach { node ->
            left = min(left, node.x)
            top = min(top, node.y)
            right = max(right, node.x)
            bottom = max(bottom, node.y)
        }
        return RectF(left, top, right, bottom)
    }

    data class RectF(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
        val center: Offset get() = Offset((left + right) / 2f, (top + bottom) / 2f)
    }
}
