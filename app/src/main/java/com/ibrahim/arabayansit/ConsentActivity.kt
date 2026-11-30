package com.ibrahim.arabayansit

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast

/**
 * Android'in "ekranı paylaş" iznini isteyen görünmez ekran.
 * Android 14+ her yansıtma başlangıcında bu onayı ister; bu bir sistem kuralıdır.
 */
class ConsentActivity : Activity() {

    companion object {
        private const val REQ = 7

        fun launch(c: Context) {
            c.startActivity(
                Intent(c, ConsentActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (MirrorState.isProjecting) {
            finish()
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= 34) {
            // Sadece "Tüm ekran" seçeneğini göster (tek uygulama paylaşımı işimize yaramaz)
            mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            mpm.createScreenCaptureIntent()
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ) {
            if (resultCode == RESULT_OK && data != null) {
                ProjectionService.start(this, resultCode, data)
            } else {
                Toast.makeText(this, "Ekran paylaşımı izni verilmedi", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }
}
