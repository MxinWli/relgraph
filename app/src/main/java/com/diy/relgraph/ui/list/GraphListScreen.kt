package com.diy.relgraph.ui.list

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.dao.GraphSummary
import com.diy.relgraph.data.dao.GraphTemplateInfo
import com.diy.relgraph.data.entity.GraphCategory
import com.diy.relgraph.data.repository.TemplatePreview
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelClickableRow
import com.diy.relgraph.ui.components.RelConfirmDialog
import com.diy.relgraph.ui.components.RelDangerButton
import com.diy.relgraph.ui.components.RelDialog
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelIconButton
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelScreen
import com.diy.relgraph.ui.components.RelSecondaryButton
import com.diy.relgraph.ui.components.RelSectionLabel
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.components.RelTextField
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.util.TemplateSeeder
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import java.util.Locale

@Composable
fun GraphListScreen(onOpenGraph: (String) -> Unit) {
    val container = localContainer()
    val context = LocalContext.current
    val viewModel: GraphListViewModel = viewModel(
        factory = GraphListViewModel.factory(container, context.applicationContext),
    )
    val graphs by viewModel.summaries.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val hiddenBuiltIns by viewModel.hiddenBuiltInTemplates.collectAsStateWithLifecycle()
    val customPreviews = remember { mutableStateMapOf<String, TemplatePreview>() }
    LaunchedEffect(templates) {
        templates.forEach { info ->
            if (customPreviews[info.id] == null) {
                container.templateRepository.preview(info.id)?.let { preview ->
                    customPreviews[info.id] = preview
                }
            }
        }
    }
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val colors = RelTheme.colors

    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var moveTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var exportTarget by remember { mutableStateOf<GraphSummary?>(null) }
    var showCategoryManage by remember { mutableStateOf(false) }

    LaunchedEffect(categories, viewModel.selectedFilter) {
        val current = viewModel.selectedFilter
        if (current != null && current != GraphListViewModel.UNCLASSIFIED &&
            categories.none { it.id == current }
        ) {
            viewModel.selectFilter(null)
        }
    }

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

    val filter = viewModel.selectedFilter
    val filtered = graphs.filter { graph ->
        when (filter) {
            null -> true
            GraphListViewModel.UNCLASSIFIED -> graph.categoryId == null
            else -> graph.categoryId == filter
        }
    }

    RelScreen(
        title = "关系图谱",
        actions = {
            RelIconButton(
                icon = Icons.Outlined.CloudUpload,
                contentDescription = "导入",
                onClick = {
                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CategoryTabs(
                categories = categories,
                selected = filter,
                onSelect = viewModel::selectFilter,
                onManage = { showCategoryManage = true },
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        RelEmptyState(
                            title = if (graphs.isEmpty()) "还没有图谱" else "这个分类下还没有图谱",
                            hint = "点右下角「＋」新建一张，或从右上角导入已有图谱",
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.id }) { graph ->
                            GraphCard(
                                graph = graph,
                                categoryName = categories.firstOrNull { it.id == graph.categoryId }?.name,
                                onOpen = { onOpenGraph(graph.id) },
                                onRename = { renameTarget = graph },
                                onMove = { moveTarget = graph },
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
            categoryName = categories.firstOrNull { it.id == filter }?.name,
            customTemplates = templates,
            customPreviews = customPreviews,
            hiddenBuiltIns = hiddenBuiltIns,
            sourceGraphs = graphs,
            onDismiss = { showCreate = false },
            onCreate = { name, choice ->
                when (choice) {
                    is TemplateChoice.BuiltIn -> viewModel.create(name, choice.template)
                    is TemplateChoice.Custom -> viewModel.createFromTemplate(name, choice.template.id)
                }
                showCreate = false
            },
            onCreateTemplate = viewModel::createTemplate,
            onDeleteTemplate = viewModel::deleteTemplate,
            onDeleteBuiltIn = viewModel::deleteBuiltInTemplate,
            onRestoreBuiltIns = viewModel::restoreBuiltInTemplates,
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        RelDialog(onDismissRequest = { renameTarget = null }) {
            Text("重命名图谱", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(16.dp))
            RelTextField(value = name, onValueChange = { name = it }, placeholder = "图谱名称")
            Spacer(Modifier.height(24.dp))
            RelPrimaryButton(
                text = "保存",
                enabled = name.isNotBlank(),
                onClick = {
                    viewModel.rename(target.id, name)
                    renameTarget = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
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

    moveTarget?.let { target ->
        MoveCategoryDialog(
            categories = categories,
            currentCategoryId = target.categoryId,
            onSelect = { categoryId ->
                viewModel.moveToCategory(target.id, categoryId)
                moveTarget = null
            },
            onDismiss = { moveTarget = null },
        )
    }

    if (showCategoryManage) {
        CategoryManageDialog(
            categories = categories,
            onCreate = viewModel::createCategory,
            onRename = viewModel::renameCategory,
            onDelete = viewModel::deleteCategory,
            onDismiss = { showCategoryManage = false },
        )
    }
}

@Composable
private fun CategoryTabs(
    categories: List<GraphCategory>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onManage: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RelChip(
            text = "全部",
            selected = selected == null,
            onClick = { onSelect(null) },
        )
        categories.forEach { category ->
            RelChip(
                text = category.name,
                selected = selected == category.id,
                onClick = { onSelect(category.id) },
            )
        }
        RelChip(
            text = "未分类",
            selected = selected == GraphListViewModel.UNCLASSIFIED,
            onClick = { onSelect(GraphListViewModel.UNCLASSIFIED) },
        )
        RelChip(text = "管理", onClick = onManage)
    }
}

@Composable
private fun GraphCard(
    graph: GraphSummary,
    categoryName: String?,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = RelTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val date = remember(graph.createdAt) {
        SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(graph.createdAt))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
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
                text = buildString {
                    append("${graph.personCount} 个人物 · $date")
                    if (categoryName != null) append(" · $categoryName")
                },
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
        Box {
            RelIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "更多",
                onClick = { menuOpen = true },
            )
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
                    text = { Text("移到分类", color = colors.textPrimary) },
                    onClick = {
                        menuOpen = false
                        onMove()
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

private sealed interface TemplateChoice {
    data class BuiltIn(val template: TemplateSeeder.Template) : TemplateChoice
    data class Custom(val template: GraphTemplateInfo) : TemplateChoice
}

private sealed interface TemplateDeleteTarget {
    data class BuiltIn(val template: TemplateSeeder.Template) : TemplateDeleteTarget
    data class Custom(val template: GraphTemplateInfo) : TemplateDeleteTarget
}

@Composable
private fun CreateGraphDialog(
    categoryName: String?,
    customTemplates: List<GraphTemplateInfo>,
    customPreviews: Map<String, TemplatePreview>,
    hiddenBuiltIns: Set<String>,
    sourceGraphs: List<GraphSummary>,
    onDismiss: () -> Unit,
    onCreate: (name: String, choice: TemplateChoice) -> Unit,
    onCreateTemplate: (name: String, sourceGraphId: String) -> Unit,
    onDeleteTemplate: (templateId: String) -> Unit,
    onDeleteBuiltIn: (TemplateSeeder.Template) -> Unit,
    onRestoreBuiltIns: () -> Unit,
) {
    val colors = RelTheme.colors
    var name by remember { mutableStateOf("") }
    var choice by remember { mutableStateOf<TemplateChoice?>(null) }
    var showNewTemplate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TemplateDeleteTarget?>(null) }
    var templateQuery by remember { mutableStateOf("") }

    val visibleBuiltIns = TemplateSeeder.Template.entries.filter { it.key !in hiddenBuiltIns }
    LaunchedEffect(hiddenBuiltIns, customTemplates) {
        val current = choice
        val stillVisible = when (current) {
            is TemplateChoice.BuiltIn -> current.template.key !in hiddenBuiltIns
            is TemplateChoice.Custom -> customTemplates.any { it.id == current.template.id }
            null -> false
        }
        if (!stillVisible) {
            choice = visibleBuiltIns.firstOrNull()?.let { TemplateChoice.BuiltIn(it) }
                ?: customTemplates.firstOrNull()?.let { TemplateChoice.Custom(it) }
        }
    }

    RelDialog(onDismissRequest = onDismiss) {
        Text("新建图谱", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        if (categoryName != null) {
            Text(
                text = "将放入分类「$categoryName」",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
        Spacer(Modifier.height(16.dp))
        RelTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = "图谱名称",
        )
        Spacer(Modifier.height(16.dp))
        RelSectionLabel("选择模板")
        if (visibleBuiltIns.isEmpty()) {
            Text(
                text = "内置模板已全部删除，可点下方「恢复内置模板」。",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            visibleBuiltIns.forEach { item ->
                TemplateCard(
                    name = item.label,
                    subtitle = if (item == TemplateSeeder.Template.BLANK) {
                        "内置 · 从空白开始"
                    } else {
                        "内置 · ${templatePersonCount(item)} 人物"
                    },
                    preview = builtInPreview(item),
                    selected = choice == TemplateChoice.BuiltIn(item),
                    onSelect = { choice = TemplateChoice.BuiltIn(item) },
                    onDelete = { deleteTarget = TemplateDeleteTarget.BuiltIn(item) },
                )
            }
        }

        if (customTemplates.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            RelSectionLabel("我的模板")
            RelTextField(
                value = templateQuery,
                onValueChange = { templateQuery = it },
                placeholder = "搜索模板名称",
            )
            val shownCustom = customTemplates.filter {
                templateQuery.isBlank() || it.name.contains(templateQuery, ignoreCase = true)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shownCustom.forEach { template ->
                    TemplateCard(
                        name = template.name,
                        subtitle = previewSubtitle(customPreviews[template.id], prefix = "我的"),
                        preview = customPreviews[template.id],
                        selected = choice == TemplateChoice.Custom(template),
                        onSelect = { choice = TemplateChoice.Custom(template) },
                        onDelete = { deleteTarget = TemplateDeleteTarget.Custom(template) },
                    )
                }
                if (shownCustom.isEmpty()) {
                    Text(
                        text = "没有匹配的模板",
                        style = RelTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        RelSecondaryButton(
            text = "＋ 新建模板",
            onClick = { showNewTemplate = true },
            modifier = Modifier.fillMaxWidth(),
        )
        if (hiddenBuiltIns.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            RelSecondaryButton(
                text = "恢复内置模板",
                onClick = onRestoreBuiltIns,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "模板会保存图谱的字段、人物、连线、时间点和图片；之后可从这里新建或删除。",
            style = RelTheme.typography.labelSmall,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(8.dp))
        val selectedChoice = choice
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            RelPrimaryButton(
                text = "创建",
                enabled = selectedChoice != null,
                onClick = { selectedChoice?.let { onCreate(name, it) } },
            )
        }
    }

    if (showNewTemplate) {
        NewTemplateDialog(
            graphs = sourceGraphs,
            onDismiss = { showNewTemplate = false },
            onConfirm = { templateName, sourceGraphId ->
                onCreateTemplate(templateName, sourceGraphId)
                showNewTemplate = false
            },
        )
    }

    deleteTarget?.let { target ->
        val targetName = when (target) {
            is TemplateDeleteTarget.BuiltIn -> target.template.label
            is TemplateDeleteTarget.Custom -> target.template.name
        }
        val message = when (target) {
            is TemplateDeleteTarget.BuiltIn ->
                "「$targetName」会从模板列表移除，不影响已经创建的图谱；之后可点「恢复内置模板」。"
            is TemplateDeleteTarget.Custom ->
                "删除「$targetName」后不可恢复；用它创建的图谱不受影响。"
        }
        RelConfirmDialog(
            title = "删除模板",
            message = message,
            confirmText = "删除",
            danger = true,
            onConfirm = {
                when (target) {
                    is TemplateDeleteTarget.BuiltIn -> onDeleteBuiltIn(target.template)
                    is TemplateDeleteTarget.Custom -> onDeleteTemplate(target.template.id)
                }
                choice = null
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun NewTemplateDialog(
    graphs: List<GraphSummary>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, sourceGraphId: String) -> Unit,
) {
    val colors = RelTheme.colors
    var name by remember { mutableStateOf("") }
    var sourceId by remember { mutableStateOf<String?>(null) }

    RelDialog(onDismissRequest = onDismiss) {
        Text("新建模板", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Text(
            text = "把一张现有图谱保存为模板，包含字段、人物、连线、时间点和图片。",
            style = RelTheme.typography.bodySmall,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(16.dp))
        RelTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = "模板名称",
        )
        Spacer(Modifier.height(16.dp))
        RelSectionLabel("从哪张图谱复制")
        if (graphs.isEmpty()) {
            Text(
                text = "还没有图谱，先创建一张再保存为模板。",
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            graphs.forEach { graph ->
                RelClickableRow(
                    onClick = { sourceId = graph.id },
                ) {
                    Text(
                        text = graph.name,
                        style = RelTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (sourceId == graph.id) {
                        Text(
                            text = "已选",
                            style = RelTheme.typography.labelSmall,
                            color = colors.accent,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            RelPrimaryButton(
                text = "保存模板",
                enabled = name.isNotBlank() && sourceId != null,
                onClick = {
                    sourceId?.let { onConfirm(name, it) }
                },
            )
        }
    }
}
@Composable
private fun MoveCategoryDialog(
    categories: List<GraphCategory>,
    currentCategoryId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    RelDialog(onDismissRequest = onDismiss) {
        Text("移到分类", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RelClickableRow(onClick = { onSelect(null) }) {
                Text(
                    text = "未分类",
                    style = RelTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (currentCategoryId == null) {
                    Text("当前", style = RelTheme.typography.labelSmall, color = colors.textTertiary)
                }
            }
            categories.forEach { category ->
                RelClickableRow(onClick = { onSelect(category.id) }) {
                    Text(
                        text = category.name,
                        style = RelTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (currentCategoryId == category.id) {
                        Text("当前", style = RelTheme.typography.labelSmall, color = colors.textTertiary)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        RelSecondaryButton(text = "关闭", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun CategoryManageDialog(
    categories: List<GraphCategory>,
    onCreate: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelTheme.colors
    var newName by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<GraphCategory?>(null) }
    var editName by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<GraphCategory?>(null) }

    RelDialog(onDismissRequest = onDismiss) {
        Text("分类管理", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(8.dp))

        deleteTarget?.let { target ->
            Text(
                text = "删除「${target.name}」后，其中的图谱会回到「未分类」。",
                style = RelTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                RelSecondaryButton(text = "取消", onClick = { deleteTarget = null })
                RelDangerButton(
                    text = "删除",
                    onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    },
                )
            }
            return@RelDialog
        }

        if (categories.isEmpty()) {
            Text(
                text = "还没有分类。建好后可以在列表顶部切换。",
                style = RelTheme.typography.bodySmall,
                color = colors.textTertiary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { category ->
                if (editing?.id == category.id) {
                    RelTextField(value = editName, onValueChange = { editName = it }, placeholder = "分类名称")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.weight(1f))
                        RelTextButton(text = "取消", onClick = { editing = null })
                        RelPrimaryButton(
                            text = "保存",
                            enabled = editName.isNotBlank(),
                            onClick = {
                                onRename(category.id, editName)
                                editing = null
                            },
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceAlt)
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = category.name,
                            style = RelTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        RelChip(
                            text = "重命名",
                            onClick = {
                                editing = category
                                editName = category.name
                            },
                        )
                        RelChip(text = "删除", onClick = { deleteTarget = category })
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        RelSectionLabel("新建分类")
        RelTextField(value = newName, onValueChange = { newName = it }, placeholder = "分类名称")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            RelPrimaryButton(
                text = "新建分类",
                enabled = newName.isNotBlank(),
                onClick = {
                    onCreate(newName)
                    newName = ""
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        RelSecondaryButton(text = "关闭", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

private fun builtInPreview(template: TemplateSeeder.Template): TemplatePreview = when (template) {
    TemplateSeeder.Template.BLANK -> TemplatePreview(0, 0, 0, 0)
    TemplateSeeder.Template.GENSHIN -> TemplatePreview(11, 2, 12, 4)
    TemplateSeeder.Template.NINE_SONS -> TemplatePreview(9, 2, 8, 4)
}

private fun previewSubtitle(preview: TemplatePreview?, prefix: String): String =
    if (preview == null) {
        "$prefix · 统计中…"
    } else if (preview.personCount == 0) {
        "$prefix · 空白"
    } else {
        "$prefix · ${preview.personCount} 人物 · ${preview.fieldCount} 字段"
    }

@Composable
private fun TemplateCard(
    name: String,
    subtitle: String,
    preview: TemplatePreview?,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = RelTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.surfaceAlt else colors.surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.line,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onSelect)
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TemplateThumb(preview)
        Spacer(Modifier.padding(start = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = RelTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RelIconButton(
            icon = Icons.Outlined.DeleteOutline,
            contentDescription = "删除模板",
            onClick = onDelete,
            tint = colors.danger,
        )
    }
}

@Composable
private fun TemplateThumb(preview: TemplatePreview?) {
    val colors = RelTheme.colors
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceAlt),
        contentAlignment = Alignment.Center,
    ) {
        when {
            preview == null -> Text("…", color = colors.textTertiary)
            preview.personCount == 0 -> Text(
                text = "空白",
                style = RelTheme.typography.labelSmall,
                color = colors.textTertiary,
            )

            else -> Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                val count = min(preview.personCount, 7)
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = min(size.width, size.height) * 0.32f
                val points = List(count) { index ->
                    if (count == 1) {
                        center
                    } else {
                        val angle = -Math.PI / 2 + 2 * Math.PI * index / count
                        Offset(
                            center.x + cos(angle).toFloat() * radius,
                            center.y + sin(angle).toFloat() * radius,
                        )
                    }
                }
                val stroke = 1.dp.toPx()
                if (points.size > 1) {
                    points.forEachIndexed { index, point ->
                        drawLine(
                            color = colors.line,
                            start = point,
                            end = points[(index + 1) % points.size],
                            strokeWidth = stroke,
                        )
                    }
                }
                points.forEachIndexed { index, point ->
                    drawCircle(
                        color = if (index == 0) colors.accent else colors.textSecondary,
                        radius = 4.dp.toPx(),
                        center = point,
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
