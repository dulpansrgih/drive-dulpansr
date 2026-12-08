package co.dulpansr.minicloud

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

private enum class UsagePeriod(val label: String) {
    TODAY("Hari ini"),
    LAST_SEVEN_DAYS("7 hari"),
    THIS_MONTH("Bulan ini"),
}

private data class NetworkBytes(
    val received: Long,
    val sent: Long,
)

private data class NetworkUsageReport(
    val wifi: NetworkBytes,
    val mobile: NetworkBytes,
    val period: UsagePeriod,
    val collectedAt: Long,
) {
    val received: Long get() = wifi.received + mobile.received
    val sent: Long get() = wifi.sent + mobile.sent
}

@Composable
internal fun NetworkUsageScreen(
    modifier: Modifier = Modifier,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf(UsagePeriod.TODAY) }
    var refreshRequest by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<NetworkUsageReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var usageAccessMayHelp by remember { mutableStateOf(false) }

    val usageAccessSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshRequest++
    }

    LaunchedEffect(period, refreshRequest) {
        loading = true
        report = null
        errorMessage = null
        usageAccessMayHelp = false
        try {
            report = withContext(Dispatchers.IO) {
                queryNetworkUsage(context, period)
            }
        } catch (error: SecurityException) {
            errorMessage = "Android menolak akses ke statistik jaringan: " +
                (error.message ?: "izin tidak tersedia.")
            usageAccessMayHelp = true
        } catch (error: Exception) {
            errorMessage = "Statistik jaringan tidak dapat dimuat: " +
                (error.message ?: "kesalahan tidak diketahui.")
        } finally {
            loading = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Penggunaan Data", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Ringkasan pemakaian jaringan aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = { refreshRequest++ },
                enabled = !loading,
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_action_sync),
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text("Perbarui")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UsagePeriod.values().forEach { option ->
                FilterChip(
                    selected = period == option,
                    onClick = { period = option },
                    label = { Text(option.label) },
                )
            }
        }

        if (loading && report == null) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        errorMessage?.let { error ->
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    if (usageAccessMayHelp) {
                        Text(
                            "Statistik untuk UID aplikasi biasanya tersedia tanpa akses tambahan. " +
                                "Jika perangkat membatasi akses ini, aktifkan Usage Access lalu perbarui.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                try {
                                    usageAccessSettings.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                } catch (exception: Exception) {
                                    onShowMessage(
                                        "Pengaturan Usage Access tidak dapat dibuka: " +
                                            (exception.message ?: "kesalahan tidak diketahui"),
                                    )
                                }
                            },
                        ) {
                            Text("Buka Usage Access")
                        }
                    }
                }
            }
        }

        report?.let { current ->
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Total ${current.period.label.lowercase()}", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        UsageValue(
                            label = "Diterima / unduh",
                            value = current.received,
                            modifier = Modifier.weight(1f),
                        )
                        UsageValue(
                            label = "Dikirim / unggah",
                            value = current.sent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        "Termasuk aktivitas aplikasi di latar depan dan latar belakang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            NetworkTypeCard(
                title = "Wi-Fi",
                icon = R.drawable.ic_nav_website,
                usage = current.wifi,
            )
            NetworkTypeCard(
                title = "Jaringan seluler",
                icon = R.drawable.ic_data_usage,
                usage = current.mobile,
            )
        }

        Text(
            "Data mengikuti statistik jaringan Android per UID aplikasi, termasuk WebView, transfer file, server, Tunnel, dan proses latar belakang. " +
                "Pembaruan dapat tertunda dan nilainya tidak selalu sama persis dengan hitungan kuota operator.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UsageValue(
    label: String,
    value: Long,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            android.text.format.Formatter.formatShortFileSize(LocalContext.current, value),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun NetworkTypeCard(
    title: String,
    icon: Int,
    usage: NetworkBytes,
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp),
                )
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UsageValue("Diterima", usage.received, Modifier.weight(1f))
                UsageValue("Dikirim", usage.sent, Modifier.weight(1f))
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun queryNetworkUsage(
    context: Context,
    period: UsagePeriod,
): NetworkUsageReport {
    val manager = requireNotNull(context.getSystemService(NetworkStatsManager::class.java)) {
        "NetworkStatsManager tidak tersedia pada perangkat ini."
    }
    val (startTime, endTime) = periodRange(period)
    return NetworkUsageReport(
        wifi = queryUidUsage(
            manager,
            ConnectivityManager.TYPE_WIFI,
            startTime,
            endTime,
        ),
        mobile = queryUidUsage(
            manager,
            ConnectivityManager.TYPE_MOBILE,
            startTime,
            endTime,
        ),
        period = period,
        collectedAt = System.currentTimeMillis(),
    )
}

@Suppress("DEPRECATION")
private fun queryUidUsage(
    manager: NetworkStatsManager,
    networkType: Int,
    startTime: Long,
    endTime: Long,
): NetworkBytes {
    val stats = manager.queryDetailsForUid(
        networkType,
        null,
        startTime,
        endTime,
        Process.myUid(),
    )
    var received = 0L
    var sent = 0L
    try {
        val bucket = NetworkStats.Bucket()
        while (stats.hasNextBucket()) {
            if (stats.getNextBucket(bucket)) {
                received += bucket.rxBytes
                sent += bucket.txBytes
            }
        }
    } finally {
        stats.close()
    }
    return NetworkBytes(received, sent)
}

private fun periodRange(period: UsagePeriod): Pair<Long, Long> {
    val endTime = System.currentTimeMillis()
    val calendar = Calendar.getInstance().apply {
        timeInMillis = endTime
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        when (period) {
            UsagePeriod.TODAY -> Unit
            UsagePeriod.LAST_SEVEN_DAYS -> add(Calendar.DAY_OF_YEAR, -6)
            UsagePeriod.THIS_MONTH -> set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    return calendar.timeInMillis to endTime
}
