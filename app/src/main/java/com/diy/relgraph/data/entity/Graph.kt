package com.diy.relgraph.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 一张图谱。id 使用 UUID 字符串，便于导入导出时保持引用关系。 */
@Entity(tableName = "graph")
data class Graph(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    /** 所属分类；为空表示「未分类」。 */
    val categoryId: String? = null,
)

/** 图谱分类，只有一层。 */
@Entity(tableName = "graph_category")
data class GraphCategory(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int,
)

/** 有序时间点。图谱可以没有时间点，此时画布不显示时间滑块。 */
@Entity(
    tableName = "time_point",
    foreignKeys = [
        ForeignKey(
            entity = Graph::class,
            parentColumns = ["id"],
            childColumns = ["graphId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("graphId")],
)
data class TimePoint(
    @PrimaryKey val id: String,
    val graphId: String,
    val label: String,
    /** 排序序号；`index` 是 SQL 关键字，列名用 time_index。 */
    @androidx.room.ColumnInfo(name = "time_index") val index: Int,
)
