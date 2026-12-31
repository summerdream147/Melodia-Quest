package com.lin0721.linmusic.feature.player.ui

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

/**
 * 动效设置页：和「样式参数」页一样的绘制方式 —— WebView 网页（assets/engine/melodia-settings.html），
 * 滚动/点击都在 WebView 内部处理，走 FoliaSettingsBridge 把改动回传 Compose 的 state。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FoliaSettingsWebView(
    mode: String,
    resolution: String,
    textScale: Float,
    offsetMs: Int,
    reducedMotion: Boolean,
    fps: Int,
    background: String,
    stereo: Boolean,
    stereoDepth: Float,
    stereoBg: Float = 0f,
    onModeChange: (String) -> Unit,
    onResolutionChange: (String) -> Unit,
    onTextScaleChange: (Float) -> Unit,
    onOffsetMsChange: (Int) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onFpsChange: (Int) -> Unit,
    onBackgroundChange: (String) -> Unit,
    onStereoChange: (Boolean) -> Unit,
    onStereoDepthChange: (Float) -> Unit,
    onStereoBgChange: (Float) -> Unit = {},
    onOpenParameters: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sMode = rememberUpdatedState(mode)
    val sRes = rememberUpdatedState(resolution)
    val sTs = rememberUpdatedState(textScale)
    val sOff = rememberUpdatedState(offsetMs)
    val sRm = rememberUpdatedState(reducedMotion)
    val sFps = rememberUpdatedState(fps)
    val sBg = rememberUpdatedState(background)
    val sSt = rememberUpdatedState(stereo)
    val sSd = rememberUpdatedState(stereoDepth)
    val sSbg = rememberUpdatedState(stereoBg)
    val cMode = rememberUpdatedState(onModeChange)
    val cRes = rememberUpdatedState(onResolutionChange)
    val cTs = rememberUpdatedState(onTextScaleChange)
    val cOff = rememberUpdatedState(onOffsetMsChange)
    val cRm = rememberUpdatedState(onReducedMotionChange)
    val cFps = rememberUpdatedState(onFpsChange)
    val cBg = rememberUpdatedState(onBackgroundChange)
    val cSt = rememberUpdatedState(onStereoChange)
    val cSd = rememberUpdatedState(onStereoDepthChange)
    val cSbg = rememberUpdatedState(onStereoBgChange)
    val cOpen = rememberUpdatedState(onOpenParameters)
    val cReset = rememberUpdatedState(onReset)
    val cDismiss = rememberUpdatedState(onDismiss)
    val main = remember { Handler(Looper.getMainLooper()) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var cachedWv by remember { mutableStateOf<WebView?>(null) }

    fun stateJson(): String = JSONObject().apply {
        put("mode", sMode.value)
        put("resolution", sRes.value)
        put("textScale", sTs.value.toDouble())
        put("offsetMs", sOff.value)
        put("reducedMotion", sRm.value)
        put("fps", sFps.value)
        put("background", sBg.value)
        put("stereo", sSt.value)
        put("stereoDepth", sSd.value.toDouble())
        put("stereoBg", sSbg.value.toDouble())
    }.toString()

    LaunchedEffect(mode, resolution, textScale, offsetMs, reducedMotion, fps, background, stereo, stereoDepth) {
        val wv = webView ?: return@LaunchedEffect
        wv.evaluateJavascript("window.melodiaUpdate && window.melodiaUpdate(${stateJson()})", null)
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            cachedWv ?: (WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                setBackgroundColor(android.graphics.Color.parseColor("#0b1020"))
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        Log.d("FoliaWeb", "settings onReceivedError ${request?.url} ${error?.description}")
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val uri = request?.url ?: return null
                        if (!ENGINE_HOST.equals(uri.host, ignoreCase = true)) return null
                        val path = uri.path ?: return null
                        if (path.contains("..")) return null
                        val c = view?.context ?: return null
                        val assetPath = if (path.startsWith(ENGINE_ASSET_PREFIX)) {
                            "engine/" + path.substring(ENGINE_ASSET_PREFIX.length)
                        } else {
                            "engine" + path
                        }
                        return try {
                            val stream = c.assets.open(assetPath)
                            val mime = mimeFor(assetPath)
                            val enc = if (mime.startsWith("text/") || mime == "application/json") "utf-8" else null
                            WebResourceResponse(mime, enc, stream)
                        } catch (e: Exception) {
                            Log.d("FoliaWeb", "settings asset miss: $assetPath (${e.message})")
                            null
                        }
                    }
                }
                webChromeClient = object : WebChromeClient() {}
                addJavascriptInterface(object {
                    @JavascriptInterface fun getState(): String = stateJson()

                    @JavascriptInterface fun set(name: String, value: String) {
                        when (name) {
                            "mode" -> cMode.value(value)
                            "resolution" -> cRes.value(value)
                            "textScale" -> cTs.value(value.toFloatOrNull() ?: return)
                            "offsetMs" -> cOff.value(value.toFloatOrNull()?.toInt() ?: return)
                            "reducedMotion" -> cRm.value(value == "true")
                            "fps" -> cFps.value(value.toIntOrNull() ?: return)
                            "background" -> cBg.value(value)
                            "stereo" -> cSt.value(value == "true")
                            "stereoDepth" -> cSd.value(value.toFloatOrNull() ?: return)
                            "stereoBg" -> cSbg.value(value.toFloatOrNull() ?: return)
                        }
                    }

                    @JavascriptInterface fun openParameters() { main.post { cOpen.value() } }
                    @JavascriptInterface fun reset() { main.post { cReset.value() } }
                    @JavascriptInterface fun close() { main.post { cDismiss.value() } }
                }, "FoliaSettingsBridge")
                loadUrl(ENGINE_BASE_URL + "melodia-settings.html")
            }.also { webView = it; cachedWv = it })
        }
    )
}
