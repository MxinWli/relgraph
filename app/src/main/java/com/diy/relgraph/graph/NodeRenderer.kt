package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt

/**
 * 节点、连线、聚拢圆的绘制（开发说明 4.3、9.6）。
 * 所有坐标都是世界坐标（dp），绘制时通过 CameraState 转到屏幕。
 */
object NodeRenderer {

    /** 只画泡泡底色和描边；标签最后单独画，避免被节点盖住。 */
    fun DrawScope.drawClusterBodies(
        circles: List<BubbleCircle>,
        camera: CameraState,
        palette: GraphPalette,
    ) {
        circles.forEach { circle ->
            val center = camera.worldToScreen(circle.center)
            val radius = circle.radius * camera.zoom
            if (radius < 4f) return@forEach
            val alpha = if (circle.group.level == 1) 0.05f else 0.08f
            // 不透明混合色：父子圆重叠时不会叠加变深
            val fill = lerp(palette.background, palette.textPrimary, alpha)
            drawCircle(color = fill, radius = radius, center = center)
            val dash = if (circle.group.level == 2) {
                PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            } else {
                null
            }
            drawCircle(
                color = palette.line,
                radius = radius,
                center = center,
                style = Stroke(width = 1.dp.toPx(), pathEffect = dash),
            )
        }
    }

    fun DrawScope.drawClusterLabels(
        circles: List<BubbleCircle>,
        camera: CameraState,
        palette: GraphPalette,
        textMeasurer: TextMeasurer,
    ) {
        val placed = mutableListOf<Rect>()
        circles.forEach { circle ->
            val center = camera.worldToScreen(circle.center)
            val radius = circle.radius * camera.zoom
            if (radius < 4f) return@forEach
            val label = textMeasurer.measure(
                AnnotatedString(circle.group.label),
                style = TextStyle(fontSize = 12.sp, color = palette.textSecondary),
            )
            val paddingX = 6.dp.toPx()
            val paddingY = 2.dp.toPx()
            val size = androidx.compose.ui.geometry.Size(
                label.size.width + paddingX * 2f,
                label.size.height + paddingY * 2f,
            )
            fun rectAt(top: Float) = Rect(
                offset = Offset(center.x - radius + 8.dp.toPx(), top),
                size = size,
            )
            // 优先放在泡泡上沿内侧；和已画标签重叠时改放到泡泡下沿内侧
            val topRect = rectAt(center.y - radius + 4.dp.toPx())
            val rect = if (placed.any { it.overlaps(topRect) }) {
                rectAt(center.y + radius - size.height - 4.dp.toPx())
            } else {
                topRect
            }
            placed += rect
            drawRoundRect(
                color = palette.background,
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    6.dp.toPx(),
                    6.dp.toPx(),
                ),
            )
            drawText(label, topLeft = rect.topLeft + Offset(paddingX, paddingY))
        }
    }
    fun DrawScope.drawEdge(
        edge: EdgeVisual,
        fromWorld: Offset,
        toWorld: Offset,
        camera: CameraState,
        palette: GraphPalette,
        textMeasurer: TextMeasurer,
        showLabel: Boolean,
    ) {
        val fromScreen = camera.worldToScreen(fromWorld)
        val toScreen = camera.worldToScreen(toWorld)
        val dx = toScreen.x - fromScreen.x
        val dy = toScreen.y - fromScreen.y
        val distance = sqrt(dx * dx + dy * dy)
        if (distance < 1f) return

        val dir = Offset(dx / distance, dy / distance)
        val perpendicular = Offset(-dir.y, dir.x)
        val radiusPx = GraphMetrics.NODE_RADIUS * camera.zoom
        val lateral = perpendicular *
            (edge.offsetIndex * GraphMetrics.PARALLEL_OFFSET.dp.toPx())
        val start = fromScreen + dir * radiusPx + lateral
        val end = toScreen - dir * radiusPx + lateral
        val alpha = if (edge.dimmed) GraphMetrics.DIM_ALPHA else 1f
        val baseColor = if (edge.selected) palette.accent else edge.color
        val color = baseColor.copy(alpha = baseColor.alpha * alpha)
        val width = if (edge.selected) {
            GraphMetrics.EDGE_SELECTED_WIDTH.dp.toPx()
        } else {
            GraphMetrics.EDGE_WIDTH.dp.toPx()
        }

        drawLine(
            color = color,
            start = start,
            end = end,
            strokeWidth = width,
            pathEffect = if (edge.dashed) {
                PathEffect.dashPathEffect(
                    floatArrayOf(7.dp.toPx(), 5.dp.toPx()),
                )
            } else {
                null
            },
        )

        val arrowSize = GraphMetrics.ARROW_SIZE * camera.zoom
        when (edge.direction) {
            com.diy.relgraph.data.entity.RelationDirection.FORWARD ->
                drawArrow(end, dir, color, arrowSize)

            com.diy.relgraph.data.entity.RelationDirection.BOTH -> {
                drawArrow(end, dir, color, arrowSize)
                drawArrow(start, -dir, color, arrowSize)
            }

            com.diy.relgraph.data.entity.RelationDirection.NONE -> Unit
        }

        if (edge.label.isNotBlank() && (edge.selected || edge.count > 1)) {
            drawEdgeLabel(
                text = edge.label,
                midpoint = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f) + lateral,
                alpha = alpha,
                palette = palette,
                textMeasurer = textMeasurer,
            )
        }
    }

    private fun DrawScope.drawArrow(tip: Offset, dir: Offset, color: Color, size: Float) {
        val perpendicular = Offset(-dir.y, dir.x)
        val base = tip - dir * size
        val path = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(base.x + perpendicular.x * size * 0.45f, base.y + perpendicular.y * size * 0.45f)
            lineTo(base.x - perpendicular.x * size * 0.45f, base.y - perpendicular.y * size * 0.45f)
            close()
        }
        drawPath(path, color)
    }

    private fun DrawScope.drawEdgeLabel(
        text: String,
        midpoint: Offset,
        alpha: Float,
        palette: GraphPalette,
        textMeasurer: TextMeasurer,
    ) {
        val style = TextStyle(
            fontSize = 11.sp,
            color = palette.textSecondary.copy(alpha = palette.textSecondary.alpha * alpha),
            fontWeight = FontWeight.Normal,
        )
        val measured = textMeasurer.measure(AnnotatedString(text), style = style)
        val topLeft = Offset(
            midpoint.x - measured.size.width / 2f,
            midpoint.y - measured.size.height / 2f,
        )
        drawHaloText(
            text = text,
            style = style,
            topLeft = topLeft,
            haloColor = palette.background.copy(alpha = 0.9f * alpha),
            haloWidth = 2.dp.toPx(),
            textMeasurer = textMeasurer,
        )
    }

    /**
     * 文字外围描一圈背景色，避免被连线穿过。
     * 不用 TextStyle.drawStyle：Stroke 在部分 Compose 版本上会被画成实心黑块。
     */
    private fun DrawScope.drawHaloText(
        text: String,
        style: TextStyle,
        topLeft: Offset,
        haloColor: Color,
        haloWidth: Float,
        textMeasurer: TextMeasurer,
    ) {
        val haloStyle = style.copy(color = haloColor)
        val halo = textMeasurer.measure(AnnotatedString(text), style = haloStyle)
        val body = textMeasurer.measure(AnnotatedString(text), style = style)
        val steps = arrayOf(
            Offset(-haloWidth, 0f),
            Offset(haloWidth, 0f),
            Offset(0f, -haloWidth),
            Offset(0f, haloWidth),
            Offset(-haloWidth, -haloWidth),
            Offset(haloWidth, -haloWidth),
            Offset(-haloWidth, haloWidth),
            Offset(haloWidth, haloWidth),
        )
        steps.forEach { drawText(halo, topLeft = topLeft + it) }
        drawText(body, topLeft = topLeft)
    }

    fun DrawScope.drawNode(
        node: NodeVisual,
        position: Offset,
        camera: CameraState,
        palette: GraphPalette,
        textMeasurer: TextMeasurer,
        selected: Boolean,
    ) {
        val center = camera.worldToScreen(position)
        val radius = GraphMetrics.NODE_RADIUS * camera.zoom
        if (radius < 1f) return
        val alpha = if (node.dimmed) GraphMetrics.DIM_ALPHA else 1f
        val ring = node.ringColor.copy(alpha = alpha)

        val avatar = node.avatar
        if (avatar != null) {
            val circle = Path().apply { addOval(Rect(center = center, radius = radius)) }
            clipPath(circle) {
                drawImage(
                    image = avatar,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(avatar.width, avatar.height),
                    dstOffset = IntOffset(
                        (center.x - radius).toInt(),
                        (center.y - radius).toInt(),
                    ),
                    dstSize = IntSize(
                        (radius * 2f).toInt().coerceAtLeast(1),
                        (radius * 2f).toInt().coerceAtLeast(1),
                    ),
                    alpha = alpha,
                    filterQuality = FilterQuality.Medium,
                )
            }
        } else {
            drawCircle(color = ring, radius = radius, center = center)
            val initial = textMeasurer.measure(
                AnnotatedString(node.initial),
                style = TextStyle(
                    fontSize = (radius * 0.8f / density).sp,
                    color = node.initialColor.copy(alpha = alpha),
                    fontWeight = FontWeight.Medium,
                ),
            )
            drawText(
                initial,
                topLeft = Offset(
                    center.x - initial.size.width / 2f,
                    center.y - initial.size.height / 2f,
                ),
            )
        }

        // 3dp 色环
        drawCircle(
            color = ring,
            radius = radius,
            center = center,
            style = Stroke(width = GraphMetrics.RING_WIDTH * camera.zoom),
        )

        // 选中：外侧 3dp 处 2dp 高亮环
        if (selected) {
            val gap = GraphMetrics.SELECTED_RING_GAP * camera.zoom
            drawCircle(
                color = palette.textPrimary.copy(alpha = alpha),
                radius = radius + gap,
                center = center,
                style = Stroke(width = GraphMetrics.SELECTED_RING_WIDTH * camera.zoom),
            )
        }

        // 角标（右下）
        node.badge?.let { badge ->
            val badgeRadius = GraphMetrics.BADGE_SIZE * camera.zoom
            val badgeCenter = center + Offset(radius * 0.72f, radius * 0.72f)
            drawCircle(
                color = palette.background.copy(alpha = alpha),
                radius = badgeRadius,
                center = badgeCenter,
            )
            val circle = Path().apply {
                addOval(Rect(center = badgeCenter, radius = badgeRadius - 1.dp.toPx()))
            }
            clipPath(circle) {
                drawImage(
                    image = badge,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(badge.width, badge.height),
                    dstOffset = IntOffset(
                        (badgeCenter.x - badgeRadius).toInt(),
                        (badgeCenter.y - badgeRadius).toInt(),
                    ),
                    dstSize = IntSize(
                        (badgeRadius * 2f).toInt().coerceAtLeast(1),
                        (badgeRadius * 2f).toInt().coerceAtLeast(1),
                    ),
                    alpha = alpha,
                    filterQuality = FilterQuality.Medium,
                )
            }
        }

        // ⚠（左上）
        if (node.warning) {
            val warningRadius = GraphMetrics.WARNING_SIZE * camera.zoom * 0.5f
            val warningCenter = center + Offset(-radius * 0.72f, -radius * 0.72f)
            drawCircle(
                color = palette.warning.copy(alpha = alpha),
                radius = warningRadius,
                center = warningCenter,
            )
            val mark = textMeasurer.measure(
                AnnotatedString("!"),
                style = TextStyle(
                    fontSize = (warningRadius * 1.4f / density).sp,
                    color = palette.onRingLight.copy(alpha = alpha),
                    fontWeight = FontWeight.Medium,
                ),
            )
            drawText(
                mark,
                topLeft = Offset(
                    warningCenter.x - mark.size.width / 2f,
                    warningCenter.y - mark.size.height / 2f,
                ),
            )
        }

    }

    /**
     * 名字单独一遍绘制：所有节点画完后再画名字，避免被相邻节点遮住。
     */
    fun DrawScope.drawNodeName(
        node: NodeVisual,
        position: Offset,
        camera: CameraState,
        palette: GraphPalette,
        textMeasurer: TextMeasurer,
    ) {
        val center = camera.worldToScreen(position)
        val radius = GraphMetrics.NODE_RADIUS * camera.zoom
        val alpha = if (node.dimmed) GraphMetrics.DIM_ALPHA else 1f
        val style = TextStyle(
            fontSize = GraphMetrics.NODE_NAME_SIZE.sp,
            color = palette.textPrimary.copy(alpha = alpha),
        )
        val name = textMeasurer.measure(AnnotatedString(node.person.name), style = style)
        val topLeft = Offset(
            center.x - name.size.width / 2f,
            center.y + radius + GraphMetrics.LABEL_OFFSET.dp.toPx(),
        )
        drawHaloText(
            text = node.person.name,
            style = style,
            topLeft = topLeft,
            haloColor = palette.background.copy(alpha = 0.9f * alpha),
            haloWidth = 1.5.dp.toPx(),
            textMeasurer = textMeasurer,
        )
    }
}
