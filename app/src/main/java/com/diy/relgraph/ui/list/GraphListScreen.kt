package com.diy.relgraph.ui.list

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.dao.GraphSummary
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.util.TemplateSeeder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GraphListScreen(onOpenGraph: (String) -> Unit) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: GraphListViewModel = viewModel(
        factory = GraphListViewModel.factory(container, context.applicationContext),
    )
    val graphs by viewModel.summaries.collectAsStateWithLifecycle()
    val colors = RelTheme.colors

    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var exportTarget by remember { mutableStateOf<GraphSummary?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val target = exportTarget
        if (uri != null && target != null) viewModel.export(target.id, uri)
        exportTarget = null
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.import(uri)
    }

    LaunchedEffect(viewModel.message) {
        viewModel.message?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    RelScreen(
        title = "关系图谱",
        actions = {
            IconButton(onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                Icon(
                    imageVector = Icons.Outlined.CloudUpload,
                    contentDescription = "导入",
                    tint = colors.textSecondary,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (graphs.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RelEmptyState(
                        title = "还没有图谱",
                        hint = "点右下角「＋」新建一张，或从右上角导入已有图谱",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(graphs, key = { it.id }) { graph ->
                        GraphCard(
                            graph = graph,
                            onOpen = { onOpenGraph(graph.id) },
                            onRename = { renameTarget = graph },
                            onExport = {
                                exportTarget = graph
                                exportLauncher.launch("${graph.name}.zip")
                            },
                            onDelete = { deleteTarget = graph },
                        )
                    }
                    item { Spacer(Modifier.height(96.dp)) }
                }
            }

            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp),
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                shape = CircleShape,
                elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    focusedElevation = 0.dp,
                    hoveredElevation = 0.dp,
                ),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建图谱")
            }
        }
    }

    if (showCreate) {
        CreateGraphDialog(
            onDismiss = { showCreate = false },
            onConfirm = { name, template ->
                viewModel.create(name, template)
                showCreate = false
            },
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { renameTarget = null }) {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text("重命名图谱", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(Modifier.height(16.dp))
                    RelTextField(value = name, onValueChange = { name = it }, placeholder = "图谱名称")
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.weight(1f))
                        RelTextButton(text = "取消", onClick = { renameTarget = null })
                        RelPrimaryButton(
                            text = "保存",
                            enabled = name.isNotBlank(),
                            onClick = {
                                viewModel.rename(target.id, name)
                                renameTarget = null
                            },
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        RelConfirmDialog(
            title = "删除图谱",
            message = "「${target.name}」中的人物、连线、图片都会一并删除，且不可恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.delete(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun GraphCard(
    graph: GraphSummary,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = RelTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val date = remember(graph.createdAt) {
        SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(graph.createdAt))
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = graph.name,
                    style = RelTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${graph.personCount} 个人物 · $date",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "更多",
                        tint = colors.textSecondary,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = colors.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text("重命名", color = colors.textPrimary) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("导出", color = colors.textPrimary) },
                        onClick = {
                            menuOpen = false
                            onExport()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除", color = colors.danger) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateGraphDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, template: TemplateSeeder.Template) -> Unit,
) {
    val colors = RelTheme.colors
    var name by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(TemplateSeeder.Template.BLANK) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.line),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("新建图谱", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(16.dp))
                RelTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = template.defaultName,
                )
                Spacer(Modifier.height(16.dp))
                RelSectionLabel("从模板开始")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TemplateSeeder.Template.entries.forEach { item ->
                        RelChip(
                            text = item.label + if (item == TemplateSeeder.Template.BLANK) "" else " · ${templatePersonCount(item)} 人物",
                            selected = template == item,
                            onClick = { template = item },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "创建",
                        onClick = {
                            onConfirm(
                                name.ifBlank { template.defaultName },
                                template,
                            )
                        },
                    )
                }
            }
        }
    }
}

private fun templatePersonCount(template: TemplateSeeder.Template): Int = when (template) {
    TemplateSeeder.Template.BLANK -> 0
    TemplateSeeder.Template.GENSHIN -> 11
    TemplateSeeder.Template.NINE_SONS -> 9
}
