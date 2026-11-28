package com.diy.relgraph.ui.person

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.ColorSource
import com.diy.relgraph.ui.components.ColorDot
import com.diy.relgraph.ui.components.ColorPickerSheet
import com.diy.relgraph.ui.components.OptionPickerSheet
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelDivider
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.components.TimeRangeDialog
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.util.newId

@Composable
fun PersonEditScreen(
    graphId: String,
    personId: String,
    onBack: () -> Unit,
    onEditRelation: (String) -> Unit,
) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: PersonEditViewModel = viewModel(
        key = "$graphId/$personId",
        factory = PersonEditViewModel.factory(
            container,
            graphId,
            personId,
            context.applicationContext,
        ),
    )
    val data by viewModel.data.collectAsStateWithLifecycle()
    val colors = RelTheme.colors

    var pickerField by remember { mutableStateOf<Field?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showTimeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let(viewModel::pickAvatar) }
    val fullImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> uri?.let(viewModel::pickFullImage) }

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    val ringHex = viewModel.effectiveRingColor()
    val ringColor = Color(ColorRules.argb(ringHex))
    val nameForInitial = viewModel.name.ifBlank { "?" }

    RelScreen(
        title = if (viewModel.isNew) "新建人物" else "编辑人物",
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
            // ---- 头像 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(ringColor),
                    contentAlignment = Alignment.Center,
                ) {
                    val preview = viewModel.avatarPreview
                    val avatarFile = viewModel.avatarPath
                        ?.takeIf { container.imageStore.exists(it) }
                        ?.let { container.imageStore.absoluteFile(it) }
                    when {
                        preview != null -> Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "头像",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )

                        avatarFile != null -> AsyncImage(
                            model = avatarFile,
                            contentDescription = "头像",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )

                        else -> Text(
                            text = nameForInitial,
                            style = RelTheme.typography.titleMedium,
                            color = if (ColorRules.prefersDarkText(ringHex)) {
                                colors.onRingDark
                            } else {
                                colors.onRingLight
                            },
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RelTextButton(
                            text = "更换头像",
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        if (viewModel.avatarPreview != null || viewModel.avatarPath != null) {
                            RelTextButton(text = "移除", onClick = viewModel::removeAvatar)
                        }
                    }
                    Text(
                        text = "选择后可拖动、缩放裁剪成圆形",
                        style = RelTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                }
            }

            // ---- 名字 ----
            Column {
                RelSectionLabel("名字")
                RelTextField(
                    value = viewModel.name,
                    onValueChange = viewModel::onNameChange,
                    placeholder = "人物名字",
                )
                if (viewModel.nameError) {
                    Text(
                        text = "名字不能为空",
                        style = RelTheme.typography.labelSmall,
                        color = colors.danger,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            // ---- 完整图 ----
            Column {
                RelSectionLabel("完整图")
                val fullFile = viewModel.fullImagePath
                    ?.takeIf { container.imageStore.exists(it) }
                    ?.let { container.imageStore.absoluteFile(it) }
                if (fullFile != null) {
                    AsyncImage(
                        model = fullFile,
                        contentDescription = "完整图",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RelTextButton(
                        text = if (fullFile == null) "添加完整图" else "更换完整图",
                        onClick = {
                            fullImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                    if (fullFile != null) {
                        RelTextButton(text = "移除", onClick = viewModel::removeFullImage)
                    }
                }
            }

            // ---- 字段 ----
            if (data.fields.isNotEmpty()) {
                Column {
                    RelSectionLabel("字段")
                    data.fields.forEach { field ->
                        val optionId = viewModel.values[field.id]
                        val option = data.option(optionId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { pickerField = field }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = field.name,
                                style = RelTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            val dotColor = option?.color?.let { Color(ColorRules.argb(it)) }
                                ?: colors.textTertiary
                            ColorDot(dotColor, size = 10.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = data.optionPath(option?.id),
                                style = RelTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        RelDivider()
                    }
                }
            }

            // ---- 个人字段 ----
            Column {
                RelSectionLabel("个人字段")
                viewModel.customFields.forEach { field ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.weight(0.8f)) {
                            RelTextField(
                                value = field.key,
                                onValueChange = { key -> viewModel.updateCustomField(field.id, key = key) },
                                placeholder = "名称",
                            )
                        }
                        Box(Modifier.weight(1.2f)) {
                            RelTextField(
                                value = field.value,
                                onValueChange = { value -> viewModel.updateCustomField(field.id, value = value) },
                                placeholder = "内容",
                            )
                        }
                        IconButton(onClick = { viewModel.removeCustomField(field.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "删除个人字段",
                                tint = colors.textTertiary,
                            )
                        }
                    }
                }
                RelTextButton(
                    text = "添加个人字段",
                    onClick = viewModel::addCustomField,
                )
            }

            // ---- 备注 ----
            Column {
                RelSectionLabel("备注")
                RelTextField(
                    value = viewModel.note,
                    onValueChange = { viewModel.note = it },
                    placeholder = "写点说明",
                    singleLine = false,
                    minLines = 3,
                )
            }

            // ---- 出现时间 ----
            if (data.timePoints.isNotEmpty()) {
                Column {
                    RelSectionLabel("出现时间")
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
                        Text(
                            text = "修改",
                            style = RelTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            // ---- 边缘色 ----
            Column {
                RelSectionLabel("边缘色")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showColorPicker = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(ringColor, size = 20.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = ringHex,
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = colorSourceLabel(viewModel.colorSource()),
                            style = RelTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                    }
                    Text(
                        text = "修改",
                        style = RelTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }

            // ---- 关系 ----
            if (!viewModel.isNew) {
                Column {
                    RelSectionLabel("关系")
                    val relations = data.relationsOf(personId)
                    if (relations.isEmpty()) {
                        Text(
                            text = "还没有连线，可在人物卡里「添加连线」。",
                            style = RelTheme.typography.bodySmall,
                            color = colors.textTertiary,
                        )
                    }
                    relations.forEach { relation ->
                        val otherId = if (relation.fromId == personId) relation.toId else relation.fromId
                        val other = data.person(otherId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditRelation(relation.id) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = relation.label.ifBlank { "关系" },
                                style = RelTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = other?.name ?: "已删除",
                                style = RelTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        RelDivider()
                    }
                }
            }

            // ---- 危险操作 ----
            if (!viewModel.isNew) {
                Column {
                    RelDivider()
                    Spacer(Modifier.height(16.dp))
                    RelDangerButton(
                        text = "删除人物",
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "该人物的连线、个人字段和图片会一并删除。",
                        style = RelTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    viewModel.cropSource?.let { source ->
        AvatarCropDialog(
            source = source,
            onDismiss = viewModel::cancelCrop,
            onConfirm = viewModel::confirmCrop,
        )
    }

    pickerField?.let { field ->
        OptionPickerSheet(
            fieldName = field.name,
            parents = data.parentOptions(field.id),
            childrenOf = { parentId -> data.childOptions(parentId) },
            selectedOptionId = viewModel.values[field.id],
            onSelect = { optionId ->
                viewModel.setFieldValue(field.id, optionId)
                pickerField = null
            },
            onDismiss = { pickerField = null },
        )
    }

    if (showColorPicker) {
        ColorPickerSheet(
            title = "边缘色",
            initialColor = viewModel.effectiveRingColor(),
            recentColors = container.recentColors.recent(graphId),
            allowReset = ColorRules.normalizeHex(viewModel.colorOverride) != null,
            onReset = {
                viewModel.resetColorOverride()
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
            onConfirm = { color ->
                viewModel.applyColorOverride(color)
                container.recentColors.add(graphId, color)
                showColorPicker = false
            },
        )
    }

    if (showTimeDialog) {
        TimeRangeDialog(
            title = "出现时间",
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
            title = "删除人物",
            message = "删除后该人物及其连线、个人字段、图片都会消失，且不可恢复。",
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

private fun colorSourceLabel(source: ColorSource): String = when (source) {
    ColorSource.OVERRIDE -> "个人设置的颜色"
    ColorSource.OPTION -> "跟随字段选项颜色"
    ColorSource.PARENT -> "跟随父选项颜色"
    ColorSource.DEFAULT -> "默认灰色"
}
