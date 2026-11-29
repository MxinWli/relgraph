package com.diy.relgraph.graph

import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.VisibilityRules

enum class EgoDirection { OUT, IN, BOTH, NONE }

data class EgoNeighbor(
    val personId: String,
    val relations: List<Relation>,
    val direction: EgoDirection,
)

data class EgoNetwork(
    val centerId: String,
    val neighbors: List<EgoNeighbor>,
    val relationCount: Int,
)

/**
 * 单人 Ego 图的数据：只取当前时间点可见、关系类型过滤后的一跳邻居。
 * 同一邻居的多条关系合并成一个邻居，count 是关系数。
 */
object EgoNetworkLayout {

    fun build(
        data: GraphData,
        centerId: String,
        timeIndex: Int,
        allowedLabels: Set<String> = emptySet(),
    ): EgoNetwork? {
        data.person(centerId) ?: return null
        val hasTime = data.timePoints.isNotEmpty()
        val t = VisibilityRules.clampIndex(timeIndex, data.timePoints.size)
        val relations = VisibilityRules.visibleRelations(
            relations = data.relations,
            t = t,
            hasTimePoints = hasTime,
            persons = data.persons,
        )
            .filter { it.fromId == centerId || it.toId == centerId }
            .filter { allowedLabels.isEmpty() || it.label in allowedLabels }

        val byNeighbor = LinkedHashMap<String, MutableList<Relation>>()
        relations.forEach { relation ->
            val other = if (relation.fromId == centerId) relation.toId else relation.fromId
            if (other == centerId) return@forEach
            byNeighbor.getOrPut(other) { mutableListOf() }.add(relation)
        }
        val neighbors = byNeighbor.mapNotNull { (personId, group) ->
            if (data.person(personId) == null) return@mapNotNull null
            val outgoing = group.any { it.fromId == centerId }
            val incoming = group.any { it.toId == centerId }
            val hasBothStyle = group.any {
                it.direction == RelationDirection.BOTH || it.direction == RelationDirection.NONE
            }
            val direction = when {
                hasBothStyle -> EgoDirection.BOTH
                outgoing && incoming -> EgoDirection.BOTH
                outgoing -> EgoDirection.OUT
                incoming -> EgoDirection.IN
                else -> EgoDirection.NONE
            }
            EgoNeighbor(
                personId = personId,
                relations = group.sortedBy { it.id },
                direction = direction,
            )
        }.sortedWith(
            compareByDescending<EgoNeighbor> { it.relations.size }
                .thenBy { data.person(it.personId)?.name.orEmpty() },
        )
        return EgoNetwork(
            centerId = centerId,
            neighbors = neighbors,
            relationCount = relations.size,
        )
    }
}
