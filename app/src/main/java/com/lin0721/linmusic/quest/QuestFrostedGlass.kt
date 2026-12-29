package com.lin0721.linmusic.quest

import android.graphics.Bitmap
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap

/**
 * 胶囊背景磨砂（frosted glass）：
 *  - 半透明冷白渐变磨砂层
 *  - 细颗粒噪点（平铺 96×96 的种子随机噪声位图，磨砂颗粒感）
 *  - 顶部柔和高光
 * 必须放在 `.clip(pillShape).background(glassColor)` 之后、`visionSpecularBorder` 之前使用。
 */
fun Modifier.questFrostedGlass(): Modifier = composed {
    val noise = remember { createFrostNoiseBrush() }
    drawBehind {
        // 半透明冷白磨砂渐变
        drawRect(
            Brush.verticalGradient(
                listOf(
                    Color(0x59FFFFFF),
                    Color(0x2EFFFFFF),
                    Color(0x17FFFFFF)
                )
            )
        )
        // 磨砂颗粒噪点
        drawRect(noise, alpha = 0.8f)
        // 顶部柔和高光
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)),
                startY = 0f,
                endY = size.height * 0.5f
            )
        )
    }
}

private fun createFrostNoiseBrush(): Brush {
    val size = 96
    val pixels = IntArray(size * size)
    val rnd = java.util.Random(0x5EED)
    for (i in pixels.indices) {
        val a = rnd.nextInt(22)   // 0..21 alpha（很淡的颗粒）
        pixels[i] = (a shl 24) or 0xFFFFFF
    }
    val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    return ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}
