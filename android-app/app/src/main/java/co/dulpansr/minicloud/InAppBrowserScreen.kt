package co.dulpansr.minicloud

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.HttpAuthHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.URLUtil
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
internal fun InAppBrowserScreen(
    initialUrl: String,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    var address by remember(initialUrl) { mutableStateOf(initialUrl) }
    var progress by remember { mutableStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var fileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var fileChooserAllowsMultiple by remember { mutableStateOf(false) }
    var pendingAuthHandler by remember { mutableStateOf<HttpAuthHandler?>(null) }
    var authHost by remember { mutableStateOf("") }
    var authRealm by remember { mutableStateOf("") }
    var authUsername by remember { mutableStateOf("") }
    var authPassword by remember { mutableStateOf("") }
    var showHttpAuthDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { selected ->
        fileChooserCallback?.onReceiveValue(
            if (fileChooserAllowsMultiple) selected.toTypedArray()
            else selected.take(1).toTypedArray(),
        )
        fileChooserCallback = null
    }

    fun navigateToAddress() {
        val normalized = normalizeBrowserAddress(address)
        if (normalized == null) {
            pageError = "Masukkan alamat HTTP atau HTTPS yang valid."
            return
        }
        address = normalized
        pageError = null
        webViewState.value?.loadUrl(normalized)
    }

    BackHandler {
        val browser = webViewState.value
        if (browser?.canGoBack() == true) {
            browser.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            fileChooserCallback?.onReceiveValue(null)
            pendingAuthHandler?.cancel()
            webViewState.value?.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                destroy()
            }
            webViewState.value = null
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                modifier = Modifier.size(40.dp),
                onClick = {
                    val browser = webViewState.value
                    if (browser?.canGoBack() == true) browser.goBack() else onClose()
                },
            ) {
                Icon(
                    painterResource(R.drawable.ic_arrow_back),
                    contentDescription = localizeUiText("Kembali", LocalAppLanguage.current),
                    modifier = Modifier.size(21.dp),
                )
            }
            Surface(
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 11.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_nav_website),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    BasicTextField(
                        value = address,
                        onValueChange = {
                            address = it
                            pageError = null
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { navigateToAddress() }),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (address.isBlank()) {
                                    Text(
                                        "Alamat situs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    IconButton(onClick = { navigateToAddress() }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            painterResource(R.drawable.ic_external_link),
                            contentDescription = localizeUiText("Buka alamat", LocalAppLanguage.current),
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            IconButton(
                onClick = { webViewState.value?.reload() },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_action_sync),
                    contentDescription = localizeUiText("Muat ulang", LocalAppLanguage.current),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val scheme = request.url.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") return false
                                onShowMessage("Tautan jenis ini tidak didukung di browser aplikasi.")
                                return true
                            }

                            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                                progress = 0
                                pageError = null
                                if (!url.isNullOrBlank()) address = url
                                canGoBack = view.canGoBack()
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                progress = 100
                                if (!url.isNullOrBlank()) address = url
                                canGoBack = view.canGoBack()
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: android.webkit.WebResourceError,
                            ) {
                                if (request.isForMainFrame) {
                                    pageError = error.description?.toString()
                                        ?: "Halaman tidak dapat dimuat."
                                    progress = 0
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView,
                                handler: android.webkit.SslErrorHandler,
                                error: android.net.http.SslError,
                            ) {
                                handler.cancel()
                                pageError = "Sertifikat HTTPS tidak valid. Koneksi dibatalkan."
                                progress = 0
                            }

                            override fun onReceivedHttpAuthRequest(
                                view: WebView,
                                handler: HttpAuthHandler,
                                host: String,
                                realm: String,
                            ) {
                                pendingAuthHandler?.cancel()
                                pendingAuthHandler = handler
                                authHost = host
                                authRealm = realm
                                showHttpAuthDialog = true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) {
                                progress = newProgress
                            }

                            override fun onShowFileChooser(
                                webView: WebView,
                                filePathCallback: ValueCallback<Array<Uri>>,
                                fileChooserParams: FileChooserParams,
                            ): Boolean {
                                fileChooserCallback?.onReceiveValue(null)
                                fileChooserCallback = filePathCallback
                                fileChooserAllowsMultiple = fileChooserParams.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                                val mimeTypes = fileChooserParams.acceptTypes
                                    .flatMap { it.split(',') }
                                    .map(String::trim)
                                    .filter { it.contains('/') }
                                    .ifEmpty { listOf("*/*") }
                                filePicker.launch(mimeTypes.toTypedArray())
                                return true
                            }
                        }

                        setDownloadListener(
                            DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                enqueueBrowserDownload(
                                    context = context,
                                    url = url,
                                    userAgent = userAgent,
                                    contentDisposition = contentDisposition,
                                    mimeType = mimeType,
                                    onShowMessage = onShowMessage,
                                )
                            },
                        )
                        webViewState.value = this
                        loadUrl(initialUrl)
                    }
                },
            )
            if (pageError != null) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            "Halaman tidak tersedia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            pageError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(16.dp))
                        Button(
                            onClick = {
                                pageError = null
                                webViewState.value?.reload()
                            },
                        ) {
                            Text("Coba lagi")
                        }
                    }
                }
            } else if (progress == 0) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
    if (showHttpAuthDialog) {
        AlertDialog(
            onDismissRequest = {
                pendingAuthHandler?.cancel()
                pendingAuthHandler = null
                showHttpAuthDialog = false
                authPassword = ""
            },
            title = { Text("Login WebDAV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "$authHost meminta autentikasi${authRealm.takeIf(String::isNotBlank)?.let { " ($it)" }.orEmpty()}.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = authUsername,
                        onValueChange = { authUsername = it },
                        label = { Text("Username") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = authPassword,
                        onValueChange = { authPassword = it },
                        label = { Text("Password WebDAV") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                    )
                    Text(
                        "Gunakan format PASSWORD#PIN. Username boleh diisi nama apa pun.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingAuthHandler?.proceed(authUsername, authPassword)
                        pendingAuthHandler = null
                        showHttpAuthDialog = false
                        authPassword = ""
                    },
                ) {
                    Text("Masuk")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingAuthHandler?.cancel()
                        pendingAuthHandler = null
                        showHttpAuthDialog = false
                        authPassword = ""
                    },
                ) {
                    Text("Batal")
                }
            },
        )
    }
}

private fun normalizeBrowserAddress(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val address = if (
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
    val uri = Uri.parse(address)
    return address.takeIf {
        (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
            !uri.host.isNullOrBlank()
    }
}

private fun enqueueBrowserDownload(
    context: Context,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    onShowMessage: (String) -> Unit,
) {
    val uri = Uri.parse(url)
    if (uri.scheme != "http" && uri.scheme != "https") {
        onShowMessage("Format unduhan ini tidak didukung.")
        return
    }
    try {
        val filename = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(180)
            .ifBlank { "unduhan" }
        val request = DownloadManager.Request(uri)
            .setTitle(filename)
            .setMimeType(mimeType)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, filename)
        userAgent?.takeIf(String::isNotBlank)?.let {
            request.addRequestHeader("User-Agent", it)
        }
        CookieManager.getInstance().getCookie(url)?.let {
            request.addRequestHeader("Cookie", it)
        }
        val manager = requireNotNull(context.getSystemService(DownloadManager::class.java)) {
            "Layanan unduhan Android tidak tersedia."
        }
        manager.enqueue(request)
        onShowMessage("Unduhan dimulai. Progres dapat dilihat di notifikasi Android.")
    } catch (error: Exception) {
        onShowMessage("Unduhan tidak dapat dimulai: ${error.message ?: "kesalahan tidak diketahui"}")
    }
}
