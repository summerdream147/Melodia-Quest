package com.lin0721.linmusic.quest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lin0721.linmusic.Screen
import com.lin0721.linmusic.core.i18n.S
import com.lin0721.linmusic.core.player.NowPlaying
import com.lin0721.linmusic.core.preferences.BottomBarItem
import com.lin0721.linmusic.core.preferences.BottomBarItemSetting
import com.lin0721.linmusic.core.ui.components.AntiFlickerCoverImage
import com.lin0721.linmusic.core.ui.components.localizedTitle
import com.lin0721.linmusic.core.ui.icons.Download
import com.lin0721.linmusic.core.ui.icons.Favorite
import com.lin0721.linmusic.core.ui.icons.FavoriteFilled
import com.lin0721.linmusic.core.ui.icons.MelodiaIcons
import com.lin0721.linmusic.core.ui.icons.Pause
import com.lin0721.linmusic.core.ui.icons.Play
import com.lin0721.linmusic.core.ui.icons.Queue
import com.lin0721.linmusic.core.ui.icons.SkipNext
import com.lin0721.linmusic.core.ui.icons.SkipPrevious
import com.lin0721.linmusic.core.ui.icons.Subtitles
import com.lin0721.linmusic.core.ui.icons.Shuffle
import com.lin0721.linmusic.core.ui.icons.Repeat
import com.lin0721.linmusic.core.ui.icons.RepeatOne
import com.lin0721.linmusic.core.ui.icons.VolumeUp
import dev.questui.QuestProgressBar
import dev.questui.QuestSelectionItem
import dev.questui.QuestSidebar
import dev.questui.QuestSidebarItem
import dev.questui.QuestTabBar
import dev.questui.visionSpecularBorder

/**
 * 参考 OmniQuest 的三区布局（用 QuestUI 组件）：
 *   左侧：独立“页面切换”区（QuestSidebar + QuestSidebarItem，图标+文字）
 *   中间：内容区（MelodiaNavHost）
 *   下方：独立“音乐播放条”区（QuestSymbolButton + QuestProgressBar + 玻璃描边）
 */

@Composable
fun questVisionNavEntries(
    isLocalMode: Boolean,
    bottomBarLayout: List<BottomBarItemSetting>
): List<QuestNavEntry> {
    val navStrings = S.nav
    return if (isLocalMode) {
        listOf(
            QuestNavEntry(navStrings.localTabLibrary, MelodiaIcons.LocalMusic, Screen.Home),
            QuestNavEntry(navStrings.localTabPlaylists, MelodiaIcons.Library, Screen.LocalPlaylists),
            QuestNavEntry(navStrings.localTabDownloads, MelodiaIcons.Download, Screen.Downloads),
            QuestNavEntry(navStrings.localTabMe, MelodiaIcons.Person, Screen.MyProfile, isSidebarAction = true)
        )
    } else {
        bottomBarLayout.filter { it.visible }.map { setting ->
            when (setting.item) {
                BottomBarItem.HOME -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Home, Screen.Home)
                BottomBarItem.SEARCH -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Search, Screen.Search)
                BottomBarItem.LIBRARY -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Library, Screen.Library)
                BottomBarItem.LOCAL_MUSIC -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.LocalMusic, Screen.LocalMusic)
                BottomBarItem.DOWNLOADS -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Download, Screen.Downloads)
                BottomBarItem.CLOUD -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Cloud, Screen.Cloud)
                BottomBarItem.PROFILE -> QuestNavEntry(setting.item.localizedTitle(navStrings), MelodiaIcons.Person, Screen.MyProfile)
            }
        }
    }
}

/** 左侧独立的页面切换区 */
@Composable
fun QuestVisionSidebar(
    modifier: Modifier = Modifier,
    currentScreen: Screen,
    activeTab: Screen?,
    isLocalMode: Boolean,
    bottomBarLayout: List<BottomBarItemSetting>,
    onNavigate: (Screen) -> Unit,
    onOpenSidebar: () -> Unit
) {
    val navItems = questVisionNavEntries(isLocalMode, bottomBarLayout)
    // visionOS / Apple Music 风格：独立的图标玻璃竖条（QuestTabBar），悬在左侧
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        QuestTabBar(
            expanded = false,
            modifier = Modifier.shadow(16.dp, RoundedCornerShape(34.dp)),
            color = Color(0x40959595)
        ) {
        navItems.forEach { item ->
            val selected = if (item.isSidebarAction) false
            else activeTab?.let { it == item.screen } ?: (currentScreen == item.screen)
            QuestSelectionItem(
                selected = selected,
                label = null,
                onClick = { if (item.isSidebarAction) onOpenSidebar() else onNavigate(item.screen) },
                modifier = Modifier.size(44.dp)
            ) { _ ->
                Icon(
                    imageVector = if (selected && item.screen == Screen.Home) MelodiaIcons.HomeFilled else item.icon,
                    contentDescription = item.label,
                    tint = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        }
    }
}


/** 下方独立的音乐胶囊区：与左侧导航胶囊同款玻璃胶囊（独立 SpatialWindow） */
private val QuestDockGlass = Color(0x40959595)
private val QuestDockPillShape = RoundedCornerShape(34.dp)
private val QuestDockItemShape = RoundedCornerShape(26.dp)
private val QuestDockItemHeight = 52.dp
private val QuestDockItemSpacing = 6.dp
private val QuestDockButtonWidth = 48.dp
/** 底部音乐胶囊的固定宽度（不再随歌名长短变化） */
private val QuestDockCapsuleWidth = 600.dp

/** 底部音乐胶囊空间窗口的固定尺寸（与左侧导航窗口同样固定申请） */
val DockWindowWidth: Dp = 640.dp
val DockWindowHeight: Dp = 84.dp

/** 主窗口把播放状态推到 QuestDockBridge，底部胶囊子窗口据此渲染 */
@Composable
fun QuestDockStatePublisher(
    visible: Boolean,
    currentTrack: NowPlaying?,
    isPlaying: Boolean,
    currentPositionProvider: () -> Long,
    duration: Long,
    isLiked: Boolean,
    playModeOrdinal: Int,
) {
    val position = currentPositionProvider()
    val progress = if (duration > 0L) position.toFloat() / duration.toFloat() else 0f
    SideEffect {
        QuestDockBridge.visible = visible
        QuestDockBridge.title = currentTrack?.title.orEmpty()
        QuestDockBridge.artist = currentTrack?.artist.orEmpty()
        QuestDockBridge.artworkUri = currentTrack?.artworkUri
        QuestDockBridge.isPlaying = isPlaying
        QuestDockBridge.progress = progress
        QuestDockBridge.liked = isLiked
        QuestDockBridge.playMode = playModeOrdinal

        QuestDockBridge.positionMs = position

        QuestDockBridge.durationMs = duration
    }
}

/** 底部音乐胶囊（独立 SpatialWindow 的内容，照左侧导航 QuestNavPill 的玻璃胶囊样式） */
@Composable
fun QuestDockWindowContent() {
    if (!QuestDockBridge.visible) return
    val isPlaying = QuestDockBridge.isPlaying
    val liked = QuestDockBridge.liked
    val playMode = QuestDockBridge.playMode
    val title = QuestDockBridge.title
    val artist = QuestDockBridge.artist
    val artworkUri = QuestDockBridge.artworkUri
    val colors = questCapsuleColors(QuestNavBridge.isDark)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 胶囊：34dp 圆角 + 主题底色 + 辉光描边；内部 = 按钮行 + 底部进度条
            Box(
                modifier = Modifier
                    .width(QuestDockCapsuleWidth)
                    .clip(QuestDockPillShape)
                    .background(colors.background)
                    .visionSpecularBorder(34.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = QuestDockItemSpacing,
                                end = QuestDockItemSpacing,
                                top = 4.dp,
                                bottom = 0.dp
                            ),
                        horizontalArrangement = Arrangement.spacedBy(QuestDockItemSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                QuestDockIconItem(MelodiaIcons.SkipPrevious, null, onClick = { QuestDockBridge.requestPrevious() })
                QuestDockIconItem(
                    icon = if (isPlaying) MelodiaIcons.Pause else MelodiaIcons.Play,
                    contentDescription = null,
                    onClick = { QuestDockBridge.requestTogglePlay() }
                )
                QuestDockIconItem(MelodiaIcons.SkipNext, null, onClick = { QuestDockBridge.requestNext() })
                QuestDockItem(
                    modifier = Modifier.weight(1f),
                    onClick = { QuestDockBridge.requestOpen() },
                    baseAlpha = 0.08f
                ) { iconAlpha ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (title.isNotEmpty()) {
                            AntiFlickerCoverImage(
                                url = artworkUri.orEmpty(),
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.widthIn(max = 150.dp)) {
                                Text(
                                    text = title,
                                    color = colors.content.copy(alpha = 0.96f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist,
                                    color = colors.content.copy(alpha = iconAlpha),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = "未在播放",
                                color = colors.content.copy(alpha = iconAlpha),
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                QuestDockIconItem(
                    icon = when (playMode) {
                        2 -> MelodiaIcons.Shuffle
                        1 -> MelodiaIcons.RepeatOne
                        else -> MelodiaIcons.Repeat
                    },
                    contentDescription = when (playMode) {
                        2 -> "随机播放"
                        1 -> "单曲循环"
                        else -> "顺序播放"
                    },
                    onClick = { QuestDockBridge.requestShuffle() },
                    selected = playMode != 0
                )
                QuestDockIconItem(
                    icon = if (liked) MelodiaIcons.FavoriteFilled else MelodiaIcons.Favorite,
                    contentDescription = "喜欢",
                    onClick = { QuestDockBridge.requestLike() },
                    selected = liked,
                    tint = if (liked) Color(0xFFFF5E7E) else null
                )
                QuestDockIconItem(MelodiaIcons.Queue, "播放队列", onClick = { QuestDockBridge.requestQueue() })
            }
                    // 胶囊内进度条：左侧播放进度时间 + 圆点进度条 + 右侧歌曲总时长；可拖动
                    var dragFraction by remember { mutableStateOf<Float?>(null) }
                    val curFraction = dragFraction ?: QuestDockBridge.progress
                    val totalMs = QuestDockBridge.durationMs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = questDockTime((totalMs * curFraction).toLong()),
                            color = colors.content.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(18.dp)
                                .padding(horizontal = 8.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                                        },
                                        onDrag = { change, _ ->
                                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                        },
                                        onDragEnd = {
                                            dragFraction?.let { QuestDockBridge.requestSeek(it) }
                                            dragFraction = null
                                        },
                                        onDragCancel = { dragFraction = null }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            QuestDockThumbProgressBar(
                                progress = curFraction,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = questDockTime(totalMs),
                            color = colors.content.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * 与左侧导航胶囊同一套条目反馈：
 *   按下 0.22 / 选中+悬停 0.18 / 选中 0.12 / 悬停 0.08 白色叠层，图标 0.96 或 0.62。
 * Quest 上悬停走原始指针事件（Enter/Move/Exit），不用 hoverable。
 */
@Composable
private fun QuestDockItem(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    // true：图标按钮用正圆（48×48 CircleShape）；false：信息条用胶囊圆角
    circle: Boolean = false,
    // 未选中/悬停时的基础底色透明度（信息条用，给一点颜色）
    baseAlpha: Float = 0f,
    content: @Composable BoxScope.(iconAlpha: Float) -> Unit
) {
    var hovered by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val itemAlpha = (baseAlpha + when {
        pressed -> 0.22f
        selected && hovered -> 0.18f
        selected -> 0.12f
        hovered -> 0.08f
        else -> 0f
    }).coerceAtMost(1f)
    val iconAlpha = if (selected || hovered) 0.96f else 0.62f

    Box(
        modifier = modifier
            .then(if (circle) Modifier.size(QuestDockButtonWidth) else Modifier.height(QuestDockItemHeight))
            .clip(if (circle) CircleShape else QuestDockItemShape)
            .background(questCapsuleColors(QuestNavBridge.isDark).overlay.copy(alpha = itemAlpha))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                hovered = true
                                if (event.changes.none { it.pressed }) pressed = false
                            }

                            PointerEventType.Press -> {
                                hovered = true
                                pressed = true
                            }

                            PointerEventType.Release -> pressed = false

                            PointerEventType.Exit -> {
                                hovered = false
                                pressed = false
                            }
                        }
                    }
                }
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        content(iconAlpha)
    }
}

@Composable
private fun QuestDockIconItem(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    selected: Boolean = false,
    tint: Color? = null
) {
    QuestDockItem(
        modifier = Modifier.width(QuestDockButtonWidth),
        selected = selected,
        onClick = onClick,
        circle = true
    ) { iconAlpha ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: questCapsuleColors(QuestNavBridge.isDark).content.copy(alpha = iconAlpha),
            modifier = Modifier.size(22.dp)
        )
    }
}

/** 胶囊进度条时间显示：把毫秒格式化成 m:ss */
private fun questDockTime(ms: Long): String {
    val sec = ms.coerceAtLeast(0L) / 1000L
    return "${sec / 60}:${(sec % 60).toString().padStart(2, '0')}"
}

/** 胶囊内进度条：轨道 + 已播放部分 + 表示当前位置的小圆点 */
@Composable
private fun QuestDockThumbProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val fraction = progress.coerceIn(0f, 1f)
    val ink = Color.White
    Canvas(modifier = modifier.height(16.dp)) {
        val trackH = 4.dp.toPx()
        val cy = size.height / 2f
        val r = trackH / 2f
        drawRoundRect(
            color = ink.copy(alpha = 0.18f),
            topLeft = Offset(0f, cy - r),
            size = Size(size.width, trackH),
            cornerRadius = CornerRadius(r, r)
        )
        val w = size.width * fraction
        if (w > 0f) {
            drawRoundRect(
                color = ink.copy(alpha = 0.9f),
                topLeft = Offset(0f, cy - r),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(r, r)
            )
        }
        val dotR = 5.dp.toPx()
        val cx = (size.width * fraction).coerceIn(dotR, (size.width - dotR).coerceAtLeast(dotR))
        drawCircle(color = ink, radius = dotR, center = Offset(cx, cy))
    }
}
/** 歌名右侧的小模式按钮：顺序 / 单曲 / 随机，点击循环切换 */
@Composable
private fun QuestDockModeButton(playMode: Int, colors: QuestCapsuleColors, modifier: Modifier = Modifier) {
    val icon = when (playMode) {
        2 -> MelodiaIcons.Shuffle
        1 -> MelodiaIcons.RepeatOne
        else -> MelodiaIcons.Repeat
    }
    val desc = when (playMode) {
        2 -> "随机播放"
        1 -> "单曲循环"
        else -> "顺序播放"
    }
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable { QuestDockBridge.requestShuffle() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = colors.content.copy(alpha = if (playMode != 0) 0.95f else 0.62f),
            modifier = Modifier.size(16.dp)
        )
    }
}
