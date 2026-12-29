package com.lin0721.linmusic.quest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 胶囊 → 全屏播放页 的一次性请求：
 *  - 歌词：展开全屏歌词
 *  - 队列：打开播放队列面板
 * 子窗口（SpatialWindow）没法直接操作播放页内部状态，用这个进程内单例传递请求；
 * 由 FullPlayerScreen 里的 LaunchedEffect 消费（计数变化即触发）。
 */
object QuestPlayerRequests {
    var pendingLyrics by mutableIntStateOf(0)
    var pendingQueue by mutableIntStateOf(0)

    fun requestLyrics() { pendingLyrics++ }
    fun requestQueue() { pendingQueue++ }
}
