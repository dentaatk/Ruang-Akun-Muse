package com.ruangakun.app.ui

import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ruangakun.app.MainActivity
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.ProxySettings

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun AppRoot(app: MainActivity) = AppTheme {
    Surface(Modifier.fillMaxSize()) {
        val current = app.accounts.firstOrNull { it.id == app.currentId }
        when {
            app.locked -> Message("Aplikasi terkunci", "Buka kunci", app::unlock)
            app.sessions == null -> Message(
                "WebView di HP ini belum mendukung banyak profil. Perbarui \"Android System WebView\" dan Chrome dari Play Store, lalu buka lagi.",
            )
            current == null -> HomeScreen(app)
            else -> SessionScreen(app, current)
        }
    }
}

@Composable
private fun Message(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        if (button != null) Button(onClick, Modifier.padding(top = 24.dp)) { Text(button) }
    }
}

@Composable
private fun Avatar(name: String) {
    val palette = listOf(0xFF6750A4, 0xFF00695C, 0xFFB3261E, 0xFF1565C0, 0xFF8D5000)
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(Color(palette[Math.floorMod(name.hashCode(), palette.size)])),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

/** Tombol proxy milik satu akun; menyala (warna utama) kalau proxy akun itu aktif. */
@Composable
private fun ProxyButton(app: MainActivity, account: Account, onClick: () -> Unit) {
    val enabled = app.proxyFor(account.id).enabled
    IconButton(onClick) {
        Icon(
            Icons.Filled.Public,
            contentDescription = if (enabled) {
                "Proxy ${account.name} aktif — ketuk untuk mengatur"
            } else {
                "Atur proxy ${account.name}"
            },
            tint = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SharedBanner(app: MainActivity) {
    if (app.sharedFiles.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${app.sharedFiles.size} file siap. Buka akun, lalu ketuk tombol lampiran.", Modifier.weight(1f))
            TextButton(app::clearShared) { Text("Batal") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(app: MainActivity) {
    var adding by rememberSaveable { mutableStateOf(false) }
    // Nama akun baru yang sudah dikonfirmasi, menunggu pilihan proxy.
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var pasteForNew by rememberSaveable { mutableStateOf(false) }
    var proxyTarget by remember { mutableStateOf<Account?>(null) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Ruang Akun Proxy") },
                actions = {
                    IconToggleButton(checked = app.lockEnabled, onCheckedChange = { app.toggleLock() }) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = if (app.lockEnabled) "Matikan kunci aplikasi" else "Aktifkan kunci aplikasi",
                        )
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Tambah akun") },
                icon = { Icon(Icons.Filled.Add, null) },
                onClick = { adding = true },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SharedBanner(app)
            if (app.accounts.isEmpty()) {
                Message("Belum ada akun. Ketuk \"Tambah akun\" untuk mulai.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(app.accounts, key = { it.id }) { account ->
                        var menu by remember { mutableStateOf(false) }
                        val supporting: (@Composable () -> Unit)? =
                            if (app.proxyFor(account.id).enabled) {
                                { Text("Proxy aktif") }
                            } else {
                                null
                            }
                        ElevatedCard(onClick = { app.open(account.id) }) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = { Avatar(account.name) },
                                headlineContent = { Text(account.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = supporting,
                                trailingContent = {
                                    Box {
                                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Opsi akun") }
                                        DropdownMenu(menu, { menu = false }) {
                                            DropdownMenuItem({ Text("Ubah nama") }, { menu = false; renaming = account })
                                            DropdownMenuItem({ Text("Setel proxy") }, { menu = false; proxyTarget = account })
                                            DropdownMenuItem({ Text("Hapus") }, { menu = false; deleting = account })
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (adding) NameDialog("Tambah akun", "", { adding = false }) { adding = false; pendingName = it }
    pendingName?.let { name ->
        fun createAndOpen(withPoolProxy: Boolean) {
            val account = app.createAccount(name)
            if (withPoolProxy) app.assignPoolProxy(account.id)
            app.open(account.id)
        }
        if (pasteForNew) {
            // Otomatis dipilih tapi kolam kosong: minta daftar proxy dulu.
            PastePoolDialog(
                app,
                onDismiss = {
                    pasteForNew = false
                    pendingName = null
                    createAndOpen(withPoolProxy = false)
                    app.notify("Akun dibuat tanpa proxy. Bisa disetel nanti lewat menu titik tiga.")
                },
                onSaved = {
                    pasteForNew = false
                    pendingName = null
                    createAndOpen(withPoolProxy = true)
                },
            )
        } else {
            ProxyChoiceDialog(
                poolSize = app.pool.size,
                // Batal = pembuatan akun dibatalkan, supaya tidak ada akun
                // yang diam-diam jalan tanpa proxy.
                onDismiss = {
                    pendingName = null
                    app.notify("Pembuatan akun dibatalkan")
                },
                onAuto = {
                    if (app.pool.isEmpty()) {
                        pasteForNew = true
                    } else {
                        pendingName = null
                        createAndOpen(withPoolProxy = true)
                    }
                },
                onManual = {
                    pendingName = null
                    val account = app.createAccount(name)
                    app.requestProxySetup(account.id)
                    app.open(account.id)
                },
                onNone = {
                    pendingName = null
                    createAndOpen(withPoolProxy = false)
                },
            )
        }
    }
    proxyTarget?.let { account ->
        ProxyDialog(app, account, { proxyTarget = null }) {
            proxyTarget = null
            app.saveProxy(account.id, it)
        }
    }
    renaming?.let { account ->
        NameDialog("Ubah nama", account.name, { renaming = null }) {
            renaming = null
            app.renameAccount(account.id, it)
        }
    }
    deleting?.let { account ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${account.name}?") },
            text = { Text("Sesi login akun ini ikut dihapus dan tidak bisa dibatalkan.") },
            confirmButton = { TextButton({ deleting = null; app.deleteAccount(account.id) }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(30) }, label = { Text("Nama akun") }, singleLine = true)
        },
        confirmButton = { TextButton({ onSave(name) }, enabled = name.isNotBlank()) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

/** Pilihan proxy saat membuat akun baru: otomatis dari kolam, setting sendiri, atau tanpa proxy. */
@Composable
private fun ProxyChoiceDialog(
    poolSize: Int,
    onDismiss: () -> Unit,
    onAuto: () -> Unit,
    onManual: () -> Unit,
    onNone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pakai proxy untuk akun ini?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (poolSize > 0) {
                        "Kolam proxy berisi $poolSize proxy. Pilihan otomatis memasang proxy " +
                            "yang belum dipakai akun lain."
                    } else {
                        "Kolam proxy masih kosong. Pilihan otomatis akan meminta daftar proxy " +
                            "dulu, lalu memasang satu ke akun ini."
                    },
                )
                Button(onAuto, Modifier.fillMaxWidth()) { Text("Otomatis dari kolam") }
                OutlinedButton(onManual, Modifier.fillMaxWidth()) { Text("Setting sendiri") }
                OutlinedButton(onNone, Modifier.fillMaxWidth()) { Text("Tanpa proxy") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

/** Minta daftar proxy saat kolam kosong; setelah tersimpan, akun baru langsung dipasangi satu. */
@Composable
private fun PastePoolDialog(app: MainActivity, onDismiss: () -> Unit, onSaved: () -> Unit) {
    // remember biasa (bukan saveable) supaya daftar proxy tidak nyangkut di field.
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kolam proxy kosong") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Tempel daftar proxy kamu (misalnya dari Webshare), satu per baris. " +
                        "Setelah tersimpan, satu proxy langsung dipasang ke akun baru ini.",
                )
                OutlinedTextField(
                    text, { text = it },
                    label = { Text("Tempel daftar proxy (satu per baris)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4, maxLines = 8,
                )
                Text(
                    "Format: host:port:username:password, host:port, atau username:password@host:port.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(
                { if (app.savePoolFromText(text) > 0) onSaved() },
                enabled = text.isNotBlank(),
            ) { Text("Simpan kolam") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ProxyDialog(
    app: MainActivity,
    account: Account,
    onDismiss: () -> Unit,
    onSave: (ProxySettings) -> Unit,
) {
    val initial = app.proxyFor(account.id)
    // Kunci state ke `initial` supaya dialog akun lain tidak mewarisi isian akun sebelumnya.
    var enabled by rememberSaveable(initial) { mutableStateOf(initial.enabled) }
    var host by rememberSaveable(initial) { mutableStateOf(initial.host) }
    var port by rememberSaveable(initial) { mutableStateOf(if (initial.port > 0) initial.port.toString() else "") }
    var username by rememberSaveable(initial) { mutableStateOf(initial.username) }
    var password by rememberSaveable(initial) { mutableStateOf(initial.password) }
    var poolText by remember(account.id) { mutableStateOf("") }
    val portNumber = port.toIntOrNull() ?: 0
    val valid = !enabled || (host.isNotBlank() && portNumber in 1..65535)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Proxy — ${account.name}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", Modifier.weight(1f))
                    Switch(enabled, { enabled = it })
                }
                OutlinedTextField(
                    host, { host = it }, label = { Text("Host") },
                    singleLine = true, enabled = enabled,
                )
                OutlinedTextField(
                    port, { port = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Port") }, singleLine = true, enabled = enabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    username, { username = it }, label = { Text("Username") },
                    singleLine = true, enabled = enabled,
                )
                OutlinedTextField(
                    password, { password = it }, label = { Text("Password") },
                    singleLine = true, enabled = enabled,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Text(
                    "Proxy ini hanya untuk akun ini, dan dipakai saat akun ini yang dibuka. " +
                        "Kredensial hanya tersimpan di HP ini, tidak dikirim ke mana-mana.",
                    style = MaterialTheme.typography.bodySmall,
                )
                HorizontalDivider()
                Text("Kolam proxy", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Isi kolam: ${app.pool.size} proxy. Menyimpan daftar baru mengganti isi kolam yang lama.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    poolText, { poolText = it },
                    label = { Text("Tempel daftar proxy (satu per baris)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3, maxLines = 6,
                )
                OutlinedButton(
                    { if (app.savePoolFromText(poolText) > 0) poolText = "" },
                    enabled = poolText.isNotBlank(),
                ) { Text("Simpan kolam") }
                Button(
                    {
                        val assigned = app.assignPoolProxy(account.id)
                        if (assigned == null) {
                            app.notify("Kolam masih kosong — tempel daftar proxy dulu di atas, lalu ketuk Simpan kolam.")
                        } else {
                            enabled = true
                            host = assigned.host
                            port = assigned.port.toString()
                            username = assigned.username
                            password = assigned.password
                        }
                    },
                    Modifier.fillMaxWidth(),
                ) { Text("Pakai satu dari kolam untuk akun ini") }
            }
        },
        confirmButton = {
            TextButton(
                { onSave(ProxySettings(enabled, host.trim(), portNumber, username, password)) },
                enabled = valid,
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionScreen(app: MainActivity, account: Account) {
    val sessions = app.sessions ?: return
    var switching by remember { mutableStateOf(false) }
    var proxyTarget by remember { mutableStateOf<Account?>(null) }

    // Akun baru pilihan "Setting sendiri": dialog proxy manualnya langsung dibuka.
    LaunchedEffect(account.id) {
        if (app.pendingProxySetup == account.id) {
            app.clearPendingProxySetup()
            proxyTarget = account
        }
    }

    BackHandler { if (!sessions.goBack()) app.open(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton({ app.open(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Daftar akun") }
                },
                title = {
                    Row(Modifier.clickable { switching = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(account.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.ArrowDropDown, "Ganti akun")
                    }
                },
                actions = {
                    ProxyButton(app, account) { proxyTarget = account }
                    IconButton(sessions::reload) { Icon(Icons.Filled.Refresh, "Muat ulang") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            SharedBanner(app)
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = {
                    sessions.host.also { (it.parent as? ViewGroup)?.removeView(it) }
                },
                update = { sessions.show(account.id) },
            )
        }
    }

    if (switching) {
        ModalBottomSheet({ switching = false }) {
            LazyColumn(Modifier.navigationBarsPadding()) {
                items(app.accounts, key = { it.id }) { item ->
                    ListItem(
                        modifier = Modifier.clickable { switching = false; app.open(item.id) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Avatar(item.name) },
                        headlineContent = { Text(item.name) },
                        trailingContent = if (item.id == account.id) {
                            { Text("Aktif") }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    proxyTarget?.let { target ->
        ProxyDialog(app, target, { proxyTarget = null }) {
            proxyTarget = null
            app.saveProxy(target.id, it)
        }
    }
}
