package com.diy.relgraph.ui.graph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.graph.GraphMetrics
import com.diy.relgraph.graph.GraphPalette
import com.diy.relgraph.graph.GraphVisualsBuilder
import com.diy.relgraph.graph.GraphCanvas
import com.diy.relgraph.ui.components.RelChip
import com.diy.relgraph.ui.components.RelEmptyState
import com.diy.relgraph.ui.components.RelTopBar
import com.diy.relgraph.ui.graph.AddTimelineButton
import com.diy.relgraph.ui.localContainer
import com.diy.relgraph.ui.theme.RelTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlin.math.max

@Composable
fun GraphScreen(
    graphId: String,
    onBack: () -> Unit,
    onAddPerson: () -> Unit,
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
    val colors = RelTheme.colors
    val density = LocalDensity.current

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

    val visuals = remember(data, viewModel.filter, viewModel.selectedPersonId, viewModel.timeIndex, palette) {
        GraphVisualsBuilder.build(
            data = data,
            filter = viewModel.filter,
            selectedId = viewModel.selectedPersonId,
            timeIndex = viewModel.timeIndex,
            palette = palette,
            imageStore = container.imageStore,
        )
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

    // 相机需要知道屏幕密度：世界坐标是 dp，绘制与手势都在 px
    LaunchedEffect(density) {
        viewModel.camera.updateDensity(density.density)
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
        viewModel.camera.fitBounds(
            bounds = viewModel.layout.bounds(),
            paddingPx = with(density) { 40.dp.toPx() },
            nodeRadius = GraphMetrics.NODE_RADIUS,
        )
        didFit = true
    }

    val pendingCount = data.pendingItems().size
    val connectFromPerson = data.person(viewModel.connectFromId)
    val selectedPerson = data.person(viewModel.selectedPersonId)

    Column(modifier = Modifier.fillMaxSize()) {
        RelTopBar(
            title = data.graph?.name ?: "图谱",
            onBack = onBack,
            actions = {
                if (pendingCount > 0) {
                    RelChip(
                        text = "$pendingCount 个待处理",
                        onClick = onPending,
                        modifier = Modifier.padding(end = 4.dp),
                        leading = {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    )
                }
                Box {
                    IconButton(onClick = viewModel::openFilter) {
                        Icon(
                            imageVector = Icons.Outlined.FilterAlt,
                            contentDescription = "筛选",
                            tint = if (viewModel.filter.isEmpty()) colors.textSecondary else colors.accent,
                        )
                    }
                    if (!viewModel.filter.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-8).dp, y = 8.dp)
                                .size(6.dp)
                                .background(colors.accent, CircleShape),
                        )
                    }
                }
                IconButton(onClick = onFields) {
                    Icon(
                        imageVector = Icons.Outlined.AccountTree,
                        contentDescription = "字段管理",
                        tint = colors.textSecondary,
                    )
                }
                IconButton(onClick = onAddPerson) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "新增人物",
                        tint = colors.accent,
                    )
                }
            },
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            GraphCanvas(
                visuals = visuals,
                data = data,
                camera = viewModel.camera,
                layout = viewModel.layout,
                selectedId = viewModel.selectedPersonId,
                palette = palette,
                backgroundColor = colors.background,
                onTapNode = { personId ->
                    val request = viewModel.onNodeTap(personId)
                    if (request != null) onNewRelation(request.fromId, request.toId)
                },
                onTapBlank = viewModel::clearSelection,
                onDragStart = viewModel::onNodeDragStart,
                onDragEnd = viewModel::onNodeDragEnd,
                onDragFinished = {},
            )

            if (connectFromPerson != null) {
                ConnectBanner(
                    personName = connectFromPerson.name,
                    onCancel = viewModel::cancelConnect,
                )
            }

            if (data.persons.isEmpty() && data.graph != null) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    RelEmptyState(
                        title = "这张图谱还没有人物",
                        hint = "点右上角「＋」添加第一个人物",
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
                onChange = viewModel::setTime,
                onSettings = onTimeline,
            )
        }
    }

    if (viewModel.showFilter) {
        FilterSheet(
            data = data,
            filter = viewModel.filter,
            onToggle = viewModel::toggleFilterOption,
            onClear = viewModel::clearFilter,
            onDismiss = viewModel::closeFilter,
        )
    }

    if (viewModel.showPersonCard && selectedPerson != null) {
        PersonCardSheet(
            data = data,
            person = selectedPerson,
            avatarModel = avatarModel(selectedPerson, container),
            onDismiss = viewModel::closeCard,
            onEdit = { onEditPerson(selectedPerson.id) },
            onDetail = viewModel::openDetail,
            onAddRelation = { viewModel.startConnect(selectedPerson.id) },
            onOpenPerson = { otherId -> viewModel.select(otherId) },
        )
    }

    if (viewModel.showDetail && selectedPerson != null) {
        PersonDetailSheet(
            data = data,
            person = selectedPerson,
            avatarModel = avatarModel(selectedPerson, container),
            fullImageModel = selectedPerson.fullImagePath?.let { path ->
                if (container.imageStore.exists(path)) container.imageStore.absoluteFile(path) else null
            },
            onDismiss = viewModel::closeDetail,
            onEdit = { onEditPerson(selectedPerson.id) },
        )
    }
}

private fun avatarModel(
    person: Person,
    container: com.diy.relgraph.AppContainer,
): Any? = person.avatarPath?.let { path ->
    if (container.imageStore.exists(path)) container.imageStore.absoluteFile(path) else null
}
