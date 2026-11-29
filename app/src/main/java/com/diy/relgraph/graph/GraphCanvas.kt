package com.diy.relgraph.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.diy.relgraph.data.entity.Relation

import kotlin.math.abs

/**
 * 自绘的图谱画布：平移、缩放、节点拖动、点击选中。
 * 视角动画和力导向的帧循环由页面负责，这里只负责绘制与手势。
 */
@Composable
fun GraphCanvas(
    visuals: GraphVisuals,
    structure: BubbleStructure,
    camera: CameraState,
    layout: ForceLayout,
    selectedId: String?,
    palette: GraphPalette,
    backgroundColor: Color,
    onTapNode: (String) -> Unit,
    onTapEdge: (List<Relation>) -> Unit,
    onTapBlank: () -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: (String) -> Unit,
    onDragFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val currentOnTapNode by rememberUpdatedState(onTapNode)
    val currentOnTapEdge by rememberUpdatedState(onTapEdge)
    val currentOnTapBlank by rememberUpdatedState(onTapBlank)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragFinished by rememberUpdatedState(onDragFinished)

    Box(modifier = modifier.background(backgroundColor)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { size ->
                    camera.setViewport(Size(size.width.toFloat(), size.height.toFloat()))
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop

                    fun hitTest(position: Offset): String? {
                        val threshold = GraphMetrics.NODE_RADIUS * camera.zoom + 4.dp.toPx()
                        var best: String? = null
                        var bestDistance = Float.MAX_VALUE
                        layout.nodes().forEach { node ->
                            val distance =
                                (camera.worldToScreen(node.position) - position).getDistance()
                            if (distance <= threshold && distance < bestDistance) {
                                best = node.id
                                bestDistance = distance
                            }
                        }
                        return best
                    }

                    fun hitTestEdge(position: Offset): EdgeVisual? {
                        val threshold = 18.dp.toPx()
                        var best: EdgeVisual? = null
                        var bestDistance = Float.MAX_VALUE
                        visuals.edges.forEach { edge ->
                            val fromNode = layout.node(edge.fromId) ?: return@forEach
                            val toNode = layout.node(edge.toId) ?: return@forEach
                            val a = camera.worldToScreen(fromNode.position)
                            val b = camera.worldToScreen(toNode.position)
                            val ab = b - a
                            val ap = position - a
                            val lengthSquared = ab.x * ab.x + ab.y * ab.y
                            if (lengthSquared < 1f) return@forEach
                            val t = ((ap.x * ab.x + ap.y * ab.y) / lengthSquared)
                                .coerceIn(0f, 1f)
                            val closest = a + ab * t
                            val distance = (position - closest).getDistance()
                            if (distance <= threshold && distance < bestDistance) {
                                best = edge
                                bestDistance = distance
                            }
                        }
                        return best
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                        var hitId = hitTest(down.position)
                        var dragging = false
                        var transformed = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break

                            if (pressedCount >= 2) {
                                // 双指缩放 + 平移
                                if (dragging) {
                                    hitId?.let {
                                        layout.endDrag(it)
                                        currentOnDragEnd(it)
                                        currentOnDragFinished()
                                    }
                                    dragging = false
                                    hitId = null
                                }
                                transformed = true
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (abs(zoom - 1f) > 0.001f) camera.zoomAround(centroid, zoom)
                                if (pan != Offset.Zero) camera.pan(pan)
                                event.changes.forEach { it.consume() }
                            } else {
                                val change = event.changes.first()
                                val delta = change.position - change.previousPosition
                                if (hitId != null) {
                                    if (!dragging &&
                                        (change.position - down.position).getDistance() > touchSlop
                                    ) {
                                        dragging = true
                                        currentOnDragStart(hitId!!)
                                        layout.beginDrag(hitId!!)
                                    }
                                    if (dragging) {
                                        val node = layout.node(hitId!!)
                                        if (node != null) {
                                            val worldDelta = camera.worldDelta(delta)
                                            layout.dragTo(
                                                hitId!!,
                                                node.x + worldDelta.x,
                                                node.y + worldDelta.y,
                                            )
                                        }
                                        if (delta != Offset.Zero) change.consume()
                                    }
                                } else if (delta != Offset.Zero) {
                                    // 单指拖动空白处：平移
                                    transformed = true
                                    camera.pan(delta)
                                    change.consume()
                                }
                            }
                        }

                        if (dragging && hitId != null) {
                            layout.endDrag(hitId!!)
                            currentOnDragEnd(hitId!!)
                            currentOnDragFinished()
                        } else if (!transformed) {
                            val tapped = hitTest(down.position)
                            if (tapped != null) {
                                currentOnTapNode(tapped)
                            } else {
                                val edge = hitTestEdge(down.position)
                                if (edge != null) {
                                    currentOnTapEdge(edge.relations)
                                } else {
                                    currentOnTapBlank()
                                }
                            }
                        }
                    }
                },
        ) {
            // 读取 frame，保证每个物理帧都会重绘
            @Suppress("UNUSED_EXPRESSION")
            layout.frame

            val positionMap = HashMap<String, Offset>(layout.size() * 2)
            layout.nodes().forEach { node -> positionMap[node.id] = node.position }

            val clusters = if (structure.groups.isNotEmpty()) {
                BubbleLayout.circles(structure, positionMap)
            } else {
                emptyList()
            }
            if (clusters.isNotEmpty()) {
                with(NodeRenderer) {
                    drawClusterBodies(clusters, camera, palette)
                }
            }

            val showNames = camera.scale >= GraphMetrics.LABEL_HIDE_BELOW_SCALE
            val showEdgeLabels = camera.scale >= GraphMetrics.EDGE_LABEL_MIN_SCALE

            visuals.edges.forEach { edge ->
                val from = positionMap[edge.fromId] ?: return@forEach
                val to = positionMap[edge.toId] ?: return@forEach
                with(NodeRenderer) {
                    drawEdge(
                        edge = edge,
                        fromWorld = from,
                        toWorld = to,
                        camera = camera,
                        palette = palette,
                        textMeasurer = textMeasurer,
                        showLabel = showEdgeLabels,
                    )
                }
            }

            visuals.nodes.forEach { node ->
                val position = positionMap[node.id] ?: return@forEach
                with(NodeRenderer) {
                    drawNode(
                        node = node,
                        position = position,
                        camera = camera,
                        palette = palette,
                        textMeasurer = textMeasurer,
                        selected = node.id == selectedId,
                    )
                }
            }

            // 名字统一在节点之后绘制，避免被相邻节点盖住
            if (showNames) {
                visuals.nodes.forEach { node ->
                    val position = positionMap[node.id] ?: return@forEach
                    with(NodeRenderer) {
                        drawNodeName(
                            node = node,
                            position = position,
                            camera = camera,
                            palette = palette,
                            textMeasurer = textMeasurer,
                        )
                    }
                }
            }

            // 组标签最后画，挂在泡泡上沿，不会被节点或节点名盖住
            if (clusters.isNotEmpty()) {
                with(NodeRenderer) {
                    drawClusterLabels(clusters, camera, palette, textMeasurer)
                }
            }
        }
    }
}
