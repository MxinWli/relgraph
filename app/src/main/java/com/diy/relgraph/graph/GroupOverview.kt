package com.diy.relgraph.graph

import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.VisibilityRules

/** 总览里的一个组（父选项，或未分类）。 */
data class OverviewGroup(
    val optionId: String,
    val label: String,
    val memberIds: List<String>,
)

/** 两个组之间的聚合关系线。 */
data class OverviewLink(
    val fromId: String,
    val toId: String,
    val count: Int,
)

data class GroupOverview(
    val groups: List<OverviewGroup>,
    val links: List<OverviewLink>,
    val personCount: Int,
    val relationCount: Int,
)

/**
 * 100+ 人物时的第一层视图：只按聚拢字段的父选项聚合，不画具体人物。
 * 统计当前时间点可见的人与关系；同一对组的多条关系合并成一条，count 为关系数。
 */
object GroupOverviewLayout {

    fun build(data: GraphData, timeIndex: Int): GroupOverview? {
        val field = data.clusterField ?: return null
        val hasTime = data.timePoints.isNotEmpty()
        val t = VisibilityRules.clampIndex(timeIndex, data.timePoints.size)
        val visibleIds = VisibilityRules.visiblePersonIds(data.persons, t, hasTime)
        val visiblePersons = data.persons.filter { it.id in visibleIds }
        if (visiblePersons.size < 2) return null

        val parents = data.parentOptions(field.id)
        val unclassifiedId = data.unclassifiedOf(field.id)?.id
        fun parentOf(personId: String): String? {
            val option = data.selectedOption(personId, field.id)
            return when {
                option == null -> unclassifiedId
                option.parentId != null -> option.parentId
                else -> option.id
            }
        }

        val membersByGroup = LinkedHashMap<String, MutableList<String>>()
        visiblePersons.forEach { person ->
            val groupId = parentOf(person.id) ?: return@forEach
            membersByGroup.getOrPut(groupId) { mutableListOf() }.add(person.id)
        }
        val groups = parents.mapNotNull { parent ->
            membersByGroup[parent.id]?.takeIf { it.isNotEmpty() }?.let { members ->
                OverviewGroup(parent.id, parent.name, members.toList())
            }
        }
        if (groups.size < 2) return null

        val groupOfPerson = mutableMapOf<String, String>()
        groups.forEach { group -> group.memberIds.forEach { groupOfPerson[it] = group.optionId } }

        val visibleRelations = VisibilityRules.visibleRelations(
            relations = data.relations,
            t = t,
            hasTimePoints = hasTime,
            persons = data.persons,
        )
        val linkCounts = LinkedHashMap<Pair<String, String>, Int>()
        var counted = 0
        visibleRelations.forEach { relation ->
            val a = groupOfPerson[relation.fromId] ?: return@forEach
            val b = groupOfPerson[relation.toId] ?: return@forEach
            if (a == b) return@forEach
            val key = if (a <= b) a to b else b to a
            linkCounts[key] = (linkCounts[key] ?: 0) + 1
            counted++
        }
        val links = linkCounts.map { (key, count) ->
            OverviewLink(fromId = key.first, toId = key.second, count = count)
        }
        return GroupOverview(
            groups = groups,
            links = links,
            personCount = visiblePersons.size,
            relationCount = counted,
        )
    }
}
