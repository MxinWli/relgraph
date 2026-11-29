package com.diy.relgraph.ui.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.relgraph.graph.GroupOverview
import com.diy.relgraph.graph.GraphPalette
import com.diy.relgraph.ui.theme.RelTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private data class HubVisual(
    val optionId: String,
    val label: String,
    val count: Int,
    val center: Offset,
    val radius: Float,
)

/**
 * 100+ 人物时的总览：只画「国家/阵营」组圆和组间聚合关系。
 * 点击组圆进入组内人物视图。
 */
@Composable
fun GroupOverviewCanvas(
    overview: GroupOverview,
    palette: GraphPalette,
    onGroupTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var size by remember { mutableStateOf(IntSize.Zero) }

    val hubs = remember(overview, size, density) {
        if (size.width == 0 || size.height == 0) return@remember emptyList()
        val center = Offset(size.width / 2f, size.height / 2f)
        val ring = min(size.width, size.height) * 0.32f
        overview.groups.mapIndexed { index, group ->
            val angle = -PI / 2 + 2 * PI * index / overview.groups.size
            val point = center + Offset(
                (cos(angle) * ring).toFloat(),
                (sin(angle) * ring).toFloat(),
            )
            val radius = with(density) {
                min(48.dp.toPx(), 26.dp.toPx() + 4.dp.toPx() * sqrt(group.memberIds.size.toFloat()))
            }
            HubVisual(
                optionId = group.optionId,
                label = group.label,
                count = group.memberIds.size,
                center = point,
                radius = radius,
            )
        }
    }

    val hubById = hubs.associateBy { it.optionId }

    Box(modifier = modifier.onSizeChanged { size = it }) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hubs) {
                    detectTapGestures { tap ->
                        hubById.values
                            .firstOrNull { (tap - it.center).getDistance() <= it.radius + 8.dp.toPx() }
                            ?.let { onGroupTap(it.optionId) }
                    }
                },
        ) {
            if (hubs.isEmpty()) return@Canvas
            // 组间聚合关系
            overview.links.forEach { link ->
                val a = hubById[link.fromId] ?: return@forEach
                val b = hubById[link.toId] ?: return@forEach
                drawLine(
                    color = palette.textTertiary.copy(alpha = 0.55f),
                    start = a.center,
                    end = b.center,
                    strokeWidth = (1f + min(link.count, 10) * 0.35f) * density.density,
                )
                val middle = (a.center + b.center) / 2f
                val label = textMeasurer.measure(
                    text = link.count.toString(),
                    style = TextStyle(fontSize = 11.sp, color = palette.textSecondary),
                )
                val pad = 4.dp.toPx()
                val topLeft = Offset(
                    middle.x - label.size.width / 2f - pad,
                    middle.y - label.size.height / 2f - pad,
                )
                drawRoundRect(
                    color = palette.background,
                    topLeft = topLeft,
                    size = Size(label.size.width + pad * 2, label.size.height + pad * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                drawText(label, topLeft = topLeft + Offset(pad, pad))
            }

            // 组圆
            hubs.forEach { hub ->
                val fill = lerp(palette.background, palette.textPrimary, 0.05f)
                drawCircle(color = fill, radius = hub.radius, center = hub.center)
                drawCircle(
                    color = palette.line,
                    radius = hub.radius,
                    center = hub.center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                val name = textMeasurer.measure(
                    text = hub.label,
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                    ),
                )
                val count = textMeasurer.measure(
                    text = "${hub.count} 人",
                    style = TextStyle(fontSize = 11.sp, color = palette.textSecondary),
                )
                val gap = 2.dp.toPx()
                val totalHeight = name.size.height + count.size.height + gap
                drawText(
                    name,
                    topLeft = Offset(
                        hub.center.x - name.size.width / 2f,
                        hub.center.y - totalHeight / 2f,
                    ),
                )
                drawText(
                    count,
                    topLeft = Offset(
                        hub.center.x - count.size.width / 2f,
                        hub.center.y - totalHeight / 2f + name.size.height + gap,
                    ),
                )
            }
        }

        Text(
            text = "${overview.personCount} 人 · ${overview.links.sumOf { it.count }} 条跨组关系 · 点分组查看成员",
            style = RelTheme.typography.labelSmall,
            color = RelTheme.colors.textTertiary,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        )
    }
}
