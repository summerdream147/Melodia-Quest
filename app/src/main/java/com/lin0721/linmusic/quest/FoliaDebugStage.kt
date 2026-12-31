package com.lin0721.linmusic.quest

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.lin0721.linmusic.core.player.domain.LyricLine
import com.lin0721.linmusic.feature.player.ui.FoliaLyricsView

/**
 * 诊断舞台：不经过播放器与全屏歌词页的布局，直接全屏渲染 FoliaLyricsView 与样例歌词，
 * 用于确认 Quest 的 WebView 能否把 engine 画出来。
 *
 * 触发：adb shell am start -n com.lin0721.linmusic.quest/com.lin0721.linmusic.MainActivity \
 *   --ez debug_folia_stage true [--es debug_folia_mode classic] [--es debug_folia_resolution 1]
 */
@Composable
fun FoliaDebugStage(mode: String = "classic", resolution: String = "1") {
    val lyrics = remember {
        listOf(
            LyricLine(timeMs = 0, durationMs = 4000, text = "夜色渐浓 风轻轻吹过", translation = "The night grows deep"),
            LyricLine(timeMs = 4000, durationMs = 4000, text = "谁在远方 唱着那首歌", translation = "Someone far away is singing"),
            LyricLine(timeMs = 8000, durationMs = 4000, text = "时间慢慢 流淌成河", translation = "Time slowly flows into a river"),
            LyricLine(timeMs = 12000, durationMs = 4000, text = "我在梦里 看见了你", translation = "I saw you in my dream"),
            LyricLine(timeMs = 16000, durationMs = 4000, text = "灯火阑珊 人声渐远", translation = "The lights fade away"),
            LyricLine(timeMs = 20000, durationMs = 4000, text = "月光落满 安静的城市", translation = "Moonlight fills the quiet city"),
            LyricLine(timeMs = 24000, durationMs = 4000, text = "我们说好 不说再见", translation = "We agreed not to say goodbye"),
            LyricLine(timeMs = 28000, durationMs = 4000, text = "就让回忆 留在昨天", translation = "Let the memories stay in yesterday"),
        )
    }
    val start = remember { SystemClock.elapsedRealtime() }
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF101010))) {
        FoliaLyricsView(
            lyrics = lyrics,
            currentPositionProvider = { SystemClock.elapsedRealtime() - start },
            isPlayingProvider = { true },
            mode = mode,
            resolution = resolution,
            modifier = Modifier.fillMaxSize()
        )
    }
}
