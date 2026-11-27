package com.diy.relgraph.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorRulesTest {

    private val options = Fixtures.countryField() +
        Fixtures.option("c_none_color", "country", name = "无颜色", sortOrder = 3) +
        Fixtures.option("c_none_color_child", "country", parentId = "c_none_color", name = "子无颜色")

    @Test
    fun `R7 个人覆盖优先于选项颜色`() {
        val person = Fixtures.person("p1", colorOverride = "#123456")
        val values = listOf(Fixtures.value("p1", "country", "c_li"))

        assertEquals("#123456", ColorRules.ringColor(person, "country", options, values))
        assertEquals(ColorSource.OVERRIDE, ColorRules.colorSource(person, "country", options, values))
    }

    @Test
    fun `R7 没有个人覆盖时取所选选项的颜色`() {
        val person = Fixtures.person("p1")
        val values = listOf(Fixtures.value("p1", "country", "c_li"))

        assertEquals("#C9A04A", ColorRules.ringColor(person, "country", options, values))
        assertEquals(ColorSource.OPTION, ColorRules.colorSource(person, "country", options, values))
    }

    @Test
    fun `R7 子选项没有颜色时取父选项颜色`() {
        val person = Fixtures.person("p1")
        val values = listOf(Fixtures.value("p1", "country", "c_li_port"))

        assertEquals("#C9A04A", ColorRules.ringColor(person, "country", options, values))
        assertEquals(ColorSource.PARENT, ColorRules.colorSource(person, "country", options, values))
    }

    @Test
    fun `R7 父子都没有颜色或未分类或没有边缘色字段时用默认灰`() {
        val noColorPerson = Fixtures.person("p1")
        assertEquals(
            ColorPalette.DEFAULT_GRAY,
            ColorRules.ringColor(
                noColorPerson,
                "country",
                options,
                listOf(Fixtures.value("p1", "country", "c_none_color_child")),
            ),
        )
        assertEquals(
            ColorPalette.DEFAULT_GRAY,
            ColorRules.ringColor(
                Fixtures.person("p2"),
                "country",
                options,
                listOf(Fixtures.value("p2", "country", "c_un")),
            ),
        )
        assertEquals(
            ColorPalette.DEFAULT_GRAY,
            ColorRules.ringColor(Fixtures.person("p3"), null, options, emptyList()),
        )
        assertEquals(
            ColorSource.DEFAULT,
            ColorRules.colorSource(Fixtures.person("p3"), null, options, emptyList()),
        )
    }

    @Test
    fun `R7 非法颜色值被忽略`() {
        val person = Fixtures.person("p1", colorOverride = "not-a-color")
        val values = listOf(Fixtures.value("p1", "country", "c_li"))

        assertEquals("#C9A04A", ColorRules.ringColor(person, "country", options, values))
    }

    @Test
    fun `R8 角标取选项图标，子选项没有则取父选项`() {
        val withIcon = options.map { option ->
            when (option.id) {
                "c_li" -> option.copy(iconPath = "images/li.png")
                "c_li_port" -> option.copy(iconPath = "images/port.png")
                else -> option
            }
        }
        val values = listOf(Fixtures.value("p1", "country", "c_li_port"))
        assertEquals("images/port.png", ColorRules.badgeIcon("p1", "country", withIcon, values))

        val onlyParentIcon = withIcon.map { if (it.id == "c_li_port") it.copy(iconPath = null) else it }
        assertEquals("images/li.png", ColorRules.badgeIcon("p1", "country", onlyParentIcon, values))

        assertNull(ColorRules.badgeIcon("p1", null, withIcon, values))
        assertNull(ColorRules.badgeIcon("p2", "country", withIcon, emptyList()))
    }

    @Test
    fun `新建选项自动取下一个未用预设色`() {
        assertEquals("#C9A04A", ColorRules.nextOptionColor(emptyList()))
        assertEquals("#7DB9D3", ColorRules.nextOptionColor(listOf("#C9A04A", "#D9694F")))
        assertEquals("#C9A04A", ColorRules.nextOptionColor(ColorPalette.PRESETS))
        // 大小写与非法值不影响判断
        assertEquals("#D9694F", ColorRules.nextOptionColor(listOf("#c9a04a", "oops")))
    }

    @Test
    fun `首字颜色按环色明度自动选择`() {
        assertFalse(ColorRules.prefersDarkText("#1F1E1B"))
        assertTrue(ColorRules.prefersDarkText("#F5F3EE"))
        // 岩色偏中性、亮度约 0.38，深色文字对比度更高
        assertFalse(ColorRules.prefersDarkText("#C9A04A"))
        assertFalse(ColorRules.prefersDarkText("#5A8FD6"))
    }

    @Test
    fun `十六进制颜色解析与规范化`() {
        assertEquals("#ABC123", ColorRules.normalizeHex("#abc123"))
        assertEquals("#112233", ColorRules.normalizeHex("#80112233"))
        assertNull(ColorRules.normalizeHex("red"))
        assertNull(ColorRules.normalizeHex("#12345"))
        assertNull(ColorRules.normalizeHex(null))

        assertEquals("#C9A04A", ColorRules.hexOf(ColorRules.argb("#C9A04A")))
        assertTrue(ColorRules.isPreset("#c9a04a"))
        assertFalse(ColorRules.isPreset("#123456"))
    }
}
