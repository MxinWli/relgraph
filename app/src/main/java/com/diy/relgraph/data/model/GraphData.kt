package com.diy.relgraph.data.model

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.Graph
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.domain.PendingItem
import com.diy.relgraph.domain.UnclassifiedRules

/**
 * 一张图谱的完整快照。画布、人物编辑、筛选等页面都基于它计算，
 * 数据变化时 Room 的 Flow 会自动重新发射。
 */
data class GraphData(
    val graph: Graph? = null,
    val fields: List<Field> = emptyList(),
    val options: List<FieldOption> = emptyList(),
    val persons: List<Person> = emptyList(),
    val values: List<PersonFieldValue> = emptyList(),
    val customFields: List<PersonCustomField> = emptyList(),
    val relations: List<Relation> = emptyList(),
    val timePoints: List<TimePoint> = emptyList(),
) {
    val edgeColorField: Field? get() = fields.firstOrNull { it.role == FieldRole.EDGE_COLOR }
    val clusterField: Field? get() = fields.firstOrNull { it.role == FieldRole.CLUSTER }
    val badgeField: Field? get() = fields.firstOrNull { it.role == FieldRole.BADGE }

    fun option(optionId: String?): FieldOption? = options.firstOrNull { it.id == optionId }

    fun field(fieldId: String?): Field? = fields.firstOrNull { it.id == fieldId }

    fun person(personId: String?): Person? = persons.firstOrNull { it.id == personId }

    fun optionsOf(fieldId: String): List<FieldOption> =
        options.filter { it.fieldId == fieldId }.sortedBy { it.sortOrder }

    fun parentOptions(fieldId: String): List<FieldOption> =
        optionsOf(fieldId).filter { it.parentId == null }

    fun childOptions(parentId: String): List<FieldOption> =
        options.filter { it.parentId == parentId }.sortedBy { it.sortOrder }

    fun unclassifiedOf(fieldId: String): FieldOption? =
        UnclassifiedRules.unclassifiedOf(fieldId, options)

    fun valueOf(personId: String, fieldId: String): PersonFieldValue? =
        values.firstOrNull { it.personId == personId && it.fieldId == fieldId }

    fun selectedOption(personId: String, fieldId: String): FieldOption? =
        option(valueOf(personId, fieldId)?.optionId)

    /** 选中值的展示文字；子选项显示「父 › 子」。 */
    fun optionPath(optionId: String?): String =
        UnclassifiedRules.optionPath(optionId, options)

    fun valuesOfPerson(personId: String): List<PersonFieldValue> =
        values.filter { it.personId == personId }

    fun customFieldsOf(personId: String): List<PersonCustomField> =
        customFields.filter { it.personId == personId }.sortedBy { it.sortOrder }

    fun relationsOf(personId: String): List<Relation> =
        relations.filter { it.fromId == personId || it.toId == personId }

    fun relation(relationId: String?): Relation? = relations.firstOrNull { it.id == relationId }

    fun pendingItems(): List<PendingItem> =
        UnclassifiedRules.pendingItems(persons, fields, options, values)

    fun hasWarning(personId: String): Boolean =
        UnclassifiedRules.hasWarning(personId, fields, options, values)

    /** 该人物在各字段上显示的标签文字（选项名），没有选项时为空。 */
    fun fieldLabels(personId: String): List<Pair<Field, String>> = fields.mapNotNull { field ->
        val option = selectedOption(personId, field.id) ?: return@mapNotNull null
        field to option.name
    }
}
