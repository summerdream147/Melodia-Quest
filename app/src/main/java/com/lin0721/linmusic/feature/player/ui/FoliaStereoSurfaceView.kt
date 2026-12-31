package com.lin0721.linmusic.feature.player.ui

import android.content.Context
import android.graphics.Path
import android.graphics.RectF
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.View
import android.webkit.WebView

/**
 * Quest 的双眼立体输出（Horizon OS 2.7+ / VR OS SDK 207+ 的 stereo surface composition）：
 * 把 SurfaceView 的 buffer 固定为 2W×H（Full SBS），系统把左半给左眼、右半给右眼；
 * 用反射调用 `metavr.view.SurfaceViewExt.setStereoComposition(SurfaceView, 1)` 打开（0 = mono）。
 *
 * 每帧用硬件 canvas 把 WebView 的画面画两遍：左半整体右移 depth 像素、右半整体左移 depth 像素，
 * 造成水平视差 → 整幅歌词舞台/它的 15 个效果看起来浮在面板前方。
 */
class FoliaStereoSurfaceView(
    context: Context,
    private val webView: WebView,
    private val depth: () -> Float,
    private val dual: () -> Boolean = { false },
    private val lyricView: () -> WebView? = { null },
    private val bgShift: () -> Float = { 0f },
) : SurfaceView(context), SurfaceHolder.Callback, Choreographer.FrameCallback {

    private val choreographer = Choreographer.getInstance()
    private var running = false
    private var stereoApplied = false
    private var frames = 0L
    @Volatile private var lyricRect: RectF? = null
    @Volatile private var animPath: Path? = null
    @Volatile private var textPath: Path? = null
    private val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> post { if (running) applySbs() } }

    init {
        holder.addCallback(this)
        addOnLayoutChangeListener(layoutListener)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val lp = layoutParams
        if (lp != null && (lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != ViewGroup.LayoutParams.MATCH_PARENT)) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            layoutParams = lp
        }
        Log.d("FoliaWeb", "stereo sdk=" + stereoSdkVersion())
    }

    private fun stereoSdkVersion(): Int = try {
        val v = Class.forName("horizonos.os.Build\$HorizonOsSdk").getMethod("getVersion").invoke(null)
        (v as? Int) ?: -1
    } catch (t: Throwable) { -1 }

    override fun surfaceCreated(holder: SurfaceHolder) {
        Log.d("FoliaWeb", "stereo surfaceCreated")
        running = true
        choreographer.postFrameCallback(this)
        applyStereoComposition()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        Log.d("FoliaWeb", "stereo surfaceChanged ${width}x$height view=${webView.width}x${webView.height}")
        if (width == webView.width && height == webView.height) {
            // surface 已经变成 2W×H：这一步（以及之后的 composition）要在 UI 队列里异步做，
            // 不能在 SurfaceView.updateSurface → surfaceChanged 里同步重入。
            post { applyStereoComposition() }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        Log.d("FoliaWeb", "stereo surfaceDestroyed")
        running = false
        choreographer.removeFrameCallback(this)
        stereoApplied = false
    }

    private fun applySbs() {
        val w = webView.width
        val h = webView.height
        if (w <= 0 || h <= 0) return
        // 不调用 setFixedSize：surface 保持 W×H，系统按 SBS 解析（OmniQuest 做法）
    }

    private fun applyStereoComposition() {
        try {
            val cls = Class.forName("metavr.view.SurfaceViewExt")
            val m = cls.getMethod("setStereoComposition", SurfaceView::class.java, Int::class.javaPrimitiveType)
            m.invoke(null, this, 1)
            stereoApplied = true
            Log.d("FoliaWeb", "stereo setStereoComposition(SBS) ok")
        } catch (t: Throwable) {
            Log.d("FoliaWeb", "stereo setStereoComposition failed: $t")
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        try {
            val surf = holder.surface
            if (surf != null && surf.isValid) {
                val w = webView.width
                val h = webView.height
                if (w > 0 && h > 0) {
                    if (false) {
                        webView.evaluateJavascript("(function(){try{var e=document.querySelector('.stage [class*=\"z-10\"]');if(!e)return '';var r=e.getBoundingClientRect(),k=window.devicePixelRatio||1;return Math.round(r.left*k)+','+Math.round(r.top*k)+','+Math.round(r.right*k)+','+Math.round(r.bottom*k)}catch(x){return ''}})()") { v ->
                            try {
                                val s = v?.trim('"') ?: ""
                                val p = s.split(",")
                                if (p.size == 4) lyricRect = RectF(p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[3].toFloat())
                            } catch (_: Throwable) {}
                        }
                    }
                    if (false) {
                        webView.evaluateJavascript("""(function(){try{var c=document.querySelector('.stage canvas');if(!c)return '';var t=document.createElement('canvas');t.width=160;t.height=90;var x=t.getContext('2d',{willReadFrequently:true});x.clearRect(0,0,160,90);x.drawImage(c,0,0,160,90);var im=x.getImageData(0,0,160,90).data;var out=[];for(var y=0;y<90;y++){var mn=160,mx=-1;for(var i=0;i<160;i++){if(im[(y*160+i)*4+3]>8){if(i<mn)mn=i;if(i>mx)mx=i}}out.push(mx<0?'-1':mn+','+mx)}return out.join(';')}catch(e){return ''}})()""") { v ->
                            try {
                                val s = v?.trim('"') ?: ""
                                if (s.isNotEmpty()) {
                                    val rows = s.split(";")
                                    val p = Path()
                                    for (i in rows.indices) {
                                        val row = rows[i]
                                        if (row == "-1") continue
                                        val ab = row.split(",")
                                        if (ab.size == 2) {
                                            p.addRect(ab[0].toFloat() * 10f, i * 10f, (ab[1].toFloat() + 1f) * 10f, (i + 1f) * 10f, Path.Direction.CW)
                                        }
                                    }
                                    if (!p.isEmpty) animPath = p
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                    if (false) {
                        webView.evaluateJavascript("(function(){try{var st=document.querySelector('.stage');if(!st)return '';var k=window.devicePixelRatio||1;var out=[];var all=st.querySelectorAll('*');for(var i=0;i<all.length&&out.length<120;i++){var e=all[i];if(e.children.length>0)continue;var tx=(e.textContent||'').trim();if(!tx)continue;var r=e.getBoundingClientRect();if(r.width<2||r.height<2)continue;out.push(Math.round(r.left*k)+','+Math.round(r.top*k)+','+Math.round(r.right*k)+','+Math.round(r.bottom*k));}return out.join(';')}catch(x){return ''}})()") { v ->
                            try {
                                val s = v?.trim('"') ?: ""
                                if (s.isNotEmpty()) {
                                    val pth = Path()
                                    for (seg in s.split(";")) { val a = seg.split(","); if (a.size == 4) pth.addRect(a[0].toFloat(), a[1].toFloat(), a[2].toFloat(), a[3].toFloat(), Path.Direction.CW) }
                                    if (!pth.isEmpty) textPath = pth
                                }
                            } catch (_: Throwable) {}
                        }
                    }
                    val c = holder.lockHardwareCanvas(); if (frames == 0L) Log.d("FoliaWeb", "stereo canvas=${c.width}x${c.height} clip=${c.clipBounds.width()}x${c.clipBounds.height()}")
                    try {
                        val d = depth().coerceIn(0f, 80f)
                        c.drawColor(android.graphics.Color.BLACK)
                        val lv = lyricView()
                        if (lv != null) {
                            val bgd = bgShift().coerceIn(-80f, 80f)
                            c.save(); c.clipRect(0, 0, w, h); c.scale(1.06f, 1.06f, w / 2f, h / 2f); c.translate(bgd, 0f); webView.draw(c); c.restore()
                            c.save(); c.clipRect(0, 0, w, h); c.scale(1.06f, 1.06f, w / 2f, h / 2f); c.translate(d, 0f); lv.draw(c); c.restore()
                            c.save(); c.clipRect(w, 0, 2 * w, h); c.translate(w.toFloat(), 0f); c.scale(1.06f, 1.06f, w / 2f, h / 2f); c.translate(-bgd, 0f); webView.draw(c); c.restore()
                            c.save(); c.clipRect(w, 0, 2 * w, h); c.translate(w.toFloat(), 0f); c.scale(1.06f, 1.06f, w / 2f, h / 2f); c.translate(-d, 0f); lv.draw(c); c.restore()
                        } else if (dual()) {
                            c.save(); c.clipRect(0, 0, w, h); c.scale(2f, 1f); webView.draw(c); c.restore()
                            c.save(); c.clipRect(w, 0, 2 * w, h); c.scale(2f, 1f); webView.draw(c); c.restore()
                        } else if (c.width >= 2 * w) {
                            c.save(); c.clipRect(0, 0, w, h); c.translate(d, 0f); webView.draw(c); c.restore()
                            c.save(); c.clipOutRect(0f, 0f, w.toFloat(), h.toFloat()); c.translate(w - d, 0f); webView.draw(c); c.restore()
                        } else {
                            val half = w / 2
                            val rect = lyricRect
                            if (rect != null && rect.width() > 4f) {
                                val dm = d * 0.55f
                                val ap: Path? = null
                                c.save(); c.clipRect(0, 0, half, h); c.scale(0.5f, 1f); webView.draw(c)
                                if (ap != null) { c.save(); c.clipPath(ap); c.translate(dm * 2f, 0f); webView.draw(c); c.restore() }
                                c.save(); c.clipRect(rect); c.translate(d * 2f, 0f); webView.draw(c); c.restore()
                                c.restore()
                                c.save(); c.clipRect(half, 0, w, h); c.scale(0.5f, 1f); c.translate(w.toFloat(), 0f); webView.draw(c)
                                if (ap != null) { c.save(); c.clipPath(ap); c.translate(-dm * 2f, 0f); webView.draw(c); c.restore() }
                                c.save(); c.clipRect(rect); c.translate(-d * 2f, 0f); webView.draw(c); c.restore()
                                c.restore()
                            } else {
                                c.save(); c.clipRect(0, 0, half, h); c.scale(0.5f, 1f); c.translate(d * 2f, 0f); webView.draw(c); c.restore()
                                c.save(); c.clipRect(half, 0, w, h); c.scale(0.5f, 1f); c.translate(w + d * 2f, 0f); webView.draw(c); c.restore()
                            }
                        }
                    } finally {
                        holder.unlockCanvasAndPost(c)
                    }
                    frames++
                    if (frames == 1L || frames % 300L == 0L) {
                        Log.d("FoliaWeb", "stereo frame=$frames surface=${holder.surfaceFrame.width()}x${holder.surfaceFrame.height()} view=${w}x${h}")
                    }
                }
            }
        } catch (t: Throwable) {
            if (frames == 0L || frames % 300L == 0L) Log.d("FoliaWeb", "stereo draw error: $t")
        }
        if (running) choreographer.postFrameCallback(this)
    }
}
