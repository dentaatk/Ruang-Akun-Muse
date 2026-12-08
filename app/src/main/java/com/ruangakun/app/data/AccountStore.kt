package com.ruangakun.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** id dipakai sebagai nama profil WebView dan tidak pernah dipakai ulang. */
data class Account(val id: String, val name: String)

/** Satu proxy untuk semua akun. Semua field mulai kosong; pengguna yang mengisinya. */
data class ProxySettings(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
)

class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    fun load(): List<Account> {
        val array = JSONArray(prefs.getString(KEY_LIST, "[]"))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            Account(o.getString("id"), o.getString("name"))
        }
    }

    fun save(accounts: List<Account>) {
        val array = JSONArray()
        accounts.forEach { array.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString(KEY_LIST, array.toString()).apply()
    }

    fun newAccount(name: String) = Account("acc-" + UUID.randomUUID(), name)

    var lockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK, value).apply()

    /** Satu proxy untuk semua akun, tersimpan di SharedPreferences privat aplikasi. */
    var proxy: ProxySettings
        get() = ProxySettings(
            enabled = prefs.getBoolean(KEY_PROXY_ENABLED, false),
            host = prefs.getString(KEY_PROXY_HOST, "").orEmpty(),
            port = prefs.getInt(KEY_PROXY_PORT, 0),
            username = prefs.getString(KEY_PROXY_USER, "").orEmpty(),
            password = prefs.getString(KEY_PROXY_PASS, "").orEmpty(),
        )
        set(value) = prefs.edit()
            .putBoolean(KEY_PROXY_ENABLED, value.enabled)
            .putString(KEY_PROXY_HOST, value.host)
            .putInt(KEY_PROXY_PORT, value.port)
            .putString(KEY_PROXY_USER, value.username)
            .putString(KEY_PROXY_PASS, value.password)
            .apply()

    /** Profil yang menunggu dihapus saat aplikasi dibuka berikutnya. */
    var pendingDeletion: Set<String>
        get() = prefs.getStringSet(KEY_DELETE, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_DELETE, value).apply()

    private companion object {
        const val KEY_LIST = "list"
        const val KEY_LOCK = "lock"
        const val KEY_DELETE = "pending_deletion"
        const val KEY_PROXY_ENABLED = "proxy_enabled"
        const val KEY_PROXY_HOST = "proxy_host"
        const val KEY_PROXY_PORT = "proxy_port"
        const val KEY_PROXY_USER = "proxy_user"
        const val KEY_PROXY_PASS = "proxy_pass"
    }
}
