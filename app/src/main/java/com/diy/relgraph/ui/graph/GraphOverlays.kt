package com.diy.relgraph.ui.graph

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.GraphFilter
import com.diy.relgraph.ui.components.OptionColorDot
import com.diy.relgraph.ui.components.RelBottomSheet
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.theme.RelTheme
import kotlin.math.roundToInt

/** 连线模式提示条。 */
@Composable
fun ConnectBanner(personName: String, onCancel: () -> Unit) {
    val colors = RelTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        color = colors.surfaceAlt,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.line),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "点选要和「$personName」连线的人物",
                style = RelTheme.typography.bodySmall,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            RelTextButton(text = "取消", onClick = onCancel)
        }
    }
}

/** 没有时间点时，画布底部显示「＋ 添加时间轴」入口。 */
@Composable
fun AddTimelineButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        RelSecondaryButton(
            text = "＋ 添加时间轴",
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 底部时间滑块；图谱没有时间点时不显示。 */
@Composable
fun TimeSliderBar(
    timePoints: List<TimePoint>,
    index: Int,
    onChange: (Int) -> Unit,
    onSettings: () -> Unit,
) {
    val colors = RelTheme.colors
    if (timePoints.isEmpty()) return
    val current = timePoints.getOrNull(index) ?: timePoints.first()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = current.label,
                style = RelTheme.typography.bodySmall,
                color = colors.accent,
            )
            Spacer(Modifier.weight(1f))
            // 文字标签的时间轴入口（阶段 7 第 4 项要求底部工具栏按钮必须带文字）
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceAlt)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .clickable(onClick = onSettings)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "时间轴",
                    style = RelTheme.typography.labelMedium,
                    color = colors.textPrimary,
                )
            }
        }
        if (timePoints.size > 1) {
            Slider(
                value = index.toFloat(),
                onValueChange = { onChange(it.roundToInt()) },
                valueRange = 0f..(timePoints.size - 1).toFloat(),
                steps = timePoints.size - 2,
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.surfaceAlt,
                ),
            )
        } else {
            Text(
                text = "只有 1 个时间点，添加更多后可拖动查看",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

/** 人物卡：底部弹出，展示字段、关系与操作入口。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonCardSheet(
    data: GraphData,
    person: Person,
    avatarModel: Any?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDetail: () -> Unit,
    onAddRelation: () -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    val colors = RelTheme.colors
    val pendingFields = data.pendingItems()
        .firstOrNull { it.personId == person.id }
        ?.fieldIds
        .orEmpty()
    val relations = data.relationsOf(person.id)

    RelBottomSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt)
                    .clickable(onClick = onDetail),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarModel != null) {
                    AsyncImage(
                        model = avatarModel,
                        contentDescription = null,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        text = person.name.take(1).ifBlank { "?" },
                        style = RelTheme.typography.titleMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clickable(onClick = onDetail),
            ) {
                Text(
                    text = person.name,
                    style = RelTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (pendingFields.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${pendingFields.size} 个字段未分类",
                            style = RelTheme.typography.labelSmall,
                            color = colors.warning,
                        )
                    }
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = colors.textSecondary,
                )
            }
        }

        if (data.fields.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.fields.forEach { field ->
                    val option = data.selectedOption(person.id, field.id)
                    if (option != null) {
                        RelChip(
                            text = data.optionPath(option.id),
                            leading = { OptionColorDot(option, size = 8.dp) },
                        )
                    }
                }
            }
        }

        if (relations.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            RelSectionLabel("关系")
            relations.forEach { relation ->
                val otherId = if (relation.fromId == person.id) relation.toId else relation.fromId
                val other = data.person(otherId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = other != null) { onOpenPerson(otherId) }
                        .padding(vertical = 8.dp),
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
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        RelPrimaryButton(
            text = "添加连线",
            onClick = onAddRelation,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RelTextButton(text = "编辑", onClick = onEdit)
            RelTextButton(text = "查看说明", onClick = onDetail)
            Spacer(Modifier.weight(1f))
            Text(
                text = if (relations.isEmpty()) "还没有连线" else "${relations.size} 条连线",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
    }
}

/** 说明页：只读的完整图、字段、个人字段、备注。 */
@Composable
fun PersonDetailSheet(
    data: GraphData,
    person: Person,
    avatarModel: Any?,
    fullImageModel: Any?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = RelTheme.colors
    val pendingFields = data.pendingItems()
        .firstOrNull { it.personId == person.id }
        ?.fieldIds
        .orEmpty()
    val customFields = data.customFieldsOf(person.id)
    val timePoints = data.timePoints

    RelBottomSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = person.name,
                style = RelTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = colors.textSecondary,
                )
            }
        }
        if (pendingFields.isNotEmpty()) {
            Text(
                text = "有 ${pendingFields.size} 个字段未分类",
                style = RelTheme.typography.labelSmall,
                color = colors.warning,
            )
            Spacer(Modifier.height(8.dp))
        }
        if (fullImageModel != null) {
            AsyncImage(
                model = fullImageModel,
                contentDescription = "完整图",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(12.dp))
        }

        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            data.fields.forEach { field ->
                val option = data.selectedOption(person.id, field.id)
                DetailRow(label = field.name, value = data.optionPath(option?.id))
            }
            customFields.forEach { field ->
                DetailRow(label = field.key, value = field.value)
            }
            if (person.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                RelSectionLabel("备注")
                Text(
                    text = person.note,
                    style = RelTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
            }
            if (timePoints.isNotEmpty() &&
                (person.startIndex != null || person.endIndex != null)
            ) {
                Spacer(Modifier.height(8.dp))
                val start = person.startIndex?.let { timePoints.getOrNull(it)?.label } ?: "不限"
                val end = person.endIndex?.let { timePoints.getOrNull(it)?.label } ?: "不限"
                DetailRow(label = "出现时间", value = "$start 至 $end")
            }
        }

        Spacer(Modifier.height(16.dp))
        RelPrimaryButton(text = "编辑", onClick = onEdit, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = RelTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = RelTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.width(88.dp),
        )
        Text(
            text = value,
            style = RelTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 筛选抽屉：同字段内多选为「或」，不同字段之间为「且」。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    data: GraphData,
    filter: GraphFilter,
    onToggle: (String, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelBottomSheet(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("筛选", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            if (!filter.isEmpty()) {
                RelTextButton(text = "清除", onClick = onClear)
            }
        }
        Text(
            text = "同一字段内多选为「或」，不同字段之间为「且」；不匹配的人物淡化为 15%。",
            style = RelTheme.typography.bodySmall,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(12.dp))
        if (data.fields.isEmpty()) {
            Text(
                text = "还没有字段，先去「字段管理」新建一个。",
                style = RelTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            data.fields.forEach { field ->
                RelSectionLabel(field.name)
                data.parentOptions(field.id).forEach { parent ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RelChip(
                            text = parent.name,
                            selected = filter.selectedOf(field.id).contains(parent.id),
                            onClick = { onToggle(field.id, parent.id) },
                            leading = { OptionColorDot(parent, size = 8.dp) },
                        )
                    }
                    val children = data.childOptions(parent.id)
                    if (children.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            children.forEach { child ->
                                RelChip(
                                    text = child.name,
                                    selected = filter.selectedOf(field.id).contains(child.id),
                                    onClick = { onToggle(field.id, child.id) },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        RelPrimaryButton(text = "完成", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

/** 未分类色点（与图谱里「未分类」圈一致）。 */
@Composable
fun UnclassifiedDot() {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(Color(ColorRules.argb(ColorPalette.DEFAULT_GRAY))),
    )
}
