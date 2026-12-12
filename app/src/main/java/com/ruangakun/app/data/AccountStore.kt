package com.ruangakun.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** id dipakai sebagai nama profil WebView dan tidak pernah dipakai ulang. */
data class Account(
    val id: String,
    val name: String,
    val note: String = "",
    val color: Int = 0,
    val favorite: Boolean = false,
    // Usage otomatis dari sesi Muse akun ini (bukan input manual).
    val plan: String = "",
    val limitPercent: Int = -1,
    val resetText: String = "",
    val extraPercent: Int = -1,
    val extraText: String = "",
    val usageUpdatedAt: Long = 0L,
)

/**
 * Proxy milik satu akun. Semua field mulai kosong; pengguna yang mengisinya.
 * ProxyController Android berlaku per proses, jadi proxy yang dipakai adalah
 * proxy akun yang sedang aktif (mengikuti akun yang dibuka).
 */
data class ProxySettings(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
)

/**
 * Satu entri kolam proxy: daftar proxy cadangan (mis. dari Webshare) yang
 * ditempel pengguna sendiri di aplikasi, lalu disebar ke akun-akun.
 * Kolam mulai kosong; tidak ada kredensial yang ditanam di kode.
 */
data class ProxyPoolEntry(
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    /** Kode negara (mis. "US", "SG"); dari Webshare atau parameter -cc-XX- di username. */
    val countryCode: String = "",
    /** "webshare", "manual" (impor tempel), atau "api:<nama sumber>". */
    val source: String = "manual",
    /** Hasil tes kecepatan terakhir (ms); null = belum dites, -1 = gagal/timeout. */
    val speedMs: Long? = null,
) {
    fun toSettings() = ProxySettings(enabled = true, host = host, port = port, username = username, password = password)
}

/**
 * Urai daftar proxy yang ditempel pengguna, satu per baris. Format yang
 * diterima: `host:port:username:password`, `host:port`, dan
 * `username:password@host:port`. Baris kosong/tidak valid dilewati,
 * duplikat (host+port+username sama) dibuang.
 */
fun parseProxyPool(text: String): List<ProxyPoolEntry> {
    val result = mutableListOf<ProxyPoolEntry>()
    val seen = mutableSetOf<String>()
    text.lines().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEach
        val entry = parseProxyLine(line) ?: return@forEach
        if (seen.add("${entry.host}:${entry.port}:${entry.username}")) result += entry
    }
    return result
}

/** Negara dari parameter username WaroengProxy: -cc-SG- = Singapura. */
/**
 * Sumber proxy via API milik pengguna (provider apa pun): nama bebas,
 * URL API (boleh mengandung {key}), API key, dan cara auth header:
 * "bearer", "x-api-key", atau "none" (key hanya di URL).
 * Hanya tersimpan di HP ini; key tidak ditampilkan penuh di UI.
 */
data class ApiProxySource(
    val id: String,
    val name: String,
    val url: String,
    val apiKey: String = "",
    val auth: String = "bearer",
)

fun countryFromUsername(username: String): String =
    Regex("""(?:^|-)cc-([A-Za-z]{2})(?:-|$)""").find(username)?.groupValues?.get(1)?.uppercase() ?: ""

fun countryLabel(code: String): String = when (code.uppercase()) {
    "SG" -> "Singapura"; "US" -> "Amerika"; "ID" -> "Indonesia"
    "MY" -> "Malaysia"; "JP" -> "Jepang"; "GB" -> "Inggris"
    "DE" -> "Jerman"; "NL" -> "Belanda"; "AU" -> "Australia"
    else -> code.uppercase()
}

private fun parseProxyLine(rawLine: String): ProxyPoolEntry? {
    var username = ""
    var password = ""
    // Buang skema http://, https://, socks5:// di depan bila ada.
    var hostPort = rawLine.replace(Regex("^(?i)(https?|socks5h?)://"), "")
    val line = hostPort
    if ('@' in line) {
        // username:password@host:port — password boleh mengandung ':'.
        val at = line.lastIndexOf('@')
        val credentials = line.substring(0, at)
        hostPort = line.substring(at + 1)
        val colon = credentials.indexOf(':')
        if (colon < 0) return null
        username = credentials.substring(0, colon).trim()
        password = credentials.substring(colon + 1).trim()
        if (username.isEmpty()) return null
    }
    val parts = hostPort.split(':').map { it.trim() }
    val host: String
    val port: Int
    when {
        parts.size == 2 -> {
            host = parts[0]
            port = parts[1].toIntOrNull() ?: return null
        }
        // host:port:username:password — password boleh mengandung ':'.
        parts.size >= 4 && username.isEmpty() -> {
            host = parts[0]
            port = parts[1].toIntOrNull() ?: return null
            username = parts[2]
            password = parts.drop(3).joinToString(":")
            if (username.isEmpty()) return null
        }
        else -> return null
    }
    if (host.isEmpty() || host.any { it.isWhitespace() || it == '/' }) return null
    if (port !in 1..65535) return null
    return ProxyPoolEntry(host, port, username, password, countryFromUsername(username), "manual")
}

class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    fun load(): List<Account> {
        val array = JSONArray(prefs.getString(KEY_LIST, "[]"))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            // Nilai plan/limit/reset lama (input manual) diabaikan:
            // hanya dipakai kalau ada cap waktu baca otomatis.
            val usageAt = o.optLong("usageAt", 0L)
            Account(
                o.getString("id"), o.getString("name"),
                o.optString("note"), o.optInt("color", 0), o.optBoolean("fav", false),
                if (usageAt > 0) o.optString("plan") else "",
                if (usageAt > 0) o.optInt("limit", -1) else -1,
                if (usageAt > 0) o.optString("reset") else "",
                if (usageAt > 0) o.optInt("extraPct", -1) else -1,
                if (usageAt > 0) o.optString("extra") else "",
                usageAt,
            )
        }
    }

    fun save(accounts: List<Account>) {
        val array = JSONArray()
        accounts.forEach {
            array.put(
                JSONObject().put("id", it.id).put("name", it.name)
                    .put("note", it.note).put("color", it.color).put("fav", it.favorite)
                    .put("plan", it.plan).put("limit", it.limitPercent).put("reset", it.resetText)
                    .put("extraPct", it.extraPercent).put("extra", it.extraText)
                    .put("usageAt", it.usageUpdatedAt),
            )
        }
        prefs.edit().putString(KEY_LIST, array.toString()).apply()
    }

    fun newAccount(name: String) = Account("acc-" + UUID.randomUUID(), name)

    var lockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK, value).apply()

    /**
     * Proxy per akun, tersimpan sebagai satu JSON map id akun -> pengaturan
     * di SharedPreferences privat aplikasi.
     *
     * Migrasi sekali jalan dari v0.3: kalau map per akun belum ada tetapi
     * proxy global lama ada, proxy lama disalin ke semua akun yang sudah ada
     * supaya tidak ada yang berubah setelah update. Kunci lama dibiarkan
     * apa adanya (tidak dipakai lagi).
     */
    fun loadProxies(accounts: List<Account>): Map<String, ProxySettings> {
        val raw = prefs.getString(KEY_PROXIES, null)
        if (raw != null) {
            val known = accounts.mapTo(mutableSetOf()) { it.id }
            return parseProxies(raw).filterKeys { it in known }
        }
        if (accounts.isEmpty() || !hasLegacyProxy()) return emptyMap()
        val legacy = legacyProxy()
        val migrated = accounts.associate { it.id to legacy }
        writeProxies(migrated)
        return migrated
    }

    fun saveProxy(accountId: String, settings: ProxySettings) {
        val next = parseProxies(prefs.getString(KEY_PROXIES, null)).toMutableMap()
        next[accountId] = settings
        writeProxies(next)
    }

    fun deleteProxy(accountId: String) {
        val next = parseProxies(prefs.getString(KEY_PROXIES, null)).toMutableMap()
        if (next.remove(accountId) != null) writeProxies(next)
    }

    /** Kolam proxy cadangan, tersimpan sebagai JSON array di SharedPreferences privat. */
    fun loadPool(): List<ProxyPoolEntry> {
        val raw = prefs.getString(KEY_POOL, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return List(array.length()) { i -> array.optJSONObject(i) }
            .filterNotNull()
            .map {
                ProxyPoolEntry(
                    host = it.optString("host"),
                    port = it.optInt("port", 0),
                    username = it.optString("username"),
                    password = it.optString("password"),
                    countryCode = it.optString("country").ifBlank { countryFromUsername(it.optString("username")) },
                    source = it.optString("source", "manual"),
                    speedMs = if (it.has("speed")) it.optLong("speed") else null,
                )
            }
            .filter { it.host.isNotBlank() && it.port in 1..65535 }
    }

    fun savePool(pool: List<ProxyPoolEntry>) {
        val array = JSONArray()
        pool.forEach { entry ->
            array.put(
                JSONObject()
                    .put("host", entry.host)
                    .put("port", entry.port)
                    .put("username", entry.username)
                    .put("password", entry.password)
                    .put("country", entry.countryCode)
                    .put("source", entry.source)
                    .apply { entry.speedMs?.let { put("speed", it) } },
            )
        }
        prefs.edit().putString(KEY_POOL, array.toString()).apply()
    }

    private fun hasLegacyProxy(): Boolean = listOf(
        KEY_PROXY_ENABLED, KEY_PROXY_HOST, KEY_PROXY_PORT, KEY_PROXY_USER, KEY_PROXY_PASS,
    ).any(prefs::contains)

    private fun legacyProxy() = ProxySettings(
        enabled = prefs.getBoolean(KEY_PROXY_ENABLED, false),
        host = prefs.getString(KEY_PROXY_HOST, "").orEmpty(),
        port = prefs.getInt(KEY_PROXY_PORT, 0),
        username = prefs.getString(KEY_PROXY_USER, "").orEmpty(),
        password = prefs.getString(KEY_PROXY_PASS, "").orEmpty(),
    )

    private fun parseProxies(raw: String?): Map<String, ProxySettings> {
        if (raw.isNullOrBlank()) return emptyMap()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<String, ProxySettings>()
        root.keys().forEach { id ->
            val o = root.optJSONObject(id) ?: return@forEach
            result[id] = ProxySettings(
                enabled = o.optBoolean("enabled", false),
                host = o.optString("host"),
                port = o.optInt("port", 0),
                username = o.optString("username"),
                password = o.optString("password"),
            )
        }
        return result
    }

    private fun writeProxies(proxies: Map<String, ProxySettings>) {
        val root = JSONObject()
        proxies.forEach { (id, s) ->
            root.put(
                id,
                JSONObject()
                    .put("enabled", s.enabled)
                    .put("host", s.host)
                    .put("port", s.port)
                    .put("username", s.username)
                    .put("password", s.password),
            )
        }
        prefs.edit().putString(KEY_PROXIES, root.toString()).apply()
    }

    /**
     * Daftar API key Webshare milik pengguna (bisa banyak, mis. dari
     * beberapa akun Webshare); hanya tersimpan di HP ini.
     * Migrasi sekali jalan dari v1.0: key tunggal lama otomatis jadi
     * entri pertama daftar.
     */
    fun loadWebshareApiKeys(): List<String> {
        val raw = prefs.getString(KEY_WEBSHARE_KEYS, null)
        if (raw != null) {
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return List(array.length()) { i -> array.optString(i).trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
        val legacy = prefs.getString(KEY_WEBSHARE_KEY, "").orEmpty().trim()
        val migrated = if (legacy.isEmpty()) emptyList() else listOf(legacy)
        writeWebshareApiKeys(migrated)
        return migrated
    }

    /** Tambah satu API key (duplikat/kosong diabaikan). Mengembalikan daftar terbaru. */
    fun addWebshareApiKey(key: String): List<String> {
        val clean = key.trim()
        val current = loadWebshareApiKeys()
        if (clean.isEmpty() || clean in current) return current
        val next = current + clean
        writeWebshareApiKeys(next)
        return next
    }

    /** Hapus satu API key. Mengembalikan daftar terbaru. */
    fun removeWebshareApiKey(key: String): List<String> {
        val next = loadWebshareApiKeys() - key
        writeWebshareApiKeys(next)
        return next
    }

    private fun writeWebshareApiKeys(keys: List<String>) {
        val array = JSONArray()
        keys.forEach { array.put(it) }
        prefs.edit().putString(KEY_WEBSHARE_KEYS, array.toString()).apply()
    }

    /** Sumber API proxy umum milik pengguna; hanya di HP ini. */
    fun loadApiSources(): List<ApiProxySource> {
        val raw = prefs.getString(KEY_API_SOURCES, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return List(array.length()) { i -> array.optJSONObject(i) }
            .filterNotNull()
            .map {
                ApiProxySource(
                    id = it.optString("id").ifBlank { "src-" + UUID.randomUUID() },
                    name = it.optString("name"),
                    url = it.optString("url"),
                    apiKey = it.optString("key"),
                    auth = it.optString("auth", "bearer"),
                )
            }
            .filter { it.name.isNotBlank() && it.url.isNotBlank() }
    }

    fun addApiSource(name: String, url: String, apiKey: String, auth: String): List<ApiProxySource> {
        val next = loadApiSources() + ApiProxySource(
            "src-" + UUID.randomUUID(), name.trim(), url.trim(), apiKey.trim(), auth,
        )
        writeApiSources(next)
        return next
    }

    fun removeApiSource(id: String): List<ApiProxySource> {
        val next = loadApiSources().filterNot { it.id == id }
        writeApiSources(next)
        return next
    }

    private fun writeApiSources(sources: List<ApiProxySource>) {
        val array = JSONArray()
        sources.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name)
                .put("url", it.url).put("key", it.apiKey).put("auth", it.auth))
        }
        prefs.edit().putString(KEY_API_SOURCES, array.toString()).apply()
    }

    /** Kolam otomatis hanya mengambil proxy US. Default aktif. */
    var usOnly: Boolean
        get() = prefs.getBoolean(KEY_US_ONLY, true)
        set(value) = prefs.edit().putBoolean(KEY_US_ONLY, value).apply()

    // PIN aplikasi: hanya hash + salt yang disimpan.
    var pinHash: String
        get() = prefs.getString(KEY_PIN_HASH, "").orEmpty()
        private set(v) = prefs.edit().putString(KEY_PIN_HASH, v).apply()
    var pinSalt: String
        get() = prefs.getString(KEY_PIN_SALT, "").orEmpty()
        private set(v) = prefs.edit().putString(KEY_PIN_SALT, v).apply()
    val hasPin get() = pinHash.isNotEmpty()
    fun setPin(pin: String?) {
        if (pin.isNullOrEmpty()) { pinHash = ""; pinSalt = ""; return }
        val salt = UUID.randomUUID().toString()
        pinSalt = salt; pinHash = hashPin(salt, pin)
    }
    fun checkPin(pin: String) = hasPin && hashPin(pinSalt, pin) == pinHash
    private fun hashPin(salt: String, pin: String): String {
        val d = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) }
    }

    /** Backup JSON. Berisi kredensial proxy + API key — file harus dijaga. */
    fun exportJson(accounts: List<Account>): String {
        val root = JSONObject().put("app", "musclone").put("v", 1)
        val arr = JSONArray()
        accounts.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name)
                .put("note", it.note).put("color", it.color).put("fav", it.favorite)
                .put("plan", it.plan).put("limit", it.limitPercent).put("reset", it.resetText)
                .put("extraPct", it.extraPercent).put("extra", it.extraText)
                .put("usageAt", it.usageUpdatedAt))
        }
        root.put("accounts", arr)
        root.put("proxies", JSONObject(prefs.getString(KEY_PROXIES, "{}") ?: "{}"))
        root.put("pool", JSONArray(prefs.getString(KEY_POOL, "[]") ?: "[]"))
        val keys = JSONArray(); loadWebshareApiKeys().forEach { keys.put(it) }
        root.put("webshareKeys", keys).put("usOnly", usOnly)
        val srcs = JSONArray()
        loadApiSources().forEach {
            srcs.put(JSONObject().put("id", it.id).put("name", it.name)
                .put("url", it.url).put("key", it.apiKey).put("auth", it.auth))
        }
        root.put("apiSources", srcs)
        return root.toString(2)
    }

    /** Impor backup. Mengembalikan daftar akun baru, atau null kalau file salah. */
    fun importJson(text: String): List<Account>? {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (root.optString("app") != "musclone") return null
        val arr = root.optJSONArray("accounts") ?: return null
        val accounts = List(arr.length()) { i ->
            val o = arr.optJSONObject(i) ?: return null
            val usageAt = o.optLong("usageAt", 0L)
            Account(o.optString("id"), o.optString("name"), o.optString("note"),
                o.optInt("color", 0), o.optBoolean("fav", false),
                if (usageAt > 0) o.optString("plan") else "",
                if (usageAt > 0) o.optInt("limit", -1) else -1,
                if (usageAt > 0) o.optString("reset") else "",
                if (usageAt > 0) o.optInt("extraPct", -1) else -1,
                if (usageAt > 0) o.optString("extra") else "", usageAt)
        }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        save(accounts)
        prefs.edit()
            .putString(KEY_PROXIES, (root.optJSONObject("proxies") ?: JSONObject()).toString())
            .putString(KEY_POOL, (root.optJSONArray("pool") ?: JSONArray()).toString())
            .putBoolean(KEY_US_ONLY, root.optBoolean("usOnly", true))
            .apply()
        val keys = root.optJSONArray("webshareKeys")
        writeWebshareApiKeys(
            if (keys == null) emptyList()
            else List(keys.length()) { keys.optString(it) }.filter { it.isNotBlank() },
        )
        val srcs = root.optJSONArray("apiSources")
        writeApiSources(
            if (srcs == null) emptyList()
            else List(srcs.length()) { i -> srcs.optJSONObject(i) }.filterNotNull().map {
                ApiProxySource(it.optString("id").ifBlank { "src-" + UUID.randomUUID() },
                    it.optString("name"), it.optString("url"),
                    it.optString("key"), it.optString("auth", "bearer"))
            }.filter { it.name.isNotBlank() && it.url.isNotBlank() },
        )
        return accounts
    }

    /** Profil yang menunggu dihapus saat aplikasi dibuka berikutnya. */
    var pendingDeletion: Set<String>
        get() = prefs.getStringSet(KEY_DELETE, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_DELETE, value).apply()

    private companion object {
        const val KEY_LIST = "list"
        const val KEY_LOCK = "lock"
        const val KEY_DELETE = "pending_deletion"
        const val KEY_PROXIES = "proxies"
        const val KEY_POOL = "proxy_pool"
        const val KEY_WEBSHARE_KEYS = "webshare_api_keys"
        // Kunci API key tunggal v1.0, hanya dibaca untuk migrasi.
        const val KEY_WEBSHARE_KEY = "webshare_api_key"
        const val KEY_US_ONLY = "us_only"
        const val KEY_API_SOURCES = "api_proxy_sources"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_SALT = "pin_salt"

        // Kunci proxy global v0.3, hanya dibaca untuk migrasi.
        const val KEY_PROXY_ENABLED = "proxy_enabled"
        const val KEY_PROXY_HOST = "proxy_host"
        const val KEY_PROXY_PORT = "proxy_port"
        const val KEY_PROXY_USER = "proxy_user"
        const val KEY_PROXY_PASS = "proxy_pass"
    }
}
