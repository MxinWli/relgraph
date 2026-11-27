package com.diy.relgraph.ui.field

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.ui.components.DragReorderList
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme

@Composable
fun FieldManageScreen(
    graphId: String,
    onBack: () -> Unit,
    onOpenField: (String) -> Unit,
) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: FieldManageViewModel = viewModel(
        key = graphId,
        factory = FieldManageViewModel.factory(container, graphId),
    )
    val fields by viewModel.fields.collectAsStateWithLifecycle()
    val colors = RelTheme.colors

    var showCreate by remember { mutableStateOf(false) }
    var roleTarget by remember { mutableStateOf<Field?>(null) }

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    RelScreen(
        title = "字段管理",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showCreate = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "新建字段", tint = colors.accent)
            }
        },
    ) { innerPadding ->
        if (fields.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                RelEmptyState(
                    title = "还没有字段",
                    hint = "字段用来给人物分类、上色、打角标或聚拢；每个字段自带「未分类」选项。",
                )
                RelPrimaryButton(
                    text = "新建字段",
                    onClick = { showCreate = true },
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = "长按左侧手柄拖动排序；点字段编辑选项树。",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                DragReorderList(
                    items = fields,
                    rowHeight = 64.dp,
                    onMove = viewModel::move,
                ) { field, dragHandle, dragging ->
                    FieldRow(
                        field = field,
                        dragHandle = dragHandle,
                        dragging = dragging,
                        onOpen = { onOpenField(field.id) },
                        onRole = { roleTarget = field },
                    )
                }
                Spacer(Modifier.height(16.dp))
                RelPrimaryButton(
                    text = "新建字段",
                    onClick = { showCreate = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showCreate) {
        CreateFieldDialog(
            onCreate = { name, role ->
                viewModel.create(name, role)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    viewModel.pending?.let { pending ->
        RelConfirmDialog(
            title = "替换功能",
            message = "「${pending.conflictName}」已经用作${pending.role.label()}，是否替换？替换后原字段的功能变为「无」。",
            confirmText = "替换",
            onConfirm = viewModel::confirmReplace,
            onDismiss = viewModel::cancelReplace,
        )
    }

    roleTarget?.let { field ->
        RolePickerDialog(
            field = field,
            onSelect = { role ->
                viewModel.changeRole(field.id, role)
                roleTarget = null
            },
            onDismiss = { roleTarget = null },
        )
    }

}

@Composable
private fun FieldRow(
    field: Field,
    dragHandle: Modifier,
    dragging: Boolean,
    onOpen: () -> Unit,
    onRole: () -> Unit,
) {
    val colors = RelTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(onClick = onOpen),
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
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(field.name, style = RelTheme.typography.bodyLarge, color = colors.textPrimary)
            Text(
                text = if (field.role == FieldRole.NONE) "无功能" else field.role.label(),
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
        RelChip(text = field.role.label(), onClick = onRole)
    }
}

@Composable
private fun RolePickerDialog(
    field: Field,
    onSelect: (FieldRole) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("字段功能", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    text = "边缘底色、聚拢、角标各最多一个字段。",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(12.dp))
                FieldRole.entries.forEach { role ->
                    RelChip(
                        text = role.label(),
                        selected = field.role == role,
                        onClick = { onSelect(role) },
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                RelTextButton(text = "取消", onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun CreateFieldDialog(
    onCreate: (name: String, role: FieldRole) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(FieldRole.NONE) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("新建字段", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(12.dp))
                RelTextField(value = name, onValueChange = { name = it }, placeholder = "字段名称，如国家、元素")
                Spacer(Modifier.height(16.dp))
                RelSectionLabel("功能")
                FieldRole.entries.forEach { item ->
                    RelChip(
                        text = item.label(),
                        selected = role == item,
                        onClick = { role = item },
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "新建后会为该字段自动创建「未分类」选项，并给已有人物赋值。",
                    style = RelTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "创建",
                        enabled = name.isNotBlank(),
                        onClick = { onCreate(name, role) },
                    )
                }
            }
        }
    }
}
