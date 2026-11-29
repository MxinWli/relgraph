package com.diy.relgraph.ui.relation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.ui.components.ColorDot
import com.diy.relgraph.ui.components.ColorPickerSheet
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelDivider
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.components.TimeRangeDialog
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelationEditScreen(
    graphId: String,
    relationId: String,
    fromId: String,
    toId: String,
    onBack: () -> Unit,
) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: RelationEditViewModel = viewModel(
        key = "$graphId/$relationId/$fromId/$toId",
        factory = RelationEditViewModel.factory(container, graphId, relationId, fromId, toId),
    )
    val data by viewModel.data.collectAsStateWithLifecycle()
    val colors = RelTheme.colors

    var showColorPicker by remember { mutableStateOf(false) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    val fromName = data.person(viewModel.fromId)?.name ?: "?"
    val toName = data.person(viewModel.toId)?.name ?: "?"

    RelScreen(
        title = if (viewModel.isNew) "添加连线" else "编辑连线",
        onBack = onBack,
        actions = {
            TextButton(onClick = { viewModel.save(onBack) }) {
                Text("保存", style = RelTheme.typography.labelLarge, color = colors.accent)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                RelSectionLabel("连线对象")
                Text(
                    text = "$fromName → $toName",
                    style = RelTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
            }

            Column {
                RelSectionLabel("关系名称")
                RelTextField(
                    value = viewModel.label,
                    onValueChange = { viewModel.label = it },
                    placeholder = "例如：雇主、契约、宿敌",
                )
                if (viewModel.usedLabels.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "本图谱已用过",
                        style = RelTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        viewModel.usedLabels.forEach { used ->
                            com.diy.relgraph.ui.components.RelChip(
                                text = used,
                                onClick = { viewModel.label = used },
                            )
                        }
                    }
                }
            }

            Column {
                RelSectionLabel("箭头方向")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectionOption("$fromName → $toName", DirectionChoice.FORWARD, viewModel, fromName, toName)
                    DirectionOption("$toName → $fromName", DirectionChoice.REVERSED, viewModel, fromName, toName)
                    DirectionOption("双向", DirectionChoice.BOTH, viewModel, fromName, toName)
                    DirectionOption("无箭头", DirectionChoice.NONE, viewModel, fromName, toName)
                }
            }

            if (data.timePoints.isNotEmpty()) {
                Column {
                    RelSectionLabel("起止时间点")
                    val start = viewModel.startIndex?.let { data.timePoints.getOrNull(it)?.label } ?: "不限"
                    val end = viewModel.endIndex?.let { data.timePoints.getOrNull(it)?.label } ?: "不限"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTimeDialog = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$start 至 $end",
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text("修改", style = RelTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            }

            Column {
                RelSectionLabel("颜色")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showColorPicker = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val effective = ColorRules.normalizeHex(viewModel.color)
                    ColorDot(
                        color = effective?.let { Color(ColorRules.argb(it)) } ?: colors.textTertiary,
                        size = 20.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = effective ?: "默认（次要文字色）",
                        style = RelTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text("修改", style = RelTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "虚线",
                    style = RelTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = viewModel.dashed,
                    onCheckedChange = { viewModel.dashed = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                        uncheckedThumbColor = colors.textTertiary,
                        uncheckedTrackColor = colors.surfaceAlt,
                        uncheckedBorderColor = colors.line,
                    ),
                )
            }

            Column {
                RelSectionLabel("关系说明")
                RelTextField(
                    value = viewModel.note,
                    onValueChange = { viewModel.note = it },
                    placeholder = "这段关系的背景、原因或备注",
                    singleLine = false,
                    minLines = 3,
                )
            }

            if (!viewModel.isNew) {
                Column {
                    RelDivider()
                    Spacer(Modifier.height(16.dp))
                    RelDangerButton(
                        text = "删除连线",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showColorPicker) {
        ColorPickerSheet(
            title = "连线颜色",
            initialColor = viewModel.color ?: ColorPalette.DEFAULT_GRAY,
            recentColors = container.recentColors.recent(graphId),
            allowReset = viewModel.color != null,
            onReset = {
                viewModel.applyColor(null)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
            onConfirm = { color ->
                viewModel.applyColor(color)
                container.recentColors.add(graphId, color)
                showColorPicker = false
            },
        )
    }

    if (showTimeDialog) {
        TimeRangeDialog(
            title = "起止时间点",
            labels = data.timePoints.map { it.label },
            startIndex = viewModel.startIndex,
            endIndex = viewModel.endIndex,
            onConfirm = { start, end ->
                viewModel.setTimeRange(start, end)
                showTimeDialog = false
            },
            onDismiss = { showTimeDialog = false },
        )
    }

    if (showDeleteConfirm) {
        RelConfirmDialog(
            title = "删除连线",
            message = "删除后这条关系不可恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                showDeleteConfirm = false
                viewModel.delete(onBack)
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun DirectionOption(
    text: String,
    choice: DirectionChoice,
    viewModel: RelationEditViewModel,
    fromName: String,
    toName: String,
) {
    // 方向文案本身已经包含两端名字，这里仅用于选中态
    com.diy.relgraph.ui.components.RelChip(
        text = text,
        selected = viewModel.direction == choice,
        onClick = { viewModel.selectDirection(choice) },
    )
}
