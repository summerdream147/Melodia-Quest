package com.lin0721.linmusic.feature.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Folia 歌词动效设置（右侧 1/3 的侧边面板，左侧留给歌词舞台做实时预览）。
 *
 * 设计参照 Folia（com.kepc.foliarear）原生设置页：分节卡片 + 列表行 / 滑块行 / 下拉选择 / 开关，
 * 末尾「恢复默认设置」用确认对话框（样式、背景、字号和各样式参数将恢复默认）。
 * 样式中文名与副标题沿用原 APK 的 VisualStyle 文案（流光、心象、云阶、浮名……）。
 */
@Composable
private fun FoliaMotionSettingsPanelOld(
    mode: String,
    resolution: String,
    textScale: Float = 1f,
    offsetMs: Int = 0,
    reducedMotion: Boolean = false,
    fps: Int = 60,
    background: String = "common",
    stereo: Boolean = false,
    stereoDepth: Float = 14f,
    stereoBg: Float = 0f,
    onModeChange: (String) -> Unit,
    onResolutionChange: (String) -> Unit,
    onTextScaleChange: (Float) -> Unit = {},
    onOffsetMsChange: (Int) -> Unit = {},
    onReducedMotionChange: (Boolean) -> Unit = {},
    onFpsChange: (Int) -> Unit = {},
    onBackgroundChange: (String) -> Unit = {},
    onStereoChange: (Boolean) -> Unit = {},
    onStereoDepthChange: (Float) -> Unit = {},
    onStereoBgChange: (Float) -> Unit = {},
    onOpenParameters: () -> Unit = {},
    onReset: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var confirmReset by remember { mutableStateOf(false) }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("恢复默认设置") },
            text = { Text("样式、背景、字号和各样式参数将恢复默认。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onReset()
                }) { Text("恢复") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("取消") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(cs.surface)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("动效设置", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
            Spacer(Modifier.weight(1f))
            Text(
                "完成",
                fontSize = 14.sp,
                color = cs.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Text(
            "选择歌词动效的样式与动态参数",
            fontSize = 12.sp,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
        )

        SectionTitle("样式")
        SettingsCard {
            FoliaStyles.chunked(4).forEachIndexed { index, rowStyles ->
                if (index > 0) RowDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowStyles.forEach { style ->
                        StyleChip(
                            style = style,
                            selected = style.id == mode,
                            modifier = Modifier.weight(1f)
                        ) { onModeChange(style.id) }
                    }
                    repeat(4 - rowStyles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        SectionTitle("画面")
        SettingsCard {
            var backgroundMenu by remember { mutableStateOf(false) }
            Box {
                SettingRow(
                    title = "背景样式",
                    value = FoliaBackgrounds.firstOrNull { it.first == background }?.second ?: background,
                    showChevron = true,
                    onClick = { backgroundMenu = true }
                )
                DropdownMenu(expanded = backgroundMenu, onDismissRequest = { backgroundMenu = false }) {
                    FoliaBackgrounds.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                backgroundMenu = false
                                onBackgroundChange(value)
                            }
                        )
                    }
                }
            }
            RowDivider()
            SliderSetting(
                title = "歌词字号",
                value = textScale,
                range = 0.75f..1.4f,
                steps = 64,
                valueText = { "${(it * 100).roundToInt()}%" },
            ) { onTextScaleChange((it * 100).roundToInt() / 100f) }
            RowDivider()
            SliderSetting(
                title = "歌词时间微调",
                value = offsetMs.toFloat(),
                range = -3000f..3000f,
                steps = 119,
                valueText = { String.format("%+d ms", (it / 50).roundToInt() * 50) },
            ) { onOffsetMsChange((it / 50).roundToInt() * 50) }
            RowDivider()
            var resMenu by remember { mutableStateOf(false) }
            Box {
                SettingRow(
                    title = "渲染分辨率",
                    value = FoliaResolutions.firstOrNull { it.first == resolution }?.second ?: resolution,
                    showChevron = true,
                    onClick = { resMenu = true }
                )
                DropdownMenu(expanded = resMenu, onDismissRequest = { resMenu = false }) {
                    FoliaResolutions.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                resMenu = false
                                onResolutionChange(value)
                            }
                        )
                    }
                }
            }
            RowDivider()
            var fpsMenu by remember { mutableStateOf(false) }
            Box {
                SettingRow(
                    title = "帧率设置",
                    subtitle = "动画帧率，会影响功耗",
                    value = "$fps FPS",
                    showChevron = true,
                    onClick = { fpsMenu = true }
                )
                DropdownMenu(expanded = fpsMenu, onDismissRequest = { fpsMenu = false }) {
                    listOf(30, 60, 120).forEach { value ->
                        DropdownMenuItem(
                            text = { Text("$value FPS") },
                            onClick = {
                                fpsMenu = false
                                onFpsChange(value)
                            }
                        )
                    }
                }
            }
        }

        SectionTitle("动画")
        SettingsCard {
            SettingRow(
                title = "减少动态效果",
                subtitle = "减少入场与背景运动",
            ) {
                Switch(checked = reducedMotion, onCheckedChange = onReducedMotionChange)
            }
        }

        SectionTitle("立体")
        SettingsCard {
            SettingRow(
                title = "双眼立体",
                subtitle = "Quest 的 SBS 立体合成（Horizon OS 2.7+）",
            ) {
                Switch(checked = stereo, onCheckedChange = onStereoChange)
            }
            if (stereo) {
                RowDivider()
                SliderSetting(
                    title = "视差深度",
                    value = stereoDepth,
                    range = 0f..40f,
                    steps = 39,
                    valueText = { "${it.roundToInt()} px" },
                ) { onStereoDepthChange(it) }
            }
        }
        SectionTitle("样式参数")
        SettingsCard {
            SettingRow(
                title = "调整样式参数",
                subtitle = "编辑「${FoliaStyles.firstOrNull { it.id == mode }?.title ?: mode}」的专属参数",
                showChevron = true,
                onClick = onOpenParameters
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { confirmReset = true }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("恢复默认设置", fontSize = 15.sp, color = cs.primary, fontWeight = FontWeight.Medium)
        }
    }
}

private data class FoliaStyleEntry(val id: String, val title: String, val subtitle: String)

private val FoliaStyles = listOf(
    FoliaStyleEntry("classic", "流光", "逐字微光"),
    FoliaStyleEntry("cadenza", "心象", "意境排布"),
    FoliaStyleEntry("partita", "云阶", "错落词阶"),
    FoliaStyleEntry("fume", "浮名", "大字漫游 · 星轨叠影"),
    FoliaStyleEntry("claddagh", "回环", "环形流转"),
    FoliaStyleEntry("tilt", "倾诉", "错落排版"),
    FoliaStyleEntry("diorama", "镜台", "三维舞台"),
    FoliaStyleEntry("monet", "莫奈", "印象流彩"),
    FoliaStyleEntry("pendolo", "时计", "时针律动"),
    FoliaStyleEntry("sonnet", "商籁", "诗句叙事"),
    FoliaStyleEntry("tempera", "凝彩", "层叠绘境"),
    FoliaStyleEntry("lumiere", "绘光", "舞台光束"),
    FoliaStyleEntry("hanabi", "花火", "花火绽放"),
    FoliaStyleEntry("nebbia", "雾笺", "雾窗书写"),
    FoliaStyleEntry("still", "静止", "静谧阅读"),
)

private val FoliaBackgrounds = listOf(
    "common" to "几何",
    "latent" to "隐现",
    "monet" to "莫奈",
    "nomand" to "游牧",
    "sora" to "空",
)

private val FoliaResolutions = listOf(
    "1.5" to "高（1.5×）",
    "1" to "标准（1×）",
    "0.75" to "低（0.75×）",
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content
    )
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f))
    )
}

@Composable
private fun RowSpacer() {
    RowDivider()
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        if (showChevron) {
            Text(
                text = "▾",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
        if (trailing != null) trailing()
    }
}

@Composable
private fun StyleChip(
    style: FoliaStyleEntry,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) cs.primary.copy(alpha = 0.16f) else cs.onSurfaceVariant.copy(alpha = 0.08f))
            .then(if (selected) Modifier.border(1.dp, cs.primary, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        Text(
            text = style.title,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.primary else cs.onSurface,
            maxLines = 1
        )
        Text(
            text = style.subtitle,
            fontSize = 9.sp,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SliderSetting(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: (Float) -> String,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableStateOf(value) }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = valueText(local),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local) },
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun FoliaMotionSettingsPanel(
    mode: String,
    resolution: String,
    textScale: Float = 1f,
    offsetMs: Int = 0,
    reducedMotion: Boolean = false,
    fps: Int = 60,
    background: String = "common",
    stereo: Boolean = false,
    stereoDepth: Float = 14f,
    stereoBg: Float = 0f,
    onModeChange: (String) -> Unit,
    onResolutionChange: (String) -> Unit,
    onTextScaleChange: (Float) -> Unit = {},
    onOffsetMsChange: (Int) -> Unit = {},
    onReducedMotionChange: (Boolean) -> Unit = {},
    onFpsChange: (Int) -> Unit = {},
    onBackgroundChange: (String) -> Unit = {},
    onStereoChange: (Boolean) -> Unit = {},
    onStereoDepthChange: (Float) -> Unit = {},
    onStereoBgChange: (Float) -> Unit = {},
    onOpenParameters: () -> Unit = {},
    onReset: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FoliaSettingsWebView(
        mode = mode,
        resolution = resolution,
        textScale = textScale,
        offsetMs = offsetMs,
        reducedMotion = reducedMotion,
        fps = fps,
        background = background,
        stereo = stereo,
        stereoDepth = stereoDepth,
        stereoBg = stereoBg,
        onModeChange = onModeChange,
        onResolutionChange = onResolutionChange,
        onTextScaleChange = onTextScaleChange,
        onOffsetMsChange = onOffsetMsChange,
        onReducedMotionChange = onReducedMotionChange,
        onFpsChange = onFpsChange,
        onBackgroundChange = onBackgroundChange,
        onStereoChange = onStereoChange,
        onStereoDepthChange = onStereoDepthChange,
        onStereoBgChange = onStereoBgChange,
        onOpenParameters = onOpenParameters,
        onReset = onReset,
        onDismiss = onDismiss,
        modifier = modifier
    )
}
