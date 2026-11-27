package com.diy.relgraph.ui.field

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.diy.relgraph.data.entity.FieldOption
import com.diy.relgraph.data.entity.FieldRole
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.ui.components.ColorPickerSheet
import com.diy.relgraph.ui.components.DragReorderList
import com.diy.relgraph.ui.components.OptionColorDot
import com.diy.relgraph.ui.components.RelBottomSheet
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelDivider
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldDetailScreen(
    graphId: String,
    fieldId: String,
    onBack: () -> Unit,
) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: FieldDetailViewModel = viewModel(
        key = "$graphId/$fieldId",
        factory = FieldDetailViewModel.factory(container, graphId, fieldId),
    )
    val data by viewModel.data.collectAsStateWithLifecycle()
    val field = data.field(fieldId)
    val colors = RelTheme.colors

    var selectedParent by remember { mutableStateOf<FieldOption?>(null) }
    var editingOption by remember { mutableStateOf<FieldOption?>(null) }
    var colorPickerFor by remember { mutableStateOf<FieldOption?>(null) }
    var iconTarget by remember { mutableStateOf<FieldOption?>(null) }
    var showAddParent by remember { mutableStateOf(false) }
    var addChildFor by remember { mutableStateOf<FieldOption?>(null) }
    var deleteOptionTarget by remember { mutableStateOf<FieldOption?>(null) }
    var showDeleteField by remember { mutableStateOf(false) }
    var showRenameField by remember { mutableStateOf(false) }

    val iconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        val target = iconTarget
        if (uri != null && target != null) viewModel.importIcon(target.id, uri)
        iconTarget = null
    }

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    RelScreen(
        title = field?.name ?: "字段详情",
        onBack = onBack,
        actions = {
            RelTextButton(text = "改名", onClick = { showRenameField = true })
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                RelSectionLabel("字段功能")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FieldRole.entries.forEach { role ->
                        RelChip(
                            text = role.label(),
                            selected = field?.role == role,
                            onClick = { viewModel.setFieldRole(role) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "边缘底色、聚拢、角标三种功能各最多一个字段；聚拢会用大圈套小圈的方式组织人物。",
                    style = RelTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }

            RelDivider()

            Column {
                RelSectionLabel("选项")
                Text(
                    text = "长按左侧手柄拖动排序；点选项编辑颜色、图标或添加子选项。",
                    style = RelTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                val parents = viewModel.parentOptions()
                DragReorderList(
                    items = parents,
                    rowHeight = 56.dp,
                    onMove = { from, to -> viewModel.moveOption(null, from, to) },
                ) { option, dragHandle, _ ->
                    OptionRow(
                        option = option,
                        dragHandle = dragHandle,
                        childCount = viewModel.childrenOf(option.id).size,
                        onClick = {
                            if (option.isUnclassified) {
                                Toast.makeText(context, "「未分类」不可修改", Toast.LENGTH_SHORT).show()
                            } else {
                                editingOption = option
                            }
                        },
                        onChildren = { selectedParent = option },
                    )
                }
                Spacer(Modifier.height(4.dp))
                RelTextButton(text = "添加选项", onClick = { showAddParent = true })
            }

            RelDivider()

            RelDangerButton(
                text = "删除字段",
                onClick = { showDeleteField = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "字段的所有选项和人物取值都会删除。",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    // 子选项抽屉
    selectedParent?.let { parent ->
        val children = viewModel.childrenOf(parent.id)
        RelBottomSheet(onDismissRequest = { selectedParent = null }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OptionColorDot(parent)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = parent.name,
                    style = RelTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                RelTextButton(
                    text = "编辑",
                    onClick = {
                        editingOption = parent
                        selectedParent = null
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            RelSectionLabel("子选项")
            if (children.isEmpty()) {
                Text(
                    text = "还没有子选项。只选父选项表示「已选该类但未细分」。",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            } else {
                DragReorderList(
                    items = children,
                    rowHeight = 48.dp,
                    onMove = { from, to -> viewModel.moveOption(parent.id, from, to) },
                ) { child, dragHandle, _ ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { editingOption = child }
                            .padding(start = 24.dp),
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
                        OptionColorDot(child, size = 8.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = child.name,
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (child.iconPath != null) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = "有图标",
                                tint = colors.textTertiary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (!parent.isUnclassified) {
                RelPrimaryButton(
                    text = "添加子选项",
                    onClick = { addChildFor = parent },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // 选项编辑
    editingOption?.let { option ->
        var editName by remember(option.id) { mutableStateOf(option.name) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { editingOption = null }) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text("编辑选项", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    RelTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        placeholder = "选项名称",
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { colorPickerFor = option },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OptionColorDot(option, size = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "颜色",
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text("修改", style = RelTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val iconFile = option.iconPath
                            ?.takeIf { container.imageStore.exists(it) }
                            ?.let { container.imageStore.absoluteFile(it) }
                        if (iconFile != null) {
                            AsyncImage(
                                model = iconFile,
                                contentDescription = "角标图标",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = "角标图标",
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        RelTextButton(
                            text = if (iconFile == null) "选择" else "更换",
                            onClick = {
                                iconTarget = option
                                iconPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        if (iconFile != null) {
                            RelTextButton(
                                text = "移除",
                                onClick = { viewModel.removeIcon(option.id) },
                            )
                        }
                    }
                    if (option.parentId == null) {
                        Spacer(Modifier.height(4.dp))
                        RelTextButton(
                            text = "添加子选项",
                            onClick = {
                                addChildFor = option
                                editingOption = null
                            },
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RelTextButton(
                            text = "删除",
                            onClick = {
                                deleteOptionTarget = option
                                editingOption = null
                            },
                        )
                        Spacer(Modifier.weight(1f))
                        RelTextButton(text = "取消", onClick = { editingOption = null })
                        RelPrimaryButton(
                            text = "保存",
                            onClick = {
                                viewModel.renameOption(option.id, editName)
                                editingOption = null
                            },
                        )
                    }
                }
            }
        }
    }

    colorPickerFor?.let { option ->
        ColorPickerSheet(
            title = "选项颜色",
            initialColor = option.color,
            recentColors = container.recentColors.recent(graphId),
            onDismiss = { colorPickerFor = null },
            onConfirm = { color ->
                viewModel.setColor(option.id, color)
                container.recentColors.add(graphId, color)
                colorPickerFor = null
            },
        )
    }

    if (showAddParent || addChildFor != null) {
        AddOptionDialog(
            title = if (addChildFor == null) "添加选项" else "添加子选项",
            onConfirm = { name ->
                viewModel.addOption(name, addChildFor?.id)
                showAddParent = false
                addChildFor = null
            },
            onDismiss = {
                showAddParent = false
                addChildFor = null
            },
        )
    }

    viewModel.pendingRoleConflict?.let { request ->
        RelConfirmDialog(
            title = "替换功能",
            message = "「${request.second.fieldName}」已经用作${request.first.label()}，是否替换？",
            confirmText = "替换",
            onConfirm = viewModel::confirmRoleConflict,
            onDismiss = viewModel::cancelRoleConflict,
        )
    }

    deleteOptionTarget?.let { option ->
        RelConfirmDialog(
            title = "删除选项",
            message = viewModel.deletionMessage(option),
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.deleteOption(option)
                deleteOptionTarget = null
            },
            onDismiss = { deleteOptionTarget = null },
        )
    }

    if (showDeleteField) {
        RelConfirmDialog(
            title = "删除字段",
            message = "「${field?.name ?: ""}」及其全部选项、人物取值都会删除，且不可恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                showDeleteField = false
                viewModel.deleteField(onBack)
            },
            onDismiss = { showDeleteField = false },
        )
    }

    if (showRenameField) {
        var fieldName by remember(field?.id) { mutableStateOf(field?.name.orEmpty()) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { showRenameField = false }) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text("字段名称", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    RelTextField(
                        value = fieldName,
                        onValueChange = { fieldName = it },
                        placeholder = "字段名称",
                    )
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.weight(1f))
                        RelTextButton(text = "取消", onClick = { showRenameField = false })
                        RelPrimaryButton(
                            text = "保存",
                            enabled = fieldName.isNotBlank(),
                            onClick = {
                                viewModel.renameField(fieldName)
                                showRenameField = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    option: FieldOption,
    dragHandle: Modifier,
    childCount: Int,
    onClick: () -> Unit,
    onChildren: () -> Unit,
) {
    val colors = RelTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick),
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
        OptionColorDot(option)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = option.name,
                style = RelTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )
            if (option.isUnclassified) {
                Text(
                    text = "不可删除、不可改名",
                    style = RelTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
        if (option.isUnclassified.not()) {
            RelChip(
                text = if (childCount > 0) "$childCount 个子选项" else "子选项",
                onClick = onChildren,
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun AddOptionDialog(
    title: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var name by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(title, style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(12.dp))
                RelTextField(value = name, onValueChange = { name = it }, placeholder = "选项名称")
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "添加",
                        enabled = name.isNotBlank(),
                        onClick = { onConfirm(name) },
                    )
                }
            }
        }
    }
}
