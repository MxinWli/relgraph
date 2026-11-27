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

/** 一个聚拢圆（大圈 / 小圈）。 */
data class ClusterCircle(
    val optionId: String,
    val label: String,
    val center: Offset,
    val radius: Float,
    /** 1 = 父选项大圈，2 = 子选项小圈。 */
    val level: Int,
    val isUnclassified: Boolean,
)

/** 聚拢锚点：成员被吸引到所属选项的锚点上。 */
data class ClusterFrame(
    val parentAnchors: Map<String, Offset> = emptyMap(),
    val childAnchors: Map<String, Offset> = emptyMap(),
    /** personId → 锚点（有子选项时用子选项锚点）。 */
    val personAnchors: Map<String, Offset> = emptyMap(),
)

/**
 * 聚拢几何（开发说明 4.3 / 4.4）：
 * - 父选项锚点均匀分布在半径 165 的圆上；
 * - 子选项锚点靠近父选项锚点；
 * - 大圈是成员位置的包围圆加边距，小圈同理；
 * - 未分类成员进入灰色「未分类」圈。
 */
object ClusterLayout {

    fun anchors(
        field: Field?,
        options: List<FieldOption>,
        persons: List<Person>,
        values: List<PersonFieldValue>,
    ): ClusterFrame {
        if (field == null) return ClusterFrame()
        val fieldOptions = options.filter { it.fieldId == field.id }
        val parents = sortedParents(fieldOptions)
        if (parents.isEmpty()) return ClusterFrame()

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
        val personAnchors = LinkedHashMap<String, Offset>()
        persons.forEach { person ->
            val option = optionOf(person.id, field.id, values, fieldOptions)
            val anchor = when {
                option == null -> parentAnchors[unclassified]
                option.parentId == null -> parentAnchors[option.id]
                else -> childAnchors[option.id] ?: parentAnchors[option.parentId]
            } ?: parentAnchors.values.firstOrNull()
            if (anchor != null) personAnchors[person.id] = anchor
        }
        return ClusterFrame(parentAnchors, childAnchors, personAnchors)
    }

    /** 根据当前布局位置计算需要绘制的圆圈。 */
    fun circles(
        field: Field?,
        options: List<FieldOption>,
        persons: List<Person>,
        values: List<PersonFieldValue>,
        positions: Map<String, Offset>,
    ): List<ClusterCircle> {
        if (field == null) return emptyList()
        val fieldOptions = options.filter { it.fieldId == field.id }
        val parents = sortedParents(fieldOptions)
        val unclassified = fieldOptions.firstOrNull { it.isUnclassified }?.id

        // 预先算好每个人物的归属，避免在父/子循环里重复扫描取值
        val optionsById = fieldOptions.associateBy { it.id }
        val optionByPerson = HashMap<String, FieldOption?>(persons.size * 2)
        values.forEach { value ->
            if (value.fieldId == field.id) {
                optionByPerson[value.personId] = optionsById[value.optionId]
            }
        }
        val membersByParent = HashMap<String, MutableList<Person>>()
        val membersByChild = HashMap<String, MutableList<Person>>()
        persons.forEach { person ->
            val option = optionByPerson[person.id]
            val parentId = parentIdOf(option, unclassified)
            if (parentId != null) {
                membersByParent.getOrPut(parentId) { mutableListOf() }.add(person)
            }
            val childId = option?.parentId?.let { option.id }
            if (childId != null) {
                membersByChild.getOrPut(childId) { mutableListOf() }.add(person)
            }
        }

        val result = mutableListOf<ClusterCircle>()
        parents.forEach { parent ->
            val parentPoints = membersByParent[parent.id]
                .orEmpty()
                .mapNotNull { positions[it.id] }
            if (parentPoints.isNotEmpty()) {
                result += circleFor(
                    optionId = parent.id,
                    label = parent.name,
                    points = parentPoints,
                    level = 1,
                    isUnclassified = parent.isUnclassified,
                    padding = GraphMetrics.CLUSTER_PADDING,
                    minRadius = GraphMetrics.MIN_CLUSTER_RADIUS,
                )
            }
            fieldOptions.filter { it.parentId == parent.id }.forEach { child ->
                val childPoints = membersByChild[child.id]
                    .orEmpty()
                    .mapNotNull { positions[it.id] }
                if (childPoints.isNotEmpty()) {
                    result += circleFor(
                        optionId = child.id,
                        label = child.name,
                        points = childPoints,
                        level = 2,
                        isUnclassified = false,
                        padding = GraphMetrics.CLUSTER_CHILD_PADDING,
                        minRadius = GraphMetrics.MIN_CHILD_CLUSTER_RADIUS,
                    )
                }
            }
        }
        return result
    }

    /** 成员所属的父选项 id；没有取值时归入未分类。 */
    fun parentIdOf(option: FieldOption?, unclassifiedId: String?): String? = when {
        option == null -> unclassifiedId
        option.parentId != null -> option.parentId
        else -> option.id
    }

    /** 某人在聚拢字段上的取值选项。 */
    fun optionOf(
        personId: String,
        fieldId: String,
        values: List<PersonFieldValue>,
        options: List<FieldOption>,
    ): FieldOption? {
        val optionId = values.firstOrNull {
            it.personId == personId && it.fieldId == fieldId
        }?.optionId ?: return null
        return options.firstOrNull { it.id == optionId }
    }

    private fun sortedParents(fieldOptions: List<FieldOption>): List<FieldOption> =
        fieldOptions
            .filter { it.parentId == null }
            .sortedWith(compareBy({ it.isUnclassified }, { it.sortOrder }))

    private fun circleFor(
        optionId: String,
        label: String,
        points: List<Offset>,
        level: Int,
        isUnclassified: Boolean,
        padding: Float,
        minRadius: Float,
    ): ClusterCircle {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        points.forEach { point ->
            left = minOf(left, point.x)
            top = minOf(top, point.y)
            right = maxOf(right, point.x)
            bottom = maxOf(bottom, point.y)
        }
        val center = Offset((left + right) / 2f, (top + bottom) / 2f)
        var radius = 0f
        points.forEach { point ->
            radius = max(radius, (point - center).getDistance())
        }
        radius += GraphMetrics.NODE_RADIUS + padding
        return ClusterCircle(
            optionId = optionId,
            label = label,
            center = center,
            radius = max(radius, minRadius),
            level = level,
            isUnclassified = isUnclassified,
        )
    }
}
