package com.lin0721.linmusic.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lin0721.linmusic.core.ui.theme.MelodiaColors
import com.lin0721.linmusic.quest.QuestSpatialLayoutStore

/**
 * 设置 → 外观 → 「空间胶囊位置」：
 * 给左侧导航胶囊、底部音乐胶囊各一组 上 / 下 / 左 / 右 / 前 / 后 按钮，
 * 直接改 QuestSpatialLayoutStore 里的 x / y / z，立刻作用到 QuestSpatialShell 的 SpatialWindow offset。
 */
@Composable
fun QuestSpatialLayoutSettings() {
    Column(modifier = Modifier.fillMaxWidth()) {
        CapsuleAdjustBlock(
            title = "左侧导航胶囊",
            x = QuestSpatialLayoutStore.navX,
            y = QuestSpatialLayoutStore.navY,
            z = QuestSpatialLayoutStore.navZ,
            onAdjust = { dx, dy, dz -> QuestSpatialLayoutStore.adjustNav(dx, dy, dz) },
            onReset = { QuestSpatialLayoutStore.resetNav() }
        )
        HorizontalDivider(color = MelodiaColors.Divider)
        CapsuleAdjustBlock(
            title = "底部音乐胶囊",
            x = QuestSpatialLayoutStore.dockX,
            y = QuestSpatialLayoutStore.dockY,
            z = QuestSpatialLayoutStore.dockZ,
            onAdjust = { dx, dy, dz -> QuestSpatialLayoutStore.adjustDock(dx, dy, dz) },
            onReset = { QuestSpatialLayoutStore.resetDock() }
        )
        HorizontalDivider(color = MelodiaColors.Divider)
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MelodiaColors.Fill)
                .clickable { QuestSpatialLayoutStore.resetAll() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "两个胶囊都恢复默认",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun CapsuleAdjustBlock(
    title: String,
    x: Float,
    y: Float,
    z: Int,
    onAdjust: (dx: Float, dy: Float, dz: Int) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = "X ${fmt(x)}dp · Y ${fmt(y)}dp · Z ${if (z > 0) "+" else ""}$z 档（-5…5）",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdjustButton("↑ 上") { onAdjust(0f, -QuestSpatialLayoutStore.XY_STEP, 0) }
            AdjustButton("↓ 下") { onAdjust(0f, QuestSpatialLayoutStore.XY_STEP, 0) }
            AdjustButton("← 左") { onAdjust(-QuestSpatialLayoutStore.XY_STEP, 0f, 0) }
            AdjustButton("→ 右") { onAdjust(QuestSpatialLayoutStore.XY_STEP, 0f, 0) }
            AdjustButton("前 +Z") { onAdjust(0f, 0f, QuestSpatialLayoutStore.Z_STEP) }
            AdjustButton("后 −Z") { onAdjust(0f, 0f, -QuestSpatialLayoutStore.Z_STEP) }
            AdjustButton("恢复默认") { onReset() }
        }
        Text(
            text = "每次 XY ±4dp，Z ±1 档；前 = 靠近用户（+Z），后 = 远离（−Z）。改完立即生效并保存。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun AdjustButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MelodiaColors.Fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp
        )
    }
}

private fun fmt(v: Float): String =
    if (v == v.toInt().toFloat()) v.toInt().toString() else String.format("%.1f", v)
