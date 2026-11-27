package com.diy.relgraph.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterRulesTest {

    private val options = Fixtures.countryField()
    private val values = listOf(
        Fixtures.value("p_li", "country", "c_li"),
        Fixtures.value("p_port", "country", "c_li_port"),
        Fixtures.value("p_md", "country", "c_md"),
        Fixtures.value("p_un", "country", "c_un"),
    )

    @Test
    fun `R13 没有筛选时全部匹配`() {
        assertTrue(FilterRules.matches("p_md", GraphFilter.EMPTY, values, options))
        assertTrue(FilterRules.dimmedPersonIds(values.map { it.personId }, GraphFilter.EMPTY, values, options).isEmpty())
    }

    @Test
    fun `R13 R5 选中父选项包含其所有子选项`() {
        val filter = GraphFilter.EMPTY.toggle("country", "c_li")

        assertTrue(FilterRules.matches("p_li", filter, values, options))
        assertTrue(FilterRules.matches("p_port", filter, values, options))
        assertFalse(FilterRules.matches("p_md", filter, values, options))
        assertFalse(FilterRules.matches("p_un", filter, values, options))
    }

    @Test
    fun `R13 选中子选项不包含父选项的值`() {
        val filter = GraphFilter.EMPTY.toggle("country", "c_li_port")

        assertTrue(FilterRules.matches("p_port", filter, values, options))
        assertFalse(FilterRules.matches("p_li", filter, values, options))
    }

    @Test
    fun `R13 同一字段内是或`() {
        val filter = GraphFilter.EMPTY
            .toggle("country", "c_li")
            .toggle("country", "c_md")

        assertTrue(FilterRules.matches("p_li", filter, values, options))
        assertTrue(FilterRules.matches("p_md", filter, values, options))
        assertFalse(FilterRules.matches("p_un", filter, values, options))
    }

    @Test
    fun `R13 不同字段之间是且`() {
        val element = Fixtures.field("element", name = "元素")
        val elementOptions = listOf(
            Fixtures.option("e_un", "element", isUnclassified = true),
            Fixtures.option("e_fire", "element", name = "火"),
        )
        val allOptions = options + elementOptions
        val allValues = values + listOf(
            Fixtures.value("p_li", "element", "e_fire"),
            Fixtures.value("p_port", "element", "e_un"),
        )
        val filter = GraphFilter.EMPTY
            .toggle("country", "c_li")
            .toggle("element", "e_fire")

        assertTrue(FilterRules.matches("p_li", filter, allValues, allOptions))
        assertFalse(FilterRules.matches("p_port", filter, allValues, allOptions))
        assertFalse(FilterRules.matches("p_md", filter, allValues, allOptions))
    }

    @Test
    fun `R13 未参与筛选的字段不影响结果`() {
        val filter = GraphFilter.EMPTY.toggle("country", "c_li")
        val extraValues = values + Fixtures.value("p_li", "element", "e_un")

        assertTrue(FilterRules.matches("p_li", filter, extraValues, options))
    }

    @Test
    fun `R13 不匹配的节点被标记为淡化`() {
        val filter = GraphFilter.EMPTY.toggle("country", "c_li")
        val dimmed = FilterRules.dimmedPersonIds(
            personIds = listOf("p_li", "p_port", "p_md", "p_un"),
            filter = filter,
            values = values,
            options = options,
        )

        assertEquals(setOf("p_md", "p_un"), dimmed)
    }

    @Test
    fun `筛选状态可以清除单个字段或整体`() {
        val filter = GraphFilter.EMPTY
            .toggle("country", "c_li")
            .toggle("element", "e_fire")

        assertTrue(filter.clearField("country").selectedOf("country").isEmpty())
        assertTrue(filter.clear().isEmpty())
        assertFalse(filter.isEmpty())
    }
}
