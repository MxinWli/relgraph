package com.diy.relgraph.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.ui.theme.RelTheme

/** 选择某个字段的取值：父选项可整体选中，也可继续选子选项。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionPickerSheet(
    fieldName: String,
    parents: List<FieldOption>,
    childrenOf: (String) -> List<FieldOption>,
    selectedOptionId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = "选择「$fieldName」",
            style = RelTheme.typography.titleMedium,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            parents.forEach { parent ->
                val selected = parent.id == selectedOptionId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable { onSelect(parent.id) }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OptionColorDot(parent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = parent.name,
                        style = RelTheme.typography.bodyLarge,
                        color = if (selected) colors.accent else colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.accent)
                    }
                }
                val children = childrenOf(parent.id)
                if (children.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        children.forEach { child ->
                            RelChip(
                                text = child.name,
                                selected = child.id == selectedOptionId,
                                onClick = { onSelect(child.id) },
                                leading = {
                                    OptionColorDot(child, size = 8.dp)
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        RelTextButton(text = "取消", onClick = onDismiss)
    }
}

@Composable
fun OptionColorDot(option: FieldOption, size: androidx.compose.ui.unit.Dp = 10.dp) {
    val hex = ColorRules.normalizeHex(option.color)
    val dotColor = when {
        option.isUnclassified -> Color(ColorRules.argb(ColorPalette.DEFAULT_GRAY))
        hex != null -> Color(ColorRules.argb(hex))
        else -> RelTheme.colors.textTertiary
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(dotColor),
    )
}

/** 时间点起止范围选择（人物 / 连线共用）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeRangeDialog(
    title: String,
    labels: List<String>,
    startIndex: Int?,
    endIndex: Int?,
    onConfirm: (Int?, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var start by remember { mutableStateOf(startIndex) }
    var end by remember { mutableStateOf(endIndex) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            color = colors.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(title, style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(16.dp))
                RelSectionLabel("出现")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelChip(
                        text = "不限",
                        selected = start == null,
                        onClick = { start = null },
                    )
                    labels.forEachIndexed { index, label ->
                        RelChip(
                            text = label,
                            selected = start == index,
                            onClick = {
                                start = index
                                val currentEnd = end
                                if (currentEnd != null && currentEnd < index) end = index
                            },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                RelSectionLabel("消失")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelChip(
                        text = "不限",
                        selected = end == null,
                        onClick = { end = null },
                    )
                    labels.forEachIndexed { index, label ->
                        val currentStart = start
                        RelChip(
                            text = label,
                            selected = end == index,
                            onClick = {
                                end = if (currentStart != null && index < currentStart) currentStart else index
                            },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "起止都包含；起止相同表示只在该时间点出现。",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "确定",
                        onClick = { onConfirm(start, end) },
                    )
                }
            }
        }
    }
}
