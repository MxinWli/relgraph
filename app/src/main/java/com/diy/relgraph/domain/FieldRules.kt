package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldRole

/** 字段功能规则（R1、R9），以及字段排序工具。 */
object FieldRules {

    fun isFunctional(role: FieldRole): Boolean = role != FieldRole.NONE

    /** R1/R9：该功能已被哪个字段占用（排除自己）。 */
    fun conflictingField(
        fields: List<Field>,
        role: FieldRole,
        exceptFieldId: String?,
    ): Field? {
        if (!isFunctional(role)) return null
        return fields.firstOrNull { it.role == role && it.id != exceptFieldId }
    }

    fun canAssign(
        fields: List<Field>,
        fieldId: String?,
        role: FieldRole,
    ): Boolean = conflictingField(fields, role, fieldId) == null

    /**
     * R9：确认替换后，原字段的 role 变为 NONE，目标字段获得该功能。
     */
    fun withRole(
        fields: List<Field>,
        fieldId: String,
        role: FieldRole,
    ): List<Field> = fields.map { field ->
        when {
            field.id == fieldId -> field.copy(role = role)
            isFunctional(role) && field.role == role -> field.copy(role = FieldRole.NONE)
            else -> field
        }
    }

    /** 字段重排：返回按新顺序排列的字段，sortOrder 连续编号。 */
    fun reordered(fields: List<Field>, orderedIds: List<String>): List<Field> {
        val byId = fields.associateBy { it.id }
        val ordered = orderedIds.mapNotNull { byId[it] }
        val rest = fields.filter { it.id !in orderedIds }.sortedBy { it.sortOrder }
        return (ordered + rest).mapIndexed { index, field -> field.copy(sortOrder = index) }
    }

    fun nextSortOrder(fields: List<Field>): Int =
        (fields.maxOfOrNull { it.sortOrder } ?: -1) + 1
}
