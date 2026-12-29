package com.lin0721.linmusic.quest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.lin0721.linmusic.Screen

/** 左侧导航的一个条目；子窗口拿不到主窗口的 ViewModel，只能靠值类型传过去 */
data class QuestNavEntry(
    val label: String,
    val icon: ImageVector,
    val screen: Screen,
    val isSidebarAction: Boolean = false
)

/**
 * 主窗口与左侧导航空间窗口分属两个 Composition（两个 Surface），彼此读不到对方的 ViewModel。
 * 这里用一个进程内单例做状态桥：
 *  - entries / currentScreen / activeTab：主窗口 → 子窗口（只读渲染）
 *  - pendingScreen / pendingOpenSidebar：子窗口 → 主窗口（点击请求，由主窗口 LaunchedEffect 消费）
 *  - clearHoverToken：主窗口指针进入时反向通知子窗口收起，弥补 Horizon OS 丢失 HOVER_EXIT 的问题
 */
object QuestNavBridge {
    var entries by mutableStateOf<List<QuestNavEntry>>(emptyList())
    var currentScreen by mutableStateOf<Screen?>(null)
    var activeTab by mutableStateOf<Screen?>(null)

    /** 导航条是否处于展开态，下游可用于窗口 Z 轴层级切换 */
    var navExpanded by mutableStateOf(false)
    /** 应用当前主题是否深色（主窗口写入；两个胶囊子窗口据此取色） */
    var isDark by mutableStateOf(true)
    var clearHoverToken by mutableIntStateOf(0)

    var pendingScreen by mutableStateOf<Screen?>(null)
    var pendingOpenSidebar by mutableIntStateOf(0)

    fun requestNavigate(screen: Screen) {
        pendingScreen = screen
    }

    fun requestOpenSidebar() {
        pendingOpenSidebar++
    }

    fun clearHover() {
        clearHoverToken++
    }
}
