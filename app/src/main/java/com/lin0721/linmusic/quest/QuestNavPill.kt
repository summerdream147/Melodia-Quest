package com.lin0721.linmusic.quest

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.questui.visionSpecularBorder
import kotlinx.coroutines.delay

// 左侧导航胶囊尺寸：空间窗口尺寸恒定按展开态申请，展开/收起只动内部宽度
val NavPillCollapsedWidth: Dp = 68.dp
val NavPillExpandedWidth: Dp = 156.dp
val NavPillItemHeight: Dp = 52.dp
val NavPillItemSpacing: Dp = 6.dp
val NavWindowShadowPad: Dp = 24.dp

private val NavPillGlass = Color(0x40959595)
private val NavPillPillShape = RoundedCornerShape(34.dp)
private val NavPillItemShape = RoundedCornerShape(26.dp)

/** 空间窗口的固定高度：条目 + 间距 + 两侧留白 */
fun navWindowHeight(entryCount: Int): Dp =
    NavPillItemHeight * entryCount + NavPillItemSpacing * (entryCount + 1) + NavWindowShadowPad * 2

fun navWindowWidth(): Dp = NavPillExpandedWidth + NavWindowShadowPad * 2

/**
 * 左侧导航胶囊（OmniQuest 方案的最小移植）：
 *  ① 容器尺寸固定，只 animate 内部宽度，左锚定展开；
 *  ② 整块面板一层 pointerInput 维护单一 hover 布尔值，不逐项挂 hoverable；
 *  ③ 空闲超时 + 主窗口反向通知两道兜底，应对指针跨窗收不到 HOVER_EXIT 的情况。
 */
@Composable
fun QuestNavPill(modifier: Modifier = Modifier) {
    val entries = QuestNavBridge.entries
    val colors = questCapsuleColors(QuestNavBridge.isDark)
    val selected = QuestNavBridge.activeTab ?: QuestNavBridge.currentScreen

    val density = LocalDensity.current
    val collapsedPx = with(density) { NavPillCollapsedWidth.toPx() }
    val shadowPadPx = with(density) { NavWindowShadowPad.toPx() }
    val itemHeightPx = with(density) { NavPillItemHeight.toPx() }
    val itemStepPx = with(density) { (NavPillItemHeight + NavPillItemSpacing).toPx() }
    val itemTopPx = shadowPadPx + with(density) { NavPillItemSpacing.toPx() }

    var pointerHovered by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var lastPointerEventMs by remember { mutableLongStateOf(0L) }

    val expanded = pointerHovered
    LaunchedEffect(expanded) { QuestNavBridge.navExpanded = expanded }

    // 主窗口指针进入时反向通知收起（Horizon OS 丢 HOVER_EXIT 时的兜底）
    LaunchedEffect(QuestNavBridge.clearHoverToken) {
        if (QuestNavBridge.clearHoverToken > 0) {
            pointerHovered = false
            hoveredIndex = -1
            pressedIndex = -1
        }
    }

    // 空闲超时兜底：1.2s 内没有指针事件且没有按下就收起
    LaunchedEffect(pointerHovered, lastPointerEventMs, pressedIndex) {
        if (pointerHovered && pressedIndex < 0) {
            delay(1200L)
            if (SystemClock.uptimeMillis() - lastPointerEventMs >= 1150L && pressedIndex < 0) {
                pointerHovered = false
                hoveredIndex = -1
            }
        }
    }

    val navWidth by animateDpAsState(
        targetValue = if (expanded) NavPillExpandedWidth else NavPillCollapsedWidth,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "melodia_nav_width"
    )
    // 文字比宽度动画更快浮现：面板先撑开，文字随即淡入
    val labelAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(stiffness = 480f),
        label = "melodia_nav_label"
    )
    // 命中判定的右边界跟着当前动画宽度走：展开后整条（含文字区）都可点
    val latestWidthPx by rememberUpdatedState(with(density) { navWidth.toPx() })

    fun indexAtY(y: Float): Int {
        val relY = y - itemTopPx
        if (relY < 0f) return -1
        val index = (relY / itemStepPx).toInt()
        if (index !in entries.indices) return -1
        val within = relY - index * itemStepPx
        return if (within in 0f..itemHeightPx) index else -1
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(entries.size, collapsedPx, shadowPadPx) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        val now = SystemClock.uptimeMillis()
                        val x = change?.position?.x ?: Float.MAX_VALUE
                        val y = change?.position?.y ?: 0f
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                // 收起态只认外侧胶囊区，避免收起动画残影被移向主窗口的光标重新激活
                                if (!pointerHovered && x > shadowPadPx + collapsedPx) continue
                                lastPointerEventMs = now
                                pointerHovered = true
                                hoveredIndex = indexAtY(y)
                            }

                            PointerEventType.Press -> {
                                if (x > shadowPadPx + latestWidthPx) continue
                                lastPointerEventMs = now
                                pointerHovered = true
                                hoveredIndex = indexAtY(y)
                                pressedIndex = hoveredIndex
                            }

                            PointerEventType.Exit -> {
                                pointerHovered = false
                                hoveredIndex = -1
                                pressedIndex = -1
                            }
                        }
                    }
                }
            }
            .pointerInput(entries.size, shadowPadPx, collapsedPx) {
                detectTapGestures(
                    onPress = {
                        pressedIndex = hoveredIndex
                        tryAwaitRelease()
                        pressedIndex = -1
                    },
                    onTap = { offset ->
                        val insideX = offset.x <= shadowPadPx + latestWidthPx + 8f
                        val index = indexAtY(offset.y)
                        if (insideX && index >= 0 && index < entries.size) {
                            val entry = entries[index]
                            if (entry.isSidebarAction) {
                                QuestNavBridge.requestOpenSidebar()
                            } else {
                                QuestNavBridge.requestNavigate(entry.screen)
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(modifier = Modifier.padding(horizontal = NavWindowShadowPad)) {
            // 胶囊外框：先画主窗口快照的 26dp 模糊背景，再叠胶囊本体
            Box(
                modifier = Modifier
                    .width(navWidth)
                    .clip(NavPillPillShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background)
                        .visionSpecularBorder(34.dp)
                        .padding(NavPillItemSpacing),
                    verticalArrangement = Arrangement.spacedBy(NavPillItemSpacing)
                ) {
                entries.forEachIndexed { index, entry ->
                    val isSelected = entry.screen == selected
                    val isHovered = hoveredIndex == index
                    val isPressed = pressedIndex == index
                    val itemAlpha = when {
                        isPressed -> 0.22f
                        isSelected && isHovered -> 0.18f
                        isSelected -> 0.12f
                        isHovered -> 0.08f
                        else -> 0f
                    }
                    val iconAlpha = if (isSelected || isHovered) 0.96f else 0.62f

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(NavPillItemHeight)
                            .clip(NavPillItemShape)
                            .background(colors.overlay.copy(alpha = itemAlpha)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(NavPillCollapsedWidth - NavPillItemSpacing * 2),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = entry.label,
                                tint = colors.content.copy(alpha = iconAlpha),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (labelAlpha > 0.01f) {
                            Text(
                                text = entry.label,
                                color = colors.content.copy(alpha = 0.92f * labelAlpha),
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
