package com.diy.relgraph.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 图谱中的一个人物。x / y 是画布世界坐标，单位与 dp 一致。 */
@Entity(
    tableName = "person",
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
data class Person(
    @PrimaryKey val id: String,
    val graphId: String,
    val name: String,
    val avatarPath: String? = null,
    val fullImagePath: String? = null,
    val note: String = "",
    val colorOverride: String? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val startIndex: Int? = null,
    val endIndex: Int? = null,
)

/**
 * 人物在某个字段上的取值。主键是三元联合（为多选预留），
 * 但 v1 仓库层保证每人物每字段只有一条。
 */
@Entity(
    tableName = "person_field_value",
    primaryKeys = ["personId", "fieldId", "optionId"],
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Field::class,
            parentColumns = ["id"],
            childColumns = ["fieldId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("fieldId"), Index("optionId")],
)
data class PersonFieldValue(
    val personId: String,
    val fieldId: String,
    val optionId: String,
)

/** 只属于某个人物的自定义字段。 */
@Entity(
    tableName = "person_custom_field",
    foreignKeys = [
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("personId")],
)
data class PersonCustomField(
    @PrimaryKey val id: String,
    val personId: String,
    /** key 是 SQL 关键字，列名用 field_key。 */
    @ColumnInfo(name = "field_key") val key: String,
    val value: String,
    val sortOrder: Int,
)
