package com.ibrahim.arabayansit

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.View
import android.view.WindowManager

/**
 * Yansıtma sırasında telefonda görünmez 1x1 piksellik bir pencere tutar:
 *  - Ekranın kapanmasını engeller (ekran kapanırsa araba ekranı kararır)
 *  - İsteğe bağlı olarak telefonu yatay moda zorlar (araba ekranını tam doldurur)
 * "Diğer uygulamaların üzerinde göster" izni gerekir.
 */
object ScreenKeeper {
    private var view: View? = null

    fun show(c: Context) {
        val ctx = c.applicationContext
        if (!Settings.canDrawOverlays(ctx)) return
        val wm = ctx.getSystemService(WindowManager::class.java)
        val lp = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            screenOrientation = if (Prefs.forceLandscape(ctx))
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val existing = view
        if (existing != null) {
            runCatching { wm.updateViewLayout(existing, lp) }
            return
        }
        val v = View(ctx).apply { keepScreenOn = true }
        runCatching { wm.addView(v, lp) }.onSuccess { view = v }
    }

    fun hide(c: Context) {
        val v = view ?: return
        val wm = c.applicationContext.getSystemService(WindowManager::class.java)
        runCatching { wm.removeView(v) }
        view = null
    }
}
