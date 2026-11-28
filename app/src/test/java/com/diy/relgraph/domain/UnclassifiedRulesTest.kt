package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.FieldRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnclassifiedRulesTest {

    private val country = Fixtures.field("country", name = "国家", role = FieldRole.CLUSTER)
    private val element = Fixtures.field("element", name = "元素", role = FieldRole.EDGE_COLOR, sortOrder = 1)
    private val fields = listOf(country, element)
    private val options = Fixtures.countryField() +
        Fixtures.option("e_un", "element", name = "未分类", isUnclassified = true) +
        Fixtures.option("e_fire", "element", name = "火", color = "#D9694F")

    @Test
    fun `R2 新建人物时每个字段的值默认是该字段的未分类`() {
        val values = UnclassifiedRules.defaultValues("p1", fields, options)

        assertEquals(2, values.size)
        assertEquals("c_un", values.first { it.fieldId == "country" }.optionId)
        assertEquals("e_un", values.first { it.fieldId == "element" }.optionId)
        assertTrue(UnclassifiedRules.hasWarning("p1", fields, options, values))
    }

    @Test
    fun `R3 新增字段后已有人物自动获得未分类值`() {
        val values = UnclassifiedRules.valuesForNewField(
            field = element,
            unclassified = options.first { it.id == "e_un" },
            personIds = listOf("p1", "p2"),
        )

        assertEquals(2, values.size)
        assertTrue(values.all { it.fieldId == "element" && it.optionId == "e_un" })
    }

    @Test
    fun `R5 R6 选了子选项不算未分类，只有父选项也不算未分类`() {
        val child = listOf(Fixtures.value("p1", "country", "c_li_port"))
        assertFalse(UnclassifiedRules.isUnclassifiedValue("p1", "country", options, child))

        val parentOnly = listOf(Fixtures.value("p1", "country", "c_li"))
        assertFalse(UnclassifiedRules.isUnclassifiedValue("p1", "country", options, parentOnly))
    }

    @Test
    fun `R6 任一字段未分类即警告，待处理清单列出对应字段`() {
        val p1 = Fixtures.person("p1")
        val p2 = Fixtures.person("p2")
        val values = listOf(
            Fixtures.value("p1", "country", "c_li"),
            Fixtures.value("p1", "element", "e_un"),
            Fixtures.value("p2", "country", "c_md"),
            Fixtures.value("p2", "element", "e_fire"),
        )

        assertTrue(UnclassifiedRules.hasWarning("p1", fields, options, values))
        assertFalse(UnclassifiedRules.hasWarning("p2", fields, options, values))
        assertEquals(listOf("element"), UnclassifiedRules.warningFieldIds("p1", fields, options, values))

        val pending = UnclassifiedRules.pendingItems(listOf(p1, p2), fields, options, values)
        assertEquals(1, pending.size)
        assertEquals("p1", pending.first().personId)
        assertEquals(listOf("element"), pending.first().fieldIds)
    }

    @Test
    fun `R4 删除子选项时人物退回父选项`() {
        val child = options.first { it.id == "c_li_port" }
        val values = listOf(Fixtures.value("p1", "country", "c_li_port"))

        val plan = UnclassifiedRules.deletionPlan(child, options, values)

        assertEquals(listOf("c_li_port"), plan.removedOptionIds)
        assertEquals(1, plan.reassignments.size)
        assertEquals("c_li", plan.reassignments.first().optionId)
        assertTrue(plan.droppedValues.isEmpty())
    }

    @Test
    fun `R4 删除父选项时子选项一并删除相关人物变为未分类`() {
        val parent = options.first { it.id == "c_li" }
        val values = listOf(
            Fixtures.value("p1", "country", "c_li"),
            Fixtures.value("p2", "country", "c_li_port"),
            Fixtures.value("p3", "country", "c_md"),
        )

        val plan = UnclassifiedRules.deletionPlan(parent, options, values)

        assertEquals(setOf("c_li", "c_li_port", "c_li_inn"), plan.removedOptionIds.toSet())
        assertEquals(2, plan.reassignments.size)
        assertTrue(plan.reassignments.all { it.optionId == "c_un" })
        assertTrue(plan.reassignments.none { it.personId == "p3" })
    }

    @Test
    fun `R5 选项祖先链与归属判断`() {
        assertEquals(setOf("c_li_port", "c_li"), UnclassifiedRules.optionWithAncestors("c_li_port", options))
        assertTrue(UnclassifiedRules.belongsTo("c_li_port", "c_li", options))
        assertFalse(UnclassifiedRules.belongsTo("c_md", "c_li", options))
    }

    @Test
    fun `选项树最多两层：只有父选项能加子选项`() {
        val parent = options.first { it.id == "c_li" }
        val child = options.first { it.id == "c_li_port" }
        val unclassified = options.first { it.id == "c_un" }

        assertTrue(UnclassifiedRules.canAddChild(parent))
        assertFalse(UnclassifiedRules.canAddChild(child))
        assertFalse(UnclassifiedRules.canAddChild(unclassified))
    }

    @Test
    fun `子选项列表只包含直接子级`() {
        assertEquals(setOf("c_li_port", "c_li_inn"), UnclassifiedRules.childIds("c_li", options).toSet())
        assertTrue(UnclassifiedRules.childIds("c_md", options).isEmpty())
    }

    @Test
    fun `缺失取值按未分类处理`() {
        assertTrue(UnclassifiedRules.isUnclassifiedValue("p9", "country", options, emptyList()))
        assertNull(UnclassifiedRules.unclassifiedOf("unknown", options))
    }

    @Test
    fun `子选项展示为父级路径`() {
        assertEquals("璃月 › 璃月港", UnclassifiedRules.optionPath("c_li_port", options))
        assertEquals("璃月", UnclassifiedRules.optionPath("c_li", options))
        assertEquals("未分类", UnclassifiedRules.optionPath("c_un", options))
        assertEquals("未分类", UnclassifiedRules.optionPath("missing", options))
        assertEquals("未分类", UnclassifiedRules.optionPath(null, options))
    }

    @Test
    fun `取值校验只接受该字段的合法选项`() {
        assertTrue(UnclassifiedRules.isValidValue("country", "c_li_port", options))
        assertTrue(UnclassifiedRules.isValidValue("country", "c_un", options))
        assertFalse(UnclassifiedRules.isValidValue("country", "e_un", options))
        assertFalse(UnclassifiedRules.isValidValue("country", "missing", options))
        assertFalse(UnclassifiedRules.isValidValue("element", "c_li", options))
    }
}
