package com.diy.relgraph.util

import com.diy.relgraph.domain.ColorRules
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** HSV ↔ 十六进制颜色转换，供自定义颜色选择器的色相 / 明暗滑块使用。 */
object HsvColor {

    /** 色相 0..360，饱和度与明度 0..1。 */
    fun toHex(hue: Float, saturation: Float, value: Float): String {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun channel(component: Float) =
            ((component + m) * 255f).roundToInt().coerceIn(0, 255)
        return "#%02X%02X%02X".format(channel(r1), channel(g1), channel(b1))
    }

    /** 返回 (色相, 饱和度, 明度)。 */
    fun fromHex(hex: String): Triple<Float, Float, Float> {
        val argb = ColorRules.argb(hex)
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxValue = max(r, max(g, b))
        val minValue = min(r, min(g, b))
        val delta = maxValue - minValue
        val hue = when {
            delta == 0f -> 0f
            maxValue == r -> 60f * (((g - b) / delta) % 6f)
            maxValue == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val saturation = if (maxValue == 0f) 0f else delta / maxValue
        return Triple(hue, saturation, maxValue)
    }
}
