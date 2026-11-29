package com.diy.relgraph.graph

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.FilterRules
import com.diy.relgraph.domain.RelationRules
import com.diy.relgraph.domain.VisibilityRules
import com.diy.relgraph.util.ImageStore

/** 绘图需要的中性色，由 Theme 注入，graph 包不直接引用 UI 主题。 */
data class GraphPalette(
    val edgeDefault: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val background: Color,
    val line: Color,
    val warning: Color,
    val onRingDark: Color,
    val onRingLight: Color,
)

data class NodeVisual(
    val id: String,
    val person: Person,
    val ringColor: Color,
    val ringHex: String,
    val avatar: ImageBitmap?,
    val badge: ImageBitmap?,
    val warning: Boolean,
    val dimmed: Boolean,
    val initial: String,
    val initialColor: Color,
)

data class EdgeVisual(
    val relation: Relation,
    val fromId: String,
    val toId: String,
    val label: String,
    val color: Color,
    val dashed: Boolean,
    val direction: RelationDirection,
    /** 同一对人物的多条线相互错开的序号（可为半整数）。 */
    val offsetIndex: Float,
    val dimmed: Boolean,
    val highlighted: Boolean,
    /** 同一对人物、同一方向合并后的关系数；1 表示普通单条。 */
    val count: Int = 1,
    /** 这条视觉线代表的所有原始关系（合并线可能多条）。 */
    val relations: List<Relation> = emptyList(),
    /** 当前被点击选中的连线（用于线宽/标签/弹窗）。 */
    val selected: Boolean = false,
)

data class GraphVisuals(
    val nodes: List<NodeVisual> = emptyList(),
    val edges: List<EdgeVisual> = emptyList(),
    val visiblePersonIds: Set<String> = emptySet(),
)

/** 把领域数据编译成一次性可绘制的视觉对象（颜色、头像、角标、淡化状态）。 */
object GraphVisualsBuilder {

    fun build(
        data: GraphData,
        filter: com.diy.relgraph.domain.GraphFilter,
        selectedId: String?,
        timeIndex: Int,
        palette: GraphPalette,
        imageStore: ImageStore,
        focusOnly: Boolean = false,
        onlyPersonIds: Set<String>? = null,
        allowedRelationLabels: Set<String> = emptySet(),
        mergeParallelEdges: Boolean = true,
        selectedRelationIds: Set<String> = emptySet(),
    ): GraphVisuals {
        val hasTime = VisibilityRules.hasTimePoints(data.timePoints)
        val t = VisibilityRules.clampIndex(timeIndex, data.timePoints.size)
        val timeVisibleIds = VisibilityRules.visiblePersonIds(data.persons, t, hasTime)
        val visibleIds = if (onlyPersonIds != null) {
            timeVisibleIds.filter { it in onlyPersonIds }.toSet()
        } else {
            timeVisibleIds
        }
        val dimmedIds = FilterRules.dimmedPersonIds(
            personIds = visibleIds.toList(),
            filter = filter,
            values = data.values,
            options = data.options,
        )

        val edgeFieldId = data.edgeColorField?.id
        val badgeFieldId = data.badgeField?.id
        val warningPersonIds = data.pendingItems().map { it.personId }.toSet()

        val connectedToSelection: Set<String> = if (selectedId == null) {
            emptySet()
        } else {
            val visibleRelationList = VisibilityRules.visibleRelations(
                relations = data.relations,
                t = t,
                hasTimePoints = hasTime,
                persons = data.persons,
            )
            visibleRelationList
                .filter { it.fromId == selectedId || it.toId == selectedId }
                .flatMap { listOf(it.fromId, it.toId) }
                .toSet() + selectedId
        }

        val displayedIds = if (focusOnly && selectedId != null) {
            visibleIds.filter { it in connectedToSelection }.toSet()
        } else {
            visibleIds
        }

        val nodes = data.persons
            .filter { it.id in displayedIds }
            .map { person ->
                val ringHex = ColorRules.ringColor(person, edgeFieldId, data.options, data.values)
                val ringColor = Color(ColorRules.argb(ringHex))
                val badgePath = ColorRules.badgeIcon(
                    personId = person.id,
                    badgeFieldId = badgeFieldId,
                    options = data.options,
                    values = data.values,
                )
                val dimmedByFilter = person.id in dimmedIds
                // 选中人物时，与它无关的节点也淡化到 15%（4.2、9.6）
                val dimmedBySelection = selectedId != null && person.id !in connectedToSelection
                NodeVisual(
                    id = person.id,
                    person = person,
                    ringColor = ringColor,
                    ringHex = ringHex,
                    // 画布上的头像按缩略图解码，避免 300 人各占一张 256×256 位图
                    avatar = imageStore.loadBitmap(person.avatarPath, maxSize = 96)?.asImageBitmap(),
                    badge = imageStore.loadBitmap(badgePath, maxSize = 48)?.asImageBitmap(),
                    warning = person.id in warningPersonIds,
                    dimmed = dimmedByFilter || dimmedBySelection,
                    initial = person.name.take(1).ifBlank { "?" },
                    initialColor = if (ColorRules.prefersDarkText(ringHex)) {
                        palette.onRingDark
                    } else {
                        palette.onRingLight
                    },
                )
            }

        val visibleRelations = VisibilityRules.visibleRelations(
            relations = data.relations,
            t = t,
            hasTimePoints = hasTime,
            persons = data.persons,
        )
        val filteredRelations = if (allowedRelationLabels.isEmpty()) {
            visibleRelations
        } else {
            visibleRelations.filter { it.label in allowedRelationLabels }
        }
        val offsets = mutableMapOf<String, Float>()
        RelationRules.groupByPair(filteredRelations).values.forEach { group ->
            val sorted = group.sortedBy { it.id }
            val middle = (sorted.size - 1) / 2f
            sorted.forEachIndexed { index, relation ->
                offsets[relation.id] = index - middle
            }
        }

        val restrictRelations = onlyPersonIds != null || (focusOnly && selectedId != null)
        val shownRelations = if (restrictRelations) {
            filteredRelations.filter { it.fromId in displayedIds && it.toId in displayedIds }
        } else {
            filteredRelations
        }
        val mergedRelations = if (mergeParallelEdges) {
            RelationRules.mergeParallel(shownRelations)
        } else {
            shownRelations.map {
                com.diy.relgraph.domain.MergedRelation(it, 1, it.direction, listOf(it))
            }
        }
        val edges = mergedRelations.map { merged ->
            val relation = merged.representative
            val highlighted = selectedId != null &&
                (relation.fromId == selectedId || relation.toId == selectedId)
            val customColor = relation.color
                ?.takeIf { ColorRules.isValidHex(it) }
                ?.let { Color(ColorRules.argb(it)) }
            val endpointDimmed = relation.fromId in dimmedIds || relation.toId in dimmedIds
            EdgeVisual(
                relation = relation,
                fromId = relation.fromId,
                toId = relation.toId,
                label = if (merged.count > 1) "×${merged.count}" else relation.label,
                color = when {
                    highlighted -> palette.accent
                    customColor != null -> customColor
                    else -> palette.edgeDefault
                },
                dashed = relation.dashed,
                direction = merged.direction,
                offsetIndex = if (mergeParallelEdges) 0f else offsets[relation.id] ?: 0f,
                dimmed = endpointDimmed || (selectedId != null && !highlighted),
                highlighted = highlighted,
                count = merged.count,
                relations = merged.relations,
                selected = merged.relations.any { it.id in selectedRelationIds },
            )
        }

        return GraphVisuals(nodes = nodes, edges = edges, visiblePersonIds = displayedIds)
    }
}
