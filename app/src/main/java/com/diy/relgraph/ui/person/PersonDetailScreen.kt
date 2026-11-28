package com.diy.relgraph.ui.person

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.diy.relgraph.data.entity.Field
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.ColorSource
import com.diy.relgraph.ui.components.ColorDot
import com.diy.relgraph.ui.components.ColorPickerSheet
import com.diy.relgraph.ui.components.OptionColorDot
import com.diy.relgraph.ui.components.OptionPickerSheet
import com.diy.relgraph.ui.components.RelClickableRow
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelDialog
import com.diy.relgraph.ui.components.RelIconButton
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.components.TimeRangeDialog
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme

@Composable
fun PersonDetailScreen(
    graphId: String,
    personId: String,
    onBack: () -> Unit,
    onEditRelation: (String) -> Unit,
    onNewRelation: (toId: String) -> Unit,
) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: PersonDetailViewModel = viewModel(
        key = "$graphId/$personId",
        factory = PersonDetailViewModel.factory(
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
    var showPersonPicker by remember { mutableStateOf(false) }
    var showFullImage by remember { mutableStateOf(false) }
    var relationToDelete by remember { mutableStateOf<Relation?>(null) }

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
    LaunchedEffect(viewModel.deleted) {
        if (viewModel.deleted) onBack()
    }

    val ringHex = viewModel.effectiveRingColor()
    val ringColor = Color(ColorRules.argb(ringHex))
    val avatarModel: Any? = viewModel.avatarPreview
        ?: viewModel.avatarPath
            ?.takeIf { container.imageStore.exists(it) }
            ?.let { container.imageStore.absoluteFile(it) }
    val fullImageModel = viewModel.fullImagePath
        ?.takeIf { container.imageStore.exists(it) }
        ?.let { container.imageStore.absoluteFile(it) }
    val relations = data.relationsOf(personId)

    RelScreen(
        title = "详情",
        onBack = onBack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // ---- 完整图 ----
            Column {
                RelSectionLabel("完整图")
                if (fullImageModel != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceAlt)
                            .pointerInput(Unit) {
                                var total = 0f
                                detectVerticalDragGestures(
                                    onVerticalDrag = { change, dragAmount ->
                                        total += dragAmount
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        if (total < -40f) showFullImage = true
                                        total = 0f
                                    },
                                    onDragCancel = { total = 0f },
                                )
                            }
                            .clickable { showFullImage = true },
                    ) {
                        AsyncImage(
                            model = fullImageModel,
                            contentDescription = "完整图",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp),
                            color = colors.background.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "查看完整图",
                                style = RelTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Text(
                        text = "点击或上滑查看完整图，双指放大",
                        style = RelTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RelSecondaryButton(
                            text = "更换完整图",
                            onClick = {
                                fullImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        RelDangerButton(text = "移除", onClick = viewModel::removeFullImage)
                    }
                } else {
                    RelSecondaryButton(
                        text = "添加完整图",
                        onClick = {
                            fullImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                }
            }

            // ---- 头像 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(ringColor)
                        .clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        viewModel.avatarPreview != null -> Image(
                            bitmap = viewModel.avatarPreview!!.asImageBitmap(),
                            contentDescription = "头像",
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )

                        avatarModel != null -> AsyncImage(
                            model = avatarModel,
                            contentDescription = "头像",
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )

                        else -> Text(
                            text = viewModel.name.take(1).ifBlank { "?" },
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelSecondaryButton(
                        text = "更换头像",
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    )
                    if (viewModel.avatarPreview != null || viewModel.avatarPath != null) {
                        RelDangerButton(text = "移除头像", onClick = viewModel::removeAvatar)
                    }
                    Text(
                        text = "点击头像也可以更换，可拖动/缩放裁剪",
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
            }

            // ---- 全局字段 ----
            if (data.fields.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RelSectionLabel("字段")
                    data.fields.forEach { field ->
                        val option = data.option(viewModel.values[field.id])
                        RelClickableRow(onClick = { pickerField = field }) {
                            Text(
                                text = field.name,
                                style = RelTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (option != null) {
                                OptionColorDot(option, size = 10.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = data.optionPath(option?.id),
                                style = RelTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // ---- 个人字段 ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelSectionLabel("个人字段")
                viewModel.customFields.forEach { field ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                onValueChange = { value ->
                                    viewModel.updateCustomField(field.id, value = value)
                                },
                                placeholder = "内容",
                            )
                        }
                        RelIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "删除个人字段",
                            onClick = { viewModel.removeCustomField(field.id) },
                        )
                    }
                }
                RelSecondaryButton(
                    text = "添加个人字段",
                    onClick = viewModel::addCustomField,
                )
            }

            // ---- 备注 ----
            Column {
                RelSectionLabel("备注")
                RelTextField(
                    value = viewModel.note,
                    onValueChange = viewModel::onNoteChange,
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
                    RelClickableRow(onClick = { showTimeDialog = true }) {
                        Text(
                            text = "$start 至 $end",
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // ---- 边缘色 ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelSectionLabel("边缘色")
                RelClickableRow(onClick = { showColorPicker = true }) {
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
                }
                if (ColorRules.normalizeHex(viewModel.colorOverride) != null) {
                    RelSecondaryButton(
                        text = "恢复默认",
                        onClick = viewModel::resetColorOverride,
                    )
                }
            }

            // ---- 关系 ----
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RelSectionLabel("关系")
                if (relations.isEmpty()) {
                    Text(
                        text = "还没有连线。点下方「添加连线」连到另一个人物。",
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .clickable { onEditRelation(relation.id) }
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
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
                        Spacer(Modifier.width(8.dp))
                        RelIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "删除连线",
                            onClick = { relationToDelete = relation },
                        )
                    }
                }
                RelPrimaryButton(
                    text = "添加连线",
                    onClick = { showPersonPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // ---- 危险操作 ----
            Column {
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

    if (showPersonPicker) {
        PersonPickerDialog(
            data = data,
            selfId = personId,
            onSelect = { otherId ->
                showPersonPicker = false
                onNewRelation(otherId)
            },
            onDismiss = { showPersonPicker = false },
        )
    }

    if (showFullImage && fullImageModel != null) {
        FullImageDialog(
            model = fullImageModel,
            onDismiss = { showFullImage = false },
        )
    }
    relationToDelete?.let { relation ->
        RelConfirmDialog(
            title = "删除连线",
            message = "删除后这条关系不可恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.deleteRelation(relation.id)
                relationToDelete = null
            },
            onDismiss = { relationToDelete = null },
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
                viewModel.deletePerson(onBack)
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
