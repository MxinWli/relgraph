package com.diy.relgraph.ui.person

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diy.relgraph.ui.components.RelPrimaryButton
import com.diy.relgraph.ui.components.RelTextButton
import com.diy.relgraph.ui.theme.RelTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 头像圆形裁剪：双指缩放（1–4 倍）、拖动调整位置，输出 256×256。
 */
@Composable
fun AvatarCropDialog(
    source: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    val colors = RelTheme.colors
    val density = androidx.compose.ui.platform.LocalDensity.current
    val image = remember(source) { source.asImageBitmap() }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var sidePx by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            color = colors.surface,
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("裁剪头像", style = RelTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "双指缩放，拖动调整位置",
                    style = RelTheme.typography.bodySmall,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(12.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceAlt),
                ) {
                    LaunchedEffect(maxWidth) {
                        sidePx = with(density) { maxWidth.toPx() }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(source) {
                                val side = size.width.toFloat()
                                val baseScale = max(side / source.width, side / source.height)
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    val displayedWidth = source.width * baseScale * nextScale
                                    val displayedHeight = source.height * baseScale * nextScale
                                    val maxDx = ((displayedWidth - side) / 2f).coerceAtLeast(0f)
                                    val maxDy = ((displayedHeight - side) / 2f).coerceAtLeast(0f)
                                    offset = Offset(
                                        (offset.x + pan.x).coerceIn(-maxDx, maxDx),
                                        (offset.y + pan.y).coerceIn(-maxDy, maxDy),
                                    )
                                }
                            },
                    ) {
                        val baseScale = max(size.width / source.width, size.height / source.height)
                        val factor = baseScale * scale
                        val displayedWidth = source.width * factor
                        val displayedHeight = source.height * factor
                        val left = (size.width - displayedWidth) / 2f + offset.x
                        val top = (size.height - displayedHeight) / 2f + offset.y

                        drawImage(
                            image = image,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(source.width, source.height),
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(
                                displayedWidth.roundToInt().coerceAtLeast(1),
                                displayedHeight.roundToInt().coerceAtLeast(1),
                            ),
                        )

                        val mask = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(0f, 0f, size.width, size.height))
                            addOval(Rect(center = center, radius = size.width / 2f))
                        }
                        drawPath(mask, colors.scrim)
                        drawCircle(
                            color = colors.textPrimary.copy(alpha = 0.35f),
                            radius = size.width / 2f,
                            center = center,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f))
                    RelTextButton(text = "取消", onClick = onDismiss)
                    RelPrimaryButton(
                        text = "确定",
                        onClick = {
                            if (sidePx > 0f) {
                                onConfirm(cropSquare(source, sidePx, scale, offset))
                            }
                        },
                    )
                }
            }
        }
    }
}

/** 把当前可见的圆形区域裁成 256×256 的 Bitmap。 */
private fun cropSquare(
    source: Bitmap,
    sidePx: Float,
    scale: Float,
    offset: Offset,
): Bitmap {
    val baseScale = max(sidePx / source.width, sidePx / source.height)
    val factor = baseScale * scale
    val left = (sidePx - source.width * factor) / 2f + offset.x
    val top = (sidePx - source.height * factor) / 2f + offset.y
    val cropLeft = (-left / factor).coerceIn(0f, (source.width - 1).toFloat())
    val cropTop = (-top / factor).coerceIn(0f, (source.height - 1).toFloat())
    val available = min(source.width - cropLeft, source.height - cropTop)
    val cropSize = (sidePx / factor).coerceAtMost(available).coerceAtLeast(1f)
    val x = cropLeft.roundToInt().coerceIn(0, source.width - 1)
    val y = cropTop.roundToInt().coerceIn(0, source.height - 1)
    val size = cropSize.roundToInt()
        .coerceAtLeast(1)
        .coerceAtMost(min(source.width - x, source.height - y))
    val cropped = Bitmap.createBitmap(source, x, y, size, size)
    return if (size == 256) cropped else Bitmap.createScaledBitmap(cropped, 256, 256, true)
}
