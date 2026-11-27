package com.diy.relgraph.domain

import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.PersonFieldValue

/**
 * 颜色与角标规则（R7、R8）。
 * 颜色值一律使用 `#RRGGBB` 字符串，解析不依赖 Android，便于单元测试。
 */
object ColorRules {

    private val HEX6 = Regex("^#[0-9a-fA-F]{6}$")
    private val HEX8 = Regex("^#[0-9a-fA-F]{8}$")

    fun isValidHex(value: String?): Boolean =
        value != null && (HEX6.matches(value) || HEX8.matches(value))

    /** 规范化成 #RRGGBB（丢弃 alpha 或补齐），非法返回 null。 */
    fun normalizeHex(value: String?): String? {
        val raw = value?.trim() ?: return null
        return when {
            HEX6.matches(raw) -> raw.uppercase()
            HEX8.matches(raw) -> "#" + raw.substring(3).uppercase()
            else -> null
        }
    }

    private fun validOrNull(value: String?): String? = normalizeHex(value)

    /** 解析为 ARGB Int。 */
    fun argb(hex: String): Int {
        val normalized = normalizeHex(hex) ?: return 0xFF9A958A.toInt()
        val r = normalized.substring(1, 3).toInt(16)
        val g = normalized.substring(3, 5).toInt(16)
        val b = normalized.substring(5, 7).toInt(16)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun hexOf(argb: Int): String {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return "#%02X%02X%02X".format(r, g, b)
    }

    /** WCAG 相对亮度，0（黑）到 1（白）。 */
    fun luminance(hex: String): Double {
        val argb = argb(hex)
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** 环色较亮时用深色文字，否则用白色，保证节点首字可读。 */
    fun prefersDarkText(hex: String): Boolean = luminance(hex) > 0.5

    /** 该颜色是否属于 11 个预设。 */
    fun isPreset(hex: String?): Boolean {
        val normalized = normalizeHex(hex) ?: return false
        return ColorPalette.PRESETS.any { it.equals(normalized, ignoreCase = true) }
    }

    /**
     * 新建选项时自动取「这 11 个色里下一个未被同字段使用的颜色」；
     * 若全部用过，则从头循环（保证有颜色可用）。
     */
    fun nextOptionColor(usedColors: Collection<String?>): String {
        val used = usedColors.filterNotNull().mapNotNull { normalizeHex(it) }.toSet()
        return ColorPalette.PRESETS.firstOrNull { it !in used }
            ?: ColorPalette.PRESETS[used.size % ColorPalette.PRESETS.size]
    }

    /** 人物在某字段上选择的选项。 */
    fun selectedOption(
        personId: String,
        fieldId: String,
        values: List<PersonFieldValue>,
        options: List<FieldOption>,
    ): FieldOption? {
        val value = values.firstOrNull { it.personId == personId && it.fieldId == fieldId }
            ?: return null
        return options.firstOrNull { it.id == value.optionId }
    }

    /** 子选项没颜色时取父选项颜色，父选项也没有则 null。 */
    fun effectiveOptionColor(option: FieldOption?, options: List<FieldOption>): String? {
        if (option == null) return null
        validOrNull(option.color)?.let { return it }
        val parentId = option.parentId ?: return null
        val parent = options.firstOrNull { it.id == parentId } ?: return null
        return validOrNull(parent.color)
    }

    /**
     * R7：边缘色。个人覆盖优先，其次 EDGE_COLOR 字段所选选项的颜色（含父选项），
     * 最后默认灰。
     */
    fun ringColor(
        person: Person,
        edgeColorFieldId: String?,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): String {
        validOrNull(person.colorOverride)?.let { return it }
        if (edgeColorFieldId == null) return ColorPalette.DEFAULT_GRAY
        val option = selectedOption(person.id, edgeColorFieldId, values, options)
        return effectiveOptionColor(option, options) ?: ColorPalette.DEFAULT_GRAY
    }

    /** 当前生效颜色的来源，供编辑页显示「个人设置 / 选项颜色 / 父选项颜色 / 默认」。 */
    fun colorSource(
        person: Person,
        edgeColorFieldId: String?,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): ColorSource {
        if (validOrNull(person.colorOverride) != null) return ColorSource.OVERRIDE
        if (edgeColorFieldId == null) return ColorSource.DEFAULT
        val option = selectedOption(person.id, edgeColorFieldId, values, options)
            ?: return ColorSource.DEFAULT
        if (validOrNull(option.color) != null) return ColorSource.OPTION
        val parentColor = option.parentId
            ?.let { parentId -> options.firstOrNull { it.id == parentId } }
            ?.let { validOrNull(it.color) }
        return if (parentColor != null) ColorSource.PARENT else ColorSource.DEFAULT
    }

    /** R8：角标取 BADGE 字段所选选项的 iconPath，子选项没有则取父选项。 */
    fun badgeIcon(
        personId: String,
        badgeFieldId: String?,
        options: List<FieldOption>,
        values: List<PersonFieldValue>,
    ): String? {
        if (badgeFieldId == null) return null
        val option = selectedOption(personId, badgeFieldId, values, options) ?: return null
        option.iconPath?.takeIf { it.isNotBlank() }?.let { return it }
        val parentId = option.parentId ?: return null
        return options.firstOrNull { it.id == parentId }?.iconPath?.takeIf { it.isNotBlank() }
    }
}
