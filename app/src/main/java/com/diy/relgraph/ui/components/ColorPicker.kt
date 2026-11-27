package com.diy.relgraph.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.util.HsvColor

/**
 * 公共颜色选择器（9.2）：11 个预设色 + 最近使用 + 自定义（色相 / 明暗，饱和度固定 55%）。
 * 选项设色与人物改色共用。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerSheet(
    title: String,
    initialColor: String?,
    recentColors: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    allowReset: Boolean = false,
    onReset: () -> Unit = {},
) {
    val colors = RelTheme.colors
    val start = ColorRules.normalizeHex(initialColor) ?: ColorPalette.DEFAULT_GRAY
    var selected by remember { mutableStateOf(start) }
    var hexInput by remember { mutableStateOf(start) }
    val startHsv = remember { HsvColor.fromHex(start) }
    var hue by remember { mutableFloatStateOf(startHsv.first) }
    var brightness by remember { mutableFloatStateOf(startHsv.third.coerceAtLeast(0.15f)) }
    var customOpen by remember { mutableStateOf(!ColorRules.isPreset(start)) }

    fun applyCustom(newHue: Float, newBrightness: Float) {
        hue = newHue
        brightness = newBrightness
        val hex = HsvColor.toHex(newHue, 0.55f, newBrightness)
        selected = hex
        hexInput = hex
    }

    RelBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(ColorRules.argb(selected))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "例",
                        style = RelTheme.typography.titleSmall,
                        color = if (ColorRules.prefersDarkText(selected)) colors.onRingDark else colors.onRingLight,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                    Text(
                        text = if (ColorRules.isPreset(selected)) "预设色" else "自定义色",
                        style = RelTheme.typography.bodySmall,
                        color = colors.textTertiary,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            RelSectionLabel("预设")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorPalette.PRESETS.forEach { hex ->
                    ColorSwatch(
                        hex = hex,
                        selected = selected.equals(hex, ignoreCase = true),
                        onClick = {
                            selected = hex
                            hexInput = hex
                        },
                    )
                }
            }

            if (recentColors.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                RelSectionLabel("最近使用")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    recentColors.take(8).forEach { hex ->
                        ColorSwatch(
                            hex = hex,
                            selected = selected.equals(hex, ignoreCase = true),
                            onClick = {
                                selected = hex
                                hexInput = hex
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            RelTextButton(
                text = if (customOpen) "收起自定义" else "自定义颜色",
                onClick = { customOpen = !customOpen },
            )

            if (customOpen) {
                Spacer(Modifier.height(8.dp))
                RelTextField(
                    value = hexInput,
                    onValueChange = { input ->
                        hexInput = input
                        val normalized = ColorRules.normalizeHex(input)
                        if (normalized != null) {
                            selected = normalized
                            val hsv = HsvColor.fromHex(normalized)
                            hue = hsv.first
                            brightness = hsv.third.coerceAtLeast(0.15f)
                        }
                    },
                    placeholder = "#RRGGBB",
                    singleLine = true,
                )
                if (!ColorRules.isValidHex(hexInput)) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "格式应为 #RRGGBB",
                        style = RelTheme.typography.bodySmall,
                        color = colors.danger,
                    )
                }
                Spacer(Modifier.height(16.dp))
                RelSectionLabel("色相")
                Slider(
                    value = hue,
                    onValueChange = { applyCustom(it, brightness) },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.surfaceAlt,
                    ),
                )
                RelSectionLabel("明暗")
                Slider(
                    value = brightness,
                    onValueChange = { applyCustom(hue, it) },
                    valueRange = 0.05f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.surfaceAlt,
                    ),
                )
                Text(
                    text = "饱和度固定为 55%",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            }

            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (allowReset) {
                    RelDangerButton(text = "恢复默认", onClick = onReset)
                }
                Spacer(Modifier.weight(1f))
                RelTextButton(text = "取消", onClick = onDismiss)
                RelPrimaryButton(
                    text = "保存",
                    onClick = { onConfirm(selected) },
                    enabled = ColorRules.isValidHex(selected),
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(hex: String, selected: Boolean, onClick: () -> Unit) {
    val colors = RelTheme.colors
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(ColorRules.argb(hex)))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.textPrimary else colors.line,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
    )
}
