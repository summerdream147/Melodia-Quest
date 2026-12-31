package com.lin0721.linmusic

import android.app.Activity
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup

/**
 * 最小复现：普通 Activity（不走 metavrx/SpatialScene），contentView 直接挂 SurfaceView，
 * Full SBS（2W×H）画两个方块并反射 setStereoComposition(SBS)。
 * 用于判断 Horizon 的 stereo surface composition 是否只在普通窗口 / 直接挂 contentView 时生效。
 */
class StereoDemoActivity : Activity(), Choreographer.FrameCallback {
    private lateinit var sv: SurfaceView
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sv = SurfaceView(this)
        setContentView(sv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        sv.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(h: SurfaceHolder) {
                Log.d("FoliaWeb", "demo surfaceCreated")
                running = true
                Choreographer.getInstance().postFrameCallback(this@StereoDemoActivity)
                sv.holder.setFixedSize(sv.width * 2, sv.height)
                sv.post { applyStereo() }
            }

            override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) {
                Log.d("FoliaWeb", "demo surfaceChanged ${w}x$hh view=${sv.width}x${sv.height}")
                if (w == sv.width * 2) sv.post { applyStereo() }
            }

            override fun surfaceDestroyed(h: SurfaceHolder) {
                running = false
            }
        })
    }

    private fun applyStereo() {
        try {
            val m = Class.forName("metavr.view.SurfaceViewExt")
                .getMethod("setStereoComposition", SurfaceView::class.java, Int::class.javaPrimitiveType)
            m.invoke(null, sv, 1)
            Log.d("FoliaWeb", "demo setStereoComposition ok")
        } catch (t: Throwable) {
            Log.d("FoliaWeb", "demo setStereoComposition fail $t")
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        try {
            val h = sv.holder
            if (h.surface.isValid) {
                val w = sv.width
                val hgt = sv.height
                val c = h.lockHardwareCanvas()
                try {
                    c.drawColor(Color.BLACK)
                    val p = Paint()
                    p.color = Color.WHITE
                    val dx = 40f
                    // 左眼（buffer 左半）：白块在中间
                    c.save(); c.translate(dx, 0f); c.drawRect(w / 2f - 100, hgt / 2f - 100, w / 2f + 100, hgt / 2f + 100, p); c.restore()
                    // 右眼（buffer 右半）：白块左移 dx
                    c.save(); c.translate(w - dx, 0f); c.drawRect(w / 2f - 100, hgt / 2f - 100, w / 2f + 100, hgt / 2f + 100, p); c.restore()
                } finally {
                    h.unlockCanvasAndPost(c)
                }
            }
        } catch (t: Throwable) {
            Log.d("FoliaWeb", "demo draw err $t")
        }
        if (running) Choreographer.getInstance().postFrameCallback(this)
    }
}
