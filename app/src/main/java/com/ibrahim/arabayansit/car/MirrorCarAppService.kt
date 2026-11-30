package com.ibrahim.arabayansit.car

import android.content.Intent
import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.ibrahim.arabayansit.ConsentActivity
import com.ibrahim.arabayansit.MirrorState
import com.ibrahim.arabayansit.Prefs
import com.ibrahim.arabayansit.ProjectionService
import com.ibrahim.arabayansit.R
import com.ibrahim.arabayansit.TouchService

/** Android Auto'nun bağlandığı giriş noktası. */
class MirrorCarAppService : CarAppService() {
    // Telefona elle yüklenen kişisel uygulama: tüm Android Auto sürümlerine izin ver
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    override fun onCreateSession(): Session = MirrorSession()
}

class MirrorSession : Session() {
    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                // Araba bağlantısı bitince yansıtmayı kapat (telefon normale dönsün)
                if (MirrorState.isProjecting) ProjectionService.stop(carContext)
            }
        })
    }

    override fun onCreateScreen(intent: Intent): Screen = MirrorScreen(carContext)
}

/**
 * Navigasyon şablonu bize tüm ekranı kaplayan bir çizim yüzeyi verir.
 * Telefon görüntüsünü bu yüzeye aynalıyoruz; dokunuşlar SurfaceCallback ile geliyor.
 */
class MirrorScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

    private var longPressMode = false
    private val stateListener: () -> Unit = { invalidate() }

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(this@MirrorScreen)
                MirrorState.addListener(stateListener)
                if (!MirrorState.isProjecting && Prefs.autoStart(carContext)) requestStart()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                MirrorState.removeListener(stateListener)
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
                MirrorState.detachCarSurface()
            }
        })
    }

    private fun requestStart() {
        runCatching { ConsentActivity.launch(carContext.applicationContext) }
    }

    private fun icon(res: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, res)).build()

    override fun onGetTemplate(): Template {
        if (!MirrorState.isProjecting) {
            val msg = if (!TouchService.isRunning)
                "Telefonda 'Arabaya Yansıt' uygulamasını açıp kurulum adımlarını tamamla (erişilebilirlik izni kapalı)."
            else
                "Telefonun ekranında çıkan izin penceresinde 'Başlat'a dokun.\nPencere çıkmadıysa telefonun kilidini aç ve 'Başlat'a bas."
            return MessageTemplate.Builder(msg)
                .setTitle("Yansıtma kapalı")
                .setHeaderAction(Action.APP_ICON)
                .addAction(
                    Action.Builder()
                        .setTitle("Başlat")
                        .setOnClickListener { requestStart() }
                        .build()
                )
                .build()
        }

        val strip = ActionStrip.Builder()
            .addAction(Action.Builder().setIcon(icon(R.drawable.ic_back)).setOnClickListener { TouchService.instance?.back() }.build())
            .addAction(Action.Builder().setIcon(icon(R.drawable.ic_home)).setOnClickListener { TouchService.instance?.home() }.build())
            .addAction(Action.Builder().setIcon(icon(R.drawable.ic_recents)).setOnClickListener { TouchService.instance?.recents() }.build())
            .addAction(
                Action.Builder()
                    .setIcon(icon(if (longPressMode) R.drawable.ic_touch_long else R.drawable.ic_touch))
                    .setOnClickListener {
                        // Bir sonraki dokunuş "uzun bas" olur (menüler, metin seçme vb. için)
                        longPressMode = !longPressMode
                        invalidate()
                    }
                    .build()
            )
            .build()

        val mapStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(Action.Builder().setIcon(icon(R.drawable.ic_stop)).setOnClickListener {
                ProjectionService.stop(carContext)
            }.build())
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .setMapActionStrip(mapStrip)
            .setPanModeListener { }
            .build()
    }

    // ---------------- Yüzey ----------------

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        MirrorState.attachCarSurface(
            surfaceContainer.surface,
            surfaceContainer.width,
            surfaceContainer.height,
            surfaceContainer.dpi
        )
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        MirrorState.detachCarSurface()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {}
    override fun onStableAreaChanged(stableArea: Rect) {}

    // ---------------- Dokunuşlar ----------------

    override fun onClick(x: Float, y: Float) {
        val t = TouchService.instance ?: return
        val p = MirrorState.carToPhone(x, y) ?: return
        if (longPressMode) {
            longPressMode = false
            t.tap(p, long = true)
            invalidate()
        } else {
            t.tap(p)
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        val t = TouchService.instance ?: return
        val s = MirrorState.scale()
        // distance = önceki - şimdiki konum; parmak hareketi bunun tersi
        t.drag(-distanceX / s, -distanceY / s)
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        val t = TouchService.instance ?: return
        val s = MirrorState.scale()
        t.fling(velocityX / s, velocityY / s)
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        val t = TouchService.instance ?: return
        val p = MirrorState.carToPhone(focusX, focusY) ?: return
        if (scaleFactor <= 0f) t.doubleTap(p) else t.pinch(p, scaleFactor)
    }
}
