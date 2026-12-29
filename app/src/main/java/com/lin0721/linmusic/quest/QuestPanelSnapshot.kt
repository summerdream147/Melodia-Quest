package com.lin0721.linmusic.quest

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 跨窗口磨砂（照 OmniQuest 的 SpatialPanelRecorder 思路）：
 * 主窗口用 GraphicsLayer 录下当前画面 → toImageBitmap() → 存进这个单例；
 * 两个胶囊（独立 SpatialWindow）拿这张快照按 26dp BlurEffect 画在自己的胶囊背后，
 * 看起来就像胶囊透出了主窗口被模糊的 app 内容。
 */
object QuestPanelSnapshot {
    var image by mutableStateOf<ImageBitmap?>(null)
    var widthPx by mutableIntStateOf(0)
    var heightPx by mutableIntStateOf(0)
}

/** 用主窗口快照做背景的模糊层（铺满父容器、按 cover 缩放） */
@Composable
fun QuestSnapshotBlurBackdrop(modifier: Modifier = Modifier, blurRadius: Dp = 26.dp) {
    val image = QuestPanelSnapshot.image ?: return
    val density = LocalDensity.current
    val blurPx = with(density) { blurRadius.toPx() }
    Box(
        modifier = modifier
            .graphicsLayer { renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal) }
            .drawBehind {
                if (size.width <= 0f || size.height <= 0f) return@drawBehind
                val scale = maxOf(size.width / image.width, size.height / image.height)
                val dw = (image.width * scale).roundToInt().coerceAtLeast(1)
                val dh = (image.height * scale).roundToInt().coerceAtLeast(1)
                drawImage(
                    image = image,
                    dstOffset = IntOffset(
                        ((size.width - dw) / 2f).roundToInt(),
                        ((size.height - dh) / 2f).roundToInt()
                    ),
                    dstSize = IntSize(dw, dh)
                )
            }
    )
}
