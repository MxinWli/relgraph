package com.diy.relgraph.domain

/**
 * 图谱配色（开发说明 9.2）。放在 domain 而不是 Theme，是因为 R7/R8 的取色规则必须
 * 能被纯 Kotlin 单元测试覆盖；界面层的颜色 token 仍集中在 ui/theme/Theme.kt。
 */
object ColorPalette {
    /** 默认灰：R7 的最终兜底，也是「未分类」选项的颜色。 */
    const val DEFAULT_GRAY = "#9A958A"

    /** 元素色（7 个）。 */
    val ELEMENT = listOf(
        "#C9A04A", // 岩
        "#D9694F", // 火
        "#7DB9D3", // 冰
        "#5DB89C", // 风
        "#9B7FD1", // 雷
        "#8DB360", // 草
        "#5A8FD6", // 水
    )

    /** 备用色（4 个）。 */
    val SPARE = listOf(
        "#D88AA6", // 粉
        "#4FA8B0", // 青
        "#A88467", // 棕
        "#8C9AAE", // 灰蓝
    )

    /** 新建选项时按顺序自动取用的 11 个颜色。 */
    val PRESETS: List<String> = ELEMENT + SPARE
}
