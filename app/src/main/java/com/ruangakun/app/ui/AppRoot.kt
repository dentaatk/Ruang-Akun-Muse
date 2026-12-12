package com.ruangakun.app.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ruangakun.app.MainActivity
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.countryLabel
import com.ruangakun.app.data.ProxySettings
import com.ruangakun.app.web.ProxyTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Palet MusClone: navy dalam premium + aksen teal/cyan, kuning seperlunya.
private val NavyDeep: Color = Color(0xFF060C22)
private val Navy: Color = Color(0xFF0D1A3D)
private val NavyCard: Color = Color(0xFF15264E)
private val NavyCardHi: Color = Color(0xFF1B3060)
private val Teal: Color = Color(0xFF16E0BE)
private val Cyan: Color = Color(0xFF2EC9F5)
private val Gold: Color = Color(0xFFFFC93C)
private val Danger: Color = Color(0xFFFF5C5C)
private val Ink: Color = Color(0xFFF2F7FF)
private val InkDim: Color = Color(0xFFB9C9E8)

private val BgGradient: Brush = Brush.verticalGradient(listOf(Color(0xFF12245A), Navy, NavyDeep))
private val AccentGradient: Brush = Brush.horizontalGradient(listOf(Teal, Cyan))
private val CardBorder: Brush = Brush.horizontalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Teal.copy(alpha = 0.10f), Color.White.copy(alpha = 0.05f)),
)

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Teal,
        onPrimary = Color(0xFF03231C),
        primaryContainer = Color(0xFF0B3D38),
        onPrimaryContainer = Color(0xFF9FF5E2),
        secondary = Cyan,
        onSecondary = Color(0xFF03222E),
        secondaryContainer = Color(0xFF0C3550),
        onSecondaryContainer = Color(0xFFB3E9FC),
        tertiary = Gold,
        onTertiary = Color(0xFF332200),
        error = Danger,
        onError = Color(0xFF3A0A0A),
        errorContainer = Color(0xFF4A1616),
        onErrorContainer = Color(0xFFFFD9D9),
        background = NavyDeep,
        onBackground = Ink,
        surface = Navy,
        onSurface = Ink,
        surfaceVariant = NavyCardHi,
        onSurfaceVariant = InkDim,
        surfaceContainerLowest = NavyDeep,
        surfaceContainerLow = Navy,
        surfaceContainer = NavyCard,
        surfaceContainerHigh = NavyCardHi,
        surfaceContainerHighest = Color(0xFF22386B),
        outline = Color(0xFF46639F),
        outlineVariant = Color(0xFF2A4170),
        inverseSurface = Ink,
        inverseOnSurface = Navy,
        inversePrimary = Color(0xFF0B7A66),
        scrim = Color.Black.copy(alpha = 0.6f),
    )
    val type = Typography(
        headlineSmall = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.ExtraBold,
        ),
        titleLarge = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = MaterialTheme.typography.bodyLarge.copy(color = Ink),
        bodyMedium = MaterialTheme.typography.bodyMedium.copy(color = Ink),
        bodySmall = MaterialTheme.typography.bodySmall.copy(color = InkDim),
        labelLarge = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
    MaterialTheme(
        colorScheme = colors,
        typography = type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
        content = content,
    )
}

@Composable
fun AppRoot(app: MainActivity) = AppTheme {
    Box(Modifier.fillMaxSize().background(BgGradient)) {
        // Cahaya lembut di sudut, biar latar tidak datar.
        Box(
            Modifier.align(Alignment.TopEnd).size(320.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Teal.copy(alpha = 0.16f), Color.Transparent))),
        )
        Box(
            Modifier.align(Alignment.BottomStart).size(360.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Cyan.copy(alpha = 0.12f), Color.Transparent))),
        )
        val current = app.accounts.firstOrNull { it.id == app.currentId }
        when {
            app.pinLocked -> PinScreen(app)
            app.locked -> Message("MusClone terkunci", "Buka kunci", app::unlock)
            app.sessions == null -> Message(
                "WebView di HP ini belum mendukung banyak profil. Perbarui \"Android System WebView\" dan Chrome dari Play Store, lalu buka lagi.",
            )
            current == null -> HomeScreen(app)
            else -> SessionScreen(app, current)
        }
    }
}

@Composable
private fun PinScreen(app: MainActivity) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).shadow(12.dp, CircleShape).clip(CircleShape)
                .background(AccentGradient),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Lock, null, tint = Color(0xFF03231C), modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("PIN MusClone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(8); wrong = false },
            label = { Text("PIN") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        if (wrong) Text("PIN salah", color = Danger, modifier = Modifier.padding(top = 8.dp))
        Button({ if (!app.checkPin(pin)) wrong = true }, Modifier.padding(top = 16.dp).fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp),
            enabled = pin.length >= 4) { Text("Buka") }
    }
}

@Composable
private fun Message(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.85f), contentColor = Ink),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
        ) {
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                if (button != null) {
                    Button(onClick, Modifier.padding(top = 24.dp)) { Text(button) }
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, size: Int = 52, colorIndex: Int = -1) {
    val palettes = listOf(
        listOf(Color(0xFF14D8B8), Color(0xFF0E7C86)),
        listOf(Color(0xFF22C7F2), Color(0xFF2563EB)),
        listOf(Color(0xFFF472B6), Color(0xFF9333EA)),
        listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
        listOf(Color(0xFFA3E635), Color(0xFF059669)),
        listOf(Color(0xFF818CF8), Color(0xFF4F46E5)),
    )
    val colors = palettes[if (colorIndex in palettes.indices) colorIndex else Math.floorMod(name.hashCode(), palettes.size)]
    Box(
        Modifier.size(size.dp).shadow(6.dp, CircleShape).clip(CircleShape)
            .background(Brush.linearGradient(colors))
            .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

/** Tombol proxy milik satu akun; menyala (teal) kalau proxy akun itu aktif. */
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
            tint = if (enabled) Teal else InkDim,
        )
    }
}

@Composable
private fun ProxyChip(app: MainActivity, account: Account) {
    val settings = app.proxyFor(account.id)
    val active = settings.enabled && settings.host.isNotBlank()
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) Teal.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) Teal.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                Modifier.size(7.dp).clip(CircleShape)
                    .background(when { !active -> InkDim.copy(alpha = 0.6f); app.proxyHealth[account.id] == false -> Danger; else -> Teal }),
            )
            Text(
                if (!active) "Tanpa proxy" else when (app.proxyHealth[account.id]) {
                    true -> "Proxy hidup"
                    false -> "Proxy mati"
                    null -> "Proxy aktif"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (active) Teal else InkDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SharedBanner(app: MainActivity) {
    if (app.sharedFiles.isEmpty()) return
    Surface(
        color = NavyCardHi,
        contentColor = Ink,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Teal.copy(alpha = 0.4f)),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${app.sharedFiles.size} file siap. Buka akun, lalu ketuk tombol lampiran.", Modifier.weight(1f))
            TextButton(app::clearShared) { Text("Batal") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(app: MainActivity) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var pasteForNew by rememberSaveable { mutableStateOf(false) }
    var proxyTarget by remember { mutableStateOf<Account?>(null) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    var showPool by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Account?>(null) }
    var showPin by remember { mutableStateOf(false) }
    var showBackupWarn by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (showPool) {
        PoolScreen(app) { showPool = false }
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, titleContentColor = Ink, navigationIconContentColor = Ink, actionIconContentColor = InkDim),
                title = {
                    Column {
                        Text(
                            "MusClone",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "${app.accounts.size} akun",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkDim,
                        )
                    }
                },
                actions = {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Menu", tint = InkDim) }
                        DropdownMenu(menu, { menu = false }, containerColor = NavyCardHi) {
                            DropdownMenuItem({ Text("Izin aplikasi") },
                                { menu = false; app.requestAppPermissions() })
                            DropdownMenuItem({ Text("Backup") }, { menu = false; showBackupWarn = true })
                            DropdownMenuItem({ Text("Impor backup") }, { menu = false; app.importBackup() })
                            DropdownMenuItem({ Text(if (app.hasPin) "Ubah / matikan PIN" else "Buat PIN") },
                                { menu = false; showPin = true })
                        }
                    }
                    IconToggleButton(checked = app.lockEnabled, onCheckedChange = { app.toggleLock() }) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = if (app.lockEnabled) "Matikan kunci aplikasi" else "Aktifkan kunci aplikasi",
                            tint = if (app.lockEnabled) Teal else InkDim,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Tambah akun", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Filled.Add, null) },
                onClick = { adding = true },
                containerColor = Teal,
                contentColor = Color(0xFF04241D),
                shape = RoundedCornerShape(20.dp),
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 10.dp),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SharedBanner(app)
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { HeroCard(app) { showPool = true } }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        enabled = app.usageRefreshing.isEmpty() && app.accounts.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        onClick = { app.refreshAllUsage() },
                    ) {
                        Text(
                            if (app.usageRefreshing.isEmpty()) "Refresh limit"
                            else "Membaca ${app.usageRefreshing.size}…",
                        )
                    }
                    OutlinedButton(
                        enabled = !checking,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            checking = true
                            scope.launch {
                                val r = withContext(Dispatchers.IO) {
                                    ProxyTools.testAccountProxies(app.proxies)
                                }
                                app.updateProxyHealth(r)
                                checking = false
                                app.notify(
                                    if (r.isEmpty()) "Belum ada proxy aktif."
                                    else "Proxy hidup: ${r.values.count { it }}/${r.size}",
                                )
                            }
                        },
                    ) { Text(if (checking) "Mengecek…" else "Cek proxy") }
                    }
                }
                if (app.accounts.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.8f), contentColor = Ink),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        ) {
                            Text(
                                "Belum ada klon akun. Ketuk \"Tambah akun\" untuk membuat klon pertamamu.",
                                Modifier.padding(24.dp),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                items(app.accounts.sortedByDescending { it.favorite }, key = { it.id }) { account ->
                    AccountCard(
                        app = app,
                        account = account,
                        onOpen = { app.open(account.id) },
                        onRename = { renaming = account },
                        onProxy = { proxyTarget = account },
                        onDelete = { deleting = account },
                        onEdit = { editing = account },
                    )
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
    editing?.let { account ->
        EditDialog(account, { editing = null }) { editing = null; app.saveAccountMeta(it) }
    }
    if (showPin) PinDialog(app) { showPin = false }
    if (showBackupWarn) {
        AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
            onDismissRequest = { showBackupWarn = false },
            title = { Text("Backup") },
            text = { Text("File berisi password proxy + API key. Jaga baik-baik.") },
            confirmButton = { TextButton({ showBackupWarn = false; app.exportBackup() }) { Text("Simpan") } },
            dismissButton = { TextButton({ showBackupWarn = false }) { Text("Batal") } },
        )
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
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${account.name}?") },
            text = { Text("Sesi login akun ini ikut dihapus dan tidak bisa dibatalkan.") },
            confirmButton = { TextButton({ deleting = null; app.deleteAccount(account.id) }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun HeroCard(app: MainActivity, onPool: () -> Unit) {
    val activeProxies = app.accounts.count { app.proxyFor(it.id).enabled }
    Box(
        Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF173A7A), Color(0xFF0B5E63), Color(0xFF0A4A5E))))
            .border(1.dp, AccentGradient, RoundedCornerShape(28.dp))
            .clickable { onPool() }
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Public, null, tint = Teal, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kolam Proxy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Webshare + impor manual · tes cepat",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkDim,
                    )
                }
                Text("Buka ›", color = Teal, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip("${app.accounts.size} akun")
                StatChip("${app.pool.size} di kolam")
                StatChip("$activeProxies proxy aktif")
            }
        }
    }
}

@Composable
private fun StatChip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.10f), contentColor = Ink, border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))) {
        Text(
            text,
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
        )
    }
}

@Composable
private fun AccountCard(
    app: MainActivity,
    account: Account,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onProxy: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    val proxyActive = app.proxyFor(account.id).enabled
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.88f), contentColor = Ink),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (proxyActive) AccentGradient else CardBorder,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(account.name, colorIndex = account.color)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    account.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ProxyChip(app, account)
                val meta = listOf(
                    if (account.usageUpdatedAt > 0) account.plan else "", account.note,
                ).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall,
                    color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (account.id in app.usageRefreshing) {
                    Text("Membaca limit…", style = MaterialTheme.typography.bodySmall, color = InkDim)
                } else if (account.usageUpdatedAt == 0L) {
                    Text("Limit belum terbaca", style = MaterialTheme.typography.bodySmall, color = InkDim)
                }
                if (account.usageUpdatedAt > 0 && account.limitPercent >= 0) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { account.limitPercent.coerceIn(0, 100) / 100f },
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50)),
                            color = if (account.limitPercent >= 85) Danger else Teal,
                            trackColor = Color.White.copy(alpha = 0.12f),
                        )
                        Text("${account.limitPercent}%", style = MaterialTheme.typography.labelMedium,
                            color = InkDim)
                    }
                    if (account.resetText.isNotBlank()) Text("Reset ${account.resetText}",
                        style = MaterialTheme.typography.bodySmall, color = InkDim)
                    if (account.extraPercent >= 0 || account.extraText.isNotBlank()) {
                        Text(
                            listOf(
                                "Token tambahan" +
                                    if (account.extraPercent >= 0) " ${account.extraPercent}%" else "",
                                account.extraText,
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = InkDim,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            IconButton({ app.toggleFavorite(account.id) }) {
                Icon(Icons.Filled.Star, "Favorit",
                    tint = if (account.favorite) Gold else InkDim.copy(alpha = 0.4f))
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Opsi akun", tint = InkDim) }
                DropdownMenu(menu, { menu = false }, containerColor = NavyCardHi) {
                    DropdownMenuItem({ Text("Refresh limit") },
                        { menu = false; app.refreshUsage(account.id) })
                    DropdownMenuItem({ Text("Edit akun") }, { menu = false; onEdit() })
                    DropdownMenuItem({ Text("Ubah nama") }, { menu = false; onRename() })
                    DropdownMenuItem({ Text("Setel proxy") }, { menu = false; onProxy() })
                    DropdownMenuItem({ Text("Hapus") }, { menu = false; onDelete() })
                }
            }
        }
    }
}

/** Tampilan API key ter-masking: hanya 4 karakter terakhir yang terlihat. */
private fun maskedApiKey(key: String): String =
    if (key.length <= 4) "••••" else "••••••" + key.takeLast(4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoolScreen(app: MainActivity, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var showAddKey by remember { mutableStateOf(false) }
    var newKeyText by remember { mutableStateOf("") }
    var fetching by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var installTarget by remember { mutableStateOf<ProxyPoolEntry?>(null) }
    var showClearPool by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    val sorted = remember(app.pool) {
        app.pool.sortedWith(
            compareBy<ProxyPoolEntry> { entry ->
                val ms = entry.speedMs
                when {
                    ms == null -> 1
                    ms < 0 -> 2
                    else -> 0
                }
            }.thenBy { it.speedMs ?: Long.MAX_VALUE },
        )
    }
    val fastest = sorted.firstOrNull { (it.speedMs ?: -1) >= 0 }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, titleContentColor = Ink, navigationIconContentColor = Ink, actionIconContentColor = InkDim),
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
                },
                title = {
                    Column {
                        Text("Kolam Proxy", fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${app.pool.size} proxy · tersimpan hanya di HP ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkDim,
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.9f), contentColor = Ink),
                    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Teal.copy(alpha = 0.4f)),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudDownload, null, tint = Teal)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Ambil otomatis via API",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (app.webshareApiKeys.isEmpty()) {
                            Text(
                                "Belum ada API key. Tambahkan dulu dari dashboard Webshare → API Keys. Boleh banyak, mis. dari beberapa akun Webshare.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkDim,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                app.webshareApiKeys.forEachIndexed { index, key ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Navy.copy(alpha = 0.65f))
                                            .border(1.dp, Teal.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "API key #${index + 1}",
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                maskedApiKey(key),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkDim,
                                            )
                                        }
                                        IconButton({ app.removeWebshareApiKey(key) }) {
                                            Icon(Icons.Filled.Delete, "Hapus API key #${index + 1}", tint = InkDim)
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            { newKeyText = ""; showAddKey = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tambah API key")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Proxy US saja", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Hanya untuk ambil otomatis Webshare. Proxy impor manual tidak disembunyikan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkDim,
                                )
                            }
                            Switch(app.usOnly, { app.updateUsOnly(it) }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF03231C), checkedTrackColor = Teal, checkedBorderColor = Teal, uncheckedThumbColor = InkDim, uncheckedTrackColor = Navy, uncheckedBorderColor = Color(0xFF46639F)))
                        }
                        Button(
                            enabled = !fetching && app.webshareApiKeys.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                            onClick = {
                                fetching = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            ProxyTools.fetchWebsharePoolFromKeys(app.webshareApiKeys, app.usOnly)
                                        }
                                    }
                                    fetching = false
                                    result.onSuccess { fetch ->
                                        val failureNote = if (fetch.failures.isEmpty()) {
                                            ""
                                        } else {
                                            "\n" + fetch.failures.joinToString("\n")
                                        }
                                        if (fetch.entries.isEmpty()) {
                                            app.notify(
                                                (if (app.usOnly) {
                                                    "Tidak ada proxy US yang valid dari API key-mu."
                                                } else {
                                                    "Tidak ada proxy valid dari API key-mu."
                                                }) + failureNote,
                                            )
                                        } else {
                                            app.replaceWebsharePool(fetch.entries)
                                            app.notify(
                                                "${fetch.entries.size} proxy masuk kolam dari ${app.webshareApiKeys.size} API key. Tinggal tes kecepatan!" +
                                                    failureNote,
                                            )
                                        }
                                    }.onFailure { error ->
                                        app.notify(error.message ?: "Gagal mengambil proxy dari Webshare.")
                                    }
                                }
                            },
                        ) {
                            if (fetching) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Mengambil…")
                            } else {
                                Icon(Icons.Filled.CloudDownload, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Ambil dari Webshare", fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            "API key hanya tersimpan di HP ini dan hanya dikirim ke Webshare.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkDim,
                        )
                    }
                }
            }

            item {
                Button(
                    enabled = !testing && app.pool.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color(0xFF03222E)),
                    onClick = {
                        testing = true
                        scope.launch {
                            val tested = withContext(Dispatchers.IO) { ProxyTools.testPoolSpeed(app.pool) }
                            app.replacePool(tested)
                            testing = false
                            val best = tested.filter { (it.speedMs ?: -1) >= 0 }.minByOrNull { it.speedMs ?: Long.MAX_VALUE }
                            app.notify(
                                if (best != null) {
                                    "Tes selesai. Tercepat: ${best.host}:${best.port} (${best.speedMs} ms)"
                                } else {
                                    "Tes selesai, tapi tidak ada proxy yang menjawab."
                                },
                            )
                        }
                    },
                ) {
                    if (testing) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Mengetes ${app.pool.size} proxy…")
                    } else {
                        Icon(Icons.Filled.Bolt, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tes kecepatan kolam", fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                OutlinedButton(
                    enabled = !testing && !fetching && app.pool.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Danger),
                    onClick = { showClearPool = true },
                ) {
                    Icon(Icons.Filled.Delete, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Hapus semua proxy", fontWeight = FontWeight.Bold)
                }
            }
            if (sorted.isEmpty()) {
                item {
                    Text(
                        "Kolam masih kosong. Ambil dari Webshare di atas, atau impor proxy di bawah.",
                        color = InkDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    )
                }
            }
            items(sorted, key = { "${it.host}:${it.port}:${it.username}" }) { entry ->
                PoolEntryCard(
                    entry = entry,
                    isFastest = fastest != null && entry.host == fastest.host && entry.port == fastest.port && entry.username == fastest.username,
                    onInstall = { installTarget = entry },
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.75f), contentColor = Ink),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Impor proxy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            pasteText, { pasteText = it },
                            label = { Text("Daftar proxy (satu per baris)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3, maxLines = 6,
                        )
                        Text(
                            "Tempel daftar dari WaroengProxy dll, satu per baris: host:port:username:password atau username:password@host:port. Masuk kolam, tidak menghapus yang lama.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkDim,
                        )
                        OutlinedButton(
                            { if (app.savePoolFromText(pasteText) > 0) pasteText = "" },
                            enabled = pasteText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("Impor ke kolam") }
                    }
                }
            }
        }
    }

    if (showClearPool) {
        AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
            onDismissRequest = { showClearPool = false },
            title = { Text("Hapus semua proxy?") },
            text = {
                Text(
                    "${app.pool.size} proxy di kolam akan dihapus. API key Webshare " +
                        "tetap tersimpan, proxy yang sudah terpasang di akun tidak berubah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkDim,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val removed = app.clearPool()
                        showClearPool = false
                        app.notify("$removed proxy dihapus dari kolam.")
                    },
                ) { Text("Hapus semua", color = Danger) }
            },
            dismissButton = {
                TextButton({ showClearPool = false }) { Text("Batal") }
            },
        )
    }

    if (showAddKey) {
        AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
            onDismissRequest = { showAddKey = false },
            title = { Text("Tambah API key Webshare") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tempel API key dari dashboard Webshare → API Keys. Boleh tambah banyak, mis. dari beberapa akun Webshare.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkDim,
                    )
                    OutlinedTextField(
                        newKeyText, { newKeyText = it },
                        label = { Text("API key Webshare") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newKeyText.isNotBlank(),
                    onClick = {
                        val clean = newKeyText.trim()
                        if (clean in app.webshareApiKeys) {
                            app.notify("API key itu sudah ada di daftar.")
                        } else {
                            app.addWebshareApiKey(clean)
                            app.notify("API key ditambahkan. Total ${app.webshareApiKeys.size} API key.")
                        }
                        newKeyText = ""
                        showAddKey = false
                    },
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton({ showAddKey = false }) { Text("Batal") }
            },
        )
    }



    installTarget?.let { entry ->
        AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
            onDismissRequest = { installTarget = null },
            title = { Text("Pasang proxy ke akun mana?") },
            text = {
                if (app.accounts.isEmpty()) {
                    Text("Belum ada akun. Buat akun dulu dari layar utama.")
                } else {
                    Column {
                        Text(
                            "${entry.host}:${entry.port}" +
                                if (entry.countryCode.isNotBlank()) " · ${entry.countryCode}" else "",
                            color = InkDim,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        app.accounts.forEach { account ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        installTarget = null
                                        app.assignSpecificProxy(account.id, entry)
                                    }
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(account.name, size = 40)
                                Spacer(Modifier.width(12.dp))
                                Text(account.name, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ installTarget = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun PoolEntryCard(entry: ProxyPoolEntry, isFastest: Boolean, onInstall: () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFastest) Color(0xFF0E3A3A) else NavyCard.copy(alpha = 0.88f),
            contentColor = Ink,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFastest) 14.dp else 8.dp),
        border = androidx.compose.foundation.BorderStroke(
            if (isFastest) 2.dp else 1.dp,
            if (isFastest) AccentGradient else CardBorder,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${entry.host}:${entry.port}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (entry.countryCode.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(50), color = Cyan.copy(alpha = 0.18f), contentColor = Cyan, border = androidx.compose.foundation.BorderStroke(1.dp, Cyan.copy(alpha = 0.45f))) {
                            Text(
                                entry.countryCode + " · " + countryLabel(entry.countryCode),
                                Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = Cyan,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (entry.username.isNotBlank()) {
                    Text(
                        entry.username.substringAfter("-s-", entry.username).take(24),
                        color = InkDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val ms = entry.speedMs
                    when {
                        isFastest -> {
                            Icon(Icons.Filled.Star, null, tint = Gold, modifier = Modifier.size(18.dp))
                            Text(
                                "Tercepat · ${entry.speedMs} ms",
                                color = Gold,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        ms == null -> Text("Belum dites", color = InkDim, style = MaterialTheme.typography.bodyMedium)
                        ms < 0 -> Text("Tidak menjawab", color = Danger, style = MaterialTheme.typography.bodyMedium)
                        else -> Text("$ms ms", color = Teal, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Button(onClick = onInstall, shape = RoundedCornerShape(16.dp)) { Text("Pasang") }
        }
    }
}

@Composable
private fun EditDialog(account: Account, onDismiss: () -> Unit, onSave: (Account) -> Unit) {
    var note by remember { mutableStateOf(account.note) }
    var favorite by remember { mutableStateOf(account.favorite) }
    var color by remember { mutableStateOf(account.color) }
    val dots = listOf(0xFF14D8B8, 0xFF22C7F2, 0xFFF472B6, 0xFFF59E0B, 0xFFA3E635, 0xFF818CF8)
    AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
        onDismissRequest = onDismiss,
        title = { Text("Edit ${account.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    dots.forEachIndexed { i, c ->
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                            .border(if (color == i) 3.dp else 1.dp,
                                if (color == i) Color.White else Color.Transparent, CircleShape)
                            .clickable { color = i })
                    }
                }
                OutlinedTextField(note, { note = it.take(40) },
                    label = { Text("Catatan (akun buat apa)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Favorit", Modifier.weight(1f))
                    Switch(favorite, { favorite = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF03231C), checkedTrackColor = Teal, checkedBorderColor = Teal, uncheckedThumbColor = InkDim, uncheckedTrackColor = Navy, uncheckedBorderColor = Color(0xFF46639F)))
                }
            }
        },
        confirmButton = {
            TextButton({
                onSave(account.copy(note = note.trim(), color = color, favorite = favorite))
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun PinDialog(app: MainActivity, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
        onDismissRequest = onDismiss,
        title = { Text("PIN aplikasi") },
        text = {
            OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("PIN baru (4-8 angka)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        },
        confirmButton = {
            TextButton({ app.setPin(pin); onDismiss() }, enabled = pin.length >= 4) { Text("Simpan") }
        },
        dismissButton = {
            Row {
                if (app.hasPin) TextButton({ app.setPin(null); onDismiss() }) { Text("Matikan") }
                TextButton(onDismiss) { Text("Batal") }
            }
        },
    )
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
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
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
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
                            "dulu, lalu memasang satu ke akun ini. Atau ambil otomatis dari " +
                            "Webshare lewat kartu Kolam Proxy di layar utama."
                    },
                )
                Button(onAuto, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Otomatis dari kolam") }
                OutlinedButton(onManual, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Setting sendiri") }
                OutlinedButton(onNone, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Tanpa proxy") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

/** Minta daftar proxy saat kolam kosong; setelah tersimpan, akun baru langsung dipasangi satu. */
@Composable
private fun PastePoolDialog(app: MainActivity, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
        onDismissRequest = onDismiss,
        title = { Text("Kolam proxy kosong") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Tempel daftar proxy kamu (WaroengProxy/Webshare), satu per baris. " +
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
                    color = InkDim,
                )
            }
        },
        confirmButton = {
            TextButton(
                { if (app.savePoolFromText(text) > 0) onSaved() },
                enabled = text.isNotBlank(),
            ) { Text("Impor ke kolam") }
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
    var enabled by rememberSaveable(initial) { mutableStateOf(initial.enabled) }
    var host by rememberSaveable(initial) { mutableStateOf(initial.host) }
    var port by rememberSaveable(initial) { mutableStateOf(if (initial.port > 0) initial.port.toString() else "") }
    var username by rememberSaveable(initial) { mutableStateOf(initial.username) }
    var password by rememberSaveable(initial) { mutableStateOf(initial.password) }
    var poolText by remember(account.id) { mutableStateOf("") }
    val portNumber = port.toIntOrNull() ?: 0
    val valid = !enabled || (host.isNotBlank() && portNumber in 1..65535)
    AlertDialog(
            containerColor = NavyCardHi,
            titleContentColor = Ink,
            textContentColor = Ink,
        onDismissRequest = onDismiss,
        title = { Text("Proxy — ${account.name}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", Modifier.weight(1f))
                    Switch(enabled, { enabled = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF03231C), checkedTrackColor = Teal, checkedBorderColor = Teal, uncheckedThumbColor = InkDim, uncheckedTrackColor = Navy, uncheckedBorderColor = Color(0xFF46639F)))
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
                    color = InkDim,
                )
                HorizontalDivider()
                Text("Kolam proxy", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Isi kolam: ${app.pool.size} proxy. Ambil otomatis dari Webshare dan tes " +
                        "kecepatan ada di kartu Kolam Proxy layar utama. Impor daftar baru " +
                        "di sini menambah isi kolam, tidak menghapus yang lama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkDim,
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
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Impor ke kolam") }
                Button(
                    {
                        val assigned = app.assignPoolProxy(account.id)
                        if (assigned == null) {
                            app.notify("Kolam masih kosong — ambil dari Webshare lewat kartu Kolam Proxy, atau tempel daftar di atas.")
                        } else {
                            enabled = true
                            host = assigned.host
                            port = assigned.port.toString()
                            username = assigned.username
                            password = assigned.password
                        }
                    },
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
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

    LaunchedEffect(account.id) {
        if (app.pendingProxySetup == account.id) {
            app.clearPendingProxySetup()
            proxyTarget = account
        }
    }

    BackHandler { if (!sessions.goBack()) app.open(null) }

    Scaffold(
        containerColor = NavyDeep,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Navy, titleContentColor = Ink, navigationIconContentColor = Ink, actionIconContentColor = InkDim),
                navigationIcon = {
                    IconButton({ app.open(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Daftar akun") }
                },
                title = {
                    Row(
                        Modifier.clickable { switching = true }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(account.name, size = 36)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            account.name,
                            Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                        )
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
        ModalBottomSheet({ switching = false }, containerColor = NavyCard, contentColor = Ink) {
            LazyColumn(
                Modifier.navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Ganti klon akun",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                items(app.accounts.sortedByDescending { it.favorite }, key = { it.id }) { item ->
                    Card(
                        onClick = { switching = false; app.open(item.id) },
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = NavyCard.copy(alpha = 0.9f), contentColor = Ink),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (item.id == account.id) AccentGradient else Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f)),
                            ),
                        ),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(item.name, size = 44)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(item.name, fontWeight = FontWeight.Bold)
                                ProxyChip(app, item)
                            }
                            if (item.id == account.id) {
                                Surface(shape = RoundedCornerShape(50), color = Teal.copy(alpha = 0.2f), contentColor = Teal, border = androidx.compose.foundation.BorderStroke(1.dp, Teal.copy(alpha = 0.5f))) {
                                    Text(
                                        "Aktif",
                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        color = Teal,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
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
