package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 阶段 7 第 8 项的泡泡规则（4.5），纯函数、可 JVM 单元测试：
 * - 泡泡是容器，半径只由人数决定：r = 30 + 42×√n；
 * - 成员被约束在泡泡内（距圆心不超过 r − 节点半径）；
 * - 不属于该组的人一旦进入泡泡，就被沿径向推出到边缘外；
 * - 同层泡泡允许 10% 轻微接触重叠，位移按成员数量反比分配；
 * - 子泡泡在父泡泡内；只选父选项的成员按「外人」规则被子泡泡推出。
 */
object BubblePhysics {

    fun radiusFor(memberCount: Int): Float = BubbleLayout.radiusFor(memberCount)

    /** 把每个组的成员拉回自己的泡泡内；返回是否移动过。 */
    fun containMembers(
        structure: BubbleStructure,
        positions: MutableMap<String, Offset>,
        pinned: Set<String> = emptySet(),
    ): Boolean {
        var moved = false
        BubbleLayout.circles(structure, positions)
            .sortedBy { it.group.level }
            .forEach { circle ->
                val maxDistance = (circle.radius - GraphMetrics.NODE_RADIUS).coerceAtLeast(1f)
                circle.group.memberIds.forEach { id ->
                    if (id in pinned) return@forEach
                    val point = positions[id] ?: return@forEach
                    val delta = point - circle.center
                    val distance = delta.getDistance()
                    if (distance <= maxDistance || distance < 0.01f) return@forEach
                    val direction = delta / distance
                    positions[id] = circle.center + direction * maxDistance
                    moved = true
                }
            }
        return moved
    }

    /** 把不属于某个泡泡的人推出该泡泡（节点圆完全在泡泡外）；返回是否移动过。 */
    fun pushOutsiders(
        structure: BubbleStructure,
        positions: MutableMap<String, Offset>,
        pinned: Set<String> = emptySet(),
    ): Boolean {
        var moved = false
        val circles = BubbleLayout.circles(structure, positions)
        circles.forEach { circle ->
            val members = circle.group.memberIds.toSet()
            val edge = circle.radius + GraphMetrics.NODE_RADIUS
            positions.keys.toList().forEach { id ->
                if (id in members || id in pinned) return@forEach
                val point = positions[id] ?: return@forEach
                var delta = point - circle.center
                var distance = delta.getDistance()
                if (distance >= edge) return@forEach
                if (distance < 0.01f) {
                    delta = Offset(1f, 0f)
                    distance = 1f
                }
                val direction = delta / distance
                positions[id] = circle.center + direction * edge
                moved = true
            }
        }
        return moved
    }

    /**
     * 同层泡泡互相挤压：目标圆心距 = rA + rB − 0.1 × min(rA, rB)。
     * 位移按成员数量反比分配，并作用到整组成员。
     */
    fun resolveSameLevel(
        circles: List<BubbleCircle>,
        positions: MutableMap<String, Offset>,
        pinned: Set<String> = emptySet(),
    ): Boolean {
        var moved = false
        val parents = circles.filter { it.group.level == 1 }
        moved = resolvePairs(parents, positions, pinned) || moved

        circles
            .filter { it.group.level == 2 }
            .groupBy { it.group.parentKey }
            .values
            .forEach { siblings ->
                moved = resolvePairs(siblings, positions, pinned) || moved
            }
        return moved
    }

    private fun resolvePairs(
        circles: List<BubbleCircle>,
        positions: MutableMap<String, Offset>,
        pinned: Set<String>,
    ): Boolean {
        var moved = false
        for (i in circles.indices) {
            for (j in i + 1 until circles.size) {
                val a = circles[i]
                val b = circles[j]
                var dx = b.center.x - a.center.x
                var dy = b.center.y - a.center.y
                var distance = sqrt(dx * dx + dy * dy)
                val target = max(
                    max(a.radius, b.radius),
                    a.radius + b.radius -
                        ForceConstants.BUBBLE_OVERLAP_RATIO * min(a.radius, b.radius),
                )
                if (distance >= target) continue
                if (distance < 0.01f) {
                    dx = 1f
                    dy = 0f
                    distance = 1f
                }
                val overlap = target - distance
                val ux = dx / distance
                val uy = dy / distance

                val countA = a.group.memberIds.size.coerceAtLeast(1)
                val countB = b.group.memberIds.size.coerceAtLeast(1)
                val total = countA + countB
                // 人多 → 权重小 → 动得少
                val weightA = countB.toFloat() / total
                val weightB = countA.toFloat() / total

                if (moveMembers(
                        a.group.memberIds,
                        Offset(-ux, -uy) * (overlap * weightA),
                        positions,
                        pinned,
                    )
                ) {
                    moved = true
                }
                if (moveMembers(
                        b.group.memberIds,
                        Offset(ux, uy) * (overlap * weightB),
                        positions,
                        pinned,
                    )
                ) {
                    moved = true
                }
            }
        }
        return moved
    }

    private fun moveMembers(
        ids: List<String>,
        delta: Offset,
        positions: MutableMap<String, Offset>,
        pinned: Set<String>,
    ): Boolean {
        var moved = false
        ids.forEach { id ->
            if (id in pinned) return@forEach
            val point = positions[id] ?: return@forEach
            positions[id] = point + delta
            moved = true
        }
        return moved
    }
}
