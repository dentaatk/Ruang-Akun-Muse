package com.ruangakun.app.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.util.concurrent.Executors

private const val HOME_URL = "https://muse.ai"
private const val MAX_LIVE = 2
private val BRIDGE_ORIGINS = setOf("https://muse.ai", "https://*.muse.ai")
private val IN_APP_DOMAINS = listOf("muse.ai", "meta.com", "facebook.com", "instagram.com")

private fun Uri.isUnder(domains: List<String>): Boolean {
    val h = host ?: return false
    return scheme == "https" && domains.any { h == it || h.endsWith(".$it") }
}

/**
 * Satu WebView per akun, masing-masing dengan profil sendiri (cookie dan
 * storage terpisah), semuanya dalam satu proses. Maksimal MAX_LIVE tetap
 * hidup; yang paling lama tidak dipakai ditutup (login tetap tersimpan).
 */
class SessionManager(
    private val activity: ComponentActivity,
    private val onReplyDone: (accountId: String) -> Unit,
    private val onUsage: (accountId: String, result: JSONObject) -> Unit,
    private val onChooseFile: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
    private val onWebPermission: (PermissionRequest) -> Unit,
) {
    val host = FrameLayout(activity)

    private val live = LinkedHashMap<String, WebView>(16, 0.75f, true)
    private val busy = mutableSetOf<String>()
    private val io = Executors.newSingleThreadExecutor()
    private var currentId: String? = null
    private val pendingUsage = mutableSetOf<String>()
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    /** Tutup video layar penuh. True kalau memang sedang layar penuh. */
    fun exitFullscreen(): Boolean {
        val view = fullscreenView ?: return false
        host.removeView(view)
        fullscreenView = null
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        live[currentId]?.visibility = View.VISIBLE
        return true
    }

    fun show(id: String) {
        currentId = id
        val view = live[id] ?: create(id)
        // Hanya akun aktif yang jalan; WebView latar dibekukan.
        live.values.forEach {
            if (it === view) {
                it.visibility = View.VISIBLE
                it.onResume()
            } else {
                it.visibility = View.INVISIBLE
                it.onPause()
            }
        }
        view.requestFocus()
        trim()
    }

    fun goBack(): Boolean {
        if (exitFullscreen()) return true
        val view = live[currentId ?: return false] ?: return false
        if (!view.canGoBack()) return false
        view.goBack()
        return true
    }

    fun reload() {
        live[currentId ?: return]?.reload()
    }

    fun reload(id: String) {
        live[id]?.reload()
    }

    /**
     * Baca usage dari sesi akun ini sendiri. Kalau WebView-nya belum hidup,
     * dibuat tersembunyi dan script jalan setelah halaman muse.ai selesai
     * dimuat. Hasil selalu datang lewat onUsage (ok=false bila gagal).
     */
    fun fetchUsage(id: String) {
        val view = live[id] ?: create(id).also { it.visibility = View.INVISIBLE; trim() }
        val host = runCatching { Uri.parse(view.url ?: "").host }.getOrNull()
        if (view.progress >= 100 && host != null && (host == "muse.ai" || host.endsWith(".muse.ai"))) {
            view.evaluateJavascript(WebScripts.USAGE, null)
        } else if (host == null || host == "muse.ai" || host.endsWith(".muse.ai")) {
            pendingUsage.add(id)
        } else {
            // Sedang di halaman login domain lain: belum bisa dibaca.
            onUsage(id, JSONObject().put("ok", false))
        }
    }

    fun flush() {
        live.values.forEach { WebViewCompat.getProfile(it).cookieManager.flush() }
    }

    /** Logout dan buang data akun. Mengembalikan false kalau profil baru bisa dihapus nanti. */
    fun delete(id: String): Boolean {
        live[id]?.let { view ->
            val profile = WebViewCompat.getProfile(view)
            profile.cookieManager.removeAllCookies(null)
            profile.cookieManager.flush()
            profile.webStorage.deleteAllData()
            view.clearCache(true)
        }
        close(id)
        if (currentId == id) currentId = null
        return deleteProfile(id)
    }

    fun deleteProfile(id: String): Boolean =
        runCatching { ProfileStore.getInstance().deleteProfile(id) }.isSuccess

    fun destroy() {
        live.keys.toList().forEach(::close)
        io.shutdown()
    }

    private fun close(id: String) {
        busy.remove(id)
        pendingUsage.remove(id)
        val view = live.remove(id) ?: return
        host.removeView(view)
        view.destroy()
    }

    private fun trim() {
        while (live.size > MAX_LIVE) {
            val others = live.keys.filter { it != currentId }
            close(others.firstOrNull { it !in busy && it !in pendingUsage } ?: others.first())
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "RequiresFeature")
    private fun create(id: String): WebView {
        val view = WebView(activity)
        // Profil harus dipasang sebelum WebView dipakai untuk apa pun.
        WebViewCompat.setProfile(view, id)
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.databaseEnabled = true
        // Wajib true supaya file content:// hasil pilihan galeri bisa
        // dibaca halaman saat upload foto/video.
        view.settings.allowContentAccess = true
        view.settings.allowFileAccess = false
        // Video/audio di halaman bisa diputar (termasuk autoplay pratinjau).
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        view.settings.loadsImagesAutomatically = true
        view.settings.javaScriptCanOpenWindowsAutomatically = true
        view.settings.setSupportZoom(true)
        view.settings.builtInZoomControls = true
        view.settings.displayZoomControls = false
        view.settings.useWideViewPort = true
        view.settings.loadWithOverviewMode = true

        WebViewCompat.addWebMessageListener(view, WebScripts.BRIDGE, BRIDGE_ORIGINS) { _, message, _, isMainFrame, _ ->
            if (isMainFrame) message.data?.let { onMessage(id, it) }
        }
        WebViewCompat.addDocumentStartJavaScript(view, WebScripts.DOCUMENT_START, BRIDGE_ORIGINS)

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (url.scheme == "https") {
                    // Redirect (alur login) tetap di dalam; link luar yang diketuk ke browser.
                    val external = request.isForMainFrame && request.hasGesture() &&
                        !request.isRedirect && !url.isUnder(IN_APP_DOMAINS)
                    if (external) openExternal(url)
                    return external
                }
                if (request.hasGesture() && url.scheme in listOf("http", "mailto", "tel")) openExternal(url)
                return true
            }

            override fun onReceivedHttpAuthRequest(
                v: WebView,
                handler: HttpAuthHandler,
                host: String,
                realm: String,
            ) {
                // Tantangan auth proxy pada CONNECT tunnel dilaporkan
                // WebView dengan host tujuan (mis. muse.ai), bukan host
                // proxy, jadi host tidak bisa dipakai membedakan. Selama
                // proxy akun aktif terpasang dan ada kredensialnya, jawab
                // dengan kredensial proxy; tanpa proxy aktif, batalkan.
                val proxy = ProxyManager.active
                if (proxy.enabled &&
                    proxy.username.isNotBlank() && proxy.password.isNotBlank()
                ) {
                    handler.proceed(proxy.username, proxy.password)
                } else {
                    handler.cancel()
                }
            }

            override fun onPageFinished(v: WebView, url: String?) {
                val host = runCatching { Uri.parse(url ?: "").host }.getOrNull()
                if (pendingUsage.remove(id)) {
                    if (host == "muse.ai" || host?.endsWith(".muse.ai") == true) {
                        v.evaluateJavascript(WebScripts.USAGE, null)
                    } else {
                        onUsage(id, JSONObject().put("ok", false))
                    }
                }
            }

            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                val wasCurrent = currentId == id
                close(id)
                if (wasCurrent) {
                    currentId = null
                    host.post { show(id) }
                }
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                v: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams,
            ) = onChooseFile(callback, params)

            // Halaman minta kamera/mikrofon: teruskan ke izin Android.
            override fun onPermissionRequest(request: PermissionRequest) = onWebPermission(request)

            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                runCatching { request.deny() }
            }

            // Video layar penuh.
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullscreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreenView = view
                fullscreenCallback = callback
                live[currentId]?.visibility = View.INVISIBLE
                host.addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }
        view.setDownloadListener { url, userAgent, disposition, mime, _ ->
            when {
                url.startsWith("blob:") || url.startsWith("data:") ->
                    view.evaluateJavascript(
                        "window.__ruangFetch && window.__ruangFetch(${JSONObject.quote(url)})", null,
                    )
                url.startsWith("https://") -> {
                    val cookies = WebViewCompat.getProfile(view).cookieManager
                    val ok = Downloads.enqueue(activity, cookies, url, userAgent, disposition, mime)
                    toast(if (ok) "Download dimulai" else "Download gagal")
                }
                else -> toast("Jenis link ini tidak didukung")
            }
        }

        host.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        live[id] = view
        view.loadUrl(HOME_URL)
        return view
    }

    private fun onMessage(id: String, raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "busy" -> busy.add(id)
            "done" -> {
                busy.remove(id)
                onReplyDone(id)
            }
            "usage" -> {
                if (id != currentId) live[id]?.onPause()
                onUsage(id, json)
            }
            "error" -> toast(json.optString("message", "Download gagal"))
            "file" -> {
                val app = activity.applicationContext
                io.execute {
                    val ok = runCatching {
                        val bytes = Base64.decode(json.getString("data"), Base64.DEFAULT)
                        Downloads.save(app, json.optString("name"), json.optString("mime"), bytes)
                    }.getOrDefault(false)
                    activity.runOnUiThread { toast(if (ok) "Tersimpan di Downloads" else "Download gagal") }
                }
            }
        }
    }

    private fun openExternal(url: Uri) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url))
        } catch (_: ActivityNotFoundException) {
            toast("Tidak ada aplikasi untuk membuka link ini")
        }
    }

    private fun toast(text: String) = Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()

    companion object {
        fun isSupported(): Boolean = listOf(
            WebViewFeature.MULTI_PROFILE,
            WebViewFeature.WEB_MESSAGE_LISTENER,
            WebViewFeature.DOCUMENT_START_SCRIPT,
        ).all(WebViewFeature::isFeatureSupported)
    }
}
