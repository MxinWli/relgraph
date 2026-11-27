package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonFieldValue

/** 颜色来源，用于人物编辑页展示「当前生效的颜色及来源」。 */
enum class ColorSource {
    OVERRIDE,
    OPTION,
    PARENT,
    DEFAULT,
}

/** 待处理条目：某人物在若干字段上仍是「未分类」。 */
data class PendingItem(
    val personId: String,
    val fieldIds: List<String>,
)

/** 功能占用冲突（R9）：请求的功能已被另一个字段占用。 */
data class RoleConflict(
    val fieldId: String,
    val fieldName: String,
)

/** 删除选项时需要执行的变更计划（R4）。 */
data class OptionDeletionPlan(
    val removedOptionIds: List<String>,
    /** 需要改写到新编码的取值（optionId 已经是新值）。 */
    val reassignments: List<PersonFieldValue>,
    /** 需要删除的取值（理论上不会出现，找不到未分类时才发生）。 */
    val droppedValues: List<PersonFieldValue> = emptyList(),
)

internal fun List<FieldOption>.optionsOf(fieldId: String): List<FieldOption> =
    filter { it.fieldId == fieldId }

internal fun List<PersonFieldValue>.valueOf(personId: String, fieldId: String): PersonFieldValue? =
    firstOrNull { it.personId == personId && it.fieldId == fieldId }

internal fun List<Person>.byId(id: String): Person? = firstOrNull { it.id == id }

internal fun List<Field>.sortedByOrder(): List<Field> = sortedBy { it.sortOrder }
