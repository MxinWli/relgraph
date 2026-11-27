package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonCustomField
import com.diy.relgraph.data.entity.PersonFieldValue
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection

/** 单元测试共用的构造器。 */
object Fixtures {

    fun graph(id: String = "g1", name: String = "图谱") =
        com.diy.relgraph.data.entity.Graph(id = id, name = name, createdAt = 0L)

    fun field(
        id: String,
        graphId: String = "g1",
        name: String = id,
        role: FieldRole = FieldRole.NONE,
        sortOrder: Int = 0,
    ) = Field(
        id = id,
        graphId = graphId,
        name = name,
        role = role,
        sortOrder = sortOrder,
    )

    fun option(
        id: String,
        fieldId: String,
        parentId: String? = null,
        name: String = id,
        color: String? = null,
        iconPath: String? = null,
        sortOrder: Int = 0,
        isUnclassified: Boolean = false,
    ) = FieldOption(
        id = id,
        fieldId = fieldId,
        parentId = parentId,
        name = name,
        color = color,
        iconPath = iconPath,
        sortOrder = sortOrder,
        isUnclassified = isUnclassified,
    )

    fun person(
        id: String,
        graphId: String = "g1",
        name: String = id,
        colorOverride: String? = null,
        startIndex: Int? = null,
        endIndex: Int? = null,
        avatarPath: String? = null,
        fullImagePath: String? = null,
    ) = Person(
        id = id,
        graphId = graphId,
        name = name,
        avatarPath = avatarPath,
        fullImagePath = fullImagePath,
        colorOverride = colorOverride,
        startIndex = startIndex,
        endIndex = endIndex,
    )

    fun value(personId: String, fieldId: String, optionId: String) =
        PersonFieldValue(personId = personId, fieldId = fieldId, optionId = optionId)

    fun relation(
        id: String,
        fromId: String,
        toId: String,
        label: String = "",
        direction: RelationDirection = RelationDirection.FORWARD,
        startIndex: Int? = null,
        endIndex: Int? = null,
        graphId: String = "g1",
    ) = Relation(
        id = id,
        graphId = graphId,
        fromId = fromId,
        toId = toId,
        label = label,
        direction = direction,
        startIndex = startIndex,
        endIndex = endIndex,
    )

    fun customField(id: String, personId: String) = PersonCustomField(
        id = id,
        personId = personId,
        key = "称号",
        value = "客卿",
        sortOrder = 0,
    )

    /** 一个典型的两级字段：国家（聚拢）→ 璃月 → 璃月港。 */
    fun countryField(): List<FieldOption> = listOf(
        option("c_un", "country", name = "未分类", isUnclassified = true, sortOrder = 0),
        option("c_li", "country", name = "璃月", color = "#C9A04A", sortOrder = 1),
        option("c_md", "country", name = "蒙德", color = "#5DB89C", sortOrder = 2),
        option("c_li_port", "country", parentId = "c_li", name = "璃月港", sortOrder = 0),
        option("c_li_inn", "country", parentId = "c_li", name = "往生堂", sortOrder = 1),
    )
}
