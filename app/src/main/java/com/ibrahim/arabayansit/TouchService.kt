package com.ibrahim.arabayansit

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Araba ekranındaki dokunuşları telefonda gerçek dokunuşa çevirir.
 * Android Auto bize şu olayları verir: tıklama (x,y), kaydırma (dx,dy), fırlatma (vx,vy),
 * yakınlaştırma (odak, ölçek). Bunları erişilebilirlik hareketleriyle (dispatchGesture) uygularız.
 */
class TouchService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: TouchService? = null
            private set

        val isRunning: Boolean get() = instance != null
    }

    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    // ---------------- Tek dokunuşlar ----------------

    fun tap(p: PointF, long: Boolean = false) {
        endDrag()
        val path = Path().apply { moveTo(p.x, p.y) }
        val dur = if (long) 750L else 40L
        dispatch(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, dur)).build())
    }

    fun doubleTap(p: PointF) {
        endDrag()
        val path = Path().apply { moveTo(p.x, p.y) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 40))
            .addStroke(GestureDescription.StrokeDescription(path, 120, 40))
            .build()
        dispatch(g)
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun home() = performGlobalAction(GLOBAL_ACTION_HOME)
    fun recents() = performGlobalAction(GLOBAL_ACTION_RECENTS)

    // ---------------- Sürükleme (kesintisiz parmak hareketi) ----------------
    // Android Auto kaydırmanın başlangıç noktasını vermiyor; ekranın ortasından başlatıyoruz.
    // Hareketi küçük parçalar halinde "devam eden parmak" (continueStroke) olarak gönderiyoruz ki
    // uygulamalar bunu gerçek bir sürükleme gibi algılasın.

    private var stroke: GestureDescription.StrokeDescription? = null
    private val cur = PointF()
    private var pendX = 0f
    private var pendY = 0f
    private var inFlight = false
    private var endRequested = false
    private var flingVx = 0f
    private var flingVy = 0f

    private val idleEnd = Runnable { requestEnd() }

    /** Telefon pikselleri cinsinden parmak hareketi. */
    fun drag(dx: Float, dy: Float) {
        pendX += dx
        pendY += dy
        endRequested = false
        main.removeCallbacks(idleEnd)
        main.postDelayed(idleEnd, 160)
        pump()
    }

    /** Telefon pikseli/saniye cinsinden fırlatma hızı. */
    fun fling(vx: Float, vy: Float) {
        main.removeCallbacks(idleEnd)
        if (stroke == null && !inFlight) {
            // Sürükleme yokken gelen fırlatma: ortadan hızlı bir kaydırma
            val s = MirrorState.phoneSize()
            val start = PointF(s.x / 2f, s.y / 2f)
            val end = clamp(PointF(start.x + vx * 0.06f, start.y + vy * 0.06f))
            if (hypot(end.x - start.x, end.y - start.y) < 10) return
            val path = Path().apply { moveTo(start.x, start.y); lineTo(end.x, end.y) }
            dispatch(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 40)).build())
            return
        }
        flingVx = vx
        flingVy = vy
        requestEnd()
    }

    private fun requestEnd() {
        endRequested = true
        pump()
    }

    private fun endDrag() {
        main.removeCallbacks(idleEnd)
        if (stroke != null) requestEnd()
    }

    private fun pump() {
        if (inFlight) return
        val s = MirrorState.phoneSize()

        if (stroke == null) {
            if (endRequested || (abs(pendX) < 1 && abs(pendY) < 1)) {
                endRequested = false
                return
            }
            cur.set(s.x / 2f, s.y / 2f)
        }

        val from = PointF(cur.x, cur.y)
        val finishing = endRequested && abs(pendX) < 1 && abs(pendY) < 1
        val to: PointF
        val duration: Long
        if (finishing) {
            // Parmağı kaldır; fırlatma varsa son parçayı hızlı yap ki liste kaymaya devam etsin
            val fx = flingVx * 0.03f
            val fy = flingVy * 0.03f
            to = clamp(PointF(from.x + fx + 0.5f, from.y + fy))
            duration = if (abs(fx) + abs(fy) > 5) 20L else 10L
        } else {
            to = clamp(PointF(from.x + pendX, from.y + pendY))
            duration = 24L
        }
        pendX = 0f
        pendY = 0f

        val path = Path().apply { moveTo(from.x, from.y); lineTo(to.x, to.y) }
        val continueAfter = !finishing && !atEdge(to, s)
        val prev = stroke
        val next = if (prev == null)
            GestureDescription.StrokeDescription(path, 0, duration, continueAfter)
        else
            prev.continueStroke(path, 0, duration, continueAfter)

        cur.set(to)
        stroke = if (continueAfter) next else null
        if (!continueAfter) {
            flingVx = 0f
            flingVy = 0f
            endRequested = false
        }

        inFlight = true
        val ok = dispatchGesture(GestureDescription.Builder().addStroke(next).build(), object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                inFlight = false
                pump()
            }

            override fun onCancelled(g: GestureDescription?) {
                inFlight = false
                stroke = null
                pump()
            }
        }, main)
        if (!ok) {
            inFlight = false
            stroke = null
        }
    }

    private fun atEdge(p: PointF, s: android.graphics.Point) =
        p.x <= 2 || p.y <= 2 || p.x >= s.x - 2 || p.y >= s.y - 2

    private fun clamp(p: PointF): PointF {
        val s = MirrorState.phoneSize()
        return PointF(p.x.coerceIn(1f, s.x - 1f), p.y.coerceIn(1f, s.y - 1f))
    }

    // ---------------- İki parmakla yakınlaştırma ----------------

    private var pinchFocus: PointF? = null
    private var pinchFactor = 1f
    private val pinchFlush = Runnable { doPinch() }

    fun pinch(focus: PointF, factor: Float) {
        endDrag()
        pinchFocus = focus
        pinchFactor *= factor
        main.removeCallbacks(pinchFlush)
        main.postDelayed(pinchFlush, 90)
    }

    private fun doPinch() {
        val f = pinchFocus ?: return
        val factor = pinchFactor.coerceIn(0.25f, 4f)
        pinchFocus = null
        pinchFactor = 1f
        if (abs(factor - 1f) < 0.03f) return
        val start = 160f
        val end = (start * factor).coerceIn(30f, 700f)
        val a1 = clamp(PointF(f.x - start, f.y)); val b1 = clamp(PointF(f.x - end, f.y))
        val a2 = clamp(PointF(f.x + start, f.y)); val b2 = clamp(PointF(f.x + end, f.y))
        val p1 = Path().apply { moveTo(a1.x, a1.y); lineTo(b1.x, b1.y) }
        val p2 = Path().apply { moveTo(a2.x, a2.y); lineTo(b2.x, b2.y) }
        dispatch(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p1, 0, 220))
                .addStroke(GestureDescription.StrokeDescription(p2, 0, 220))
                .build()
        )
    }

    private fun dispatch(g: GestureDescription) {
        runCatching { dispatchGesture(g, null, null) }
    }
}
