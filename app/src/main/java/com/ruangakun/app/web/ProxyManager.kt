package com.ruangakun.app.web

import android.os.Handler
import android.os.Looper
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.ruangakun.app.data.ProxySettings
import java.util.concurrent.Executors

/**
 * Satu proxy global untuk semua WebView di aplikasi. ProxyController
 * berlaku per proses, jadi tidak bisa beda proxy per akun.
 *
 * Kredensial proxy tidak pernah ditulis di kode; pengguna mengisinya
 * sendiri di dialog pengaturan dan tersimpan di SharedPreferences privat.
 */
object ProxyManager {
    @Volatile
    var active: ProxySettings = ProxySettings()
        private set

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    fun apply(settings: ProxySettings, onApplied: () -> Unit = {}) {
        active = settings
        if (!isSupported()) {
            onApplied()
            return
        }
        // Listener setProxyOverride jalan di executor, jadi pindahkan
        // ke main thread karena onApplied menyentuh WebView.
        val onMain = Runnable { mainHandler.post { onApplied() } }
        val controller = ProxyController.getInstance()
        if (settings.enabled && settings.host.isNotBlank() && settings.port in 1..65535) {
            val config = ProxyConfig.Builder()
                .addProxyRule("${settings.host}:${settings.port}")
                .build()
            controller.setProxyOverride(config, executor, onMain)
        } else {
            controller.clearProxyOverride(executor, onMain)
        }
    }
}
