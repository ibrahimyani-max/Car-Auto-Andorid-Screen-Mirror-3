package com.ibrahim.arabayansit

import android.app.Application
import android.content.Context

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        MirrorState.init(this)
    }
}

/** Basit ayarlar. */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    /** Yansıtma sırasında telefonu yatay moda zorla (araba ekranını tam doldurur). */
    fun forceLandscape(c: Context) = p(c).getBoolean("yatay", true)
    fun setForceLandscape(c: Context, v: Boolean) = p(c).edit().putBoolean("yatay", v).apply()

    /** Araba bağlanınca izin penceresini telefonda otomatik aç. */
    fun autoStart(c: Context) = p(c).getBoolean("otomatik", true)
    fun setAutoStart(c: Context, v: Boolean) = p(c).edit().putBoolean("otomatik", v).apply()
}
