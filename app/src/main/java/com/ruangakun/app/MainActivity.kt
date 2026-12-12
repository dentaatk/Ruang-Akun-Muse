package com.ruangakun.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.WindowManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.AccountStore
import com.ruangakun.app.data.ApiProxySource
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.ProxySettings
import com.ruangakun.app.data.parseProxyPool
import com.ruangakun.app.ui.AppRoot
import com.ruangakun.app.web.ProxyManager
import com.ruangakun.app.web.SessionManager
import java.io.File

private const val EXTRA_ACCOUNT = "account_id"
private const val STATE_ACCOUNT = "current_account"
private const val LOCK_AFTER_MS = 15_000L
private const val LOCK_AFTER_PICKER_MS = 120_000L
private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

class MainActivity : FragmentActivity() {
    private lateinit var store: AccountStore
    var sessions: SessionManager? = null
        private set

    var accounts by mutableStateOf(listOf<Account>())
        private set
    var currentId by mutableStateOf<String?>(null)
        private set
    var locked by mutableStateOf(false)
        private set
    var lockEnabled by mutableStateOf(false)
        private set
    var proxies by mutableStateOf(mapOf<String, ProxySettings>())
        private set
    var pool by mutableStateOf(listOf<ProxyPoolEntry>())
        private set
    var webshareApiKeys by mutableStateOf(listOf<String>())
        private set
    var apiSources by mutableStateOf(listOf<ApiProxySource>())
        private set
    var usOnly by mutableStateOf(true)
        private set
    var proxyHealth by mutableStateOf(mapOf<String, Boolean>())
        private set
    var usageRefreshing by mutableStateOf(setOf<String>())
        private set
    var pinLocked by mutableStateOf(false)
        private set
    val hasPin get() = store.hasPin
    /** Akun baru yang dialog proxy manualnya harus langsung dibuka di layar sesi. */
    var pendingProxySetup by mutableStateOf<String?>(null)
        private set
    var sharedFiles by mutableStateOf(listOf<Uri>())
        private set

    private var resumed = false
    private var stoppedAt = 0L
    private var pickerOpen = false
    private var prompting = false
    private var autoPrompt = true
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var cameraUri: Uri? = null

    private val filePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            var uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            if (uris == null && result.resultCode == RESULT_OK) {
                // Kamera menulis ke cameraUri dan tidak mengembalikan data.
                val photo = cameraUri
                if (photo != null && hasContent(photo)) uris = arrayOf(photo)
            }
            pickerOpen = false
            fileCallback?.onReceiveValue(uris)
            fileCallback = null
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // --- Izin aplikasi (kamera, mikrofon, media, notifikasi) ---

    private var pendingWebPermission: PermissionRequest? = null

    private val webPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val request = pendingWebPermission
            pendingWebPermission = null
            if (request != null) grantWebPermission(request)
        }

    private val appPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val granted = result.values.count { it }
            toast("Izin aktif: $granted dari ${result.size}")
        }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    /** Semua izin yang dideklarasikan, sesuai versi Android. */
    private fun appPermissions(): Array<String> {
        val list = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            list += Manifest.permission.READ_MEDIA_IMAGES
            list += Manifest.permission.READ_MEDIA_VIDEO
            list += Manifest.permission.READ_MEDIA_AUDIO
            list += Manifest.permission.POST_NOTIFICATIONS
        } else {
            list += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return list.toTypedArray()
    }

    /** Tombol menu "Izin aplikasi": minta semua izin sekaligus. */
    fun requestAppPermissions() {
        val missing = appPermissions().filterNot(::hasPermission)
        if (missing.isEmpty()) toast("Semua izin sudah aktif")
        else appPermissionLauncher.launch(missing.toTypedArray())
    }

    /** Halaman WebView minta kamera/mikrofon (getUserMedia). */
    private fun onWebPermission(request: PermissionRequest) {
        val needed = mutableListOf<String>()
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in request.resources &&
            !hasPermission(Manifest.permission.CAMERA)
        ) needed += Manifest.permission.CAMERA
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources &&
            !hasPermission(Manifest.permission.RECORD_AUDIO)
        ) needed += Manifest.permission.RECORD_AUDIO
        if (needed.isEmpty()) {
            grantWebPermission(request)
        } else {
            pendingWebPermission?.deny()
            pendingWebPermission = request
            pickerOpen = true
            webPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun grantWebPermission(request: PermissionRequest) {
        pickerOpen = false
        val granted = request.resources.filter { resource ->
            when (resource) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> hasPermission(Manifest.permission.CAMERA)
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> hasPermission(Manifest.permission.RECORD_AUDIO)
                else -> false
            }
        }.toTypedArray()
        if (granted.isEmpty()) request.deny() else request.grant(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = AccountStore(this)
        accounts = store.load()
        proxies = store.loadProxies(accounts)
        pool = store.loadPool()
        webshareApiKeys = store.loadWebshareApiKeys()
        apiSources = store.loadApiSources()
        usOnly = store.usOnly
        lockEnabled = store.lockEnabled
        locked = lockEnabled
        pinLocked = store.hasPin
        applySecureFlag()
        Notifications.createChannel(this)

        if (SessionManager.isSupported()) {
            sessions = SessionManager(
                this, ::onReplyDone, ::onUsageResult, ::chooseFile, ::onWebPermission,
            ).also { manager ->
                store.pendingDeletion = store.pendingDeletion.filterNot(manager::deleteProfile).toSet()
            }
        }
        currentId = savedInstanceState?.getString(STATE_ACCOUNT)?.takeIf { id -> accounts.any { it.id == id } }
        if (savedInstanceState == null) handle(intent)
        // Akun yang dipulihkan dari state tidak lewat open(); terapkan proxynya di sini.
        currentId?.let { applyAccountProxy(it) }
        updateShortcuts()
        setContent { AppRoot(this) }

        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        if ((lockEnabled || store.hasPin) && stoppedAt != 0L) {
            val limit = if (pickerOpen) LOCK_AFTER_PICKER_MS else LOCK_AFTER_MS
            if (SystemClock.elapsedRealtime() - stoppedAt > limit) {
                locked = true
                autoPrompt = true
                if (store.hasPin) pinLocked = true
            }
        }
        stoppedAt = 0L
        pickerOpen = false
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        currentId?.let { Notifications.cancel(this, it) }
        // Sekali saja per penguncian, supaya membatalkan prompt tidak berulang terus.
        if (locked && autoPrompt) {
            autoPrompt = false
            unlock()
        }
    }

    override fun onPause() {
        resumed = false
        sessions?.flush()
        super.onPause()
    }

    override fun onStop() {
        stoppedAt = SystemClock.elapsedRealtime()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACCOUNT, currentId)
    }

    override fun onDestroy() {
        sessions?.destroy()
        super.onDestroy()
    }

    // --- Akun ---

    fun open(id: String?) {
        currentId = id?.takeIf { wanted -> accounts.any { it.id == wanted } }
        currentId?.let {
            Notifications.cancel(this, it)
            ShortcutManagerCompat.reportShortcutUsed(this, it)
            // Proxy mengikuti akun aktif.
            applyAccountProxy(it)
            // Limit basi (>1 jam) dibaca ulang otomatis dari sesi akun ini.
            val account = accounts.firstOrNull { a -> a.id == it }
            if (account != null &&
                System.currentTimeMillis() - account.usageUpdatedAt > 3_600_000L
            ) {
                Handler(Looper.getMainLooper()).postDelayed({
                    if (currentId == it) refreshUsage(it)
                }, 3_000)
            }
        }
    }

    // --- Limit otomatis dari sesi Muse tiap akun ---

    private val usageQueue = ArrayDeque<String>()
    private var usageBusy: String? = null
    private val usageHandler = Handler(Looper.getMainLooper())
    private var usageTimeout: Runnable? = null

    /** Refresh limit satu akun (antre; proxy akun itu diterapkan dulu). */
    fun refreshUsage(id: String) {
        if (id == usageBusy || id in usageQueue) return
        usageQueue.add(id)
        usageRefreshing = usageRefreshing + id
        pumpUsage()
    }

    fun refreshAllUsage() = accounts.forEach { refreshUsage(it.id) }

    private fun pumpUsage() {
        if (usageBusy != null) return
        val id = usageQueue.removeFirstOrNull()
        if (id == null) {
            // Selesai semua: kembalikan proxy akun yang sedang dibuka.
            currentId?.let { applyAccountProxy(it) }
            return
        }
        if (accounts.none { it.id == id } || sessions == null) {
            usageRefreshing = usageRefreshing - id
            pumpUsage()
            return
        }
        usageBusy = id
        // ProxyController per proses: pakai proxy akun yang dibaca.
        ProxyManager.apply(proxyFor(id)) {
            if (usageBusy == id) sessions?.fetchUsage(id)
        }
        val timeout = Runnable { onUsageResult(id, org.json.JSONObject().put("ok", false)) }
        usageTimeout = timeout
        usageHandler.postDelayed(timeout, 45_000)
    }

    private fun onUsageResult(id: String, result: org.json.JSONObject) {
        if (usageBusy != id) return
        usageTimeout?.let { usageHandler.removeCallbacks(it) }
        usageTimeout = null
        usageBusy = null
        usageRefreshing = usageRefreshing - id
        if (result.optBoolean("ok")) {
            update(accounts.map { account ->
                if (account.id != id) account else account.copy(
                    plan = result.optString("plan"),
                    limitPercent = result.optInt("percent", -1),
                    resetText = result.optString("reset"),
                    extraPercent = result.optInt("extraPct", -1),
                    extraText = result.optString("extra"),
                    usageUpdatedAt = System.currentTimeMillis(),
                )
            })
        } else if (usageQueue.isEmpty()) {
            toast("Limit belum terbaca. Buka akunnya, pastikan sudah login, lalu refresh lagi.")
        }
        pumpUsage()
    }

    /** Buat akun tanpa membukanya; pemanggil yang menentukan proxy + membuka sesi. */
    fun createAccount(name: String): Account {
        val account = store.newAccount(name.trim().take(30))
        update(accounts + account)
        return account
    }

    fun requestProxySetup(accountId: String) {
        pendingProxySetup = accountId
    }

    fun clearPendingProxySetup() {
        pendingProxySetup = null
    }

    fun renameAccount(id: String, name: String) =
        update(accounts.map { if (it.id == id) it.copy(name = name.trim().take(30)) else it })

    fun deleteAccount(id: String) {
        if (currentId == id) currentId = null
        proxies = proxies - id
        proxyHealth = proxyHealth - id
        usageRefreshing = usageRefreshing - id
        usageQueue.remove(id)
        store.deleteProxy(id)
        update(accounts.filterNot { it.id == id })
        Notifications.cancel(this, id)
        ShortcutManagerCompat.removeLongLivedShortcuts(this, listOf(id))
        if (sessions?.delete(id) == false) store.pendingDeletion = store.pendingDeletion + id
    }

    private fun update(next: List<Account>) {
        accounts = next
        store.save(next)
        updateShortcuts()
    }

    private fun updateShortcuts() {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(this).coerceAtMost(4)
        val shortcuts = accounts.take(max).map {
            ShortcutInfoCompat.Builder(this, it.id)
                .setShortLabel(it.name)
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(openIntent(this, it.id))
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(this, shortcuts) }
    }

    private fun onReplyDone(id: String) {
        if (resumed && !locked && currentId == id) return
        accounts.firstOrNull { it.id == id }?.let { Notifications.replyDone(this, it) }
    }

    // --- Intent masuk: pintasan, notifikasi, dan "Bagikan" ---

    private fun handle(intent: Intent) {
        intent.getStringExtra(EXTRA_ACCOUNT)?.let(::open)
        val incoming = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        // Hanya content:// milik aplikasi lain; jangan sampai file internal ikut terkirim.
        val files = incoming.filter { it.scheme == "content" && it.authority != "$packageName.files" }
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        if (files.isNotEmpty()) {
            sharedFiles = files
            currentId = null
        } else if (!text.isNullOrBlank()) {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Dibagikan", text))
            currentId = null
            toast("Teks disalin. Pilih akun, lalu tempel.")
        }
    }

    fun clearShared() {
        sharedFiles = emptyList()
    }

    // --- Upload ---

    private fun chooseFile(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
        fileCallback?.onReceiveValue(null)
        fileCallback = null
        if (sharedFiles.isNotEmpty()) {
            val many = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            callback.onReceiveValue((if (many) sharedFiles else sharedFiles.take(1)).toTypedArray())
            clearShared()
            return true
        }
        val accept = params.acceptTypes.filter { it.isNotBlank() }
        val wantsVideo = accept.any { it.startsWith("video") }
        val wantsImage = accept.any { it.startsWith("image") }
        // Halaman minta capture langsung (atribut capture): buka kamera.
        if (params.isCaptureEnabled && (wantsVideo || wantsImage)) {
            val capture = if (wantsVideo) videoCaptureIntent() else cameraIntent()
            if (capture != null) {
                return try {
                    fileCallback = callback
                    pickerOpen = true
                    filePicker.launch(capture)
                    true
                } catch (_: ActivityNotFoundException) {
                    fileCallback = null
                    false
                }
            }
        }
        val pick = params.createIntent().apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
        val chooser = Intent.createChooser(pick, "Lampirkan")
        // Pilihan kamera ikut muncul bila halaman menerima foto/video.
        val extras = mutableListOf<Intent>()
        if (accept.isEmpty() || wantsImage) cameraIntent()?.let(extras::add)
        if (accept.isEmpty() || wantsVideo) videoCaptureIntent()?.let(extras::add)
        if (extras.isNotEmpty()) {
            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, extras.toTypedArray())
        }
        return try {
            fileCallback = callback
            pickerOpen = true
            filePicker.launch(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            fileCallback = null
            false
        }
    }

    private fun cameraIntent(): Intent? = captureIntent(
        MediaStore.ACTION_IMAGE_CAPTURE, "foto-${System.currentTimeMillis()}.jpg",
    )

    private fun videoCaptureIntent(): Intent? = captureIntent(
        MediaStore.ACTION_VIDEO_CAPTURE, "video-${System.currentTimeMillis()}.mp4",
    )

    private fun captureIntent(action: String, fileName: String): Intent? = runCatching {
        val dir = File(cacheDir, "camera").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }
        val uri = FileProvider.getUriForFile(
            this, "$packageName.files", File(dir, fileName),
        )
        cameraUri = uri
        Intent(action)
            .putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri("media", uri) }
    }.getOrNull()

    private fun hasContent(uri: Uri): Boolean = runCatching {
        contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0 } ?: false
    }.getOrDefault(false)

    fun saveAccountMeta(account: Account) =
        update(accounts.map { if (it.id == account.id) account else it })

    fun toggleFavorite(id: String) =
        update(accounts.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })

    fun updateProxyHealth(result: Map<String, Boolean>) { proxyHealth = result }

    fun checkPin(pin: String): Boolean {
        val ok = store.checkPin(pin)
        if (ok) pinLocked = false
        return ok
    }
    fun setPin(pin: String?) { store.setPin(pin); toast(if (pin.isNullOrEmpty()) "PIN mati" else "PIN aktif") }

    private val exportDoc = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        pickerOpen = false
        runCatching {
            contentResolver.openOutputStream(uri)?.use {
                it.write(store.exportJson(accounts).toByteArray(Charsets.UTF_8))
            }
        }.onSuccess { toast("Backup tersimpan. Jaga file-nya!") }
            .onFailure { toast("Backup gagal") }
    }
    private val importDoc = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        pickerOpen = false
        if (uri == null) return@registerForActivityResult
        val text = runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val imported = text?.let { store.importJson(it) }
        if (imported == null) { toast("File backup salah"); return@registerForActivityResult }
        accounts = imported
        proxies = store.loadProxies(accounts)
        pool = store.loadPool()
        webshareApiKeys = store.loadWebshareApiKeys()
        apiSources = store.loadApiSources()
        usOnly = store.usOnly
        proxyHealth = emptyMap()
        currentId = null
        updateShortcuts()
        toast("Backup dimuat: ${accounts.size} akun")
    }
    fun exportBackup() { pickerOpen = true; exportDoc.launch("musclone-backup.json") }
    fun importBackup() { pickerOpen = true; importDoc.launch(arrayOf("application/json", "text/plain")) }

    // --- Proxy per akun ---

    fun proxyFor(accountId: String): ProxySettings = proxies[accountId] ?: ProxySettings()

    /**
     * Simpan proxy satu akun. Kalau akun itu sedang aktif, langsung
     * diterapkan dan halamannya dimuat ulang; akun lain cukup disimpan,
     * proxynya baru dipakai saat akun itu dibuka.
     */
    fun saveProxy(accountId: String, settings: ProxySettings) {
        proxies = proxies + (accountId to settings)
        store.saveProxy(accountId, settings)
        if (accountId == currentId) applyAccountProxy(accountId, forceReload = true)
    }

    /**
     * Impor daftar proxy tempel (mis. WaroengProxy) ke kolam: digabung
     * dengan isi kolam yang ada, duplikat host:port:username dibuang.
     * Mengembalikan jumlah proxy baru; 0 = tidak ada yang valid/baru.
     */
    fun savePoolFromText(text: String): Int {
        val parsed = parseProxyPool(text)
        if (parsed.isEmpty()) {
            toast("Tidak ada proxy yang valid. Format: host:port:username:password, satu per baris.")
            return 0
        }
        val existing = pool.map { "${it.host}:${it.port}:${it.username}" }.toSet()
        val fresh = parsed.filter { "${it.host}:${it.port}:${it.username}" !in existing }
        if (fresh.isEmpty()) {
            toast("Proxy itu sudah ada semua di kolam.")
            return 0
        }
        pool = pool + fresh
        store.savePool(pool)
        toast("${fresh.size} proxy masuk kolam")
        return fresh.size
    }

    /** Ambil Webshare mengganti entri Webshare saja; impor manual tetap. */
    fun replaceWebsharePool(entries: List<ProxyPoolEntry>) {
        pool = pool.filter { it.source != "webshare" } + entries
        store.savePool(pool)
    }

    /**
     * Pasang satu proxy dari kolam ke akun [accountId] (langsung aktif).
     * Aturan sebar: ambil entri pertama yang host:port-nya belum dipakai
     * proxy aktif akun lain; kalau semua sudah dipakai, ambil yang paling
     * sedikit dipakai (seri -> yang pertama). Null kalau kolam kosong.
     */
    fun assignPoolProxy(accountId: String): ProxySettings? {
        if (pool.isEmpty()) return null
        val usage = mutableMapOf<String, Int>()
        proxies.forEach { (id, settings) ->
            if (id != accountId && settings.enabled && settings.host.isNotBlank()) {
                val key = "${settings.host}:${settings.port}:${settings.username}"
                usage[key] = (usage[key] ?: 0) + 1
            }
        }
        val entry = pool.firstOrNull { (usage["${it.host}:${it.port}:${it.username}"] ?: 0) == 0 }
            ?: pool.minByOrNull { usage["${it.host}:${it.port}:${it.username}"] ?: 0 }
            ?: return null
        val settings = entry.toSettings()
        saveProxy(accountId, settings)
        toast("Proxy dari kolam dipasang: ${entry.host}:${entry.port}")
        return settings
    }

    fun addWebshareApiKey(key: String) {
        webshareApiKeys = store.addWebshareApiKey(key)
    }

    fun removeWebshareApiKey(key: String) {
        webshareApiKeys = store.removeWebshareApiKey(key)
    }

    fun addApiSource(name: String, url: String, apiKey: String, auth: String) {
        apiSources = store.addApiSource(name, url, apiKey, auth)
    }

    fun removeApiSource(id: String) {
        apiSources = store.removeApiSource(id)
    }

    /**
     * Gabung entri hasil ambil API ke kolam: duplikat host:port:username
     * dibuang, impor manual tidak dihapus. Mengembalikan jumlah baru.
     */
    fun mergePoolEntries(entries: List<ProxyPoolEntry>): Int {
        val existing = pool.map { "${it.host}:${it.port}:${it.username}" }.toSet()
        val fresh = entries.filter { "${it.host}:${it.port}:${it.username}" !in existing }
            .distinctBy { "${it.host}:${it.port}:${it.username}" }
        if (fresh.isNotEmpty()) {
            pool = pool + fresh
            store.savePool(pool)
        }
        return fresh.size
    }

    fun updateUsOnly(value: Boolean) {
        usOnly = value
        store.usOnly = value
    }

    /** Ganti isi kolam (hasil ambil otomatis Webshare / hasil tes kecepatan). */
    fun replacePool(entries: List<ProxyPoolEntry>) {
        pool = entries
        store.savePool(entries)
    }

    /**
     * Kosongkan kolam saja. Sumber API key (Webshare + provider lain) dan
     * proxy yang sudah terpasang di akun tidak disentuh.
     */
    fun clearPool(): Int {
        val removed = pool.size
        pool = emptyList()
        store.savePool(pool)
        return removed
    }

    /** Pasang proxy kolam tertentu (mis. yang tercepat) ke satu akun. */
    fun assignSpecificProxy(accountId: String, entry: ProxyPoolEntry) {
        saveProxy(accountId, entry.toSettings())
        val name = accounts.firstOrNull { it.id == accountId }?.name ?: "akun"
        toast("Proxy ${entry.host}:${entry.port} dipasang ke $name")
    }

    /**
     * Terapkan proxy akun [accountId]. WebView akun itu hanya dimuat ulang
     * kalau jalur efektifnya (aktif + host + port) benar-benar berubah dari
     * yang sedang diterapkan, supaya pindah akun tidak selalu memuat ulang.
     */
    private fun applyAccountProxy(accountId: String, forceReload: Boolean = false) {
        val settings = proxyFor(accountId)
        val routeChanged = !ProxyManager.isRouteApplied(settings)
        ProxyManager.apply(settings) {
            // Pengguna mungkin sudah pindah akun lagi sebelum proxy terpasang;
            // jangan muat ulang akun yang sudah tidak di depan.
            if ((forceReload || routeChanged) && currentId == accountId) {
                sessions?.reload(accountId)
            }
        }
    }

    // --- Kunci aplikasi ---

    private fun canAuthenticate() =
        BiometricManager.from(this).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun toggleLock() {
        if (!canAuthenticate()) {
            toast("Aktifkan dulu kunci layar HP")
            return
        }
        authenticate { setLock(!lockEnabled) }
    }

    fun unlock() {
        if (!canAuthenticate()) {
            // Kunci layar HP sudah dimatikan; jangan sampai pengguna terkunci permanen.
            setLock(false)
            locked = false
            return
        }
        authenticate { locked = false }
    }

    private fun setLock(enabled: Boolean) {
        lockEnabled = enabled
        store.lockEnabled = enabled
        applySecureFlag()
    }

    private fun applySecureFlag() {
        if (lockEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun authenticate(onSuccess: () -> Unit) {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompting = false
                    pickerOpen = false
                    stoppedAt = 0L
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    pickerOpen = false
                }
            },
        )
        // PIN di Android 10 membuka activity lain; jangan hitung sebagai keluar aplikasi.
        pickerOpen = true
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Buka MusClone")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build(),
        )
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    /** Toast untuk UI (alur tambah akun). */
    fun notify(text: String) = toast(text)

    companion object {
        fun openIntent(context: Context, accountId: String): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(EXTRA_ACCOUNT, accountId)
    }
}
