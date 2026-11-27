package com.diy.relgraph.util

import android.content.Context

/**
 * 每个图谱「最近使用的自定义颜色」（最多 8 个）。
 * 这是纯展示偏好，不进数据库，避免为它破坏已冻结的数据模型。
 */
class RecentColorsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("recent_colors", Context.MODE_PRIVATE)

    fun recent(graphId: String): List<String> =
        prefs.getString(key(graphId), null)
            ?.split(',')
            ?.filter { it.isNotBlank() }
            ?.take(8)
            ?: emptyList()

    fun add(graphId: String, color: String) {
        val normalized = color.trim().uppercase()
        if (!normalized.startsWith("#")) return
        val next = (listOf(normalized) + recent(graphId))
            .distinct()
            .take(8)
        prefs.edit().putString(key(graphId), next.joinToString(",")).apply()
    }

    private fun key(graphId: String) = "graph_$graphId"
}
