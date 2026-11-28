package com.diy.relgraph.graph

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 相机换算的单元测试。重点覆盖阶段 7 第 1 项：
 * 屏幕像素 → 世界 dp 只能经过 CameraState，且拖动 1:1。
 */
class CameraStateTest {

    private fun camera(density: Float, scale: Float): CameraState = CameraState().apply {
        setViewport(Size(1080f, 1920f))
        updateDensity(density)
        snapTo(Offset(120f, -80f), scale)
    }

    @Test
    fun `拖动位移在屏幕上是 1 比 1`() {
        val densities = listOf(2.0f, 2.75f, 3.0f)
        val scales = listOf(0.5f, 1f, 2f)
        val deltas = listOf(
            Offset(37f, -21f),
            Offset(-120f, 64f),
            Offset(5f, 3f),
            Offset(0f, 0f),
        )

        densities.forEach { density ->
            scales.forEach { scale ->
                deltas.forEach { deltaPx ->
                    val cam = camera(density, scale)
                    val world = Offset(40f, 30f)
                    val startScreen = cam.worldToScreen(world)
                    val movedWorld = world + cam.worldDelta(deltaPx)
                    val endScreen = cam.worldToScreen(movedWorld)
                    val actual = endScreen - startScreen

                    assertTrue(
                        "density=$density scale=$scale delta=$deltaPx actual=$actual",
                        abs(actual.x - deltaPx.x) <= 1f && abs(actual.y - deltaPx.y) <= 1f,
                    )
                }
            }
        }
    }

    @Test
    fun `屏幕与世界互为逆变换`() {
        val cam = camera(2.75f, 0.8f)
        val screen = Offset(740f, 1160f)
        val roundTrip = cam.worldToScreen(cam.screenToWorld(screen))
        assertEquals(screen.x, roundTrip.x, 0.01f)
        assertEquals(screen.y, roundTrip.y, 0.01f)
    }

    @Test
    fun `缩放保持手指下的世界点不变`() {
        val cam = camera(2.75f, 1f)
        val focus = Offset(300f, 500f)
        val before = cam.screenToWorld(focus)

        cam.zoomAround(focus, 1.7f)

        val after = cam.screenToWorld(focus)
        assertEquals(before.x, after.x, 0.01f)
        assertEquals(before.y, after.y, 0.01f)
    }

    @Test
    fun `缩放被限制在 0_3 到 3 倍`() {
        val cam = camera(2f, 1f)
        cam.zoomAround(Offset(500f, 500f), 100f)
        assertEquals(3f, cam.scale, 0.0001f)

        cam.zoomAround(Offset(500f, 500f), 0.0001f)
        assertEquals(0.3f, cam.scale, 0.0001f)
    }
}
