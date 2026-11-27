package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.TimePoint

/**
 * 时间可见性（R12）。t 是时间点序号；没有时间点时全部可见。
 */
object VisibilityRules {

    fun hasTimePoints(timePoints: List<TimePoint>): Boolean = timePoints.isNotEmpty()

    fun isInRange(start: Int?, end: Int?, t: Int): Boolean =
        (start == null || start <= t) && (end == null || t <= end)

    fun isPersonVisible(person: Person, t: Int, hasTimePoints: Boolean): Boolean =
        !hasTimePoints || isInRange(person.startIndex, person.endIndex, t)

    fun visiblePersonIds(
        persons: List<Person>,
        t: Int,
        hasTimePoints: Boolean,
    ): Set<String> = persons
        .filter { isPersonVisible(it, t, hasTimePoints) }
        .map { it.id }
        .toSet()

    /** 连线可见当且仅当自身时间范围命中，且两端人物都可见。 */
    fun isRelationVisible(
        relation: Relation,
        t: Int,
        hasTimePoints: Boolean,
        visiblePersonIds: Set<String>,
    ): Boolean {
        if (!hasTimePoints) return true
        return isInRange(relation.startIndex, relation.endIndex, t) &&
            relation.fromId in visiblePersonIds &&
            relation.toId in visiblePersonIds
    }

    fun visibleRelations(
        relations: List<Relation>,
        t: Int,
        hasTimePoints: Boolean,
        persons: List<Person>,
    ): List<Relation> {
        if (!hasTimePoints) return relations
        val visible = visiblePersonIds(persons, t, hasTimePoints)
        return relations.filter { isRelationVisible(it, t, hasTimePoints, visible) }
    }

    fun clampIndex(index: Int, timePointCount: Int): Int = when {
        timePointCount <= 0 -> 0
        index < 0 -> 0
        index >= timePointCount -> timePointCount - 1
        else -> index
    }

    /** 起止时间点是否合法：start 不为空时 end 不应早于 start。 */
    fun isRangeValid(start: Int?, end: Int?): Boolean {
        if (start == null || end == null) return true
        return start <= end
    }
}
