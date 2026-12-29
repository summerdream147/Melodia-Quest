package com.lin0721.linmusic.core.ui.components

import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.questui.QuestToggle

// QuestUI 版开关：visionOS 风格的 QuestToggle 替换原来的 M3 Switch。
// 保留原名和参数签名，调用方不用改。colors 仅为兼容旧签名，QuestUI 开关外观由组件库决定。

@Composable
fun MelodiaSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors()
) {
    QuestToggle(
        checked = checked,
        onCheckedChange = { onCheckedChange?.invoke(it) },
        modifier = modifier,
        enabled = enabled
    )
}
