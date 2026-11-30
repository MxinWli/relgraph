package com.diy.relgraph.ui.graph

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.Relation
import androidx.compose.ui.unit.Density
import com.diy.relgraph.graph.BubbleLayout
import com.diy.relgraph.graph.ForceLayout
import com.diy.relgraph.graph.CameraState
import com.diy.relgraph.graph.GraphCanvas
import com.diy.relgraph.graph.GraphMetrics
import com.diy.relgraph.graph.EgoNetworkLayout
import com.diy.relgraph.graph.GroupOverviewLayout
import com.diy.relgraph.graph.GraphPalette
import com.diy.relgraph.graph.GraphVisualsBuilder
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelIconButton
import com.diy.relgraph.ui.components.RelTopBar
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.min

@Composable
fun GraphScreen(
    graphId: String,
    onBack: () -> Unit,
    onEditPerson: (String) -> Unit,
    onNewRelation: (fromId: String, toId: String) -> Unit,
    onFields: () -> Unit,
    onPending: () -> Unit,
    onTimeline: () -> Unit,
) {
    val container = localContainer()
    val viewModel: GraphViewModel = viewModel(
        key = graphId,
        factory = GraphViewModel.factory(container, graphId),
    )
    val data by viewModel.data.collectAsStateWithLifecycle()
    val overview = remember(data, viewModel.timeIndex) {
        GroupOverviewLayout.build(data, viewModel.timeIndex)
    }
    val focusGroup = overview?.groups?.firstOrNull { it.optionId == viewModel.focusGroupId }
    val egoNetwork = remember(data, viewModel.egoPersonId, viewModel.timeIndex, viewModel.relationFilter) {
        viewModel.egoPersonId?.let { id ->
            EgoNetworkLayout.build(
                data = data,
                centerId = id,
                timeIndex = viewModel.timeIndex,
                allowedLabels = viewModel.relationFilter,
            )
        }
    }
    val showEgo = viewModel.egoPersonId != null && egoNetwork != null
    val showOverview = !showEgo &&
        viewModel.overviewMode &&
        viewModel.focusGroupId == null &&
        overview != null &&
        overview.groups.size > 1
    val onlyGroupIds = focusGroup?.memberIds?.toSet()
    val context = LocalContext.current
    var exportMenuOpen by remember { mutableStateOf(false) }
    var pendingPng by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPdf by remember { mutableStateOf<ByteArray?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var edgeInfo by remember { mutableStateOf<List<Relation>?>(null) }

    fun captureScreen(): Bitmap? {
        val activity = context as? Activity ?: return null
        val view = activity.window.decorView
        if (view.width <= 0 || view.height <= 0) return null
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
            view.draw(Canvas(it))
        }
    }

    fun Bitmap.pngBytes(): ByteArray {
        val out = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

    fun Bitmap.pdfBytes(): ByteArray {
        val pdf = PdfDocument()
        val pageWidth = 1240
        val pageHeight = (height.toFloat() * pageWidth / width).toInt().coerceAtLeast(1)
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        page.canvas.drawColor(android.graphics.Color.WHITE)
        page.canvas.drawBitmap(
            this,
            null,
            RectF(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    val pngSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        val bytes = pendingPng
        pendingPng = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("无法写入文件")
            }.onSuccess { Toast.makeText(context, "图片已导出", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val pdfSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val bytes = pendingPdf
        pendingPdf = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("无法写入文件")
            }.onSuccess { Toast.makeText(context, "PDF 已导出", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val colors = RelTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val palette = remember(colors) {
        GraphPalette(
            edgeDefault = colors.textTertiary.copy(alpha = 0.6f),
            accent = colors.accent,
            textPrimary = colors.textPrimary,
            textSecondary = colors.textSecondary,
            textTertiary = colors.textTertiary,
            background = colors.background,
            line = colors.line,
            warning = colors.warning,
            onRingDark = colors.onRingDark,
            onRingLight = colors.onRingLight,
        )
    }

    val selectedEdgeIds = edgeInfo?.map { it.id }?.toSet().orEmpty()
    val visuals = remember(
        data,
        viewModel.filter,
        viewModel.selectedPersonId,
        viewModel.timeIndex,
        palette,
        viewModel.focusOnly,
        onlyGroupIds,
        viewModel.relationFilter,
        viewModel.mergeParallelEdges,
        selectedEdgeIds,
    ) {
        GraphVisualsBuilder.build(
            data = data,
            filter = viewModel.filter,
            selectedId = viewModel.selectedPersonId,
            timeIndex = viewModel.timeIndex,
            palette = palette,
            imageStore = container.imageStore,
            focusOnly = viewModel.focusOnly,
            onlyPersonIds = onlyGroupIds,
            allowedRelationLabels = viewModel.relationFilter,
            mergeParallelEdges = viewModel.mergeParallelEdges,
            selectedRelationIds = selectedEdgeIds,
        )
    }

    // 相机需要知道屏幕密度：世界坐标是 dp，绘制与手势都在 px
    LaunchedEffect(density) {
        viewModel.camera.updateDensity(density.density)
    }

    // 力导向帧循环：静止时等待温度重置信号，避免空转
    LaunchedEffect(viewModel) {
        var last = 0L
        while (isActive) {
            if (viewModel.isSettled()) {
                snapshotFlow { viewModel.layout.alpha }.first { it > 0.5f }
                last = 0L
            }
            withFrameNanos { now ->
                val dt = if (last == 0L) {
                    0f
                } else {
                    ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                last = now
                viewModel.onFrame(dt)
            }
        }
    }

    // 选中后把镜头平移到该节点，缩放不小于 1
    LaunchedEffect(viewModel.selectedPersonId) {
        val id = viewModel.selectedPersonId ?: return@LaunchedEffect
        val node = viewModel.layout.node(id) ?: return@LaunchedEffect
        viewModel.camera.animateTo(node.position, max(viewModel.camera.scale, 1f))
    }

    // 首次进入时把全部节点放进视口
    var didFit by remember(graphId) { mutableStateOf(false) }
    LaunchedEffect(data.persons.isNotEmpty()) {
        if (didFit || data.persons.isEmpty()) return@LaunchedEffect
        snapshotFlow { viewModel.camera.viewportSize.width }.first { it > 0f }
        viewModel.camera.updateDensity(density.density)
        while (viewModel.layout.bounds() == null) delay(16)
        fitBubbles(viewModel, viewModel.camera, density)
        // 力导向会继续移动节点；等它基本稳定后再适配一次，避免进入图谱时气泡在屏幕外
        delay(1200)
        fitBubbles(viewModel, viewModel.camera, density)
        didFit = true
    }

    val displayStructure = remember(data, visuals.visiblePersonIds, viewModel.bubbleStructure, viewModel.focusOnly, viewModel.focusGroupId) {
        if (viewModel.focusOnly || viewModel.focusGroupId != null) {
            BubbleLayout.structure(
                field = data.clusterField,
                options = data.options,
                persons = data.persons.filter { it.id in visuals.visiblePersonIds },
                values = data.values,
            )
        } else {
            viewModel.bubbleStructure
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying, data.timePoints.size) {
        if (!isPlaying) return@LaunchedEffect
        while (isPlaying) {
            delay(1200)
            val last = data.timePoints.lastIndex
            if (viewModel.timeIndex >= last) {
                isPlaying = false
                break
            }
            viewModel.setTime(viewModel.timeIndex + 1)
        }
    }

    // 下钻到某个组时，把镜头适配到该组成员
    LaunchedEffect(focusGroup?.optionId) {
        val group = focusGroup ?: return@LaunchedEffect
        delay(250)
        val ids = group.memberIds.toSet()
        val nodes = viewModel.layout.nodes().filter { it.id in ids }
        if (nodes.isEmpty()) return@LaunchedEffect
        var left = nodes.minOf { it.x } - GraphMetrics.NODE_RADIUS
        var top = nodes.minOf { it.y } - GraphMetrics.NODE_RADIUS
        var right = nodes.maxOf { it.x } + GraphMetrics.NODE_RADIUS
        var bottom = nodes.maxOf { it.y } + GraphMetrics.NODE_RADIUS
        viewModel.camera.fitBounds(
            bounds = ForceLayout.RectF(left, top, right, bottom),
            paddingPx = with(density) { 24.dp.toPx() },
            nodeRadius = GraphMetrics.NODE_RADIUS,
        )
    }
    LaunchedEffect(overview, viewModel.focusGroupId) {
        if (viewModel.focusGroupId != null && focusGroup == null) {
            viewModel.closeGroup()
        }
    }
    val pendingCount = data.pendingItems().size
    val connectFromPerson = data.person(viewModel.connectFromId)
    val selectedPerson = data.person(viewModel.selectedPersonId)

    Column(modifier = Modifier.fillMaxSize()) {
        BackHandler(enabled = showEgo) {
            edgeInfo = null
            viewModel.closeEgo()
        }
        BackHandler(enabled = !showEgo && viewModel.focusGroupId != null) {
            viewModel.closeGroup()
        }

        RelTopBar(
            title = data.graph?.name ?: "图谱",
            onBack = {
                when {
                    showEgo -> {
                        edgeInfo = null
                        viewModel.closeEgo()
                    }
                    viewModel.focusGroupId != null -> viewModel.closeGroup()
                    else -> onBack()
                }
            },
            actions = {
                if (pendingCount > 0) {
                    PendingButton(count = pendingCount, onClick = onPending)
                }
                Box {
                    RelIconButton(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = "更多",
                        onClick = { exportMenuOpen = true },
                    )
                    DropdownMenu(
                        expanded = exportMenuOpen,
                        onDismissRequest = { exportMenuOpen = false },
                        containerColor = colors.surface,
                    ) {
                        if (!showEgo && overview != null && overview.groups.size > 1) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when {
                                            viewModel.focusGroupId != null -> "返回分组总览"
                                            viewModel.overviewMode -> "人物视图"
                                            else -> "分组总览"
                                        },
                                        color = colors.textPrimary,
                                    )
                                },
                                onClick = {
                                    exportMenuOpen = false
                                    when {
                                        viewModel.focusGroupId != null -> viewModel.closeGroup()
                                        viewModel.overviewMode -> viewModel.exitOverview()
                                        else -> viewModel.enterOverview()
                                    }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("导出图片", color = colors.textPrimary) },
                            onClick = {
                                exportMenuOpen = false
                                scope.launch {
                                    delay(120)
                                    val bitmap = captureScreen()
                                    if (bitmap == null) {
                                        Toast.makeText(context, "导出失败：无法截取画布", Toast.LENGTH_SHORT).show()
                                    } else {
                                        pendingPng = bitmap.pngBytes()
                                        pngSaver.launch("关系图谱.png")
                                    }
                                }
                            },
                        )
                        if (!showOverview && !showEgo) {
                            DropdownMenuItem(
                                text = { Text("查找人物", color = colors.textPrimary) },
                                onClick = {
                                    exportMenuOpen = false
                                    showSearch = true
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (viewModel.focusOnly) "显示全部人物" else "只看邻居",
                                        color = colors.textPrimary,
                                    )
                                },
                                onClick = {
                                    exportMenuOpen = false
                                    viewModel.toggleFocusOnly()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("关系类型", color = colors.textPrimary) },
                                onClick = {
                                    exportMenuOpen = false
                                    viewModel.openRelationFilter()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (viewModel.mergeParallelEdges) "展开同对关系" else "合并同对关系",
                                        color = colors.textPrimary,
                                    )
                                },
                                onClick = {
                                    exportMenuOpen = false
                                    viewModel.toggleMergeParallelEdges()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("导出 PDF", color = colors.textPrimary) },
                            onClick = {
                                exportMenuOpen = false
                                scope.launch {
                                    delay(120)
                                    val bitmap = captureScreen()
                                    if (bitmap == null) {
                                        Toast.makeText(context, "导出失败：无法截取画布", Toast.LENGTH_SHORT).show()
                                    } else {
                                        pendingPdf = bitmap.pdfBytes()
                                        pdfSaver.launch("关系图谱.pdf")
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )

        if (showEgo && egoNetwork != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RelChip(text = "← 返回图谱", onClick = {
                    edgeInfo = null
                    viewModel.closeEgo()
                })
                Text(
                    text = "${data.person(egoNetwork.centerId)?.name.orEmpty()} · 关系图",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        } else if (focusGroup != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RelChip(text = "← 总览", onClick = viewModel::closeGroup)
                Text(
                    text = "${focusGroup.label} · ${focusGroup.memberIds.size} 人",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
        if (!showOverview && !showEgo && viewModel.relationFilter.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RelChip(
                    text = "关系筛选 · ${viewModel.relationFilter.size} 类 ×",
                    selected = true,
                    onClick = viewModel::clearRelationFilter,
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showEgo && egoNetwork != null) {
                EgoCanvas(
                    network = egoNetwork,
                    data = data,
                    imageStore = container.imageStore,
                    palette = palette,
                    onSwitchPerson = { id ->
                        edgeInfo = null
                        viewModel.switchEgo(id)
                    },
                    onTapEdge = { relations -> edgeInfo = relations },
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (showOverview) {
                GroupOverviewCanvas(
                    overview = overview,
                    palette = palette,
                    onGroupTap = viewModel::enterGroup,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                GraphCanvas(
                    visuals = visuals,
                    structure = displayStructure,
                    camera = viewModel.camera,
                    layout = viewModel.layout,
                    selectedId = viewModel.selectedPersonId,
                    palette = palette,
                    backgroundColor = colors.background,
                    onTapNode = { personId ->
                        edgeInfo = null
                        val request = viewModel.onNodeTap(personId)
                        if (request != null) onNewRelation(request.fromId, request.toId)
                    },
                    onTapEdge = { relations ->
                        val center = viewModel.selectedPersonId
                            ?: relations.firstOrNull()?.fromId
                        if (center != null) {
                            edgeInfo = null
                            viewModel.openEgo(center)
                        } else {
                            edgeInfo = relations
                        }
                    },
                    onTapBlank = {
                        edgeInfo = null
                        viewModel.clearSelection()
                    },
                    onDragStart = viewModel::onNodeDragStart,
                    onDragEnd = viewModel::onNodeDragEnd,
                    onDragFinished = {},
                )
            }

            if (!showEgo && !showOverview && connectFromPerson != null) {
                ConnectBanner(
                    personName = connectFromPerson.name,
                    onCancel = viewModel::cancelConnect,
                )
            }

            if (!showEgo && !showOverview && data.persons.isEmpty() && data.graph != null) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    RelEmptyState(
                        title = "这张图谱还没有人物",
                        hint = "点下方「人物」添加第一个人物",
                    )
                }
            }
        }

        if (data.timePoints.isEmpty()) {
            AddTimelineButton(onClick = onTimeline)
        } else {
            TimeSliderBar(
                timePoints = data.timePoints,
                index = viewModel.timeIndex,
                isPlaying = isPlaying,
                onChange = {
                    isPlaying = false
                    viewModel.setTime(it)
                },
                onTogglePlay = {
                    if (!isPlaying && viewModel.timeIndex >= data.timePoints.lastIndex) {
                        viewModel.setTime(0)
                    }
                    isPlaying = !isPlaying
                },
                onSettings = {
                    isPlaying = false
                    onTimeline()
                },
            )
        }

        if (!showEgo) {
            GraphToolbar(
                onAddPerson = {
                scope.launch {
                    val id = container.personRepository.create(graphId, "新人物")
                    onEditPerson(id)
                }
            },
            onFilter = viewModel::openFilter,
            onFields = onFields,
            onTimeline = onTimeline,
                filterActive = !viewModel.filter.isEmpty(),
            )
        }
    }

    if (viewModel.showRelationFilter) {
        val labels = data.relations
            .map { it.label }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        RelationFilterDialog(
            labels = labels,
            selected = viewModel.relationFilter,
            onToggle = viewModel::toggleRelationLabel,
            onClear = viewModel::clearRelationFilter,
            onDismiss = viewModel::closeRelationFilter,
        )
    }

    edgeInfo?.let { relations ->
        RelationInfoDialog(
            relations = relations,
            data = data,
            onDismiss = { edgeInfo = null },
        )
    }
    if (showSearch) {
        PersonSearchDialog(
            persons = focusGroup?.let { group ->
                data.persons.filter { it.id in group.memberIds }
            } ?: data.persons,
            onSelect = { id ->
                viewModel.select(id)
                showSearch = false
            },
            onDismiss = { showSearch = false },
        )
    }

    if (viewModel.showFilter) {
        FilterDialog(
            data = data,
            filter = viewModel.filter,
            onToggle = viewModel::toggleFilterOption,
            onClear = viewModel::clearFilter,
            onDismiss = viewModel::closeFilter,
        )
    }

    if (viewModel.showPersonWindow && selectedPerson != null) {
        PersonDisplayDialog(
            data = data,
            person = selectedPerson,
            avatarModel = avatarModel(selectedPerson, container),
            onDismiss = viewModel::closePersonWindow,
            onAddRelation = { viewModel.startConnect(selectedPerson.id) },
            onDetail = {
                viewModel.closePersonWindow()
                onEditPerson(selectedPerson.id)
            },
            onEgo = {
                viewModel.openEgo(selectedPerson.id)
            },
            onOpenPerson = { otherId -> viewModel.select(otherId) },
        )
    }

}


private fun fitBubbles(
    viewModel: GraphViewModel,
    camera: CameraState,
    density: Density,
) {
    val nodes = viewModel.layout.nodes()
    if (nodes.isEmpty()) return
    val positions = nodes.associate { it.id to it.position }
    val circles = BubbleLayout.circles(viewModel.bubbleStructure, positions)
    var left = nodes.minOf { it.x } - GraphMetrics.NODE_RADIUS
    var top = nodes.minOf { it.y } - GraphMetrics.NODE_RADIUS
    var right = nodes.maxOf { it.x } + GraphMetrics.NODE_RADIUS
    var bottom = nodes.maxOf { it.y } + GraphMetrics.NODE_RADIUS
    circles.forEach { circle ->
        left = min(left, circle.center.x - circle.radius - 36f)
        top = min(top, circle.center.y - circle.radius - 36f)
        right = maxOf(right, circle.center.x + circle.radius + 36f)
        bottom = maxOf(bottom, circle.center.y + circle.radius + 36f)
    }
    camera.fitBounds(
        bounds = ForceLayout.RectF(left, top, right, bottom),
        paddingPx = with(density) { 16.dp.toPx() },
        nodeRadius = 0f,
    )
}
private fun avatarModel(
    person: Person,
    container: com.diy.relgraph.AppContainer,
): Any? = person.avatarPath?.let { path ->
    if (container.imageStore.exists(path)) container.imageStore.absoluteFile(path) else null
}
