package com.ruangakun.app.web

import android.util.Base64
import com.ruangakun.app.data.ApiProxySource
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.countryFromUsername
import com.ruangakun.app.data.parseProxyPool
import com.ruangakun.app.data.ProxySettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Ambil kolam proxy otomatis via API (Webshare / provider lain) + tes
 * kecepatan kolam. API key milik pengguna, hanya tersimpan di HP dan
 * hanya dikirim ke provider yang dipilih pengguna. Semua fungsi di sini
 * blocking — panggil dari background thread/coroutine IO.
 */
object ProxyTools {

    /**
     * GET daftar proxy Webshare (mode direct). Kalau [usOnly], hanya
     * country_code == "US" yang diambil. Proxy yang valid=false dibuang.
     * Melempar Exception dengan pesan Bahasa Indonesia kalau gagal.
     */
    fun fetchWebsharePool(apiKey: String, usOnly: Boolean): List<ProxyPoolEntry> {
        val key = apiKey.trim()
        require(key.isNotEmpty()) { "API key Webshare masih kosong" }
        val result = mutableListOf<ProxyPoolEntry>()
        var page = 1
        while (page <= 10) {
            val url = URL(
                "https://proxy.webshare.io/api/v2/proxy/list/" +
                    "?mode=direct&page=$page&page_size=100",
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Token $key")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 401 || code == 403) {
                conn.disconnect()
                throw IllegalStateException("API key Webshare ditolak (HTTP $code). Cek lagi key-nya di dashboard Webshare → API Keys.")
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Webshare menjawab HTTP $code. Coba lagi sebentar lagi.")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            conn.disconnect()
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: break
            for (i in 0 until results.length()) {
                val o = results.optJSONObject(i) ?: continue
                if (!o.optBoolean("valid", true)) continue
                val country = o.optString("country_code").uppercase()
                if (usOnly && country != "US") continue
                val host = o.optString("proxy_address")
                val port = o.optInt("port", 0)
                if (host.isBlank() || port !in 1..65535) continue
                result += ProxyPoolEntry(
                    host = host,
                    port = port,
                    username = o.optString("username"),
                    password = o.optString("password"),
                    countryCode = country,
                    source = "webshare",
                )
            }
            if (root.isNull("next") || results.length() == 0) break
            page++
        }
        return result.distinctBy { "${it.host}:${it.port}:${it.username}" }
    }


    /**
     * Ambil proxy dari sumber API umum milik pengguna. URL boleh
     * mengandung {key} (diganti API key, ter-encode). Auth header sesuai
     * pilihan sumber: Bearer / X-API-Key / tanpa header.
     * Respons yang diterima: teks baris host:port:user:pass atau
     * user:pass@host:port, ATAU JSON array objek (host/ip, port,
     * username/user, password/pass) — juga dibungkus results/data/proxies.
     * Melempar Exception Bahasa Indonesia dengan status HTTP bila gagal.
     */
    fun fetchApiPool(source: ApiProxySource): List<ProxyPoolEntry> {
        val rawUrl = source.url.trim()
        require(rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            "URL API ${source.name} harus diawali http:// atau https://"
        }
        val key = source.apiKey.trim()
        val finalUrl = rawUrl.replace("{key}", URLEncoder.encode(key, "UTF-8"))
        val conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("User-Agent", "MusClone/1.0")
            if (key.isNotEmpty()) {
                when (source.auth) {
                    "bearer" -> setRequestProperty("Authorization", "Bearer $key")
                    "x-api-key" -> setRequestProperty("X-API-Key", key)
                }
            }
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IllegalStateException(
                "${source.name} menjawab HTTP $code." +
                    if (code == 401 || code == 403) " API key mungkin salah/ditolak." else " Coba lagi nanti.",
            )
        }
        val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
            .use { it.readText() }
        conn.disconnect()
        val entries = parseApiBody(body, source.name)
        if (entries.isEmpty()) {
            throw IllegalStateException(
                "Respons ${source.name} tidak berisi proxy yang bisa dibaca " +
                    "(butuh teks host:port:user:pass atau JSON daftar proxy).",
            )
        }
        return entries.distinctBy { "${it.host}:${it.port}:${it.username}" }
    }

    private fun parseApiBody(body: String, sourceName: String): List<ProxyPoolEntry> {
        val trimmed = body.trim()
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val fromJson = runCatching { parseApiJson(trimmed, sourceName) }.getOrDefault(emptyList())
            if (fromJson.isNotEmpty()) return fromJson
        }
        return parseProxyPool(body).map { it.copy(source = "api:$sourceName") }
    }

    private fun parseApiJson(text: String, sourceName: String): List<ProxyPoolEntry> {
        val array: JSONArray = if (text.startsWith("[")) {
            JSONArray(text)
        } else {
            val root = JSONObject(text)
            listOf("results", "data", "proxies", "list", "items")
                .firstNotNullOfOrNull { root.optJSONArray(it) }
                ?: return emptyList()
        }
        val result = mutableListOf<ProxyPoolEntry>()
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            if (item is String) {
                result += parseProxyPool(item).map { it.copy(source = "api:$sourceName") }
                continue
            }
            val o = item as? JSONObject ?: continue
            if (o.has("valid") && !o.optBoolean("valid", true)) continue
            val host = listOf("host", "ip", "proxy_address", "address", "server", "hostname")
                .firstNotNullOfOrNull { o.optString(it).trim().ifBlank { null } } ?: continue
            val port = o.optInt("port", 0).takeIf { it in 1..65535 }
                ?: o.optString("port").toIntOrNull()?.takeIf { it in 1..65535 }
                ?: continue
            val username = listOf("username", "user", "login")
                .firstNotNullOfOrNull { o.optString(it).ifBlank { null } } ?: ""
            val password = listOf("password", "pass")
                .firstNotNullOfOrNull { o.optString(it).ifBlank { null } } ?: ""
            val country = listOf("country_code", "country")
                .firstNotNullOfOrNull { o.optString(it).trim().ifBlank { null } }
                ?.uppercase()?.takeIf { it.length == 2 }
                ?: countryFromUsername(username)
            result += ProxyPoolEntry(host, port, username, password, country, "api:$sourceName")
        }
        return result
    }

    /** Hasil ambil gabungan: entri kolam + pesan kegagalan per API key. */
    data class WebshareFetchResult(
        val entries: List<ProxyPoolEntry>,
        /** Pesan gagal per key, mis. "API key #2: ...". Tidak memuat nilai key. */
        val failures: List<String>,
    )

    /**
     * Ambil kolam dari SEMUA API key tersimpan lalu gabung dan dedupe
     * berdasarkan host:port. Satu key gagal tidak menggagalkan key lain;
     * kegagalannya dicatat di [WebshareFetchResult.failures].
     */
    fun fetchWebsharePoolFromKeys(apiKeys: List<String>, usOnly: Boolean): WebshareFetchResult {
        val keys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(keys.isNotEmpty()) { "Belum ada API key Webshare. Tambahkan dulu ya." }
        val merged = mutableListOf<ProxyPoolEntry>()
        val failures = mutableListOf<String>()
        keys.forEachIndexed { index, key ->
            runCatching { fetchWebsharePool(key, usOnly) }
                .onSuccess { merged += it }
                .onFailure { error ->
                    failures += "API key #${index + 1}: " +
                        (error.message ?: "gagal mengambil proxy dari Webshare.")
                }
        }
        return WebshareFetchResult(
            entries = merged.distinctBy { "${it.host}:${it.port}:${it.username}" },
            failures = failures,
        )
    }

    /**
     * Tes kecepatan semua proxy kolam secara paralel (maks 6 bersamaan).
     * Yang diukur: waktu konek ke proxy + CONNECT ke api.ipify.org:443
     * sampai proxy menjawab 200. Hasil dikembalikan sebagai salinan daftar
     * dengan speedMs terisi (-1 kalau gagal/timeout), urutan asli dipertahankan.
     */
    fun testPoolSpeed(pool: List<ProxyPoolEntry>): List<ProxyPoolEntry> {
        if (pool.isEmpty()) return pool
        val executor = Executors.newFixedThreadPool(minOf(6, pool.size))
        try {
            val futures = pool.map { entry -> executor.submit<Long> { testOne(entry) } }
            return pool.mapIndexed { index, entry ->
                val ms = runCatching { futures[index].get(30, TimeUnit.SECONDS) }.getOrDefault(-1L)
                entry.copy(speedMs = ms)
            }
        } finally {
            executor.shutdownNow()
        }
    }

    /** Cek proxy akun: id akun -> hidup? Paralel, maks 6. */
    fun testAccountProxies(proxies: Map<String, ProxySettings>): Map<String, Boolean> {
        val active = proxies.filterValues { it.enabled && it.host.isNotBlank() && it.port in 1..65535 }
        if (active.isEmpty()) return emptyMap()
        val executor = Executors.newFixedThreadPool(minOf(6, active.size))
        try {
            val futures = active.mapValues { (_, s) ->
                executor.submit<Long> { testOne(ProxyPoolEntry(s.host, s.port, s.username, s.password)) }
            }
            return futures.mapValues { (_, f) ->
                runCatching { f.get(30, TimeUnit.SECONDS) }.getOrDefault(-1L) >= 0
            }
        } finally { executor.shutdownNow() }
    }

    private fun testOne(entry: ProxyPoolEntry): Long {
        val start = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(entry.host, entry.port), 8_000)
                socket.soTimeout = 8_000
                val auth = if (entry.username.isNotEmpty()) {
                    val raw = "${entry.username}:${entry.password}".toByteArray(Charsets.UTF_8)
                    "\r\nProxy-Authorization: Basic " +
                        Base64.encodeToString(raw, Base64.NO_WRAP)
                } else {
                    ""
                }
                val request = "CONNECT api.ipify.org:443 HTTP/1.1\r\n" +
                    "Host: api.ipify.org:443$auth\r\n\r\n"
                socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
                socket.getOutputStream().flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val statusLine = reader.readLine() ?: return -1L
                if (!statusLine.contains(" 200")) return -1L
                (System.nanoTime() - start) / 1_000_000
            }
        } catch (_: Exception) {
            -1L
        }
    }
}
