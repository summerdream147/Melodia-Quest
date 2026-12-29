package com.lin0721.linmusic.quest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import dev.questui.QuestTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import metavrx.layout.compose.SpatialScene
import metavrx.layout.window.compose.SpatialWindow
import metavrx.layout.window.compose.layout.OffsetStep
import metavrx.layout.window.compose.layout.WindowAnchor
import metavrx.layout.window.compose.layout.WindowEdge
import metavrx.layout.window.compose.layout.WindowModifier
import metavrx.layout.window.compose.layout.anchor
import metavrx.layout.window.compose.layout.background
import metavrx.layout.window.compose.layout.offset
import metavrx.layout.window.compose.layout.size

/**
 * 空间外壳：主窗口内容 + 贴附在左外侧的导航子窗口。
 *
 * 参考 OmniQuest 的做法——一级导航不内嵌进主面板，而是用 Meta Spatial SDK 的
 * [SpatialWindow] 把导航胶囊作为贴附子窗口挂在主面板 Start 边外侧：
 *  - 窗口尺寸恒定按展开态申请，避免 Horizon OS 改变窗口尺寸时重建 Surface；
 *  - 收起态 z 落在主窗口后方，立即交还左侧点击，展开态上浮到前方；
 *  - 页面切换只换子窗口内容，不重建空间窗口，也不会推动主窗口位移。
 */
@Composable
fun QuestSpatialShell(content: @Composable () -> Unit) {
    // 读取「设置 → 外观 → 空间胶囊位置」里保存的偏移（SharedPreferences）
    val context = LocalContext.current
    remember(context) { QuestSpatialLayoutStore.init(context); true }

    // 窗口尺寸只在启动时锁定一次：entries 由主窗口组合后才推入，锁定后再变也不重建 Surface
    var lockedEntryCount by remember { mutableIntStateOf(0) }
    val liveEntryCount = QuestNavBridge.entries.size
    LaunchedEffect(liveEntryCount) {
        if (liveEntryCount > 0) lockedEntryCount = liveEntryCount
    }
    val entryCount = lockedEntryCount.coerceAtLeast(1)
    val windowWidth = navWindowWidth()
    val windowHeight = navWindowHeight(entryCount)
    // z 存在 QuestSpatialLayoutStore（设置里可调，-5..5 档）；展开态再升一档，保证 hover 展开时浮到前面
    val windowZ = if (QuestNavBridge.navExpanded) {
        OffsetStep((QuestSpatialLayoutStore.navZ + 1).coerceIn(QuestSpatialLayoutStore.MIN_Z, QuestSpatialLayoutStore.MAX_Z))
    } else {
        OffsetStep(QuestSpatialLayoutStore.navZ)
    }

    SpatialScene {
        Box(modifier = Modifier.fillMaxSize()) {
            content()

            SpatialWindow(
                key = NAV_WINDOW_KEY,
                modifier = WindowModifier
                    .size(windowWidth, windowHeight)
                    // 子窗口 Start 边锚主面板 Start 边：左边缘锁死，展开只向右生长
                    .anchor(WindowAnchor(parent = WindowEdge.Start, child = WindowEdge.Start))
                    .offset(
                        x = QuestSpatialLayoutStore.navX.dp,
                        y = QuestSpatialLayoutStore.navY.dp,
                        z = windowZ
                    )
            ) {
                QuestTheme {
                    QuestNavPill(modifier = Modifier.fillMaxSize())
                }
            }

            // 底部音乐胶囊同样是独立子窗口：锚在主窗口 Bottom 边，居中凸出
            SpatialWindow(
                key = DOCK_WINDOW_KEY,
                modifier = WindowModifier
                    .size(DockWindowWidth, DockWindowHeight)
                    .anchor(WindowAnchor(parent = WindowEdge.Bottom, child = WindowEdge.Bottom))
                    .offset(
                        x = QuestSpatialLayoutStore.dockX.dp,
                        y = QuestSpatialLayoutStore.dockY.dp,
                        z = OffsetStep(QuestSpatialLayoutStore.dockZ)
                    )
            ) {
                QuestTheme {
                    QuestDockWindowContent()
                }
            }
        }
    }
}

private val NAV_GAP = 8.dp
private const val NAV_WINDOW_KEY = "melodia_left_nav"
private const val DOCK_WINDOW_KEY = "melodia_bottom_dock"
