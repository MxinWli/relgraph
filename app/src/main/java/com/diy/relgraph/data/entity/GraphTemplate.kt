package com.diy.relgraph.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 自定义模板：保存一份图谱 zip（graph.json + images）的快照。
 * 用 zip 而不是只存关系数据，导入时可以直接复用 ImportExport，图片也完整。
 */
@Entity(tableName = "graph_template")
data class GraphTemplate(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val zip: ByteArray,
)
