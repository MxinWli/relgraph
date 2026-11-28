package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonFieldValue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 一个组（父选项，或同一父选项下的子选项）。气泡的成员是人物 id。
 */
data class BubbleGroup(
    /** 父组是父选项 id；子组是子选项 id。 */
    val key: String,
    val level: Int,
    val parentKey: String?,
    val label: String,
    val isUnclassified: Boolean,
    val memberIds: List<String>,
)

/**
 * 聚拢结构：组成员、锚点。由数据变化时计算一次，每帧只根据位置算气泡圆心/半径。
 */
data class BubbleStructure(
    val groups: List<BubbleGroup> = emptyList(),
    val parentAnchors: Map<String, Offset> = emptyMap(),
    val childAnchors: Map<String, Offset> = emptyMap(),
    val memberParent: Map<String, String> = emptyMap(),
    /** personId → 子选项 id；只选父选项时为 null。 */
    val memberChild: Map<String, String?> = emptyMap(),
) {
    val parentGroups: Map<String, List<String>> =
        groups.filter { it.level == 1 }.associate { it.key to it.memberIds }

    val childGroups: Map<String, List<String>> =
        groups.filter { it.level == 2 }.associate { it.key to it.memberIds }

    /** 只选了父选项、没有子选项的成员。 */
    val parentOnlyMembers: Set<String> =
        memberParent.keys.filter { memberChild[it] == null }.toSet()

    companion object {
        val EMPTY = BubbleStructure()
    }
}

/** 某一帧里的一个气泡：圆心是成员实时重心，半径由人数决定（见 4.5）。 */
data class BubbleCircle(
    val group: BubbleGroup,
    val center: Offset,
    val radius: Float,
)

/**
 * 阶段 7 第 8 项：聚拢泡泡。
 * - 父选项锚点均匀分布在半径 165dp 的圆上；
 * - 子选项锚点靠近父选项锚点；
 * - 每个成员都属于一个父组，选了子选项时同时属于子组。
 */
object BubbleLayout {

    fun radiusFor(memberCount: Int): Float =
        ForceConstants.BUBBLE_BASE_RADIUS +
            ForceConstants.BUBBLE_RADIUS_PER_SQRT_MEMBER *
            kotlin.math.sqrt(memberCount.coerceAtLeast(1).toFloat())

    fun structure(
        field: Field?,
        options: List<FieldOption>,
        persons: List<Person>,
        values: List<PersonFieldValue>,
    ): BubbleStructure {
        if (field == null) return BubbleStructure.EMPTY
        val fieldOptions = options.filter { it.fieldId == field.id }
        val optionsById = fieldOptions.associateBy { it.id }
        val parents = fieldOptions
            .filter { it.parentId == null }
            .sortedWith(compareBy({ it.isUnclassified }, { it.sortOrder }))
        if (parents.isEmpty()) return BubbleStructure.EMPTY

        val parentAnchors = LinkedHashMap<String, Offset>()
        val childAnchors = LinkedHashMap<String, Offset>()
        parents.forEachIndexed { index, parent ->
            val angle = -PI / 2 + 2 * PI * index / parents.size
            val anchor = Offset(
                (cos(angle) * ForceConstants.CLUSTER_RING_RADIUS).toFloat(),
                (sin(angle) * ForceConstants.CLUSTER_RING_RADIUS).toFloat(),
            )
            parentAnchors[parent.id] = anchor
            val children = fieldOptions
                .filter { it.parentId == parent.id }
                .sortedBy { it.sortOrder }
            children.forEachIndexed { childIndex, child ->
                val childAngle = 2 * PI * childIndex / children.size
                childAnchors[child.id] = anchor + Offset(
                    (cos(childAngle) * ForceConstants.CHILD_ANCHOR_RADIUS).toFloat(),
                    (sin(childAngle) * ForceConstants.CHILD_ANCHOR_RADIUS).toFloat(),
                )
            }
        }

        val unclassified = fieldOptions.firstOrNull { it.isUnclassified }?.id
        val memberParent = LinkedHashMap<String, String>()
        val memberChild = LinkedHashMap<String, String?>()
        val parentMembers = LinkedHashMap<String, MutableList<String>>()
        val childMembers = LinkedHashMap<String, MutableList<String>>()

        persons.forEach { person ->
            val valueOptionId = values.firstOrNull {
                it.personId == person.id && it.fieldId == field.id
            }?.optionId
            val option = valueOptionId?.let { optionsById[it] }
            val parentId = when {
                option == null -> unclassified
                option.parentId != null -> option.parentId
                else -> option.id
            } ?: return@forEach
            val childId = option?.parentId?.let { option.id }
            memberParent[person.id] = parentId
            memberChild[person.id] = childId
            parentMembers.getOrPut(parentId) { mutableListOf() }.add(person.id)
            if (childId != null) {
                childMembers.getOrPut(childId) { mutableListOf() }.add(person.id)
            }
        }

        val groups = mutableListOf<BubbleGroup>()
        parents.forEach { parent ->
            parentMembers[parent.id]?.takeIf { it.isNotEmpty() }?.let { members ->
                groups += BubbleGroup(
                    key = parent.id,
                    level = 1,
                    parentKey = null,
                    label = parent.name,
                    isUnclassified = parent.isUnclassified,
                    memberIds = members.toList(),
                )
            }
            fieldOptions.filter { it.parentId == parent.id }.forEach { child ->
                childMembers[child.id]?.takeIf { it.isNotEmpty() }?.let { members ->
                    groups += BubbleGroup(
                        key = child.id,
                        level = 2,
                        parentKey = parent.id,
                        label = child.name,
                        isUnclassified = false,
                        memberIds = members.toList(),
                    )
                }
            }
        }

        return BubbleStructure(
            groups = groups,
            parentAnchors = parentAnchors,
            childAnchors = childAnchors,
            memberParent = memberParent,
            memberChild = memberChild,
        )
    }

    /**
     * 根据当前布局位置算气泡；父组在前、子组在后，便于先画父再画子。
     * 半径只由成员数决定；父泡泡还会扩大到能完全包住最远的子泡泡。
     */
    fun circles(
        structure: BubbleStructure,
        positions: Map<String, Offset>,
    ): List<BubbleCircle> {
        val base = structure.groups.mapNotNull { group ->
            val points = group.memberIds.mapNotNull { positions[it] }
            if (points.isEmpty()) return@mapNotNull null
            val center = Offset(
                points.sumOf { it.x.toDouble() }.toFloat() / points.size,
                points.sumOf { it.y.toDouble() }.toFloat() / points.size,
            )
            BubbleCircle(
                group = group,
                center = center,
                radius = radiusFor(group.memberIds.size),
            )
        }
        val parents = base.filter { it.group.level == 1 }
        val children = base.filter { it.group.level == 2 }
        val expandedParents = parents.map { parent ->
            var radius = parent.radius
            val gap = ForceConstants.BUBBLE_CHILD_GAP
            children.forEach { child ->
                if (child.group.parentKey == parent.group.key) {
                    radius = max(
                        radius,
                        (child.center - parent.center).getDistance() + child.radius + gap,
                    )
                }
            }
            parent.copy(radius = radius)
        }
        return (expandedParents + children).sortedBy { it.group.level }
    }
}
