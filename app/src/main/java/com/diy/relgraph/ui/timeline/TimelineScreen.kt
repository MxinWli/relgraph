package com.diy.relgraph.ui.timeline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.ui.components.DragReorderList
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme

@Composable
fun TimelineScreen(graphId: String, onBack: () -> Unit) {
    val container = localContainer()
    val viewModel: TimelineViewModel = viewModel(
        key = graphId,
        factory = TimelineViewModel.factory(container, graphId),
    )
    val points by viewModel.points.collectAsStateWithLifecycle()
    val colors = RelTheme.colors
    var showAdd by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TimePoint?>(null) }

    RelScreen(
        title = "时间轴设置",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showAdd = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "添加时间点", tint = colors.accent)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                text = "时间点按顺序对应画布底部的滑块。人物与连线可以设置出现的起止时间点。",
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(12.dp))

            if (points.isEmpty()) {
                Text(
                    text = "还没有时间点。添加后，画布底部会显示时间滑块。",
                    style = RelTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            } else {
                DragReorderList(
                    items = points,
                    rowHeight = 64.dp,
                    onMove = viewModel::move,
                ) { point, dragHandle, _ ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .then(dragHandle),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = "拖动排序",
                                tint = colors.textTertiary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        var label by remember(point.id) { mutableStateOf(point.label) }
                        RelTextField(
                            value = label,
                            onValueChange = {
                                label = it
                                viewModel.rename(point.id, it)
                            },
                            placeholder = "时间点名称",
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { deleteTarget = point }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "删除时间点",
                                tint = colors.textTertiary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            RelTextButton(text = "添加时间点", onClick = { showAdd = true })
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAdd) {
        AddTimePointDialog(
            onConfirm = { label ->
                viewModel.add(label)
                showAdd = false
            },
            onDismiss = { showAdd = false },
        )
    }

    deleteTarget?.let { point ->
        RelConfirmDialog(
            title = "删除时间点",
            message = "删除「${point.label}」后，人物与连线的起止时间会相应前移。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.delete(point.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun AddTimePointDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = RelTheme.colors
    var label by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("添加时间点", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(12.dp))
                RelTextField(
                    value = label,
                    onValueChange = { label = it },
                    placeholder = "例如：蒙德篇",
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "添加",
                        enabled = label.isNotBlank(),
                        onClick = { onConfirm(label) },
                    )
                }
            }
        }
    }
}
