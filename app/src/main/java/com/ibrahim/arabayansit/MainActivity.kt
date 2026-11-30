package com.ibrahim.arabayansit

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Telefondaki kurulum ve kontrol ekranı. */
class MainActivity : Activity() {

    private lateinit var list: LinearLayout
    private val stateListener: () -> Unit = { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply { addView(list) })
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        MirrorState.addListener(stateListener)
        render()
    }

    override fun onPause() {
        MirrorState.removeListener(stateListener)
        super.onPause()
    }

    // ---------------- Durum kontrolleri ----------------

    private fun overlayOk() = Settings.canDrawOverlays(this)

    private fun accessibilityOk(): Boolean {
        val expected = ComponentName(this, TouchService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }
        return splitter.any { it.equals(expected, ignoreCase = true) } || TouchService.isRunning
    }

    private fun batteryOk() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    // ---------------- Arayüz ----------------

    private fun render() {
        list.removeAllViews()

        title("Arabaya Yansıt")
        text("Telefon ekranını Android Auto'ya aktarır. Reklam yok, internet kullanmaz.", 14f, Color.GRAY)
        space(16)

        val projecting = MirrorState.isProjecting
        status(
            if (projecting) "● Yansıtma AÇIK" else "○ Yansıtma kapalı",
            if (projecting) Color.rgb(20, 140, 60) else Color.GRAY
        )
        if (MirrorState.isCarConnected) text("Araba ekranı bağlı", 13f, Color.rgb(20, 140, 60))
        button(if (projecting) "Yansıtmayı durdur" else "Yansıtmayı başlat") {
            if (projecting) ProjectionService.stop(this) else ConsentActivity.launch(this)
        }
        text("İzin penceresinde \"Tüm ekran\" seçili olsun ve \"Başlat\"a bas.", 12f, Color.GRAY)

        space(24)
        section("Kurulum (bir kez)")

        step(
            "1. Kısıtlı ayarlara izin ver",
            "HyperOS, sonradan yüklenen uygulamaların erişilebilirlik iznini kilitler. Açılan sayfada sağ üstteki ⋮ menüsünden \"Kısıtlı ayarlara izin ver\"e dokun. (Menüde yoksa bu adımı geç.)",
            null
        ) { openAppDetails() }

        step(
            "2. Erişilebilirlik izni",
            "Araba ekranındaki dokunuşların telefona geçmesi için. Listeden \"Arabaya Yansıt\"ı bulup aç.",
            accessibilityOk()
        ) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

        step(
            "3. Diğer uygulamaların üzerinde göster",
            "Ekranın kapanmasını engellemek, yatay modu zorlamak ve arabadan yansıtmayı başlatabilmek için.",
            overlayOk()
        ) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }

        step(
            "4. Pil kısıtlaması yok",
            "HyperOS arka planda uygulamayı kapatmasın.",
            batteryOk()
        ) {
            @Suppress("BatteryLife")
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }

        step(
            "5. Xiaomi özel izinleri",
            "Açılan sayfada \"Otomatik başlatma\" ve \"Arka planda çalışırken açılır pencereleri göster\" izinlerini aç. (Arabadan başlatma için gerekli.)",
            null
        ) { openXiaomiPermissions() }

        step(
            "6. Android Auto geliştirici modu",
            "Android Auto ayarlarında en alttaki \"Sürüm\" yazısına 10 kez dokun → sağ üst ⋮ → \"Geliştirici ayarları\" → \"Bilinmeyen kaynaklar\"ı aç. Sonra Android Auto ayarları → \"Başlatıcıyı özelleştir\" → \"Arabaya Yansıt\" işaretli olsun.",
            null
        ) { openAndroidAuto() }

        space(24)
        section("Ayarlar")
        check("Telefonu yatay moda zorla (araba ekranını tam doldurur)", Prefs.forceLandscape(this)) {
            Prefs.setForceLandscape(this, it)
            if (MirrorState.isProjecting) ScreenKeeper.show(this)
        }
        check("Araba bağlanınca izin penceresini otomatik aç", Prefs.autoStart(this)) {
            Prefs.setAutoStart(this, it)
        }

        space(24)
        section("Kullanım")
        text(
            "• Araba ekranında dokun = tıkla, sürükle = kaydır, iki parmak = yakınlaştır.\n" +
                "• Sağ üstteki düğmeler: Geri, Ana ekran, Son uygulamalar, Uzun bas (bir sonraki dokunuş uzun basma olur).\n" +
                "• Kare düğme yansıtmayı kapatır.\n" +
                "• Netflix, beIN/TOD, Exxen gibi korumalı (DRM) uygulamalar ekran paylaşımını engeller; arabada siyah görünür.\n" +
                "• Telefon ekranı yansıtma süresince açık kalır; parlaklığı en düşüğe alabilirsin.",
            14f, null
        )
    }

    // ---------------- Yönlendirmeler ----------------

    private fun openAppDetails() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun openXiaomiPermissions() {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", packageName)
        runCatching { startActivity(miui) }.onFailure { openAppDetails() }
    }

    private fun openAndroidAuto() {
        val pkg = "com.google.android.projection.gearhead"
        val i = packageManager.getLaunchIntentForPackage(pkg)
            ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        runCatching { startActivity(i) }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
            }
        }
    }

    // ---------------- Küçük arayüz yardımcıları ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun space(h: Int) = list.addView(View(this), LinearLayout.LayoutParams(1, dp(h)))

    private fun title(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 26f; setTypeface(typeface, Typeface.BOLD)
    })

    private fun section(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 18f; setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, dp(8))
    })

    private fun text(t: String, size: Float, color: Int?) = list.addView(TextView(this).apply {
        text = t; textSize = size; color?.let { setTextColor(it) }; setPadding(0, dp(2), 0, dp(2))
    })

    private fun status(t: String, color: Int) = list.addView(TextView(this).apply {
        text = t; textSize = 20f; setTextColor(color); setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 0, 0, dp(8))
    })

    private fun button(t: String, onClick: () -> Unit) = list.addView(Button(this).apply {
        text = t; textSize = 16f; setOnClickListener { onClick() }
    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)))

    private fun check(t: String, value: Boolean, onChange: (Boolean) -> Unit) = list.addView(CheckBox(this).apply {
        text = t; isChecked = value; setOnCheckedChangeListener { _, v -> onChange(v) }
    })

    private fun step(t: String, desc: String, ok: Boolean?, onClick: () -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply {
            text = when (ok) {
                true -> "✓ $t"
                false -> "✗ $t"
                null -> t
            }
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            when (ok) {
                true -> setTextColor(Color.rgb(20, 140, 60))
                false -> setTextColor(Color.rgb(200, 50, 40))
                null -> {}
            }
        })
        texts.addView(TextView(this).apply { text = desc; textSize = 13f; setTextColor(Color.GRAY) })
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Button(this).apply { text = "Aç"; setOnClickListener { onClick() } })
        list.addView(row)
    }
}
