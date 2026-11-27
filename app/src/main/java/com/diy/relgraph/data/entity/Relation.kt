package com.diy.relgraph.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 连线方向。FORWARD 表示 from → to；BOTH 两端箭头；NONE 无箭头。 */
enum class RelationDirection {
    FORWARD,
    BOTH,
    NONE,
}

/** 两人之间的连线。同一对人物允许多条。 */
@Entity(
    tableName = "relation",
    foreignKeys = [
        ForeignKey(
            entity = Graph::class,
            parentColumns = ["id"],
            childColumns = ["graphId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["fromId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Person::class,
            parentColumns = ["id"],
            childColumns = ["toId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("graphId"), Index("fromId"), Index("toId")],
)
data class Relation(
    @PrimaryKey val id: String,
    val graphId: String,
    val fromId: String,
    val toId: String,
    val label: String,
    val direction: RelationDirection,
    val color: String? = null,
    val dashed: Boolean = false,
    val note: String = "",
    val startIndex: Int? = null,
    val endIndex: Int? = null,
)
