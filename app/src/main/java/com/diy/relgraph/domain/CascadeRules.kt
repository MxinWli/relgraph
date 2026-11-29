package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection

/** 同向合并后的连线：representative 保留样式，count 是这一对之间同向关系数。 */
data class MergedRelation(
    val representative: Relation,
    val count: Int,
    val direction: RelationDirection,
    val relations: List<Relation>,
)

/** 连线规则（R11）：同一对人物允许多条连线。 */
object RelationRules {

    /** 与某人相连的全部连线。 */
    fun relationsOf(relations: List<Relation>, personId: String): List<Relation> =
        relations.filter { it.fromId == personId || it.toId == personId }

    /** 两人之间的所有连线（方向无关，A→B 与 B→A 视为同一对）。 */
    fun relationsBetween(relations: List<Relation>, aId: String, bId: String): List<Relation> =
        relations.filter {
            (it.fromId == aId && it.toId == bId) || (it.fromId == bId && it.toId == aId)
        }

    /** 无向对键（小的 id 在前），用于给多条平行连线分配偏移。 */
    fun pairKey(relation: Relation): Pair<String, String> =
        if (relation.fromId <= relation.toId) {
            relation.fromId to relation.toId
        } else {
            relation.toId to relation.fromId
        }

    /** 按无向对分组，组内顺序稳定，用于在同一对人物之间错开多条线。 */
    fun groupByPair(relations: List<Relation>): Map<Pair<String, String>, List<Relation>> =
        relations.groupBy { pairKey(it) }

    /**
     * 同一对人物（方向无关）的多条关系合并为一条，代表关系取 id 最小的一条。
     * 如果组内方向不一致，合并后的方向为 BOTH，避免两条反向线完全重叠。
     */
    fun mergeParallel(relations: List<Relation>): List<MergedRelation> =
        relations
            .groupBy { pairKey(it) }
            .values
            .map { group ->
                val representative = group.minBy { it.id }
                val directions = group.map { it.direction }.toSet()
                val forwardOrientation = group.map {
                    it.fromId == representative.fromId && it.toId == representative.toId
                }.toSet()
                val direction = when {
                    forwardOrientation.size > 1 -> RelationDirection.BOTH
                    directions.contains(RelationDirection.BOTH) -> RelationDirection.BOTH
                    else -> directions.first()
                }
                MergedRelation(
                    representative = representative,
                    count = group.size,
                    direction = direction,
                    relations = group.sortedBy { it.id },
                )
            }
}

/**
 * 级联删除计划（R10、R14）。仓库层按计划执行显式删除，同时清理图片文件；
 * 计划本身是纯函数，可以被单元测试覆盖。
 */
object CascadeRules {

    data class PersonDeletion(
        val personId: String,
        val relationIds: List<String>,
        val fieldValueCount: Int,
        val customFieldIds: List<String>,
        val imagePaths: List<String>,
    )

    fun planPersonDeletion(
        person: Person,
        relations: List<Relation>,
        values: List<PersonFieldValue>,
        customFields: List<PersonCustomField>,
    ): PersonDeletion = PersonDeletion(
        personId = person.id,
        relationIds = relations
            .filter { it.fromId == person.id || it.toId == person.id }
            .map { it.id },
        fieldValueCount = values.count { it.personId == person.id },
        customFieldIds = customFields.filter { it.personId == person.id }.map { it.id },
        imagePaths = listOfNotNull(person.avatarPath, person.fullImagePath)
            .filter { it.isNotBlank() },
    )

    data class FieldDeletion(
        val fieldId: String,
        val optionIds: List<String>,
        val affectedValueCount: Int,
        val iconPaths: List<String>,
    )

    fun planFieldDeletion(
        field: Field,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): FieldDeletion {
        val fieldOptions = options.filter { it.fieldId == field.id }
        val optionIds = fieldOptions.map { it.id }.toSet()
        return FieldDeletion(
            fieldId = field.id,
            optionIds = optionIds.toList(),
            affectedValueCount = values.count { it.optionId in optionIds },
            iconPaths = fieldOptions.mapNotNull { it.iconPath }.filter { it.isNotBlank() },
        )
    }
}
