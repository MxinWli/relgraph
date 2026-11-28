package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonFieldValue

/**
 * 未分类机制（R2、R3、R4、R5、R6）与选项树规则。
 * 全部为纯函数：输入数据、输出需要写入数据库的变更，不依赖 Android。
 */
object UnclassifiedRules {

    /** 该字段自带的「未分类」选项，没有则返回 null（正常情况下每个字段都有）。 */
    fun unclassifiedOf(fieldId: String, options: List<FieldOption>): FieldOption? =
        options.firstOrNull { it.fieldId == fieldId && it.isUnclassified }

    fun unclassifiedByField(fields: List<Field>, options: List<FieldOption>): Map<String, FieldOption> =
        fields.mapNotNull { field ->
            unclassifiedOf(field.id, options)?.let { field.id to it }
        }.toMap()

    /**
     * R2：新建人物时，每个字段的值默认是该字段的「未分类」。
     */
    fun defaultValues(
        personId: String,
        fields: List<Field>,
        options: List<FieldOption>,
    ): List<PersonFieldValue> = fields.mapNotNull { field ->
        unclassifiedOf(field.id, options)?.let { option ->
            PersonFieldValue(personId = personId, fieldId = field.id, optionId = option.id)
        }
    }

    /**
     * R3：新增字段后，已有人物对该字段自动赋值「未分类」。
     */
    fun valuesForNewField(
        field: Field,
        unclassified: FieldOption,
        personIds: List<String>,
    ): List<PersonFieldValue> = personIds.map { personId ->
        PersonFieldValue(personId = personId, fieldId = field.id, optionId = unclassified.id)
    }

    /** 人物在指定字段上的取值选项；没有取值视为未分类。 */
    fun optionOf(
        personId: String,
        fieldId: String,
        values: List<PersonFieldValue>,
        options: List<FieldOption>,
    ): FieldOption? {
        val value = values.valueOf(personId, fieldId) ?: return null
        return options.firstOrNull { it.id == value.optionId }
    }

    /**
     * R6：人物在任一字段上的值是「未分类」选项，即需要警告。
     * 取值缺失（脏数据）也视为未分类。
     */
    fun isUnclassifiedValue(
        personId: String,
        fieldId: String,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): Boolean {
        if (options.none { it.fieldId == fieldId }) return false
        val option = optionOf(personId, fieldId, values, options) ?: return true
        return option.isUnclassified
    }

    fun warningFieldIds(
        personId: String,
        fields: List<Field>,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): List<String> = fields
        .filter { isUnclassifiedValue(personId, it.id, options, values) }
        .map { it.id }

    fun hasWarning(
        personId: String,
        fields: List<Field>,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): Boolean = warningFieldIds(personId, fields, options, values).isNotEmpty()

    /** 待处理清单：所有含「未分类」值的人物及对应字段。 */
    fun pendingItems(
        persons: List<Person>,
        fields: List<Field>,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): List<PendingItem> = persons.mapNotNull { person ->
        val fieldIds = warningFieldIds(person.id, fields, options, values)
        if (fieldIds.isEmpty()) null else PendingItem(person.id, fieldIds)
    }

    /** R5：某个选项及其所有父级链。 */
    fun optionWithAncestors(optionId: String, options: List<FieldOption>): Set<String> {
        val result = linkedSetOf<String>()
        var current = options.firstOrNull { it.id == optionId }
        var guard = 0
        while (current != null && guard < 8) {
            if (!result.add(current.id)) break
            current = current.parentId?.let { parentId -> options.firstOrNull { it.id == parentId } }
            guard++
        }
        return result
    }

    /** R5：选择子选项视为同时属于父选项，因此「选项是否属于某父选项」需要向上查找。 */
    fun belongsTo(optionId: String, parentOptionId: String, options: List<FieldOption>): Boolean =
        optionWithAncestors(optionId, options).contains(parentOptionId)

    /** 某父选项下所有子选项的 id。 */
    fun childIds(parentId: String, options: List<FieldOption>): List<String> =
        options.filter { it.parentId == parentId }.map { it.id }

    /** 只有父选项（且不是未分类）才能添加子选项，最多两层。 */
    fun canAddChild(option: FieldOption): Boolean =
        option.parentId == null && !option.isUnclassified

    /**
     * 选中值用于展示时的层级路径，例如「蒙德 › 魔女会」。
     * 父选项只有自己的名字；找不到选项时按未分类处理。
     */
    fun optionPath(
        optionId: String?,
        options: List<FieldOption>,
        separator: String = " › ",
    ): String {
        val option = options.firstOrNull { it.id == optionId } ?: return "未分类"
        val parent = option.parentId?.let { parentId ->
            options.firstOrNull { it.id == parentId }
        }
        return if (parent != null) {
            "${parent.name}$separator${option.name}"
        } else {
            option.name
        }
    }

    /**
     * 仓库层写入人物取值前的校验：选项必须存在，且属于该字段。
     * 子选项属于其字段，是合法值（阶段 7 第 3 项）。
     */
    fun isValidValue(
        fieldId: String,
        optionId: String,
        options: List<FieldOption>,
    ): Boolean {
        val option = options.firstOrNull { it.id == optionId } ?: return false
        return option.fieldId == fieldId
    }

    /**
     * R4：删除选项的影响计划。
     * - 删除子选项：相关人物退回其父选项。
     * - 删除父选项：子选项一并删除，相关人物变为「未分类」。
     */
    fun deletionPlan(
        option: FieldOption,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): OptionDeletionPlan {
        val removedIds = linkedSetOf(option.id)
        // 父选项被删时，子选项一并删除
        if (option.parentId == null) {
            removedIds += childIds(option.id, options)
        }
        val fallbackId = option.parentId ?: unclassifiedOf(option.fieldId, options)?.id

        val reassignments = mutableListOf<PersonFieldValue>()
        val dropped = mutableListOf<PersonFieldValue>()
        values.forEach { value ->
            if (value.optionId in removedIds) {
                if (fallbackId != null) {
                    reassignments += value.copy(optionId = fallbackId)
                } else {
                    dropped += value
                }
            }
        }
        return OptionDeletionPlan(
            removedOptionIds = removedIds.toList(),
            reassignments = reassignments,
            droppedValues = dropped,
        )
    }
}
