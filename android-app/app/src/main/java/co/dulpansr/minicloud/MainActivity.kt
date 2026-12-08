package co.dulpansr.minicloud

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import android.view.WindowManager
import android.graphics.drawable.Drawable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.documentfile.provider.DocumentFile
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val DRIVE_URL = "https://drive.dulpansr.co/"
private const val WEBDAV_URL = "https://drive.dulpansr.co/dav/"
private const val LOCAL_WEBSITE_URL = "http://localhost:8080"
private const val LOCAL_WEBDAV_URL = "http://localhost:8080/dav/"
private const val ADMIN_VAULT_URL = "https://www.dulpansr.co/admin/master-api-env"
private const val CLOUDFLARE_DASHBOARD_URL = "https://one.dash.cloudflare.com/"
private const val VAULT_STATUS_URL =
    "https://api.dulpansr.co/v1/personal-clouds-sdcard-mini"
private const val MAX_BACKUP_BYTES = 16_384
private const val CHANGELOG_UPDATED_AT = "8 Desember 2026"

private data class ChangelogRelease(
    val version: String,
    val title: String,
    val date: String,
    val highlights: List<String>,
)

private val HISTORICAL_CHANGELOG = listOf(
    ChangelogRelease(
        version = "0.1.1",
        title = "Panduan penggunaan web",
        date = "4 Desember 2026",
        highlights = listOf(
            "Menambahkan halaman /docs dan tautan dokumentasi pada Web UI.",
            "Menambahkan tombol Explorer Docs dan panduan penggunaan publik.",
        ),
    ),
    ChangelogRelease(
        version = "0.1.0",
        title = "Rilis APK Android pertama",
        date = "4 Desember 2026",
        highlights = listOf(
            "Menerbitkan APK debug untuk pengujian awal Dulpansr Drive.",
            "Rilis ini merupakan build uji coba, bukan rilis Google Play Store.",
        ),
    ),
)

private enum class AppDestination {
    HOME,
    APPS,
    SETTINGS,
}

private enum class AppsPage {
    MENU,
    BROWSER,
    GUIDE,
    CHANGELOG,
    APK_EXTRACTOR,
    DATA_USAGE,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DulpansrDriveApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DulpansrDriveApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var themeMode by remember { mutableStateOf(AppConfig.themeMode(context)) }
    var appLanguage by remember {
        mutableStateOf(AppLanguage.fromCode(AppConfig.languageCode(context)))
    }
    var destination by remember { mutableStateOf(AppDestination.HOME) }
    var appsPage by remember { mutableStateOf(AppsPage.MENU) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var serverStatus by remember { mutableStateOf(ServiceStatus.status) }
    var tunnelStatus by remember { mutableStateOf(ServiceStatus.tunnelStatus) }
    var recentLogs by remember { mutableStateOf(ServiceStatus.recentLogs()) }
    var showExitConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            serverStatus = ServiceStatus.status
            tunnelStatus = ServiceStatus.tunnelStatus
            recentLogs = ServiceStatus.recentLogs()
            delay(250)
        }
    }

    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = Color(0xFF9BC5FF),
            secondary = Color(0xFF80D6C7),
            tertiary = Color(0xFFD0B7FF),
            background = Color(0xFF0D1522),
            surface = Color(0xFF152131),
            surfaceVariant = Color(0xFF283747),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF245A78),
            secondary = Color(0xFF237D76),
            tertiary = Color(0xFF62569A),
            background = Color(0xFFF4F7FB),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE6EDF4),
        )
    }
    val view = LocalView.current
    SideEffect {
        val window = (context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
            if (serverStatus.startsWith("Server aktif")) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(localizeUiText(message, appLanguage)) }
    }

    BackHandler {
        when {
            showExitConfirmation -> showExitConfirmation = false
            showLanguageSheet -> showLanguageSheet = false
            showThemeSheet -> showThemeSheet = false
            destination != AppDestination.HOME -> {
                destination = AppDestination.HOME
                appsPage = AppsPage.MENU
            }
            else -> showExitConfirmation = true
        }
    }

    MaterialTheme(colorScheme = colorScheme) {
        CompositionLocalProvider(LocalAppLanguage provides appLanguage) {
        Scaffold(
            topBar = {
                if (destination != AppDestination.APPS || appsPage != AppsPage.BROWSER) {
                    TopAppBar(
                        title = { Text("Dulpansr Drive") },
                        actions = {
                            IconButton(
                                onClick = { showLanguageSheet = true },
                                modifier = Modifier.semantics {
                                    contentDescription = localizeUiText("Pilih bahasa", appLanguage)
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(appLanguage.flag, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        appLanguage.code.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            IconButton(onClick = { showThemeSheet = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nav_theme),
                                    contentDescription = localizeUiText("Pilih tema", appLanguage),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (destination != AppDestination.APPS || appsPage == AppsPage.MENU) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = destination == AppDestination.HOME,
                            onClick = {
                                destination = AppDestination.HOME
                                appsPage = AppsPage.MENU
                            },
                            icon = {
                                Icon(
                                    painterResource(R.drawable.ic_nav_home),
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            label = { Text("Beranda", style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = true,
                        )
                        NavigationBarItem(
                            selected = destination == AppDestination.APPS,
                            onClick = {
                                destination = AppDestination.APPS
                                appsPage = AppsPage.MENU
                            },
                            icon = {
                                Icon(
                                    painterResource(R.drawable.ic_nav_apps),
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            label = { Text("Apps", style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = true,
                        )
                        NavigationBarItem(
                            selected = destination == AppDestination.SETTINGS,
                            onClick = {
                                destination = AppDestination.SETTINGS
                                appsPage = AppsPage.MENU
                            },
                            icon = {
                                Icon(
                                    painterResource(R.drawable.ic_nav_settings),
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            },
                            label = { Text("Pengaturan", style = MaterialTheme.typography.labelSmall) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            when (destination) {
                AppDestination.HOME -> HomeScreen(
                    serverStatus = serverStatus,
                    tunnelStatus = tunnelStatus,
                    recentLogs = recentLogs,
                    onShowMessage = ::showMessage,
                    modifier = Modifier.padding(innerPadding),
                )

                AppDestination.APPS -> AppsScreen(
                    page = appsPage,
                    onPageChange = { appsPage = it },
                    serverRunning = serverStatus.startsWith("Server aktif"),
                    onShowMessage = ::showMessage,
                    modifier = Modifier.padding(innerPadding),
                    onOpenSettings = { destination = AppDestination.SETTINGS },
                    onCopied = { label ->
                        showMessage("$label disalin ke clipboard.")
                    },
                    onOpenAdmin = {
                        openExternalUrl(context, ADMIN_VAULT_URL, ::showMessage)
                    },
                    onOpenStatus = {
                        openExternalUrl(context, VAULT_STATUS_URL, ::showMessage)
                    },
                    onOpenCloudflare = {
                        openExternalUrl(context, CLOUDFLARE_DASHBOARD_URL, ::showMessage)
                    },
                )

                AppDestination.SETTINGS -> SettingsScreen(
                    serverStatus = serverStatus,
                    onThemeRestored = { themeMode = it },
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }

        if (showThemeSheet) {
            ModalBottomSheet(
                onDismissRequest = { showThemeSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            ) {
                ThemeSheet(
                    selected = themeMode,
                    onSelect = { mode ->
                        themeMode = mode
                        AppConfig.saveThemeMode(context, mode)
                    },
                    onDismiss = { showThemeSheet = false },
                )
            }
        }
        if (showLanguageSheet) {
            ModalBottomSheet(
                onDismissRequest = { showLanguageSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            ) {
                LanguageSheet(
                    selected = appLanguage,
                    onSelect = { language ->
                        appLanguage = language
                        AppConfig.saveLanguageCode(context, language.code)
                        showLanguageSheet = false
                    },
                    onDismiss = { showLanguageSheet = false },
                )
            }
        }
        if (showExitConfirmation) {
            val serverWillStop = AppConfig.serverEnabled(context) ||
                serverStatus.startsWith("Server aktif") ||
                serverStatus == "Server sedang dimulai"
            AlertDialog(
                onDismissRequest = { showExitConfirmation = false },
                title = { Text("Keluar dari aplikasi?") },
                text = {
                    Text(
                        if (serverWillStop) {
                            "Anda akan keluar dari Dulpansr Drive. Server masih berjalan di latar belakang. " +
                                "Hentikan server sebelum keluar?"
                        } else {
                            "Anda akan keluar dari Dulpansr Drive."
                        },
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            try {
                                if (serverWillStop) {
                                    context.startService(
                                        Intent(context, CloudService::class.java)
                                            .setAction(CloudService.ACTION_STOP),
                                    )
                                }
                                showExitConfirmation = false
                                (context as? Activity)?.finish()
                            } catch (error: Exception) {
                                showMessage("Tidak dapat menghentikan server: ${error.message ?: "kesalahan tidak diketahui"}")
                            }
                        },
                    ) {
                        Text(if (serverWillStop) "Hentikan server & keluar" else "Keluar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirmation = false }) {
                        Text("Tetap di aplikasi")
                    }
                },
            )
        }
        }
    }
}

@Composable
private fun HomeScreen(
    serverStatus: String,
    tunnelStatus: String,
    recentLogs: String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDiagnostics by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_dulpansr_drive_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "SELAMAT DATANG",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        )
                        Text(
                            "Dulpansr Drive",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            "Belum dirilis di Play Store. Website dan koneksi perangkat tersedia saat server aktif; akses publik memerlukan Tunnel aktif.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            "Developer — Dulpan Adi Saragih",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.86f),
                        )
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Status koneksi", style = MaterialTheme.typography.titleMedium)
                StatusLine(
                    title = "Server lokal",
                    value = serverStatus,
                    connected = serverStatus.startsWith("Server aktif"),
                )
                StatusLine(
                    title = "Cloudflare Tunnel",
                    value = tunnelStatus,
                    connected = tunnelStatus.contains("terhubung", ignoreCase = true),
                )
                StatusLine(
                    title = "FTP lokal",
                    value = if (serverStatus.startsWith("Server aktif")) {
                        "FTP lokal aktif"
                    } else {
                        "FTP belum dijalankan"
                    },
                    connected = serverStatus.startsWith("Server aktif"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { showDiagnostics = !showDiagnostics }) {
                        Text(if (showDiagnostics) "Sembunyikan detail" else "Lihat detail koneksi & log")
                    }
                    if (showDiagnostics) {
                        val clipboard = LocalClipboardManager.current
                        Row {
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(recentLogs))
                                    onShowMessage("Log disalin ke clipboard.")
                                },
                            ) {
                                Text("Salin Log")
                            }
                            TextButton(onClick = { ServiceStatus.clearLogs() }) {
                                Text("Bersihkan")
                            }
                        }
                    }
                }
                if (showDiagnostics) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Text(
                                recentLogs.ifBlank { "Belum ada aktivitas atau keluaran dari server." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        var showAboutMore by remember { mutableStateOf(false) }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Apa itu Dulpansr Drive?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Dulpansr Drive membagikan penyimpanan internal atau kartu SD perangkat ini melalui Website, Windows Explorer, Android, dan iPhone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showAboutMore) {
                    Text(
                        "Privasi: File tetap tersimpan di perangkat. Akses jarak jauh memerlukan server dan Tunnel aktif. Lihat Panduan untuk konfigurasi Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { showAboutMore = !showAboutMore },
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    Text(if (showAboutMore) "Tutup" else "Baca selengkapnya")
                }
            }
        }
    }
}

@Composable
private fun StatusLine(title: String, value: String, connected: Boolean) {
    val statusText = when {
        connected -> "AKTIF"
        value.contains("gagal", ignoreCase = true) ||
            value.contains("berhenti", ignoreCase = true) ||
            value.contains("kode", ignoreCase = true) -> "PERIKSA"
        else -> "MENUNGGU"
    }
    val statusColor = if (connected) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = statusColor.copy(alpha = 0.14f),
        ) {
            Text(
                statusText,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
            )
        }
    }
}

@Composable
private fun AppsScreen(
    page: AppsPage,
    onPageChange: (AppsPage) -> Unit,
    serverRunning: Boolean,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    onCopied: (String) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenCloudflare: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var browserUrl by remember { mutableStateOf(DRIVE_URL) }
    fun openBrowser(url: String) {
        browserUrl = url
        onPageChange(AppsPage.BROWSER)
    }
    BackHandler(enabled = page != AppsPage.MENU) {
        onPageChange(AppsPage.MENU)
    }
    when (page) {
        AppsPage.MENU -> AppsMenuScreen(
            modifier = modifier,
            serverRunning = serverRunning,
            onOpenSettings = onOpenSettings,
            onOpenLocalWebsite = { openBrowser(LOCAL_WEBSITE_URL) },
            onOpenPublicWebsite = { openBrowser(DRIVE_URL) },
            onOpenLocalWebDav = { openBrowser(LOCAL_WEBDAV_URL) },
            onOpenPublicWebDav = { openBrowser(WEBDAV_URL) },
            onOpenLanTransfer = {
                if (serverRunning) openBrowser("$LOCAL_WEBSITE_URL/lan-transfer")
                else onShowMessage("Aktifkan server dari Beranda dahulu.")
            },
            onCopied = onCopied,
            onShareRelease = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Dulpansr Drive — penyimpanan pribadi Android: " +
                            "https://github.com/dulpansrgih/drive-dulpansr/releases/latest",
                    )
                }
                try {
                    context.startActivity(Intent.createChooser(share, "Bagikan tautan rilis"))
                } catch (_: ActivityNotFoundException) {
                    onShowMessage("Tidak ada aplikasi yang dapat membagikan tautan.")
                }
            },
            onShareApk = {
                scope.launch {
                    try {
                        shareApkPackage(
                            context = context,
                            sourcePath = context.applicationInfo.sourceDir,
                            targetName = "dulpansr.apk",
                            chooserTitle = "Bagikan APK Dulpansr Drive",
                        )
                    } catch (error: Exception) {
                        onShowMessage("Gagal membagikan APK: ${error.message ?: "kesalahan tidak diketahui"}")
                    }
                }
            },
            onGuide = { onPageChange(AppsPage.GUIDE) },
            onChangelog = { onPageChange(AppsPage.CHANGELOG) },
            onApkExtractor = { onPageChange(AppsPage.APK_EXTRACTOR) },
            onDataUsage = { onPageChange(AppsPage.DATA_USAGE) },
        )

        AppsPage.BROWSER -> InAppBrowserScreen(
            initialUrl = browserUrl,
            modifier = modifier.fillMaxSize(),
            onClose = { onPageChange(AppsPage.MENU) },
            onShowMessage = onShowMessage,
        )

        AppsPage.GUIDE -> GuideScreen(
            modifier = modifier.fillMaxSize(),
            onOpenAdmin = onOpenAdmin,
            onOpenStatus = onOpenStatus,
            onOpenCloudflare = onOpenCloudflare,
        )

        AppsPage.CHANGELOG -> ChangelogScreen(
            version = BuildConfig.VERSION_NAME,
            modifier = modifier,
        )

        AppsPage.APK_EXTRACTOR -> ApkExtractorScreen(
            modifier = modifier,
            onShowMessage = onShowMessage,
        )

        AppsPage.DATA_USAGE -> NetworkUsageScreen(
            modifier = modifier,
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun AppsMenuScreen(
    serverRunning: Boolean,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    onOpenLocalWebsite: () -> Unit,
    onOpenPublicWebsite: () -> Unit,
    onOpenLocalWebDav: () -> Unit,
    onOpenPublicWebDav: () -> Unit,
    onOpenLanTransfer: () -> Unit,
    onCopied: (String) -> Unit,
    onShareRelease: () -> Unit,
    onShareApk: () -> Unit,
    onGuide: () -> Unit,
    onChangelog: () -> Unit,
    onApkExtractor: () -> Unit,
    onDataUsage: () -> Unit,
) {
    val ftpIp = remember(serverRunning) { FtpServer.localIpAddress() }
    val context = LocalContext.current
    var storageCards by remember { mutableStateOf<List<StorageCardInfo>>(emptyList()) }
    LaunchedEffect(context) {
        while (true) {
            storageCards = withContext(Dispatchers.IO) { loadStorageCards(context) }
            delay(3_000L)
        }
    }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StorageShelf(
            cards = storageCards,
            onOpenSettings = onOpenSettings,
        )
        Text("Apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        PortAccessDropdown(
            serverRunning = serverRunning,
            ftpIp = ftpIp,
            onOpenLocalWebsite = onOpenLocalWebsite,
            onOpenPublicWebsite = onOpenPublicWebsite,
            onOpenLocalWebDav = onOpenLocalWebDav,
            onOpenPublicWebDav = onOpenPublicWebDav,
            onCopied = onCopied,
        )
        AppsMenuItem(
            icon = R.drawable.ic_nav_transfer,
            title = "Kirim File via QR",
            description = "Kirim atau terima file melalui Wi-Fi lokal.",
            onClick = onOpenLanTransfer,
        )
        AppsMenuItem(
            icon = R.drawable.ic_google_drive,
            title = "Google Drive",
            description = "Akses file di Google Drive.",
            onClick = {},
            enabled = false,
            badge = "SEGERA",
            iconTint = Color.Unspecified,
        )
        AppsMenuItem(
            icon = R.drawable.ic_apk_extractor,
            title = "APK Extractor",
            description = "Ekstrak APK dan simpan ikon aplikasi.",
            onClick = onApkExtractor,
        )
        Text(
            "Penggunaan",
            modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        AppsMenuItem(
            icon = R.drawable.ic_data_usage,
            title = "Penggunaan Data",
            description = "Wi-Fi dan jaringan seluler.",
            onClick = onDataUsage,
        )
        AppsMenuItem(
            icon = R.drawable.ic_nav_help,
            title = "Panduan",
            description = "Cara konfigurasi dan penggunaan.",
            onClick = onGuide,
        )
        AppsMenuItem(
            icon = R.drawable.ic_nav_changelog,
            title = "Changelog",
            description = "Riwayat rilis dan pembaruan.",
            onClick = onChangelog,
        )
        Spacer(Modifier.height(6.dp))
        ShareAppCard(onShareRelease = onShareRelease, onShareApk = onShareApk)
    }
}

private data class StorageCardInfo(
    val id: String,
    val label: String,
    val freeBytes: Long? = null,
    val totalBytes: Long? = null,
    val connected: Boolean = true,
    val readOnly: Boolean = false,
    val error: String? = null,
)

private fun loadStorageCards(context: Context): List<StorageCardInfo> {
    val selectedId = AppConfig.selectedVolumeId(context)
    val volumes = AppConfig.storageVolumes(context)
    if (AppConfig.isSafMode(context)) {
        val uri = AppConfig.storageUri(context)
            ?: return listOf(StorageCardInfo("saf", "Folder penyimpanan belum dipilih", connected = false))
        val folder = DocumentFile.fromTreeUri(context, uri)
        return try {
            val capacity = CloudStorage(context).capacity()
            listOf(
                StorageCardInfo(
                    id = "saf",
                    label = folder?.name?.ifBlank { "Folder penyimpanan SAF" } ?: "Folder penyimpanan SAF",
                    freeBytes = capacity?.first,
                    totalBytes = capacity?.second,
                    connected = folder?.exists() == true,
                    error = if (capacity == null) "Kapasitas tidak tersedia." else null,
                ),
            )
        } catch (error: SecurityException) {
            listOf(
                StorageCardInfo(
                    id = "saf",
                    label = folder?.name?.ifBlank { "Folder penyimpanan SAF" } ?: "Folder penyimpanan SAF",
                    connected = folder?.exists() == true,
                    error = "Izin folder tidak aktif: ${error.message ?: "akses ditolak."}",
                ),
            )
        } catch (error: IllegalStateException) {
            listOf(
                StorageCardInfo(
                    id = "saf",
                    label = folder?.name?.ifBlank { "Folder penyimpanan SAF" } ?: "Folder penyimpanan SAF",
                    connected = folder?.exists() == true,
                    error = "Kapasitas tidak dapat dibaca: ${error.message ?: "kesalahan penyimpanan."}",
                ),
            )
        } catch (error: IllegalArgumentException) {
            listOf(
                StorageCardInfo(
                    id = "saf",
                    label = folder?.name?.ifBlank { "Folder penyimpanan SAF" } ?: "Folder penyimpanan SAF",
                    connected = folder?.exists() == true,
                    error = "Lokasi penyimpanan tidak valid: ${error.message ?: "pilih ulang folder."}",
                ),
            )
        }
    }

    if (selectedId == AppConfig.ALL_VOLUMES_ID) {
        return if (volumes.isEmpty()) {
            listOf(StorageCardInfo("all", "Tidak ada memori terhubung", connected = false))
        } else {
            volumes.map(::storageCardInfo)
        }
    }
    if (selectedId.isNullOrBlank()) return emptyList()
    val selected = volumes.firstOrNull { it.id == selectedId }
        ?: return listOf(
            StorageCardInfo(
                id = selectedId,
                label = "Memori terpilih tidak terhubung",
                connected = false,
            ),
        )
    return listOf(storageCardInfo(selected))
}

private fun storageCardInfo(volume: AppConfig.StorageVolumeInfo): StorageCardInfo =
    try {
        val stats = StatFs(volume.directory.path)
        StorageCardInfo(
            id = volume.id,
            label = volume.label,
            freeBytes = stats.availableBytes,
            totalBytes = stats.totalBytes,
            readOnly = !volume.directory.canWrite(),
        )
    } catch (error: IllegalArgumentException) {
        StorageCardInfo(
            id = volume.id,
            label = volume.label,
            error = "Kapasitas tidak dapat dibaca: ${error.message ?: "media baru saja dilepas."}",
        )
    } catch (error: SecurityException) {
        StorageCardInfo(
            id = volume.id,
            label = volume.label,
            error = "Akses memori ditolak: ${error.message ?: "periksa izin penyimpanan."}",
        )
    }

@Composable
private fun StorageShelf(
    cards: List<StorageCardInfo>,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Penyimpanan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (cards.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSettings),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_storage),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pilih memori penyimpanan", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Atur lokasi penyimpanan dari Pengaturan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onOpenSettings) { Text("Atur") }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                cards.forEach { card ->
                    Card(
                        modifier = Modifier.width(236.dp).clickable(onClick = onOpenSettings),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_storage),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    card.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                Text(
                                    when {
                                        !card.connected -> "Tidak terhubung"
                                        card.readOnly -> "Terhubung · hanya-baca"
                                        else -> "Terhubung"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (card.connected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                val capacityText = when {
                                    card.error != null -> card.error
                                    card.freeBytes != null && card.totalBytes != null ->
                                        "${android.text.format.Formatter.formatShortFileSize(context, card.freeBytes)} " +
                                            "tersedia dari ${android.text.format.Formatter.formatShortFileSize(context, card.totalBytes)}"
                                    else -> "Kapasitas belum tersedia."
                                }
                                Text(
                                    capacityText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsMenuItem(
    icon: Int,
    title: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    badge: String? = null,
    iconTint: Color? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.11f else 0.06f),
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = iconTint ?: if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.padding(11.dp).size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold,
                )
            } else if (enabled) {
                Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PortAccessDropdown(
    serverRunning: Boolean,
    ftpIp: String?,
    onOpenLocalWebsite: () -> Unit,
    onOpenPublicWebsite: () -> Unit,
    onOpenLocalWebDav: () -> Unit,
    onOpenPublicWebDav: () -> Unit,
    onCopied: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_nav_website),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(11.dp).size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Port Akses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Akses lokal, publik, dan FTP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (serverRunning) "AKTIF" else "OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (serverRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    painterResource(R.drawable.ic_arrow_down),
                    contentDescription = localizeUiText(
                        if (expanded) "Tutup Port Akses" else "Buka Port Akses",
                        LocalAppLanguage.current,
                    ),
                    modifier = Modifier.size(19.dp).rotate(if (expanded) 180f else 0f),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (expanded) {
                HorizontalDivider()
                Column(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PortAccessGroup(
                        title = "LOKAL",
                        subtitle = "Perangkat ini",
                        icon = R.drawable.ic_storage,
                        tint = MaterialTheme.colorScheme.secondary,
                    ) {
                        AddressActionRow(
                            label = "Website",
                            value = LOCAL_WEBSITE_URL,
                            onCopy = {
                                clipboard.setText(AnnotatedString(LOCAL_WEBSITE_URL))
                                onCopied("Alamat Website lokal")
                            },
                            onOpen = onOpenLocalWebsite,
                        )
                        AddressActionRow(
                            label = "WebDAV",
                            value = LOCAL_WEBDAV_URL,
                            onCopy = {
                                clipboard.setText(AnnotatedString(LOCAL_WEBDAV_URL))
                                onCopied("Alamat WebDAV lokal")
                            },
                            onOpen = onOpenLocalWebDav,
                        )
                    }
                    PortAccessGroup(
                        title = "PUBLIK",
                        subtitle = "Melalui Tunnel",
                        icon = R.drawable.ic_external_link,
                        tint = MaterialTheme.colorScheme.tertiary,
                    ) {
                        AddressActionRow(
                            label = "Website",
                            value = DRIVE_URL,
                            onCopy = {
                                clipboard.setText(AnnotatedString(DRIVE_URL))
                                onCopied("Alamat Website publik")
                            },
                            onOpen = onOpenPublicWebsite,
                        )
                        AddressActionRow(
                            label = "WebDAV",
                            value = WEBDAV_URL,
                            onCopy = {
                                clipboard.setText(AnnotatedString(WEBDAV_URL))
                                onCopied("Alamat WebDAV publik")
                            },
                            onOpen = onOpenPublicWebDav,
                        )
                    }
                    PortAccessGroup(
                        title = "FTP LOKAL",
                        subtitle = "Port ${FtpServer.DEFAULT_PORT}",
                        icon = R.drawable.ic_nav_website,
                        tint = MaterialTheme.colorScheme.primary,
                    ) {
                        AddressActionRow(
                            label = "Alamat FTP",
                            value = if (serverRunning && ftpIp != null) ftpIp else "Jalankan server dahulu",
                            onCopy = if (serverRunning && ftpIp != null) {
                                {
                                    clipboard.setText(AnnotatedString(ftpIp))
                                    onCopied("IP FTP")
                                }
                            } else null,
                            onOpen = null,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortAccessGroup(
    title: String,
    subtitle: String,
    icon: Int,
    tint: Color,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = tint.copy(alpha = 0.14f),
                ) {
                    Icon(
                        painterResource(icon),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.padding(8.dp).size(18.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun ShareAppCard(
    onShareRelease: () -> Unit,
    onShareApk: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onShareRelease,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_external_link), contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Link rilis")
                }
                Button(
                    onClick = onShareApk,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_apk_extractor), contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("File APK")
                }
            }
        }
    }
}

private suspend fun shareApkPackage(
    context: Context,
    sourcePath: String,
    targetName: String,
    chooserTitle: String,
) {
    val sharedFile = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "apk-share")
        check(directory.isDirectory || directory.mkdirs()) {
            "Folder sementara untuk berbagi APK tidak dapat dibuat."
        }
        val file = File(directory, targetName)
        File(sourcePath).inputStream().use { input ->
            file.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        }
        file
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sharedFile)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.android.package-archive"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newUri(context.contentResolver, targetName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, chooserTitle))
}

@Composable
private fun AppsPageHeader(title: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChangelogScreen(
    version: String,
    modifier: Modifier = Modifier,
) {
    var expandedVersion by remember(version) { mutableStateOf(version) }
    val releases = listOf(
        ChangelogRelease(
            version = version,
            title = "Penyempurnaan aplikasi",
            date = "$CHANGELOG_UPDATED_AT · Dalam pengembangan",
            highlights = listOf(
                "Kirim dan terima file melalui QR di jaringan Wi-Fi lokal.",
                "Menambahkan ikon Web UI dan dukungan instalasi PWA.",
                "Mempercepat pemuatan ulang daftar WebDAV dengan cache singkat.",
                "Port Akses dan browser internal dibuat lebih ringkas.",
                "Menambahkan ringkasan penggunaan data Wi-Fi dan seluler.",
                "Merapikan pencarian APK dan status pemuatan aplikasi.",
                "Menyederhanakan Changelog dan nama file APK.",
            ),
        ),
    ) + HISTORICAL_CHANGELOG

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppsPageHeader("Changelog")
        Text(
            "Terakhir diperbarui $CHANGELOG_UPDATED_AT",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        releases.forEachIndexed { index, release ->
            ChangelogReleaseCard(
                release = release,
                isLatest = index == 0,
                expanded = expandedVersion == release.version,
                onToggle = {
                    expandedVersion = if (expandedVersion == release.version) "" else release.version
                },
            )
        }
    }
}

@Composable
private fun ChangelogReleaseCard(
    release: ChangelogRelease,
    isLatest: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLatest) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "v${release.version}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (isLatest) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ) {
                                Text(
                                    "DALAM PENGEMBANGAN",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(release.title, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        release.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_arrow_down),
                    contentDescription = localizeUiText(
                        if (expanded) "Tutup versi ${release.version}" else "Buka versi ${release.version}",
                        LocalAppLanguage.current,
                    ),
                    modifier = Modifier.size(20.dp).rotate(if (expanded) 180f else 0f),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (expanded) {
                HorizontalDivider()
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    release.highlights.forEach { highlight ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                "•",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(highlight, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private data class InstalledAppEntry(
    val label: String,
    val packageName: String,
    val sourcePath: String,
    val icon: Bitmap,
)

@Composable
private fun ApkExtractorScreen(
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var filter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var pendingApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        loadError = null
        try {
            apps = withContext(Dispatchers.IO) {
                val packageManager = context.packageManager
                val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.getInstalledApplications(
                        PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                }
                installed.asSequence()
                    .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                    .map { info ->
                        val icon = try {
                            packageManager.getApplicationIcon(info)
                        } catch (_: PackageManager.NameNotFoundException) {
                            packageManager.defaultActivityIcon
                        }
                        InstalledAppEntry(
                            label = packageManager.getApplicationLabel(info).toString().ifBlank { info.packageName },
                            packageName = info.packageName,
                            sourcePath = info.sourceDir,
                            icon = drawableToBitmap(icon),
                        )
                    }
                    .sortedBy { it.label.lowercase() }
                    .toList()
            }
        } catch (error: Exception) {
            loadError = error.message ?: "Daftar aplikasi tidak dapat dimuat."
        } finally {
            loading = false
        }
    }

    val extractApk = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive"),
    ) { uri ->
        val app = pendingApp
        if (uri != null && app != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = requireNotNull(context.contentResolver.openOutputStream(uri)) {
                            "File tujuan tidak dapat dibuka."
                        }
                        output.use { stream ->
                            File(app.sourcePath).inputStream().use { it.copyTo(stream, 64 * 1024) }
                        }
                    }
                    onShowMessage("APK utama ${app.label} berhasil diekspor.")
                } catch (error: Exception) {
                    onShowMessage("Gagal mengekspor APK: ${error.message ?: "kesalahan tidak diketahui"}")
                }
            }
        }
    }

    val saveIcon = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        val app = pendingApp
        if (uri != null && app != null) {
            try {
                val output = requireNotNull(context.contentResolver.openOutputStream(uri)) {
                    "File tujuan tidak dapat dibuka."
                }
                output.use {
                    check(app.icon.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                        "Ikon tidak dapat ditulis sebagai PNG."
                    }
                }
                onShowMessage("Ikon ${app.label} berhasil disimpan.")
            } catch (error: Exception) {
                onShowMessage("Gagal menyimpan ikon: ${error.message ?: "kesalahan tidak diketahui"}")
            }
        }
    }

    fun shareApk(app: InstalledAppEntry) {
        scope.launch {
            try {
                shareApkPackage(
                    context,
                    app.sourcePath,
                    "${app.packageName}.apk",
                    "Bagikan APK ${app.label}",
                )
            } catch (error: Exception) {
                onShowMessage("Gagal membagikan APK: ${error.message ?: "kesalahan tidak diketahui"}")
            }
        }
    }

    val visibleApps = apps.filter {
        val query = filter.trim()
        query.isEmpty() ||
            it.label.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppsPageHeader("APK Extractor")
        Text(
            "Temukan aplikasi terpasang, lalu ekspor APK utama, simpan ikon, atau bagikan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            label = { Text("Cari aplikasi") },
            leadingIcon = {
                Icon(
                    painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
            trailingIcon = {
                if (filter.isNotEmpty()) {
                    IconButton(onClick = { filter = "" }) {
                        Icon(
                            painterResource(R.drawable.ic_clear),
                            contentDescription = localizeUiText("Hapus pencarian", LocalAppLanguage.current),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!loading && loadError == null && apps.isNotEmpty()) {
            Text(
                if (filter.isBlank()) "${apps.size} aplikasi terpasang"
                else "${visibleApps.size} hasil dari ${apps.size} aplikasi",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            loading -> Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(38.dp),
                    strokeWidth = 3.dp,
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    "Sedang memuat aplikasi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            loadError != null -> Text("Gagal memuat aplikasi: $loadError", color = MaterialTheme.colorScheme.error)
            apps.isEmpty() -> Text("Tidak ada aplikasi pengguna yang ditemukan.")
            visibleApps.isEmpty() -> Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Aplikasi tidak ditemukan", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Coba nama aplikasi atau nama paket yang berbeda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                visibleApps.forEach { app ->
                    var menuExpanded by remember(app.packageName) { mutableStateOf(false) }
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                bitmap = app.icon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        painterResource(R.drawable.ic_more_vert),
                                        contentDescription = localizeUiText(
                                            "Aksi untuk ${app.label}",
                                            LocalAppLanguage.current,
                                        ),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Extract APK") },
                                        onClick = {
                                            menuExpanded = false
                                            pendingApp = app
                                            extractApk.launch("${app.packageName}.apk")
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("App info") },
                                        onClick = {
                                            menuExpanded = false
                                            try {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.parse("package:${app.packageName}"),
                                                    ),
                                                )
                                            } catch (error: ActivityNotFoundException) {
                                                onShowMessage("Info aplikasi tidak dapat dibuka: ${error.message}")
                                            }
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Save icon") },
                                        onClick = {
                                            menuExpanded = false
                                            pendingApp = app
                                            saveIcon.launch("${app.packageName}.png")
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share") },
                                        onClick = {
                                            menuExpanded = false
                                            shareApk(app)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.coerceIn(1, 512)
    val height = drawable.intrinsicHeight.coerceIn(1, 512)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
    }
}

@Composable
private fun AddressActionRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)?,
    onOpen: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f)
                .clickable(enabled = onOpen != null) { onOpen?.invoke() },
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (onOpen != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onCopy != null) {
            TextButton(
                onClick = onCopy,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
                Text("Salin", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (onOpen != null) {
            IconButton(onClick = onOpen, modifier = Modifier.size(40.dp)) {
                Icon(
                    painterResource(R.drawable.ic_nav_website),
                    contentDescription = localizeUiText(
                        "Buka $label di browser aplikasi",
                        LocalAppLanguage.current,
                    ),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    serverStatus: String,
    onThemeRestored: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var vaultUrl by remember { mutableStateOf(AppConfig.vaultUrl(context)) }
    var vaultKey by remember { mutableStateOf(AppConfig.vaultKey(context)) }
    var message by remember { mutableStateOf("") }
    var syncingVault by remember { mutableStateOf(false) }
    var showAccessSheet by remember { mutableStateOf(false) }
    var notificationPermissionDenied by remember { mutableStateOf(false) }
    var startAfterPermission by remember { mutableStateOf(false) }
    var launchPending by remember { mutableStateOf(false) }
    var startRequestedAt by remember { mutableStateOf(0L) }
    var notificationsAllowed by remember {
        mutableStateOf(AppConfig.notificationsAllowed(context))
    }
    var safFolderSelected by remember { mutableStateOf(AppConfig.isSafMode(context)) }
    var storageVolumes by remember { mutableStateOf(AppConfig.storageVolumes(context)) }
    var selectedVolumeId by remember {
        mutableStateOf(AppConfig.selectedVolumeId(context).orEmpty())
    }
    var showStopServerWarning by remember { mutableStateOf(false) }
    LaunchedEffect(showAccessSheet) {
        if (!showAccessSheet) return@LaunchedEffect
        while (true) {
            storageVolumes = withContext(Dispatchers.IO) { AppConfig.storageVolumes(context) }
            selectedVolumeId = AppConfig.selectedVolumeId(context).orEmpty()
            safFolderSelected = AppConfig.isSafMode(context)
            delay(2_000L)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            try {
                AppConfig.saveStorageUri(context, uri)
                safFolderSelected = true
                message = "Folder penyimpanan dipilih."
            } catch (error: SecurityException) {
                message = "Izin folder tidak dapat disimpan: ${error.message}"
            }
        }
    }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            try {
                val output = requireNotNull(context.contentResolver.openOutputStream(uri)) {
                    "File cadangan tidak dapat dibuka untuk ditulis."
                }
                output.use {
                    it.write(AppConfig.settingsBackup(context).toByteArray(Charsets.UTF_8))
                }
                message = "Cadangan pengaturan berhasil disimpan."
            } catch (error: Exception) {
                message = "Gagal menyimpan cadangan: ${error.message}"
            }
        }
    }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val backupText = readTextLimited(context, uri, MAX_BACKUP_BYTES)
                val folderNeedsSelection = AppConfig.restoreSettings(context, backupText)
                vaultUrl = AppConfig.vaultUrl(context)
                selectedVolumeId = AppConfig.selectedVolumeId(context).orEmpty()
                safFolderSelected = false
                onThemeRestored(AppConfig.themeMode(context))
                message = if (folderNeedsSelection) {
                    "Pengaturan pulih. Pilih ulang folder SAF dan masukkan kembali ENV_VAULT_KEY."
                } else {
                    "Pengaturan pulih. Periksa izin memori dan masukkan kembali ENV_VAULT_KEY."
                }
            } catch (error: Exception) {
                message = "Gagal memulihkan cadangan: ${error.message}"
            }
        }
    }
    fun startServer() {
        val storageIssue = AppConfig.storageSelectionIssue(context)
        if (storageIssue != null) {
            message = storageIssue
            showAccessSheet = true
            return
        }
        if (!AppConfig.notificationsAllowed(context)) {
            notificationsAllowed = false
            message = "Aktifkan notifikasi agar server berjalan dengan indikator latar belakang."
            showAccessSheet = true
            return
        }
        startRequestedAt = System.currentTimeMillis()
        launchPending = true
        val intent = Intent(context, CloudService::class.java)
            .setAction(CloudService.ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        message = "Server sedang dimulai."
    }

    LaunchedEffect(launchPending) {
        if (!launchPending) return@LaunchedEffect
        while (true) {
            val currentStatus = ServiceStatus.status
            val elapsed = System.currentTimeMillis() - startRequestedAt
            when {
                currentStatus == "Server aktif" -> {
                    delay((650L - elapsed).coerceAtLeast(0L))
                    launchPending = false
                    message = "Server sedang berjalan."
                    break
                }
                currentStatus.startsWith("Gagal memulai server") -> {
                    launchPending = false
                    message = currentStatus
                    break
                }
                elapsed >= 15_000L -> {
                    launchPending = false
                    message = "Server belum memberi status berjalan. Periksa status koneksi."
                    break
                }
                else -> delay(100L)
            }
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = AppConfig.notificationsAllowed(context)
        notificationPermissionDenied = !granted
        if (startAfterPermission) {
            startAfterPermission = false
            if (granted && notificationsAllowed) {
                startServer()
            } else {
                message = "Izin notifikasi diperlukan agar server dapat berjalan dengan indikator aktif."
            }
        } else {
            message = if (notificationsAllowed) {
                "Notifikasi Dulpansr Drive aktif."
            } else {
                "Aktifkan notifikasi aplikasi agar status server terlihat."
            }
        }
    }
    val notificationSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        notificationsAllowed = AppConfig.notificationsAllowed(context)
        if (notificationsAllowed) {
            notificationPermissionDenied = false
            if (startAfterPermission) {
                startAfterPermission = false
                startServer()
            }
        } else if (startAfterPermission) {
            startAfterPermission = false
            message = "Aktifkan notifikasi untuk menjalankan server dengan indikator latar belakang."
        }
    }
    val allFilesSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (AppConfig.hasAllFilesAccess()) {
            AppConfig.selectManagedStorage(context)
            selectedVolumeId = AppConfig.selectedVolumeId(context).orEmpty()
            safFolderSelected = false
            message = "Akses penyimpanan penuh aktif."
        } else {
            message = "Akses penuh belum diberikan; Anda masih dapat memilih folder lewat SAF."
        }
    }

    fun openNotificationSettings() {
        showAccessSheet = false
        if (Build.VERSION.SDK_INT >= 33 && !notificationsAllowed && !notificationPermissionDenied) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        try {
            notificationSettings.launch(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        } catch (error: ActivityNotFoundException) {
            message = "Pengaturan notifikasi tidak dapat dibuka: ${error.message}"
        }
    }

    fun openAllFilesAccess() {
        showAccessSheet = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                allFilesSettings.launch(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            } catch (error: ActivityNotFoundException) {
                message = "Pengaturan izin tidak dapat dibuka: ${error.message}"
            }
        } else {
            message = "Pilih folder tertentu untuk memberikan akses penyimpanan."
            folderPicker.launch(null)
        }
    }

    val serverIsStarting = launchPending || serverStatus == "Server sedang dimulai"
    val serverIsRunning = serverStatus == "Server aktif" && !launchPending
    var uptimeText by remember { mutableStateOf("") }
    LaunchedEffect(serverIsRunning) {
        if (!serverIsRunning) {
            uptimeText = ""
            return@LaunchedEffect
        }
        while (true) {
            val startedAt = ServiceStatus.startedAtMillis
            if (startedAt > 0L) {
                val totalSeconds = ((System.currentTimeMillis() - startedAt).coerceAtLeast(0L)) / 1000L
                val hours = totalSeconds / 3600L
                val minutes = (totalSeconds % 3600L) / 60L
                val seconds = totalSeconds % 60L
                uptimeText = "%02d:%02d:%02d".format(hours, minutes, seconds)
            }
            delay(1000L)
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Pengaturan", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (serverIsRunning) {
                            context.startService(
                                Intent(context, CloudService::class.java)
                                    .setAction(CloudService.ACTION_STOP),
                            )
                            message = "Server dihentikan; notifikasi akan dihapus."
                        } else {
                            AppConfig.save(context, vaultUrl, vaultKey)
                            val storageIssue = AppConfig.storageSelectionIssue(context)
                            if (storageIssue != null) {
                                message = storageIssue
                                showAccessSheet = true
                            } else if (!notificationsAllowed) {
                                startAfterPermission = true
                                if (Build.VERSION.SDK_INT < 33 || notificationPermissionDenied) {
                                    showAccessSheet = true
                                } else {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                startServer()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    enabled = !serverIsStarting,
                ) {
                    if (serverIsStarting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            painterResource(
                                if (serverIsRunning) R.drawable.ic_action_stop else R.drawable.ic_action_play,
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when {
                            serverIsStarting -> "Memulai..."
                            serverIsRunning -> "Stop"
                            else -> "Jalankan"
                        },
                    )
                }
                OutlinedButton(
                    onClick = { showAccessSheet = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_permissions),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Izin & Notif.")
                }
            }
            Text(
                when {
                    serverIsStarting -> "Server sedang dimulai"
                    serverIsRunning -> if (uptimeText.isNotEmpty()) {
                        "Server sedang berjalan ($uptimeText)"
                    } else {
                        "Server sedang berjalan"
                    }
                    serverStatus.startsWith("Gagal memulai server") -> serverStatus
                    else -> "Server berhenti"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (serverIsRunning) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(start = 4.dp),
            )

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_vault),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Environment Vault", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Atur URL consumer dan key untuk sinkronisasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = vaultUrl,
                        onValueChange = { vaultUrl = it },
                        label = { Text("ENV_VAULT_URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = vaultKey,
                        onValueChange = { vaultKey = it },
                        label = { Text("ENV_VAULT_KEY") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    Button(
                        onClick = {
                            if (syncingVault) return@Button
                            AppConfig.save(context, vaultUrl, vaultKey)
                            syncingVault = true
                            scope.launch {
                                message = withContext(Dispatchers.IO) {
                                    runCatching {
                                        EnvVault.shared(context).sync()
                                        if (ServiceStatus.status.startsWith("Server aktif")) {
                                            context.startService(
                                                Intent(context, CloudService::class.java)
                                                    .setAction(CloudService.ACTION_RESTART_TUNNEL),
                                            )
                                        }
                                        "Pengaturan disimpan & Environment berhasil disinkronkan."
                                    }.getOrElse {
                                        "Pengaturan disimpan, namun sync gagal: ${it.message}"
                                    }
                                }
                                syncingVault = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !syncingVault,
                    ) {
                        if (syncingVault) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                painterResource(R.drawable.ic_action_sync),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(if (syncingVault) "Menyimpan & Sinkronisasi..." else "Simpan & Sync Env")
                    }
                }
            }

            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Cadangan & Pemulihan", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Ekspor pengaturan ke file agar bisa dipulihkan setelah instal ulang. ENV_VAULT_KEY dan data file tidak disertakan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                exportBackup.launch("Dulpansr-Drive-settings.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_action_save),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Ekspor")
                        }
                        OutlinedButton(
                            onClick = {
                                importBackup.launch(arrayOf("application/json", "text/*"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_action_restore),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Pulihkan")
                        }
                    }
                    Text(
                        "Cache upload sementara berada di folder privat aplikasi dan akan terhapus saat aplikasi di-uninstall. Simpan file cadangan di SD card atau lokasi lain yang tidak ikut dihapus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
        }
        if (showAccessSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAccessSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            ) {
                AccessSheetContent(
                    notificationsAllowed = notificationsAllowed,
                    serverActive = serverIsRunning || serverIsStarting,
                    storageVolumes = storageVolumes,
                    selectedVolumeId = selectedVolumeId,
                    hasAllFilesAccess = AppConfig.hasAllFilesAccess(),
                    safFolderSelected = safFolderSelected,
                    onRequireStopServer = { showStopServerWarning = true },
                    onSelectAll = {
                        selectedVolumeId = AppConfig.ALL_VOLUMES_ID
                        AppConfig.saveStorageVolumeId(context, AppConfig.ALL_VOLUMES_ID)
                        safFolderSelected = false
                        message = "Semua memori yang terpasang dipilih."
                    },
                    onVolumeSelected = { volume ->
                        selectedVolumeId = volume.id
                        AppConfig.saveStorageVolumeId(context, volume.id)
                        safFolderSelected = false
                        message = "Memori ${volume.label} dipilih."
                    },
                    onAllFiles = ::openAllFilesAccess,
                    onSaf = {
                        showAccessSheet = false
                        folderPicker.launch(null)
                    },
                    onNotifications = ::openNotificationSettings,
                )
            }
        }
        if (showStopServerWarning) {
            AlertDialog(
                onDismissRequest = { showStopServerWarning = false },
                title = { Text("Server Masih Berjalan") },
                text = {
                    Text("Hentikan server terlebih dahulu sebelum mengubah lokasi memori penyimpanan agar akses file tidak terputus.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            context.startService(
                                Intent(context, CloudService::class.java)
                                    .setAction(CloudService.ACTION_STOP),
                            )
                            launchPending = false
                            showStopServerWarning = false
                            message = "Server dihentikan. Silakan pilih memori penyimpanan."
                        },
                    ) {
                        Text("Hentikan Server")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showStopServerWarning = false }) {
                        Text("Tutup")
                    }
                },
            )
        }
    }
}

@Composable
private fun AccessSheetContent(
    notificationsAllowed: Boolean,
    serverActive: Boolean,
    storageVolumes: List<AppConfig.StorageVolumeInfo>,
    selectedVolumeId: String,
    hasAllFilesAccess: Boolean,
    safFolderSelected: Boolean,
    onRequireStopServer: () -> Unit,
    onSelectAll: () -> Unit,
    onVolumeSelected: (AppConfig.StorageVolumeInfo) -> Unit,
    onAllFiles: () -> Unit,
    onSaf: () -> Unit,
    onNotifications: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Izin & Notifikasi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Pastikan izin dan lokasi file siap sebelum menjalankan server.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AccessOption(
            icon = R.drawable.ic_notifications,
            title = "Notifikasi",
            description = if (notificationsAllowed) {
                "Aktif — indikator server dapat ditampilkan."
            } else {
                "Belum aktif — diperlukan untuk menjalankan server di latar belakang."
            },
            onClick = onNotifications,
        )
        AccessOption(
            icon = R.drawable.ic_permissions,
            title = "Izinkan akses",
            description = if (hasAllFilesAccess) {
                "Akses penyimpanan penuh sudah diizinkan."
            } else {
                "Izinkan Dulpansr Drive membaca memori perangkat."
            },
            onClick = onAllFiles,
        )
        Text(
            "Pilih lokasi penyimpanan yang akan dibagikan oleh server:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StoragePickerOption(
            serverActive = serverActive,
            storageVolumes = storageVolumes,
            selectedVolumeId = selectedVolumeId,
            safFolderSelected = safFolderSelected,
            onRequireStopServer = onRequireStopServer,
            onSelectAll = onSelectAll,
            onSelectVolume = onVolumeSelected,
            onSelectSaf = onSaf,
            modifier = Modifier.fillMaxWidth(),
        )
        if (serverActive) {
            Text(
                "Server sedang berjalan — hentikan server terlebih dahulu untuk mengganti memori.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun StoragePickerOption(
    serverActive: Boolean,
    storageVolumes: List<AppConfig.StorageVolumeInfo>,
    selectedVolumeId: String,
    safFolderSelected: Boolean,
    onRequireStopServer: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectVolume: (AppConfig.StorageVolumeInfo) -> Unit,
    onSelectSaf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val internalVolume = storageVolumes.firstOrNull { it.id == "primary" }
    val externalVolumes = storageVolumes.filterNot { it.id == "primary" }
    val selectedLabel = when {
        safFolderSelected -> "Pilihan folder SAF (aktif)"
        selectedVolumeId == AppConfig.ALL_VOLUMES_ID -> "Semua memori terpasang"
        selectedVolumeId == "primary" && internalVolume != null -> "Memori Perangkat (${internalVolume.label})"
        selectedVolumeId.isNotBlank() ->
            storageVolumes.firstOrNull { it.id == selectedVolumeId }?.label ?: "Memori tidak tersedia"
        else -> "Pilih lokasi memori"
    }
    Box(modifier = modifier) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(62.dp)
                .clickable {
                    if (serverActive) onRequireStopServer()
                    else expanded = true
                },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_storage),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Memori Penyimpanan", style = MaterialTheme.typography.labelLarge)
                    Text(
                        selectedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_arrow_down),
                    contentDescription = localizeUiText("Pilih memori", LocalAppLanguage.current),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Semua memori terpasang (${storageVolumes.size})") },
                enabled = storageVolumes.isNotEmpty(),
                onClick = {
                    onSelectAll()
                    expanded = false
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        if (internalVolume != null) "Memori Perangkat"
                        else "Memori Perangkat (tidak tersedia)",
                    )
                },
                enabled = internalVolume != null,
                onClick = {
                    internalVolume?.let(onSelectVolume)
                    expanded = false
                },
            )
            externalVolumes.forEach { volume ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (volume.directory.canWrite()) volume.label
                            else "${volume.label} (hanya-baca)",
                        )
                    },
                    enabled = volume.directory.canWrite(),
                    onClick = {
                        onSelectVolume(volume)
                        expanded = false
                    },
                )
            }
            if (externalVolumes.isEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                                "Pilih USB/SD melalui SAF"
                            } else {
                                "SD/USB belum terpasang"
                            },
                        )
                    },
                    enabled = false,
                    onClick = {},
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Pilih folder lain (SAF)") },
                onClick = {
                    expanded = false
                    onSelectSaf()
                },
            )
        }
    }
}

@Composable
private fun AccessOption(
    icon: Int,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GuideScreen(
    modifier: Modifier = Modifier,
    onOpenAdmin: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenCloudflare: () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Panduan Dulpansr Drive",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Ikuti urutan langkah berikut agar server lokal, Tunnel, WebDAV, dan FTP berjalan lancar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GuideStep(
                number = "1",
                title = "Buat consumer di Admin Vault",
                body = "Masuk ke dulpansr.co → Admin → Admin Vault, buka project personal-clouds-sdcard-mini, lalu salin ENV_VAULT_URL dan ENV_VAULT_KEY.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenAdmin,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Admin Vault")
                    }
                    OutlinedButton(
                        onClick = onOpenStatus,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Status JSON")
                    }
                }
            }
            GuideStep(
                number = "2",
                title = "Simpan & sinkronkan Vault",
                body = "Buka Pengaturan, isi ENV_VAULT_URL dan ENV_VAULT_KEY, lalu tekan Simpan & Sync Env. Pastikan Status JSON bernilai active dan confirmed.",
            )
            GuideStep(
                number = "3",
                title = "Pasang token & rute Cloudflare Tunnel",
                body = "Simpan token tunnel dengan nama CLOUDFLARE_TUNNEL_TOKEN di Vault, lalu arahkan Public Hostname drive.dulpansr.co ke http://127.0.0.1:8080.",
            ) {
                OutlinedButton(
                    onClick = onOpenCloudflare,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Buka Cloudflare Zero Trust")
                }
            }
            GuideStep(
                number = "4",
                title = "Atur izin & jalankan server",
                body = "Buka Pengaturan → Izin & Notif. Aktifkan Notifikasi, beri akses penyimpanan, lalu pilih memori internal, SD/USB yang terpasang (Android 11+), semua memori, atau folder SAF sebelum menekan Jalankan.",
            )
            GuideStep(
                number = "5",
                title = "Hubungkan dari perangkat lain",
                body = "• Browser: https://drive.dulpansr.co/\n• Windows / Owlfiles (WebDAV): https://drive.dulpansr.co/dav/\n• Samsung My Files (LAN): FTP ke IP HP port 2121 (Keamanan: Tidak ada, Sandi: PASSWORD#PIN).",
            )
            GuideStep(
                number = "!",
                title = "Jika koneksi bermasalah",
                body = "Error 1033 berarti konektor Tunnel belum terhubung. Cek Beranda → Lihat detail koneksi untuk melihat log terakhir.",
            )
        }
    }
}

@Composable
private fun GuideStep(
    number: String,
    title: String,
    body: String,
    actions: (@Composable () -> Unit)? = null,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    number,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                actions?.invoke()
            }
        }
    }
}

@Composable
private fun ThemeSheet(
    selected: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Tampilan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Pilih tema yang nyaman untuk Dulpansr Drive.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ) {
            Column {
                ThemeOption("Sistem", selected == AppThemeMode.SYSTEM) {
                    onSelect(AppThemeMode.SYSTEM)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ThemeOption("Terang", selected == AppThemeMode.LIGHT) {
                    onSelect(AppThemeMode.LIGHT)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ThemeOption("Gelap", selected == AppThemeMode.DARK) {
                    onSelect(AppThemeMode.DARK)
                }
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Text("Selesai")
        }
    }
}

@Composable
private fun LanguageSheet(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Bahasa aplikasi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Pilih bahasa untuk seluruh aplikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ) {
            Column {
                AppLanguage.entries.forEachIndexed { index, language ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onSelect(language) }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(language.flag, style = MaterialTheme.typography.titleLarge)
                        Text(
                            language.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        RadioButton(
                            selected = selected == language,
                            onClick = { onSelect(language) },
                        )
                    }
                    if (index < AppLanguage.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Text("Selesai")
        }
    }
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onError: (String) -> Unit,
) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (error: ActivityNotFoundException) {
        onError("Browser tidak tersedia: ${error.message}")
    }
}

private fun readTextLimited(context: Context, uri: Uri, maxBytes: Int): String {
    val input = requireNotNull(context.contentResolver.openInputStream(uri)) {
        "File cadangan tidak dapat dibuka."
    }
    val output = ByteArrayOutputStream()
    input.use { stream ->
        val buffer = ByteArray(4096)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(output.size() + count <= maxBytes) {
                "File cadangan melebihi batas ukuran."
            }
            output.write(buffer, 0, count)
        }
    }
    return output.toString(Charsets.UTF_8.name())
}
