package com.diy.relgraph.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 字段的功能。EDGE_COLOR / CLUSTER / BADGE 全局各最多一个，NONE 不限。 */
enum class FieldRole {
    NONE,
    EDGE_COLOR,
    CLUSTER,
    BADGE,
}

/** 用户自定义的分类字段。 */
@Entity(
    tableName = "field",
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
data class Field(
    @PrimaryKey val id: String,
    val graphId: String,
    val name: String,
    val role: FieldRole,
    val sortOrder: Int,
    /** 预留：多选。v1 恒为 false，界面不提供。 */
    val multiSelect: Boolean = false,
)

/**
 * 字段的选项。最多两层：parentId 为空是父选项，不为空是子选项。
 * isUnclassified = true 的选项是字段自带的「未分类」，不可删改。
 */
@Entity(
    tableName = "field_option",
    foreignKeys = [
        ForeignKey(
            entity = Field::class,
            parentColumns = ["id"],
            childColumns = ["fieldId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("fieldId")],
)
data class FieldOption(
    @PrimaryKey val id: String,
    val fieldId: String,
    val parentId: String? = null,
    val name: String,
    val color: String? = null,
    val iconPath: String? = null,
    val sortOrder: Int,
    val isUnclassified: Boolean = false,
)
