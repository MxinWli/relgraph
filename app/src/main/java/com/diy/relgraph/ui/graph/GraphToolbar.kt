package com.diy.relgraph.ui.graph

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.diy.relgraph.ui.theme.RelTheme

/** 画布底部工具栏：图标在上、文字在下，等宽（9.5）。 */
@Composable
fun GraphToolbar(
    onAddPerson: () -> Unit,
    onFilter: () -> Unit,
    onFields: () -> Unit,
    onTimeline: () -> Unit,
    filterActive: Boolean,
) {
    val colors = RelTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = colors.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(colors.surface),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarItem(
                icon = Icons.Outlined.PersonAdd,
                label = "＋人物",
                onClick = onAddPerson,
            )
            ToolbarItem(
                icon = Icons.Outlined.FilterAlt,
                label = "筛选",
                onClick = onFilter,
                active = filterActive,
            )
            ToolbarItem(
                icon = Icons.Outlined.AccountTree,
                label = "字段",
                onClick = onFields,
            )
            ToolbarItem(
                icon = Icons.Outlined.Schedule,
                label = "时间轴",
                onClick = onTimeline,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolbarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val colors = RelTheme.colors
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) colors.accent else colors.textSecondary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = RelTheme.typography.labelSmall,
            color = if (active) colors.accent else colors.textSecondary,
        )
    }
}

/** 顶栏「⚠ n」图标按钮。 */
@Composable
fun PendingButton(count: Int, onClick: () -> Unit) {
    val colors = RelTheme.colors
    Row(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .background(colors.surfaceAlt, RoundedCornerShape(12.dp))
                .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "待处理",
                tint = colors.warning,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = count.toString(),
                style = RelTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
        }
    }
}
