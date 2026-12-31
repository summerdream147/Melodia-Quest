package com.lin0721.linmusic.feature.player.ui

import android.graphics.Color as AndroidColor
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.lin0721.linmusic.core.player.domain.LyricLine
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

/**
 * 全屏歌词的 JIZURA 引擎视图（WebView 直显）。
 *
 * 把 Melodia 的歌词时间轴转成 LRC，交给 JIZURA 的 J.plan() 自动构成「文字 PV」切割，
 * 每帧用当前播放位置驱动 J.Renderer.frame() 渲染到 canvas。
 *
 * 注：此前发现 Quest VR 面板里 WebView 的 canvas 更新不会刷新到屏幕，
 * 本版在每次 evaluateJavascript 喂时间后调用 webView.invalidate() 强制重绘，验证是否能恢复刷新。
 */
@Suppress("DEPRECATION")
@Composable
fun JizuraLyricsView(
    lyrics: List<LyricLine>,
    currentPositionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    val lrc = remember(lyrics) { buildJizuraLrc(lyrics) }
    var pageReady by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(Unit) { Log.d("JizuraWeb", "JizuraLyricsView composed") }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                settings.allowFileAccessFromFileURLs = true
                settings.allowUniversalAccessFromFileURLs = true
                settings.domStorageEnabled = true
                settings.allowContentAccess = true
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        Log.d("JizuraWeb", "onPageStarted $url")
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        Log.d("JizuraWeb", "onPageFinished $url")
                        pageReady = true
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        Log.d("JizuraWeb", "onReceivedError ${request?.url} ${error?.description}")
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        Log.d("JizuraWeb", "console: ${consoleMessage?.message()} @${consoleMessage?.lineNumber()}")
                        return true
                    }
                }
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun log(message: String) {
                        Log.d("JizuraWeb", message)
                    }
                }, "JzBridge")
                loadUrl("file:///android_asset/jizura/player.html")
            }.also { webView = it }
        }
    )

    // 页面加载完成后 init：把 LRC 交给 JIZURA 生成 plan
    LaunchedEffect(pageReady, lrc) {
        if (!pageReady) return@LaunchedEffect
        val wv = webView ?: return@LaunchedEffect
        if (lrc.isEmpty()) return@LaunchedEffect
        Log.d("JizuraWeb", "call jzInit lrcLen=${lrc.length}")
        val quoted = JSONObject.quote(lrc)
        wv.evaluateJavascript("window.jzInit($quoted, '16:9', 720)", null)
    }

    // 每帧把当前播放位置喂给 JIZURA，并强制 WebView 重绘
    LaunchedEffect(pageReady) {
        if (!pageReady) return@LaunchedEffect
        val wv = webView ?: return@LaunchedEffect
        var feed = 0
        while (true) {
            delay(16)
            val t = currentPositionProvider() / 1000.0
            if (feed++ % 300 == 0) Log.d("JizuraWeb", "feed t=$t")
            wv.evaluateJavascript("window.jzSetTime($t)", null)
            wv.invalidate()
        }
    }
}

/** 把 Melodia 的带时间歌词转成 JIZURA 能解析的标准 LRC。 */
private fun buildJizuraLrc(lyrics: List<LyricLine>): String {
    val sb = StringBuilder()
    for (line in lyrics) {
        val text = line.text.trim()
        if (text.isEmpty()) continue
        val ms = line.timeMs.coerceAtLeast(0)
        val mm = ms / 60000
        val sec = (ms % 60000) / 1000.0
        sb.append('[').append(mm.toString().padStart(2, '0')).append(':')
        sb.append(String.format(Locale.US, "%06.3f", sec))
        sb.append(']').append(text).append('\n')
    }
    return sb.toString()
}
