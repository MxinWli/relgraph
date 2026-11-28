package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 阶段 7 第 8 项的泡泡规则（4.5），纯函数、可 JVM 单元测试：
 * - 同层泡泡不能互相包含（圆心距 ≥ max(rA, rB)）；
 * - 允许轻微挤压：目标圆心距 = rA + rB − 0.15 × min(rA, rB)；
 * - 位移按成员数量反比分配（人多的动得少）；
 * - 子组在父组内部，不受父子约束；兄弟子组之间遵守同层规则；
 * - 只选父选项的成员被轻微推出子组泡泡（强度 0.02）。
 */
object BubblePhysics {

    fun resolveSameLevel(
        circles: List<BubbleCircle>,
        positions: MutableMap<String, Offset>,
        pinned: Set<String> = emptySet(),
    ) {
        val parents = circles.filter { it.group.level == 1 }
        resolvePairs(parents, positions, pinned)

        circles
            .filter { it.group.level == 2 }
            .groupBy { it.group.parentKey }
            .values
            .forEach { siblings -> resolvePairs(siblings, positions, pinned) }
    }

    private fun resolvePairs(
        circles: List<BubbleCircle>,
        positions: MutableMap<String, Offset>,
        pinned: Set<String>,
    ) {
        for (i in circles.indices) {
            for (j in i + 1 until circles.size) {
                val a = circles[i]
                val b = circles[j]
                var dx = b.center.x - a.center.x
                var dy = b.center.y - a.center.y
                var distance = sqrt(dx * dx + dy * dy)
                val target = max(
                    max(a.radius, b.radius),
                    a.radius + b.radius - ForceConstants.BUBBLE_OVERLAP_RATIO * min(a.radius, b.radius),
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

                moveMembers(a.group.memberIds, Offset(-ux, -uy) * (overlap * weightA), positions, pinned)
                moveMembers(b.group.memberIds, Offset(ux, uy) * (overlap * weightB), positions, pinned)
            }
        }
    }

    /** 只选了父选项的成员留在父泡泡内、子泡泡外；在子泡泡里时按 0.02 强度往外推。 */
    fun pushParentOnlyOut(
        structure: BubbleStructure,
        circles: List<BubbleCircle>,
        positions: MutableMap<String, Offset>,
        pinned: Set<String> = emptySet(),
    ) {
        circles.filter { it.group.level == 2 }.forEach { child ->
            val parentKey = child.group.parentKey ?: return@forEach
            structure.parentOnlyMembers.forEach { personId ->
                if (structure.memberParent[personId] != parentKey) return@forEach
                if (personId in pinned) return@forEach
                val point = positions[personId] ?: return@forEach
                val d = (point - child.center).getDistance()
                if (d >= child.radius) return@forEach
                val direction = if (d < 0.01f) Offset(1f, 0f) else (point - child.center) / d
                val push = (child.radius - d) * ForceConstants.PARENT_ONLY_PUSH
                positions[personId] = point + direction * push
            }
        }
    }

    private fun moveMembers(
        ids: List<String>,
        delta: Offset,
        positions: MutableMap<String, Offset>,
        pinned: Set<String>,
    ) {
        ids.forEach { id ->
            if (id in pinned) return@forEach
            val point = positions[id] ?: return@forEach
            positions[id] = point + delta
        }
    }
}
