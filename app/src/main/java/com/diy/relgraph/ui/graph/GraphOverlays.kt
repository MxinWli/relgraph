package com.diy.relgraph.ui.graph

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.entity.RelationDirection
import com.diy.relgraph.data.entity.TimePoint
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorPalette
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.domain.GraphFilter
import com.diy.relgraph.ui.components.OptionColorDot
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelClickableRow
import com.diy.relgraph.ui.components.RelDialog
import com.diy.relgraph.ui.components.RelIconButton
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextField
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
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.line),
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

/** 底部时间滑块。 */
@Composable
fun TimeSliderBar(
    timePoints: List<TimePoint>,
    index: Int,
    isPlaying: Boolean,
    onChange: (Int) -> Unit,
    onTogglePlay: () -> Unit,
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
            RelIconButton(
                icon = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = if (isPlaying) "暂停播放" else "播放时间轴",
                onClick = onTogglePlay,
                modifier = Modifier.size(32.dp),
                tint = colors.accent,
            )
            Spacer(Modifier.width(4.dp))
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

/** 人物展示页：居中浮窗，只在已选中的人物被再次点击时弹出。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonDisplayDialog(
    data: GraphData,
    person: Person,
    avatarModel: Any?,
    onDismiss: () -> Unit,
    onAddRelation: () -> Unit,
    onDetail: () -> Unit,
    onEgo: () -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    val colors = RelTheme.colors
    val pendingFields = data.pendingItems()
        .firstOrNull { it.personId == person.id }
        ?.fieldIds
        .orEmpty()
    val relations = data.relationsOf(person.id)

    RelDialog(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceAlt),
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = person.name,
                    style = RelTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (pendingFields.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${pendingFields.size} 个字段未分类",
                        style = RelTheme.typography.labelSmall,
                        color = colors.warning,
                    )
                }
            }
            RelIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = "关闭",
                onClick = onDismiss,
            )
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

        val customFields = data.customFieldsOf(person.id)
            .filter { it.key.isNotBlank() || it.value.isNotBlank() }
            .take(3)
        if (customFields.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            RelSectionLabel("个人字段")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                customFields.forEach { field ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = field.key.ifBlank { "未命名" },
                            style = RelTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.width(96.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = field.value.ifBlank { "—" },
                            style = RelTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (relations.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            RelSectionLabel("关系")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                relations.forEach { relation ->
                    val otherId = if (relation.fromId == person.id) relation.toId else relation.fromId
                    val other = data.person(otherId)
                    RelClickableRow(
                        enabled = other != null,
                        onClick = { onOpenPerson(otherId) },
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
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RelPrimaryButton(
                text = "添加连线",
                onClick = onAddRelation,
                modifier = Modifier.weight(1f),
            )
            RelSecondaryButton(
                text = "关系图",
                onClick = onEgo,
                modifier = Modifier.weight(1f),
            )
            RelSecondaryButton(
                text = "详情",
                onClick = onDetail,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 筛选对话框：同字段内「或」、跨字段「且」。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterDialog(
    data: GraphData,
    filter: GraphFilter,
    onToggle: (String, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelDialog(onDismissRequest = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("筛选", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            if (!filter.isEmpty()) {
                RelChip(text = "清除", onClick = onClear)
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
                text = "还没有字段，先去「字段」新建一个。",
                style = RelTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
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
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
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
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            RelPrimaryButton(text = "完成", onClick = onDismiss)
        }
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

/** 查找人物：输入名字过滤，点一行选中并关闭。 */
@Composable
fun PersonSearchDialog(
    persons: List<Person>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var query by remember { mutableStateOf("") }
    val matched = persons
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .sortedBy { it.name }

    RelDialog(onDismissRequest = onDismiss) {
        Text("查找人物", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))
        RelTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "输入名字",
        )
        Spacer(Modifier.height(12.dp))
        if (matched.isEmpty()) {
            Text(
                text = "没有匹配的人物",
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            matched.forEach { person ->
                RelClickableRow(onClick = { onSelect(person.id) }) {
                    Text(
                        text = person.name,
                        style = RelTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        RelSecondaryButton(
            text = "关闭",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelationFilterDialog(
    labels: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelDialog(onDismissRequest = onDismiss) {
        Text("关系类型", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Text(
            text = "只显示选中的关系类型；不选表示全部。",
            style = RelTheme.typography.bodySmall,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(12.dp))
        if (labels.isEmpty()) {
            Text("这张图谱还没有带名字的关系。", style = RelTheme.typography.bodySmall, color = colors.textTertiary)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            labels.forEach { label ->
                RelChip(
                    text = label,
                    selected = label in selected,
                    onClick = { onToggle(label) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            RelTextButton(text = "清除", onClick = onClear)
            Spacer(Modifier.width(8.dp))
            RelPrimaryButton(text = "完成", onClick = onDismiss)
        }
    }
}

@Composable
fun RelationInfoDialog(
    relations: List<Relation>,
    data: GraphData,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelDialog(onDismissRequest = onDismiss) {
        Text("关系", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (relations.size > 1) "这条线包含 ${relations.size} 条关系" else "点击连线查看说明",
            style = RelTheme.typography.bodySmall,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(12.dp))
        relations.forEachIndexed { index, relation ->
            val from = data.person(relation.fromId)?.name ?: "?"
            val to = data.person(relation.toId)?.name ?: "?"
            val arrow = when (relation.direction) {
                RelationDirection.BOTH -> "↔"
                RelationDirection.NONE -> "—"
                RelationDirection.FORWARD -> "→"
            }
            Text(
                text = relation.label.ifBlank { "未命名关系" },
                style = RelTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "$from $arrow $to",
                style = RelTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = relation.note.ifBlank { "暂无说明" },
                style = RelTheme.typography.bodySmall,
                color = if (relation.note.isBlank()) colors.textTertiary else colors.textPrimary,
            )
            if (index < relations.lastIndex) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.line)
                Spacer(Modifier.height(12.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        RelSecondaryButton(
            text = "关闭",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
