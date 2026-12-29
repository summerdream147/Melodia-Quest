package com.lin0721.linmusic.quest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 主窗口 ↔ 底部音乐胶囊空间窗口 的状态桥（与 QuestNavBridge 同一套做法）。
 * 两个 Composition（两个 SpatialWindow）读不到彼此的 ViewModel，只能用进程内单例传值：
 *  - 主窗口 → 子窗口：曲目信息、播放态、进度、喜欢态、是否显示
 *  - 子窗口 → 主窗口：播放控制请求（计数自增，主窗口 LaunchedEffect 消费）
 */
object QuestDockBridge {
    var visible by mutableStateOf(false)
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var artworkUri by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var progress by mutableStateOf(0f)
    var liked by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    // 播放模式 ordinal：0=LIST_LOOP 顺序 1=SINGLE_LOOP 单曲 2=SHUFFLE 随机
    var playMode by mutableStateOf(0)
    var positionMs by mutableStateOf(0L)
    var durationMs by mutableStateOf(0L)

    var pendingTogglePlay by mutableStateOf(0)
    var pendingNext by mutableStateOf(0)
    var pendingPrevious by mutableStateOf(0)
    var pendingLike by mutableStateOf(0)
    var pendingOpen by mutableStateOf(0)
    var pendingShuffle by mutableStateOf(0)
    var pendingSeek by mutableStateOf(0)
    var pendingLyrics by mutableStateOf(0)
    var pendingQueue by mutableStateOf(0)
    var seekFraction by mutableStateOf(0f)

    fun requestTogglePlay() { pendingTogglePlay++ }
    fun requestNext() { pendingNext++ }
    fun requestPrevious() { pendingPrevious++ }
    fun requestLike() { pendingLike++ }
    fun requestOpen() { pendingOpen++ }
    fun requestShuffle() { pendingShuffle++ }
    fun requestSeek(fraction: Float) { seekFraction = fraction.coerceIn(0f, 1f); pendingSeek++ }
    fun requestLyrics() { pendingLyrics++ }
    fun requestQueue() { pendingQueue++ }
}
