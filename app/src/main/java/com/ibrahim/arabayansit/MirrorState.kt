package com.ibrahim.arabayansit

import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.graphics.PointF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Surface
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.min

/**
 * Yansıtmanın merkezi durumu.
 *
 * Yöntem: MediaProjection ile telefonun ekranını doğrudan Android Auto'nun verdiği
 * çizim yüzeyine (Surface) aynalıyoruz. Arada kopyalama/kodlama yok → düşük gecikme.
 * Sistem görüntüyü en-boy oranını koruyarak ortalar; dokunuş koordinatlarını da
 * aynı hesapla telefona çeviriyoruz.
 */
object MirrorState {
    private const val TAG = "ArabayaYansit"
    private lateinit var appContext: Context
    private val main = Handler(Looper.getMainLooper())

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null

    private var carSurface: Surface? = null
    private var carW = 0
    private var carH = 0
    private var carDpi = 160

    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    val isProjecting: Boolean get() = projection != null
    val isCarConnected: Boolean get() = carSurface != null

    fun init(c: Context) {
        appContext = c.applicationContext
    }

    fun addListener(l: () -> Unit) = listeners.add(l)
    fun removeListener(l: () -> Unit) = listeners.remove(l)
    private fun notifyChanged() = main.post { listeners.forEach { it() } }

    // ---------- Telefon tarafı ----------

    fun startProjection(mp: MediaProjection) {
        stopProjection()
        projection = mp
        // Android 14+: createVirtualDisplay'den önce callback kaydı zorunlu
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                main.post {
                    if (projection === mp) {
                        releaseDisplay()
                        projection = null
                        ScreenKeeper.hide(appContext)
                        appContext.stopService(Intent(appContext, ProjectionService::class.java))
                        notifyChanged()
                    }
                }
            }
        }, main)
        ensureDisplay()
        notifyChanged()
    }

    fun stopProjection() {
        releaseDisplay()
        projection?.let { runCatching { it.stop() } }
        projection = null
        notifyChanged()
    }

    private fun releaseDisplay() {
        virtualDisplay?.let { runCatching { it.release() } }
        virtualDisplay = null
    }

    // ---------- Araba tarafı ----------

    fun attachCarSurface(surface: Surface?, width: Int, height: Int, dpi: Int) {
        carSurface = surface
        carW = width
        carH = height
        carDpi = if (dpi > 0) dpi else 160
        ensureDisplay()
        notifyChanged()
    }

    fun detachCarSurface() {
        carSurface = null
        virtualDisplay?.let { runCatching { it.setSurface(null) } }
        notifyChanged()
    }

    /**
     * Android 14'ten itibaren bir MediaProjection ile yalnızca BİR kez sanal ekran
     * oluşturulabilir. Bu yüzden ekranı bir kez yaratıp yüzey değişince
     * resize + setSurface ile güncelliyoruz.
     */
    private fun ensureDisplay() {
        val mp = projection ?: return
        val w = if (carW > 0) carW else 1280
        val h = if (carH > 0) carH else 720
        try {
            val vd = virtualDisplay
            if (vd == null) {
                virtualDisplay = mp.createVirtualDisplay(
                    "ArabayaYansit", w, h, carDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    carSurface, null, null
                )
            } else {
                vd.resize(w, h, carDpi)
                vd.surface = carSurface
            }
        } catch (e: Exception) {
            Log.e(TAG, "Sanal ekran hatası", e)
        }
    }

    // ---------- Koordinat dönüşümü ----------

    /** Telefonun gerçek ekran boyutu (o anki dönüşe göre). */
    @Suppress("DEPRECATION")
    fun phoneSize(): Point {
        val dm = appContext.getSystemService(DisplayManager::class.java)
        val p = Point()
        dm.getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p)
        return p
    }

    /** Araba ekranı pikselinin telefon ekranındaki karşılığı / ölçek. */
    fun scale(): Float {
        val ps = phoneSize()
        if (carW <= 0 || carH <= 0 || ps.x <= 0 || ps.y <= 0) return 1f
        return min(carW.toFloat() / ps.x, carH.toFloat() / ps.y)
    }

    /** Araba ekranındaki noktayı telefon ekranına çevirir. Görüntü dışındaysa null. */
    fun carToPhone(x: Float, y: Float): PointF? {
        val ps = phoneSize()
        if (carW <= 0 || carH <= 0) return null
        val s = scale()
        val offX = (carW - ps.x * s) / 2f
        val offY = (carH - ps.y * s) / 2f
        val px = (x - offX) / s
        val py = (y - offY) / s
        if (px < 0 || py < 0 || px > ps.x || py > ps.y) return null
        return PointF(px, py)
    }
}
