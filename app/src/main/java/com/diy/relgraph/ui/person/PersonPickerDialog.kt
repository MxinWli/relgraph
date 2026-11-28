package com.diy.relgraph.ui.person

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelClickableRow
import com.diy.relgraph.ui.components.RelDialog
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.theme.RelTheme

/**
 * 选人物：先按字段 + 父选项分组，再列成员；也支持全部/搜索。
 * 人数多时不用把所有人平铺在一起。
 */
@Composable
fun PersonPickerDialog(
    data: GraphData,
    selfId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var query by remember { mutableStateOf("") }
    var fieldId by remember {
        mutableStateOf(data.clusterField?.id ?: data.fields.firstOrNull()?.id)
    }
    val others = data.persons
        .filter { it.id != selfId }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }

    RelDialog(onDismissRequest = onDismiss) {
        Text("连到哪个人物", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))
        RelTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "搜索名字",
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RelChip(
                text = "全部",
                selected = fieldId == null,
                onClick = { fieldId = null },
            )
            data.fields.forEach { field ->
                RelChip(
                    text = field.name,
                    selected = fieldId == field.id,
                    onClick = { fieldId = field.id },
                )
            }
        }

        val selectedField = data.fields.firstOrNull { it.id == fieldId }
        if (selectedField == null) {
            if (others.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "没有匹配的人物",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                others.sortedBy { it.name }.forEach { person ->
                    PersonRow(
                        name = person.name,
                        detail = null,
                        onClick = { onSelect(person.id) },
                    )
                }
            }
        } else {
            val groups = data.parentOptions(selectedField.id).mapNotNull { parent ->
                val members = others.filter { person ->
                    val option = data.selectedOption(person.id, selectedField.id)
                    option != null && (option.id == parent.id || option.parentId == parent.id)
                }
                if (members.isEmpty()) null else parent to members
            }
            if (groups.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "这个字段下没有其他人物",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            }
            groups.forEach { (parent, members) ->
                Spacer(Modifier.height(12.dp))
                RelSectionLabel("${parent.name} · ${members.size}")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { person ->
                        val option = data.selectedOption(person.id, selectedField.id)
                        PersonRow(
                            name = person.name,
                            detail = option
                                ?.takeIf { it.parentId != null }
                                ?.let { data.optionPath(it.id) },
                            onClick = { onSelect(person.id) },
                        )
                    }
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

@Composable
private fun PersonRow(name: String, detail: String?, onClick: () -> Unit) {
    val colors = RelTheme.colors
    RelClickableRow(onClick = onClick) {
        Text(
            text = name,
            style = RelTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = detail,
                style = RelTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
