package com.diy.relgraph.graph

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import kotlin.math.max
import kotlin.math.min

/**
 * 画布相机：center 是视口中心对应的世界坐标（dp），scale 是缩放倍数。
 * 屏幕像素 = 世界 dp × scale × density，density 由页面注入。
 */
class CameraState {

    var scale by mutableFloatStateOf(1f)
        private set

    var center by mutableStateOf(Offset.Zero)
        private set

    var viewportSize by mutableStateOf(Size.Zero)
        private set

    /** 每 dp 多少像素。 */
    var density by mutableFloatStateOf(1f)
        private set

    private var animationToken = 0

    /** 每世界单位（dp）对应的屏幕像素。 */
    val zoom: Float get() = scale * density

    val viewportCenter: Offset
        get() = Offset(viewportSize.width / 2f, viewportSize.height / 2f)

    fun updateDensity(value: Float) {
        if (value > 0f) density = value
    }

    fun setViewport(size: Size) {
        if (size.width > 0f && size.height > 0f && size != viewportSize) {
            viewportSize = size
        }
    }

    fun worldToScreen(world: Offset): Offset = viewportCenter + (world - center) * zoom

    fun screenToWorld(screen: Offset): Offset = center + (screen - viewportCenter) / zoom

    /**
     * 屏幕像素增量换算成世界坐标（dp）增量。
     * 拖动节点必须走这里，保证手指移动多少像素、节点就移动多少像素（1:1）。
     */
    fun worldDelta(screenDelta: Offset): Offset = screenDelta / zoom

    /** 单指拖动空白处平移。 */
    fun pan(deltaScreen: Offset) {
        animationToken++
        center -= deltaScreen / zoom
    }

    /** 双指缩放，保持手指中心下的世界点不动。 */
    fun zoomAround(focusScreen: Offset, factor: Float) {
        val target = (scale * factor).coerceIn(GraphMetrics.MIN_SCALE, GraphMetrics.MAX_SCALE)
        if (target == scale) return
        animationToken++
        val worldAtFocus = screenToWorld(focusScreen)
        scale = target
        center = worldAtFocus - (focusScreen - viewportCenter) / zoom
    }

    fun snapTo(center: Offset, scale: Float) {
        animationToken++
        this.center = center
        this.scale = scale.coerceIn(GraphMetrics.MIN_SCALE, GraphMetrics.MAX_SCALE)
    }

    /** 平滑移动镜头，200ms ease-out。 */
    suspend fun animateTo(targetCenter: Offset, targetScale: Float) {
        val token = ++animationToken
        val startCenter = center
        val startScale = scale
        val endScale = targetScale.coerceIn(GraphMetrics.MIN_SCALE, GraphMetrics.MAX_SCALE)
        animate(0f, 1f, animationSpec = tween(200, easing = FastOutSlowInEasing)) { value, _ ->
            if (token != animationToken) return@animate
            center = lerp(startCenter, targetCenter, value)
            scale = startScale + (endScale - startScale) * value
        }
    }

    /** 让所有节点落在视口内（留出边距），用于首次进入画布。 */
    fun fitBounds(bounds: ForceLayout.RectF?, paddingPx: Float, nodeRadius: Float) {
        if (bounds == null || viewportSize.width <= 0f || viewportSize.height <= 0f) return
        val contentWidth = bounds.width + nodeRadius * 2f
        val contentHeight = bounds.height + nodeRadius * 2f
        if (contentWidth <= 0f || contentHeight <= 0f) return
        val paddingDp = paddingPx / density
        val availableWidth = (viewportSize.width / density - paddingDp * 2f).coerceAtLeast(1f)
        val availableHeight = (viewportSize.height / density - paddingDp * 2f).coerceAtLeast(1f)
        val fit = min(availableWidth / contentWidth, availableHeight / contentHeight)
        val target = fit.coerceIn(GraphMetrics.MIN_SCALE, 1.4f)
        animationToken++
        scale = target
        center = bounds.center
    }

    /** 计算让某节点居中且缩放不小于 1 的目标值。 */
    fun centeredTarget(worldPosition: Offset): Pair<Offset, Float> =
        worldPosition to max(scale, 1f)
}
