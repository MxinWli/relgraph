package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.data.entity.RelationDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CascadeRulesTest {

    @Test
    fun `R10 删除人物需要级联删除连线、取值、个人字段和图片`() {
        val person = Fixtures.person(
            "p1",
            avatarPath = "images/a.jpg",
            fullImagePath = "images/f.jpg",
        )
        val relations = listOf(
            Fixtures.relation("r1", "p1", "p2"),
            Fixtures.relation("r2", "p3", "p1"),
            Fixtures.relation("r3", "p2", "p3"),
        )
        val values = listOf(
            Fixtures.value("p1", "country", "c_li"),
            Fixtures.value("p2", "country", "c_md"),
        )
        val customFields = listOf(
            Fixtures.customField("cf1", "p1"),
            Fixtures.customField("cf2", "p2"),
        )

        val plan = CascadeRules.planPersonDeletion(person, relations, values, customFields)

        assertEquals(setOf("r1", "r2"), plan.relationIds.toSet())
        assertEquals(1, plan.fieldValueCount)
        assertEquals(listOf("cf1"), plan.customFieldIds)
        assertEquals(listOf("images/a.jpg", "images/f.jpg"), plan.imagePaths)
    }

    @Test
    fun `R14 删除字段需要级联删除选项与取值并清理角标图标`() {
        val field = Fixtures.field("country", name = "国家", role = FieldRole.CLUSTER)
        val options = Fixtures.countryField().map { option ->
            if (option.id == "c_li") option.copy(iconPath = "images/li.png") else option
        }
        val values = listOf(
            Fixtures.value("p1", "country", "c_li"),
            Fixtures.value("p2", "country", "c_li_port"),
            Fixtures.value("p2", "element", "e_fire"),
        )

        val plan = CascadeRules.planFieldDeletion(field, options, values)

        assertEquals(5, plan.optionIds.size)
        assertEquals(2, plan.affectedValueCount)
        assertEquals(listOf("images/li.png"), plan.iconPaths)
    }

    @Test
    fun `R11 同一对人物允许多条连线`() {
        val relations = listOf(
            Fixtures.relation("r1", "a", "b", label = "宿敌", direction = RelationDirection.FORWARD),
            Fixtures.relation("r2", "b", "a", label = "互相嫌弃", direction = RelationDirection.BOTH),
            Fixtures.relation("r3", "a", "c", label = "同僚"),
        )

        assertEquals(2, RelationRules.relationsBetween(relations, "a", "b").size)
        assertEquals(2, RelationRules.relationsBetween(relations, "b", "a").size)
        assertEquals(1, RelationRules.relationsBetween(relations, "a", "c").size)
        assertEquals(2, RelationRules.groupByPair(relations)[RelationRules.pairKey(relations[0])]?.size)
    }

    @Test
    fun `同向多条关系合并，反向关系仍保留`() {
        val relations = listOf(
            Fixtures.relation("r1", "a", "b", label = "宿敌"),
            Fixtures.relation("r2", "a", "b", label = "互相嫌弃"),
            Fixtures.relation("r3", "b", "a", label = "旧友"),
            Fixtures.relation("r4", "a", "c", label = "同僚"),
        )

        val merged = RelationRules.mergeParallel(relations)
        assertEquals(2, merged.size)
        val ab = merged.first { it.representative.id == "r1" }
        assertEquals(3, ab.count)
        assertEquals(RelationDirection.BOTH, ab.direction)
        assertEquals(1, merged.first { it.representative.id == "r4" }.count)
    }
    @Test
    fun `与某人相关的连线包含发出和接收`() {
        val relations = listOf(
            Fixtures.relation("r1", "a", "b"),
            Fixtures.relation("r2", "c", "a"),
            Fixtures.relation("r3", "b", "c"),
        )

        assertEquals(setOf("r1", "r2"), RelationRules.relationsOf(relations, "a").map { it.id }.toSet())
        assertTrue(RelationRules.relationsOf(relations, "nobody").isEmpty())
    }
}
