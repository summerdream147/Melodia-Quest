package com.lin0721.linmusic.quest

import androidx.compose.ui.graphics.Color

/**
 * 两个空间胶囊（左侧导航、底部音乐）的配色，跟随应用的亮/暗主题。
 * 取值与 Melodia 的调色板一致：
 *  - 暗色：surface #2A2A2A、文字 #FFFFFF、次要 #B3B3B3、叠加白
 *  - 亮色：surface #F0F0F0、文字 #121212、次要 #5E5E5E、叠加黑
 */
data class QuestCapsuleColors(
    val background: Color,
    val content: Color,
    val secondary: Color,
    val overlay: Color
)

fun questCapsuleColors(isDark: Boolean): QuestCapsuleColors = if (isDark) {
    QuestCapsuleColors(
        background = Color(0xFF2A2A2A),
        content = Color(0xFFFFFFFF),
        secondary = Color(0xFFB3B3B3),
        overlay = Color(0xFFFFFFFF)
    )
} else {
    QuestCapsuleColors(
        background = Color(0xFFF0F0F0),
        content = Color(0xFF121212),
        secondary = Color(0xFF5E5E5E),
        overlay = Color(0xFF000000)
    )
}
