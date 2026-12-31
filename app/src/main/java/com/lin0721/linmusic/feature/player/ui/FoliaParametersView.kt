package com.lin0721.linmusic.feature.player.ui

import android.graphics.Color as AndroidColor
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lin0721.linmusic.core.player.domain.LyricLine
import kotlinx.coroutines.delay

/**
 * 样式参数页：加载 Folia 引擎自带的 `stage.html?parameters` 调参界面（每个样式专属的滑块）。
 * 页面通过 FoliaBridge.tuning(JSON) 回传全部 tunings（形如 {"classic": {...}}），
 * 由调用方写入设置并在后续快照的 settings.tunings 里带给歌词舞台。
 */
@Suppress("DEPRECATION")
@Composable
fun FoliaParametersView(
    lyrics: List<LyricLine>,
    mode: String,
    textScale: Float,
    offsetMs: Int,
    reducedMotion: Boolean,
    fps: Int,
    background: String,
    tunings: String,
    onTuning: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pageReady by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val lyricsState = rememberUpdatedState(lyrics)
    val modeState = rememberUpdatedState(mode)
    val textScaleState = rememberUpdatedState(textScale)
    val offsetState = rememberUpdatedState(offsetMs)
    val reducedState = rememberUpdatedState(reducedMotion)
    val fpsState = rememberUpdatedState(fps)
    val backgroundState = rememberUpdatedState(background)
    val tuningsState = rememberUpdatedState(tunings)
    val onTuningState = rememberUpdatedState(onTuning)

    Column(modifier = modifier.fillMaxSize().background(Color(0xFF0B1020)).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("样式参数", color = Color(0xFFE5E8F0), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                "完成",
                color = Color(0xFFE8BE59),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            Log.d("FoliaWeb", "params onPageFinished $url")
                            // Quest 的 WebView 把 100vh 解析成 0：stage.html 只在普通舞台模式里用 innerHeight
                            // 钉 --folia-vh，?parameters 模式跳过了那段，这里补钉页面像素高度，否则参数面板高度为 0。
                            view?.evaluateJavascript(
                                "(function(){try{" +
                                    // .parameters 是 position:absolute;inset:0，而 #root 不是定位元素 → 包含块是视口
                                    // （Quest WebView 的 ICB 高度只有 40px，不是 innerHeight）。让 #root 成为定位上下文，
                                    // 绝对定位的 .parameters 才会按 --folia-vh 的高度铺开。
                                    "var st=document.getElementById('melodia-params-fix');if(!st){st=document.createElement('style');st.id='melodia-params-fix';st.textContent='#root{position:relative!important}';document.head.appendChild(st)}" +
                                    "var p=function(){document.documentElement.style.setProperty('--folia-vh',window.innerHeight+'px')};" +
                                    "p();window.addEventListener('resize',p);setTimeout(p,300);setTimeout(p,1200);" +
                                    "return 'vh='+window.innerHeight+' dpr='+window.devicePixelRatio+' w='+window.innerWidth}catch(e){return 'pin-err:'+e.message}})()"
                            ) { r -> Log.d("FoliaWeb", "params layout fix -> $r") }
                            pageReady = true
                        }
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            Log.d("FoliaWeb", "params onReceivedError ${request?.url} ${error?.description}")
                        }
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            if (!ENGINE_HOST.equals(uri.host, ignoreCase = true)) return null
                            val path = uri.path ?: return null
                            if (path.contains("..")) return null
                            val ctx = view?.context ?: return null
                            val assetPath = if (path.startsWith(ENGINE_ASSET_PREFIX)) {
                                "engine/" + path.substring(ENGINE_ASSET_PREFIX.length)
                            } else {
                                "engine" + path
                            }
                            return try {
                                val stream = ctx.assets.open(assetPath)
                                val mime = mimeFor(assetPath)
                                val encoding = if (mime.startsWith("text/") || mime == "application/json") "utf-8" else null
                                WebResourceResponse(mime, encoding, stream)
                            } catch (e: Exception) {
                                Log.d("FoliaWeb", "params asset miss: $assetPath (${e.message})")
                                null
                            }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            Log.d("FoliaWeb", "params console: ${consoleMessage?.message()} @${consoleMessage?.lineNumber()}")
                            return true
                        }
                    }
                    addJavascriptInterface(object {
                        @JavascriptInterface fun viewport(): String = "null"
                        @JavascriptInterface fun log(message: String) { Log.d("FoliaWeb", "params log $message") }
                        @JavascriptInterface fun boot(payload: String) { Log.d("FoliaWeb", "params boot ${payload.take(120)}") }
                        @JavascriptInterface fun ready(modes: String) { Log.d("FoliaWeb", "params ready") }
                        @JavascriptInterface fun control(action: String, value: String) { }
                        @JavascriptInterface fun control(action: String, value: Double) { }
                        @JavascriptInterface fun error(message: String) { Log.d("FoliaWeb", "params error $message") }
                        @JavascriptInterface fun tuning(payload: String) {
                            Log.d("FoliaWeb", "params tuning len=${payload.length}")
                            onTuningState.value(payload)
                        }
                    }, "FoliaBridge")
                    loadUrl(ENGINE_BASE_URL + "stage.html?parameters")
                }.also { webView = it }
            }
        )
    }

    LaunchedEffect(pageReady) {
        if (!pageReady) return@LaunchedEffect
        val wv = webView ?: return@LaunchedEffect
        val ready = waitForFoliaRender(wv, 80)
        Log.d("FoliaWeb", "params FoliaRender ready=$ready")
        if (!ready) return@LaunchedEffect
        val snap = buildSnapshotJson(
            lyricsState.value, 0.0, false, modeState.value, 1, 1,
            textScaleState.value * 0.6f, offsetState.value, reducedState.value, fpsState.value,
            backgroundState.value, tuningsState.value
        )
        pushToFolia(wv, "window.FoliaRender.accept($snap)", "params snapshot") { }
        delay(400)
        Log.d("FoliaWeb", "params pushed")
    }
}
