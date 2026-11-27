package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.PersonFieldValue

/**
 * 筛选规则（R13）：同一字段内是「或」且父选项包含其子选项；不同字段之间是「且」。
 */
data class GraphFilter(
    val selected: Map<String, Set<String>> = emptyMap(),
) {
    fun isEmpty(): Boolean = selected.values.all { it.isEmpty() }

    fun selectedOf(fieldId: String): Set<String> = selected[fieldId].orEmpty()

    fun isFieldActive(fieldId: String): Boolean = selectedOf(fieldId).isNotEmpty()

    fun withField(fieldId: String, optionIds: Set<String>): GraphFilter {
        val next = selected.toMutableMap()
        if (optionIds.isEmpty()) next.remove(fieldId) else next[fieldId] = optionIds
        return copy(selected = next)
    }

    fun toggle(fieldId: String, optionId: String): GraphFilter =
        withField(fieldId, selectedOf(fieldId).toggle(optionId))

    fun clearField(fieldId: String): GraphFilter = withField(fieldId, emptySet())

    fun clear(): GraphFilter = GraphFilter()

    companion object {
        val EMPTY = GraphFilter()
    }
}

private fun Set<String>.toggle(id: String): Set<String> =
    if (contains(id)) this - id else this + id

object FilterRules {

    /** 把选中的选项展开为「自身 + 所有子选项」。 */
    fun expandSelection(selectedIds: Set<String>, options: List<FieldOption>): Set<String> {
        if (selectedIds.isEmpty()) return emptySet()
        val result = selectedIds.toMutableSet()
        selectedIds.forEach { parentId ->
            options.filter { it.parentId == parentId }.forEach { child -> result += child.id }
        }
        return result
    }

    /**
     * 一个人物是否匹配整个筛选条件。
     * 未参与筛选的字段不影响结果；没有任何筛选时全部匹配。
     */
    fun matches(
        personId: String,
        filter: GraphFilter,
        values: List<PersonFieldValue>,
        options: List<FieldOption>,
    ): Boolean {
        if (filter.isEmpty()) return true
        return filter.selected.all { (fieldId, selectedIds) ->
            if (selectedIds.isEmpty()) {
                true
            } else {
                val expanded = expandSelection(selectedIds, options)
                val personOptionIds = values
                    .filter { it.personId == personId && it.fieldId == fieldId }
                    .map { it.optionId }
                personOptionIds.any { it in expanded }
            }
        }
    }

    /** 需要淡化的（不匹配的）人物。 */
    fun dimmedPersonIds(
        personIds: List<String>,
        filter: GraphFilter,
        values: List<PersonFieldValue>,
        options: List<FieldOption>,
    ): Set<String> = if (filter.isEmpty()) {
        emptySet()
    } else {
        personIds.filterNot { matches(it, filter, values, options) }.toSet()
    }
}
