package com.diy.relgraph.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 内置模板没有数据库行，用 SharedPreferences 记录「已删除」的内置模板 key。
 * 删除只影响新建图谱时的模板列表，不影响已经创建的图谱；可一键恢复。
 */
class TemplateSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("template_settings", Context.MODE_PRIVATE)
    private val _hidden = MutableStateFlow(
        prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet(),
    )
    val hidden: StateFlow<Set<String>> = _hidden.asStateFlow()

    fun hide(templateKey: String) {
        update(_hidden.value + templateKey)
    }

    fun restoreAll() {
        update(emptySet())
    }

    private fun update(value: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN, value).apply()
        _hidden.value = value
    }

    private companion object {
        const val KEY_HIDDEN = "hidden_builtin_templates"
    }
}
