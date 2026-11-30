package com.diy.relgraph.ui.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.relgraph.data.entity.Person
import com.diy.relgraph.data.entity.Relation
import com.diy.relgraph.data.model.GraphData
import com.diy.relgraph.domain.ColorRules
import com.diy.relgraph.graph.EgoDirection
import com.diy.relgraph.graph.EgoNetwork
import com.diy.relgraph.graph.EgoNeighbor
import com.diy.relgraph.graph.GraphPalette
import com.diy.relgraph.ui.components.RelIconButton
import com.diy.relgraph.ui.theme.RelTheme
import com.diy.relgraph.util.ImageStore
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class EgoNodeVisual(
    val person: Person,
    val center: Offset,
    val radius: Float,
    val ringColor: Color,
    val avatar: ImageBitmap?,
    val initial: String,
    val initialColor: Color,
    val isCenter: Boolean,
    val labelDirection: Offset = Offset(0f, 1f),
)

private data class EgoEdgeVisual(
    val neighbor: EgoNeighbor,
    val from: Offset,
    val to: Offset,
    val label: String,
    val showLabel: Boolean,
)

/**
 * 单人关系图：中心人物 + 一跳邻居环形排列。
 * 邻居多时最多显示 28 个，超出部分提示返回总图看；点邻居切换中心。
 */
@Composable
fun EgoCanvas(
    network: EgoNetwork,
    data: GraphData,
    imageStore: ImageStore,
    palette: GraphPalette,
    onSwitchPerson: (String) -> Unit,
    onTapEdge: (List<Relation>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val currentScale by rememberUpdatedState(scale)
    val currentPan by rememberUpdatedState(pan)

    LaunchedEffect(network.centerId) {
        scale = 1f
        pan = Offset.Zero
    }

    fun clampPan(value: Offset, s: Float): Offset {
        if (size.width == 0 || size.height == 0) return Offset.Zero
        val maxX = (s - 1f) * size.width / 2f
        val maxY = (s - 1f) * size.height / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    fun zoomBy(factor: Float) {
        val next = (scale * factor).coerceIn(1f, 3f)
        scale = next
        pan = if (next <= 1.001f) Offset.Zero else clampPan(pan, next)
    }

    fun resetZoom() {
        scale = 1f
        pan = Offset.Zero
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 3f)
        scale = next
        pan = if (next <= 1.001f) Offset.Zero else clampPan(pan + panChange, next)
    }
    val centerPerson = data.person(network.centerId)
    if (centerPerson == null) return

    val edgeFieldId = data.edgeColorField?.id
    val avatarById = remember(network) {
        buildMap {
            put(centerPerson.id, imageStore.loadBitmap(centerPerson.avatarPath, maxSize = 128)?.asImageBitmap())
            network.neighbors.forEach { neighbor ->
                val person = data.person(neighbor.personId)
                put(neighbor.personId, imageStore.loadBitmap(person?.avatarPath, maxSize = 96)?.asImageBitmap())
            }
        }
    }

    val geometry = remember(network, size, density) {
        if (size.width == 0 || size.height == 0) return@remember null
        val center = Offset(size.width / 2f, size.height / 2f)
        val neighborRadius = with(density) { 22.dp.toPx() }
        val centerRadius = with(density) { 32.dp.toPx() }
        val gap = with(density) { 12.dp.toPx() }
        val maxR = min(size.width, size.height) / 2f - neighborRadius - with(density) { 30.dp.toPx() }
        if (maxR <= centerRadius + with(density) { 36.dp.toPx() }) {
            return@remember EgoGeometry(
                center = center,
                centerRadius = centerRadius,
                nodes = emptyList(),
                edges = emptyList(),
                hidden = network.neighbors.size,
            )
        }
        // 邻居少时把环拉大，给线段和名字留空间；邻居多时退回两圈。
        val sparse = network.neighbors.size <= 6
        val innerR = maxR * if (sparse) 0.80f else 0.62f
        val outerR = maxR * 0.98f
        val nodeStep = neighborRadius * 2 + gap
        val capacityInner = max(6, floor(2 * PI * innerR / nodeStep).toInt())
        val capacityOuter = max(6, floor(2 * PI * outerR / nodeStep).toInt())
        val shown = network.neighbors.take(min(28, capacityInner + capacityOuter))
        val innerCount = min(shown.size, capacityInner)
        val inner = shown.take(innerCount)
        val outer = shown.drop(innerCount)

        fun position(index: Int, count: Int, radius: Float): Offset {
            val angle = -PI / 2 + 2 * PI * index / count
            return center + Offset(
                (cos(angle) * radius).toFloat(),
                (sin(angle) * radius).toFloat(),
            )
        }

        val nodeVisuals = mutableListOf<EgoNodeVisual>()
        val edgeVisuals = mutableListOf<EgoEdgeVisual>()
        listOf(inner to innerR, outer to outerR).forEach { (group, ringRadius) ->
            group.forEachIndexed { index, neighbor ->
                val person = data.person(neighbor.personId) ?: return@forEachIndexed
                val point = position(index, group.size, ringRadius)
                val ringHex = ColorRules.ringColor(person, edgeFieldId, data.options, data.values)
                val ringColor = Color(ColorRules.argb(ringHex))
                nodeVisuals += EgoNodeVisual(
                    person = person,
                    center = point,
                    radius = neighborRadius,
                    ringColor = ringColor,
                    avatar = avatarById[person.id],
                    initial = person.name.take(1).ifBlank { "?" },
                    initialColor = if (ColorRules.prefersDarkText(ringHex)) {
                        palette.onRingDark
                    } else {
                        palette.onRingLight
                    },
                    isCenter = false,
                    labelDirection = run {
                        val lx = point.x - center.x
                        val ly = point.y - center.y
                        val length = kotlin.math.sqrt(lx * lx + ly * ly).coerceAtLeast(0.01f)
                        Offset(lx / length, ly / length)
                    },
                )
                val dx = point.x - center.x
                val dy = point.y - center.y
                val length = kotlin.math.sqrt(dx * dx + dy * dy)
                val start = center + Offset(dx / length * centerRadius, dy / length * centerRadius)
                val end = point - Offset(dx / length * neighborRadius, dy / length * neighborRadius)
                val single = neighbor.relations.singleOrNull()
                edgeVisuals += EgoEdgeVisual(
                    neighbor = neighbor,
                    from = start,
                    to = end,
                    label = when {
                        neighbor.relations.size > 1 -> "×${neighbor.relations.size}"
                        single != null -> single.label
                        else -> ""
                    },
                    showLabel = false,
                )
            }
        }
        val centerHex = ColorRules.ringColor(centerPerson, edgeFieldId, data.options, data.values)
        EgoGeometry(
            center = center,
            centerRadius = centerRadius,
            nodes = nodeVisuals,
            edges = edgeVisuals,
            hidden = network.neighbors.size - shown.size,
            centerVisual = EgoNodeVisual(
                person = centerPerson,
                center = center,
                radius = centerRadius,
                ringColor = Color(ColorRules.argb(centerHex)),
                avatar = avatarById[centerPerson.id],
                initial = centerPerson.name.take(1).ifBlank { "?" },
                initialColor = if (ColorRules.prefersDarkText(centerHex)) {
                    palette.onRingDark
                } else {
                    palette.onRingLight
                },
                isCenter = true,
                labelDirection = Offset(0f, -1f),
            ),
        )
    }

    Box(modifier = modifier.onSizeChanged { size = it }) {
        val geo = geometry

        fun toScreen(point: Offset): Offset = geo?.let {
            it.center + (point - it.center) * currentScale + currentPan
        } ?: point

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .transformable(transformState)
                .pointerInput(geo) {
                    detectTapGestures { tap ->
                        val g = geo ?: return@detectTapGestures
                        val hit = g.nodes.firstOrNull {
                            val center = g.center + (it.center - g.center) * currentScale + currentPan
                            (tap - center).getDistance() <= it.radius * currentScale + 4.dp.toPx()
                        }
                        if (hit != null) {
                            onSwitchPerson(hit.person.id)
                        } else {
                            val threshold = 18.dp.toPx()
                            val edge = g.edges.firstOrNull { edge ->
                                val a = toScreen(edge.from)
                                val b = toScreen(edge.to)
                                val ab = b - a
                                val ap = tap - a
                                val lengthSquared = ab.x * ab.x + ab.y * ab.y
                                if (lengthSquared < 1f) return@firstOrNull false
                                val t = ((ap.x * ab.x + ap.y * ab.y) / lengthSquared)
                                    .coerceIn(0f, 1f)
                                (tap - (a + ab * t)).getDistance() <= threshold
                            }
                            if (edge != null) onTapEdge(edge.neighbor.relations)
                        }
                    }
                },
        ) {
            if (geo == null) return@Canvas
            geo.edges.forEach { edge ->
                val start = toScreen(edge.from)
                val end = toScreen(edge.to)
                drawLine(
                    color = palette.edgeDefault.copy(alpha = 0.65f),
                    start = start,
                    end = end,
                    strokeWidth = 1.2.dp.toPx() * currentScale.coerceIn(1f, 2f),
                )
                when (edge.neighbor.direction) {
                    EgoDirection.OUT -> drawArrowHead(end, start, palette.edgeDefault)
                    EgoDirection.IN -> drawArrowHead(start, end, palette.edgeDefault)
                    EgoDirection.BOTH -> {
                        drawArrowHead(end, start, palette.edgeDefault)
                        drawArrowHead(start, end, palette.edgeDefault)
                    }
                    EgoDirection.NONE -> Unit
                }
                if (edge.label.isNotBlank() && edge.showLabel) {
                    drawEdgeLabel(
                        text = edge.label,
                        midpoint = toScreen(edge.from + (edge.to - edge.from) * 0.55f),
                        palette = palette,
                        textMeasurer = textMeasurer,
                    )
                }
            }
            geo.centerVisual?.let {
                drawEgoNode(
                    it.copy(center = toScreen(it.center), radius = it.radius * currentScale),
                    palette,
                    textMeasurer,
                )
            }
            geo.nodes.forEach {
                drawEgoNode(
                    it.copy(center = toScreen(it.center), radius = it.radius * currentScale),
                    palette,
                    textMeasurer,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            RelIconButton(
                icon = Icons.Outlined.Remove,
                contentDescription = "缩小",
                onClick = { zoomBy(1f / 1.25f) },
            )
            RelIconButton(
                icon = Icons.Outlined.Add,
                contentDescription = "放大",
                onClick = { zoomBy(1.25f) },
            )
            RelIconButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = "重置缩放",
                onClick = ::resetZoom,
            )
        }

        if (network.neighbors.isEmpty()) {
            Text(
                text = "当前时间点没有可见关系",
                style = RelTheme.typography.bodySmall,
                color = RelTheme.colors.textTertiary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 140.dp),
            )
        }
        Text(
            text = if ((geo?.hidden ?: 0) > 0) {
                "双指缩放 / 拖动 · 点邻居切换中心 · 另有 ${geo?.hidden} 人未显示"
            } else {
                "双指缩放 / 拖动 · 点邻居切换中心"
            },
            style = RelTheme.typography.labelSmall,
            color = RelTheme.colors.textTertiary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        )
    }
}
private data class EgoGeometry(
    val center: Offset,
    val centerRadius: Float,
    val nodes: List<EgoNodeVisual>,
    val edges: List<EgoEdgeVisual>,
    val hidden: Int,
    val centerVisual: EgoNodeVisual? = null,
)

private fun DrawScope.drawEgoNode(
    node: EgoNodeVisual,
    palette: GraphPalette,
    textMeasurer: TextMeasurer,
) {
    // 头像裁剪成圆
    val path = Path().apply {
        addOval(Rect(node.center - Offset(node.radius, node.radius), Size(node.radius * 2, node.radius * 2)))
    }
    clipPath(path) {
        val avatar = node.avatar
        if (avatar != null) {
            drawImage(
                image = avatar,
                dstOffset = IntOffset(
                    (node.center.x - node.radius).toInt(),
                    (node.center.y - node.radius).toInt(),
                ),
                dstSize = IntSize((node.radius * 2).toInt(), (node.radius * 2).toInt()),
            )
        } else {
            drawCircle(color = node.ringColor, radius = node.radius, center = node.center)
        }
    }
    drawCircle(
        color = node.ringColor,
        radius = node.radius,
        center = node.center,
        style = Stroke(width = if (node.isCenter) 2.dp.toPx() else 1.dp.toPx()),
    )
    if (node.avatar == null) {
        val initial = textMeasurer.measure(
            text = node.initial,
            style = TextStyle(fontSize = if (node.isCenter) 20.sp else 15.sp, color = node.initialColor),
        )
        drawText(
            initial,
            topLeft = Offset(
                node.center.x - initial.size.width / 2f,
                node.center.y - initial.size.height / 2f,
            ),
        )
    }
    if (node.isCenter) return

    val label = textMeasurer.measure(
        text = node.person.name,
        style = TextStyle(
            fontSize = if (node.isCenter) 14.sp else 12.sp,
            fontWeight = if (node.isCenter) FontWeight.Medium else FontWeight.Normal,
            color = palette.textPrimary,
        ),
    )
    val padX = 5.dp.toPx()
    val padY = 2.dp.toPx()
    val labelSize = Size(label.size.width + padX * 2, label.size.height + padY * 2)
    val direction = node.labelDirection
    val labelCenter = node.center + direction * (node.radius + 4.dp.toPx() + labelSize.height / 2f)
    val unclamped = Offset(
        labelCenter.x - labelSize.width / 2f,
        labelCenter.y - labelSize.height / 2f,
    )
    val topLeft = Offset(
        unclamped.x.coerceIn(0f, (size.width - labelSize.width).coerceAtLeast(0f)),
        unclamped.y.coerceIn(0f, (size.height - labelSize.height).coerceAtLeast(0f)),
    )
    drawRoundRect(
        color = palette.background.copy(alpha = 0.9f),
        topLeft = topLeft,
        size = labelSize,
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    drawText(label, topLeft = topLeft + Offset(padX, padY))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrowHead(
    tip: Offset,
    from: Offset,
    color: Color,
) {
    val angle = atan2(tip.y - from.y, tip.x - from.x)
    val len = 9.dp.toPx()
    val spread = 0.42f
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(
            tip.x - len * cos(angle - spread),
            tip.y - len * sin(angle - spread),
        )
        lineTo(
            tip.x - len * cos(angle + spread),
            tip.y - len * sin(angle + spread),
        )
        close()
    }
    drawPath(path, color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawEdgeLabel(
    text: String,
    midpoint: Offset,
    palette: GraphPalette,
    textMeasurer: TextMeasurer,
) {
    val measured = textMeasurer.measure(
        text = text,
        style = TextStyle(fontSize = 10.sp, color = palette.textSecondary),
    )
    val padX = 4.dp.toPx()
    val padY = 2.dp.toPx()
    val topLeft = Offset(
        midpoint.x - measured.size.width / 2f - padX,
        midpoint.y - measured.size.height / 2f - padY,
    )
    drawRoundRect(
        color = palette.background.copy(alpha = 0.9f),
        topLeft = topLeft,
        size = Size(measured.size.width + padX * 2, measured.size.height + padY * 2),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    drawText(measured, topLeft = topLeft + Offset(padX, padY))
}

private fun ImageBitmap?.asImageBitmap(): ImageBitmap? = this
