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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.viewinterop.AndroidView
import com.lin0721.linmusic.core.player.domain.LyricLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

internal const val ENGINE_HOST = "melodia.local"
internal const val ENGINE_BASE_URL = "https://melodia.local/assets/engine/"
internal const val ENGINE_ASSET_PREFIX = "/assets/engine/"
internal const val PROBE_JS =
    "(function(){try{return !!(window.FoliaRender&&window.FoliaRender.accept)}catch(e){return false}})()"

/** 运行时自检：视口/舞台/画布尺寸、WebGL 上下文是否存活、引擎当前行。用于定位"ready 但画面空白"。 */
private const val DIAG_JS =
    "(function(){try{var o={};" +
    "o.vw=innerWidth;o.vh=innerHeight;o.dpr=devicePixelRatio;" +
    "var m=document.querySelector('meta[name=\"viewport\"]');o.meta=m?m.content:null;" +
    "o.panel=window.__foliaPhysicalPanel||null;" +
    "var s=document.querySelector('[data-engine-stage]');" +
    "o.stage=s?{w:s.clientWidth,h:s.clientHeight}:null;" +
    "var cs=s?s.querySelectorAll('canvas'):[];o.canvases=[];" +
    "for(var i=0;i<cs.length;i++){var c=cs[i],g=null;" +
    "try{g=c.getContext('webgl2')||c.getContext('webgl')}catch(e){}" +
    "o.canvases.push({w:c.width,h:c.height,cw:c.clientWidth,ch:c.clientHeight,gl:!!g,lost:g&&g.isContextLost?g.isContextLost():null});}" +
    "var p=document.createElement('canvas'),pg=null;" +
    "try{pg=p.getContext('webgl2')||p.getContext('webgl')}catch(e){o.glErr=String(e)}" +
    "o.glAvail=!!pg;" +
    "if(pg){var d=pg.getExtension('WEBGL_debug_renderer_info');o.glRenderer=d?pg.getParameter(d.UNMASKED_RENDERER_WEBGL):pg.getParameter(pg.RENDERER);}" +
    "var n=window.FoliaRender&&window.FoliaRender.inspect?window.FoliaRender.inspect():null;" +
    "if(n){o.t=n.time;o.style=n.style;o.idx=n.currentLineIndex;o.text=n.currentText;o.layout=n.layout;}" +
    "return JSON.stringify(o)}catch(e){return 'diag-err:'+((e&&e.message)||e)}})()"

/**
 * Folia（https://github.com/huleixin/folia-rear-lyrics，即 Tingyu Android 使用的 engine）歌词舞台。
 *
 * stage.html 通过 `<script type="module" src="./rear.js">` 加载 ES 模块，Chromium 在 file:// 下会按
 * CORS 规则拦截模块脚本，所以这里用一个虚拟的 https 源（melodia.local）并提供 shouldInterceptRequest
 * 把 /assets/engine/ 目录下的资源从 APK assets 直接回写，保证模块脚本和 wasm 能正常加载。
 *
 * 数据接口：window.FoliaRender.accept(snapshot)，window.FoliaBridge.viewport() 提供面板尺寸。
 */
@Suppress("DEPRECATION")
@Composable
fun FoliaLyricsView(
    lyrics: List<LyricLine>,
    currentPositionProvider: () -> Long,
    isPlayingProvider: () -> Boolean,
    mode: String = "classic",
    resolution: String = "1",
    textScale: Float = 1f,
    offsetMs: Int = 0,
    reducedMotion: Boolean = false,
    fps: Int = 60,
    background: String = "common",
    tunings: String = "{}",
    title: String = "",
    artist: String = "",
    coverUrl: String = "",
    trackId: String = "",
    durationMs: Long = 0L,
    stereo: Boolean = false,
    stereoDepth: Float = 14f,
    stereoBg: Float = 0f,
    modifier: Modifier = Modifier,
) {
    var pageReady by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val resolutionState = rememberUpdatedState(resolution)
    val textScaleState = rememberUpdatedState(textScale)
    val offsetMsState = rememberUpdatedState(offsetMs)
    val reducedMotionState = rememberUpdatedState(reducedMotion)
    val fpsState = rememberUpdatedState(fps)
    val backgroundState = rememberUpdatedState(background)
    val tuningsState = rememberUpdatedState(tunings)
    val stereoDepthState = rememberUpdatedState(stereoDepth)
    val stereoBgState = rememberUpdatedState(stereoBg)
    val titleState = rememberUpdatedState(title)
    val artistState = rememberUpdatedState(artist)
    val trackIdState = rememberUpdatedState(trackId)
    val durationState = rememberUpdatedState(durationMs)
    var coverData by remember { mutableStateOf("") }
    var dualView by remember { mutableStateOf(false) }
    var webView2 by remember { mutableStateOf<WebView?>(null) }
    var page2Ready by remember { mutableStateOf(false) }
    var reloadEpoch by remember { mutableStateOf(0) }

    // 封面：下载后转成 data URL 交给 engine（页面 CSP 只允许 img-src 'self' data: blob:）。
    LaunchedEffect(coverUrl) {
        coverData = loadCoverDataUrl(coverUrl)
        Log.d("FoliaWeb", "cover loaded len=${coverData.length}")
    }
    val lyricsState = rememberUpdatedState(lyrics)
    val modeState = rememberUpdatedState(mode)
    val posProvider = rememberUpdatedState(currentPositionProvider)
    val playingProvider = rememberUpdatedState(isPlayingProvider)

    LaunchedEffect(Unit) { Log.d("FoliaWeb", "FoliaLyricsView composed (engine https)") }

    Box(modifier = modifier.fillMaxSize()) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView.setWebContentsDebuggingEnabled(true)
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                settings.domStorageEnabled = true
                setBackgroundColor(AndroidColor.TRANSPARENT)
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        Log.d("FoliaWeb", "onPageStarted $url")
                    }
                    override fun onPageFinished(view: WebView?, url: String?) {
                        Log.d("FoliaWeb", "onPageFinished $url")
                        view?.evaluateJavascript(
                            "(function(){try{return typeof window.FoliaRender+'/'+typeof (window.FoliaRender&&window.FoliaRender.accept)}catch(e){return 'probe-err:'+e.message}})()"
                        ) { r -> Log.d("FoliaWeb", "probe(rear) -> $r") }
                        pageReady = true
                    }
                    override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                        Log.d("FoliaWeb", "onRenderProcessGone didCrash=${detail?.didCrash()} prio=${detail?.rendererPriorityAtExit()}")
                        return true
                    }
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        Log.d("FoliaWeb", "onReceivedError ${request?.url} ${error?.description}")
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
                        // stage.html 在 /assets/engine/ 下；Vite 产物里的绝对路径（/assets/VisualizerShell-*.js 等）
                        // 指向 engine 内部的 assets/ 子目录，这里统一映射回 APK assets。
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
                            Log.d("FoliaWeb", "asset miss: $assetPath (${e.message})")
                            null
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        Log.d("FoliaWeb", "console: ${consoleMessage?.message()} @${consoleMessage?.lineNumber()}")
                        return true
                    }
                }
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun viewport(): String {
                        val w = this@apply.width
                        val h = this@apply.height
                        if (w <= 0 || h <= 0) return "null"
                        val f = (resolutionState.value.toFloatOrNull() ?: 1f).coerceIn(0.5f, 2f)
                        return "{\"width\":${(w * f).toInt()},\"height\":${(h * f).toInt()}}"
                    }
                    @JavascriptInterface fun log(message: String) { Log.d("FoliaWeb", message) }
                    @JavascriptInterface fun boot(payload: String) { Log.d("FoliaWeb", "boot ${payload.take(180)}") }
                    @JavascriptInterface fun ready(modes: String) { Log.d("FoliaWeb", "ready $modes") }
                    @JavascriptInterface fun control(action: String, value: String) { Log.d("FoliaWeb", "control $action $value") }
                    @JavascriptInterface fun control(action: String, value: Double) { Log.d("FoliaWeb", "control $action $value") }
                    @JavascriptInterface fun error(message: String) { Log.d("FoliaWeb", "error $message") }
                    @JavascriptInterface fun tuning(payload: String) { Log.d("FoliaWeb", "tuning ${payload.take(180)}") }
                }, "FoliaBridge")
                loadUrl(ENGINE_BASE_URL + "stage.html")
            }.also { webView = it }
        }
    )

    run {
        AndroidView(
            modifier = Modifier.fillMaxSize().alpha(if (stereo) 1f else 0f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = true
                    settings.domStorageEnabled = true
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            Log.d("FoliaWeb", "onPageFinished2 $url")
                            view?.evaluateJavascript("(function(){try{var st=document.createElement('style');st.textContent='[data-background-mode]{visibility:hidden !important} html,body,#root,main.viewport,.stage,.renderer-content{background:transparent !important}';document.head.appendChild(st);var L=function(){try{var c=document.querySelectorAll('[data-background-mode] canvas');for(var i=0;i<c.length;i++){try{var g=c[i].getContext('webgl2')||c[i].getContext('webgl');if(g){var e=g.getExtension('WEBGL_lose_context');if(e)e.loseContext();}}catch(e){}}}catch(e){}};return 'lyr-css-ok'}catch(e){return 'err:'+e.message}})()") { r -> Log.d("FoliaWeb", "lyric layer css -> $r") }
                            page2Ready = true
                        }
                        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                            Log.d("FoliaWeb", "onRenderProcessGone didCrash=${detail?.didCrash()} prio=${detail?.rendererPriorityAtExit()}")
                            return true
                        }
                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            Log.d("FoliaWeb", "onReceivedError2 ${request?.url} ${error?.description}")
                        }
                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            if (!ENGINE_HOST.equals(uri.host, ignoreCase = true)) return null
                            val path = uri.path ?: return null
                            if (path.contains("..")) return null
                            val cx = view?.context ?: return null
                            val assetPath = if (path.startsWith(ENGINE_ASSET_PREFIX)) "engine/" + path.substring(ENGINE_ASSET_PREFIX.length) else "engine" + path
                            return try {
                                val stream = cx.assets.open(assetPath)
                                val mime = mimeFor(assetPath)
                                val encoding = if (mime.startsWith("text/") || mime == "application/json") "utf-8" else null
                                WebResourceResponse(mime, encoding, stream)
                            } catch (e: Exception) { Log.d("FoliaWeb", "asset miss2: $assetPath (${e.message})"); null }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean { return true }
                    }
                    addJavascriptInterface(object {
                        @JavascriptInterface fun viewport(): String {
                            val w = this@apply.width
                            val h = this@apply.height
                            if (w <= 0 || h <= 0) return "null"
                            val f = (resolutionState.value.toFloatOrNull() ?: 1f).coerceIn(0.5f, 2f)
                            return "{\"width\":${(w * f).toInt()},\"height\":${(h * f).toInt()}}"
                        }
                        @JavascriptInterface fun log(message: String) { }
                        @JavascriptInterface fun boot(payload: String) { }
                        @JavascriptInterface fun ready(modes: String) { }
                        @JavascriptInterface fun control(action: String, value: String) { }
                        @JavascriptInterface fun control(action: String, value: Double) { }
                        @JavascriptInterface fun error(message: String) { Log.d("FoliaWeb", "layer2 error $message") }
                        @JavascriptInterface fun tuning(payload: String) { }
                    }, "FoliaBridge")
                    loadUrl(ENGINE_BASE_URL + "stage.html")
                }.also { webView2 = it }
            }
        )
    }
    if (stereo) {
        val wv = webView
        if (wv != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> FoliaStereoSurfaceView(ctx, wv, { stereoDepthState.value }, { dualView }, { webView2 }, { stereoBgState.value }) }
            )
        }
    }
    }

    LaunchedEffect(pageReady, stereo) {
        val bgwv = webView ?: return@LaunchedEffect
        if (pageReady && stereo) {
            bgwv.evaluateJavascript("(function(){try{var st=document.createElement('style');st.id='melodia-bg-hide';st.textContent='.stage{visibility:hidden !important}';document.head.appendChild(st);var L=function(){try{var c=document.querySelectorAll('.stage canvas');for(var i=0;i<c.length;i++){try{var g=c[i].getContext('webgl2')||c[i].getContext('webgl');if(g){var e=g.getExtension('WEBGL_lose_context');if(e)e.loseContext();}}catch(e){}}}catch(e){}};return 'bg-css-ok'}catch(e){return 'err:'+e.message}})()") { r -> Log.d("FoliaWeb", "bg layer css -> $r") }
        } else if (pageReady) {
            bgwv.evaluateJavascript("(function(){try{var had=false;if(window.__melodiaLoseTimer){clearInterval(window.__melodiaLoseTimer);window.__melodiaLoseTimer=null;had=true;}var e=document.getElementById('melodia-bg-hide');if(e)e.remove();return had?'reload':'bg-css-removed'}catch(x){return 'err'}})()") { r -> Log.d("FoliaWeb", "bg layer css off -> $r"); if (r != null && r.contains("reload")) { bgwv.loadUrl(ENGINE_BASE_URL + "stage.html"); reloadEpoch++ } }
        }
    }

    LaunchedEffect(pageReady) {
        if (pageReady) {
            val wv = webView ?: return@LaunchedEffect
            wv.evaluateJavascript("(function(){try{if(localStorage.getItem('use_cover_color_bg')==='true'){localStorage.removeItem('use_cover_color_bg');return 'removed'}return 'clean'}catch(e){return 'err'}})()") { r ->
                Log.d("FoliaWeb", "cover color setting -> $r")
                if (r != null && r.contains("removed")) { wv.loadUrl(ENGINE_BASE_URL + "stage.html"); reloadEpoch++ }
            }
        }
    }
    // 快照推送：等 FoliaRender 出现后，歌词/样式变化时发完整 track+settings；否则每 500ms 只发播放锚点。
    LaunchedEffect(pageReady) {
        if (!pageReady) return@LaunchedEffect
        val wv = webView ?: return@LaunchedEffect
        fun pushAll(expr: String, label: String, onFail: () -> Unit) {
            pushToFolia(wv, expr, label, onFail)
            val v2 = webView2
            if (v2 != null && page2Ready) pushToFolia(v2, expr, "", onFail)
        }
        var renderReady = waitForFoliaRender(wv, 80)
        Log.d("FoliaWeb", "FoliaRender ready=$renderReady")
        var lastLinesSig = "\u0000"
        var revision = 0
        var clockRevision = 0
        var tick = 0
        var dualInjected = false
        while (true) {
            if (!renderReady) {
                renderReady = waitForFoliaRender(wv, 20)
                if (renderReady) {
                    Log.d("FoliaWeb", "FoliaRender appeared later")
                    lastLinesSig = "\u0000"
                } else {
                    delay(500)
                    continue
                }
            }
            if (false && !dualInjected && stereo) {
                dualInjected = true
                wv.evaluateJavascript(STEREO_DUAL_JS) { r ->
                    Log.d("FoliaWeb", "stereo dual inject -> $r")
                    if (r != null && r.contains("injected")) dualView = true
                }
            }
            val lyricsNow = lyricsState.value
            val modeNow = modeState.value
            val textScaleNow = textScaleState.value * 0.6f
            val offsetNow = offsetMsState.value
            val reducedNow = reducedMotionState.value
            val fpsNow = fpsState.value
            val backgroundNow = backgroundState.value
            val tuningsNow = tuningsState.value
            val titleNow = titleState.value
            val artistNow = artistState.value
            val trackIdNow = trackIdState.value
            val durationNow = durationState.value
            val coverNow = coverData
            val t = posProvider.value() / 1000.0
            val playing = playingProvider.value()

            val linesSig = lyricsHash(lyricsNow) + "|" + modeNow + "|nativeControls|" +
                textScaleNow + "|" + offsetNow + "|" + reducedNow + "|" + fpsNow + "|" +
                backgroundNow + "|" + tuningsNow + "|" + trackIdNow + "|" + titleNow + "|" +
                artistNow + "|" + durationNow + "|" + coverNow.hashCode() + "|" + reloadEpoch
            if (linesSig != lastLinesSig) {
                lastLinesSig = linesSig
                revision++
                clockRevision++
                val snap = buildSnapshotJson(
                    lyricsNow, t, playing, modeNow, revision, clockRevision,
                    textScaleNow, offsetNow, reducedNow, fpsNow, backgroundNow, tuningsNow,
                    trackIdNow, titleNow, artistNow, coverNow, durationNow
                )
                pushAll("window.FoliaRender.accept($snap)", "full rev=$revision lines=${lyricsNow.size}") {
                    lastLinesSig = "\u0000"
                }
            } else {
                tick++
                if (tick % 4 == 0) {
                    val sentAt = System.currentTimeMillis()
                    val s = "{\"position\":$t,\"playing\":$playing,\"speed\":1,\"sentAt\":$sentAt,\"clockRevision\":$clockRevision}"
                    val v2a = webView2; if (v2a != null && page2Ready) pushToFolia(v2a, "window.FoliaRender.accept($s)", "", { lastLinesSig = "\u0000" }) else pushToFolia(wv, "window.FoliaRender.accept($s)", "", { lastLinesSig = "\u0000" })
                    if (tick % 20 == 0) Log.d("FoliaWeb", "snap t=$t playing=$playing")
                }
            }
            if (tick % 10 == 0) {
                wv.evaluateJavascript(DIAG_JS) { r -> Log.d("FoliaWeb", "diag $r") }
            }
            delay(500)
        }
    }

    LaunchedEffect(stereoBg, stereoDepth, dualView) {
        if (dualView) {
            val wv = webView ?: return@LaunchedEffect
        fun pushAll(expr: String, label: String, onFail: () -> Unit) {
            pushToFolia(wv, expr, label, onFail)
            val v2 = webView2
            if (v2 != null && page2Ready) pushToFolia(v2, expr, "", onFail)
        }
            wv.evaluateJavascript("window.__melodiaSetStereo && window.__melodiaSetStereo($stereoBg, $stereoDepth)") { }
        }
    }}

/** 轮询 window.FoliaRender 是否已由 rear.js 的 module 脚本挂载。 */
internal suspend fun waitForFoliaRender(wv: WebView, attempts: Int): Boolean {
    repeat(attempts) { attempt ->
        val r = suspendCancellableCoroutine<String?> { cont ->
            wv.evaluateJavascript(PROBE_JS) { value -> if (cont.isActive) cont.resume(value) }
        }
        if (r == "true") return true
        if (attempt == 0 || attempt == attempts - 1) Log.d("FoliaWeb", "wait FoliaRender #$attempt -> $r")
        delay(250)
    }
    return false
}

/** 把一段 JS 表达式交给页面执行，失败时记录日志并回调（用于重置 lastLinesSig 触发重发）。 */
internal fun pushToFolia(wv: WebView, expr: String, label: String, onFail: () -> Unit) {
    wv.evaluateJavascript("(function(){try{$expr;return 'ok'}catch(e){return 'err:'+((e&&e.message)||e)}})()") { r ->
        if (r != "\"ok\"") {
            Log.d("FoliaWeb", "$label failed -> $r")
            onFail()
        } else if (label.isNotEmpty()) {
            Log.d("FoliaWeb", "$label -> ok")
        }
    }
}

internal fun mimeFor(path: String): String {
    return when (path.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"
        "js", "mjs" -> "text/javascript"
        "css" -> "text/css"
        "json" -> "application/json"
        "wasm" -> "application/wasm"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "txt" -> "text/plain"
        "webmanifest" -> "application/manifest+json"
        else -> "application/octet-stream"
    }
}

private fun lyricsHash(lyrics: List<LyricLine>): String {
    val sb = StringBuilder()
    for (l in lyrics) sb.append(l.timeMs).append('|').append(l.text).append('\n')
    return sb.toString()
}

/** 构造完整快照：track（lines/title/artist/duration）+ settings(style/fps/offsetMs) + 播放锚点。 */
internal fun buildSnapshotJson(
    lyrics: List<LyricLine>,
    position: Double,
    playing: Boolean,
    style: String,
    revision: Int,
    clockRevision: Int,
    textScale: Float = 1f,
    offsetMs: Int = 0,
    reducedMotion: Boolean = false,
    fps: Int = 60,
    background: String = "common",
    tunings: String = "{}",
    trackId: String = "",
    title: String = "",
    artist: String = "",
    cover: String = "",
    durationMs: Long = 0L,
): String {
    val valid = lyrics.filter { it.text.isNotBlank() }
    val lines = JSONArray()
    for (i in valid.indices) {
        val cur = valid[i]
        val start = cur.timeMs / 1000.0
        val nextStart = if (i + 1 < valid.size) valid[i + 1].timeMs / 1000.0 else start + 5.0
        var end = if (nextStart > start) nextStart else start + maxOf(cur.durationMs / 1000.0, 2.0)
        if (end - start > 12.0) end = start + 12.0
        val text = cur.text.trim()
        val o = JSONObject()
        o.put("startTime", start)
        o.put("endTime", end)
        o.put("fullText", text)
        if (!cur.translation.isNullOrBlank()) o.put("translation", cur.translation)
        val words = JSONArray()
        if (cur.words.isNotEmpty()) {
            for (wi in cur.words) {
                if (wi.text.isBlank()) continue
                val w = JSONObject()
                w.put("text", wi.text)
                w.put("startTime", start + wi.startOffsetMs / 1000.0)
                w.put("endTime", start + (wi.startOffsetMs + wi.durationMs) / 1000.0)
                words.put(w)
            }
        } else {
            val tokens = tokenize(text)
            val dur = (end - start).coerceAtLeast(0.1)
            val totalLen = tokens.sumOf { it.length }.coerceAtLeast(1)
            var acc = 0
            for (tok in tokens) {
                val wStart = start + dur * acc / totalLen
                acc += tok.length
                val wEnd = start + dur * acc / totalLen
                val w = JSONObject()
                w.put("text", tok)
                w.put("startTime", wStart)
                w.put("endTime", wEnd)
                words.put(w)
            }
        }
        o.put("words", words)
        lines.put(o)
    }
    val duration = if (durationMs > 0) durationMs / 1000.0
        else if (valid.isNotEmpty()) valid.last().timeMs / 1000.0 + 5.0 else 0.0

    val track = JSONObject()
    track.put("id", trackId.ifBlank { "melodia" })
    track.put("title", title)
    track.put("artist", artist)
    if (cover.isNotBlank()) track.put("cover", cover)
    track.put("lines", lines)
    track.put("duration", duration)

    val settings = JSONObject()
    settings.put("style", style)
    settings.put("fps", fps)
    settings.put("offsetMs", offsetMs)
    settings.put("textScale", textScale.toDouble())
    settings.put("reducedMotion", reducedMotion)
    settings.put("background", background)
    runCatching { settings.put("tunings", JSONObject(tunings)) }
    // 不要 Folia 自带的上一首/播放/下一首按钮（由 Melodia 的底部胶囊负责播放控制）。
    settings.put("nativeControls", true)

    val root = JSONObject()
    root.put("revision", revision)
    root.put("position", position)
    root.put("playing", playing)
    root.put("speed", 1)
    root.put("sentAt", System.currentTimeMillis())
    root.put("clockRevision", clockRevision)
    root.put("settings", settings)
    root.put("track", track)
    return root.toString()
}

/** 下载封面并转成 data URL（页面 CSP 的 img-src 只允许 'self' data: blob:；data URL 也不会有跨域读像素的问题）。 */
private suspend fun loadCoverDataUrl(url: String): String {
    if (url.isBlank()) return ""
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val conn = java.net.URL(url).openConnection()
            conn.connectTimeout = 4000
            conn.readTimeout = 6000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            val bmp = conn.getInputStream().use { android.graphics.BitmapFactory.decodeStream(it) }
                ?: return@withContext ""
            val scaled = if (bmp.width > 512) {
                android.graphics.Bitmap.createScaledBitmap(bmp, 512, (bmp.height * 512 / bmp.width).coerceAtLeast(1), true)
            } else bmp
            val out = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, out)
            "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.d("FoliaWeb", "cover load failed: ${e.message}")
            ""
        }
    }
}

private fun tokenize(text: String): List<String> {
    val tokens = ArrayList<String>()
    if (text.contains(' ')) {
        val sb = StringBuilder()
        for (ch in text) {
            sb.append(ch)
            if (ch == ' ') { tokens.add(sb.toString()); sb.setLength(0) }
        }
        if (sb.isNotEmpty()) tokens.add(sb.toString())
    } else {
        text.forEach { tokens.add(it.toString()) }
    }
    return tokens
}

internal const val STEREO_DUAL_JS = """
(function(){try{
 if(window.__melodiaDual) return 'injected';
 var bg=0, mid=0, near=0;
 var CSS='main.viewport > div[data-background-mode]{translate:var(--melodia-bg,0px) 0 !important;scale:1.06 !important}main.viewport .stage canvas{translate:var(--melodia-mid,0px) 0 !important}main.viewport:not([data-style="diorama"]) .stage [class*="z-10"]{translate:var(--melodia-near,0px) 0 !important}';
 var s=document.createElement('style'); s.textContent=CSS; document.head.appendChild(s);
 window.__melodiaSetStereo=function(bgv,lyrv){
   window.__melodiaBgVal=bgv; window.__melodiaLyrVal=lyrv;
   bg=bgv*0.8; near=lyrv*0.8; mid=lyrv*0.8*0.55;
   var e=document.documentElement.style;
   e.setProperty('--melodia-bg', bg+'px'); e.setProperty('--melodia-mid', mid+'px'); e.setProperty('--melodia-near', near+'px');
   try{var q=f.contentWindow; if(q&&q.document&&q.document.documentElement){var g=q.document.documentElement.style; g.setProperty('--melodia-bg', (-bg)+'px'); g.setProperty('--melodia-mid', (-mid)+'px'); g.setProperty('--melodia-near', (-near)+'px');}}catch(err){}
 };
 document.documentElement.style.width='1280px';
 document.documentElement.style.height='720px';
 document.body.style.width='1280px';
 document.body.style.height='720px';
 document.body.style.transform='scale(0.5,1)';
 document.body.style.transformOrigin='0 0';
 var f=document.createElement('iframe');
 f.id='melodia-eye-r';
 f.style.cssText='position:fixed;left:640px;top:0;width:1280px;height:720px;border:0;transform:scale(0.5,1);transform-origin:0 0;z-index:2147483647;background:#000';
 f.src='stage.html';
 document.documentElement.appendChild(f);
 var orig=window.FoliaRender.accept.bind(window.FoliaRender);
 window.FoliaRender.accept=function(x){window.__melodiaLastSnap=x;orig(x);try{var fr=f.contentWindow;if(fr&&fr.FoliaRender&&fr.FoliaRender.accept)fr.FoliaRender.accept(x)}catch(e){}};
 setInterval(function(){try{
   var fr=f.contentWindow; if(!fr||!fr.document) return;
   if(!fr.__melodiaCss&&fr.document.head){fr.__melodiaCss=true;
     var st=fr.document.createElement('style'); st.textContent=CSS; fr.document.head.appendChild(st);
     window.__melodiaSetStereo(window.__melodiaBgVal||0, window.__melodiaLyrVal||14);}
   if(!window.__melodiaEyeR&&fr.FoliaRender&&fr.FoliaRender.accept){window.__melodiaEyeR=true; if(window.__melodiaLastSnap) fr.FoliaRender.accept(window.__melodiaLastSnap);}
   try{var A=document.getAnimations(),B=fr.document.getAnimations();for(var ii=0;ii<B.length&&ii<A.length;ii++){try{if(B[ii].currentTime!=null&&A[ii].currentTime!=null)B[ii].currentTime=A[ii].currentTime;}catch(e){}}}catch(e){}
 }catch(e){}},500);
 window.__melodiaDual=true;
 return 'injected';
}catch(e){return 'err:'+(e&&e.message)}})()
"""
