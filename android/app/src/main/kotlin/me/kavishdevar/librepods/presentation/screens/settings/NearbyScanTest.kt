package me.kavishdevar.librepods.presentation.screens.settings

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import me.kavishdevar.librepods.LibrePodsApplication
import me.kavishdevar.librepods.core.bluetooth.ble.ScanSample
import me.kavishdevar.librepods.presentation.components.primitives.StyledButton

private const val TEST_MS = 30_000L

@Composable
internal fun NearbyScanTest() {
    val app = LocalContext.current.applicationContext as? LibrePodsApplication ?: return
    var running by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { running = false }
    // Leaving the screen or pressing Stop cancels this effect and unregisters the callback.
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        try {
            runScanTest(app) { report = it }
        } finally {
            running = false
        }
    }

    StyledButton(onClick = { running = !running }, modifier = Modifier.fillMaxWidth()) {
        Text(if (running) "Stop scan test" else "Run 30-second scan test")
    }
    Text(
        report.ifEmpty { "Open the case near your phone during the test. Keep this screen open. Only counts are kept." },
        style = MaterialTheme.typography.bodyMedium
    )
}

private suspend fun runScanTest(app: LibrePodsApplication, display: (String) -> Unit) {
    if (app.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED ||
        app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
    ) return display("Allow Nearby devices in Android settings and try again.")

    val sample = ScanSample()
    val service = app.nearbyDiagnostics
    val initialResults = service.results
    val initialBuds = service.broadcasts
    val initialMatches = service.matched
    var matchUnavailable = false
    var error: Int? = null
    var active = true
    val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!active) return
            val known = try {
                service.matchesPairedDevice?.invoke(result.device.address)
            } catch (_: SecurityException) {
                null
            }
            if (known == null) matchUnavailable = true
            sample.record(result.scanRecord?.getManufacturerSpecificData(0x004C), known == true)
        }

        override fun onBatchScanResults(results: List<ScanResult?>?) {
            results?.filterNotNull()?.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
        }

        override fun onScanFailed(errorCode: Int) {
            error = errorCode
        }
    }

    fun report(status: String) = display(buildString {
        appendLine(status)
        appendLine("All BLE results ${sample.results} · Apple ${sample.apple}")
        if (matchUnavailable || service.matchesPairedDevice == null) {
            appendLine("Paired device check unavailable")
        } else {
            appendLine("Paired results ${sample.paired} · Apple ${sample.pairedApple} · Proximity ${sample.pairedProximity}")
        }
        appendLine("Apple types: ${sample.topTypes()}")
        if (sample.pairedApple > 0) appendLine("Paired types: ${sample.topTypes(pairedOnly = true)}")
        appendLine("Embedded proximity ${sample.embedded}")
        appendLine("Earbuds ${sample.buds} · Cases ${sample.cases} · Other proximity ${sample.otherProximity}")
        if (app.nearbyDiagnostics !== service) append("Service restarted. Run the test again.")
        else append("Normal scan ${service.results - initialResults} · Earbuds ${service.broadcasts - initialBuds} · Matched ${service.matched - initialMatches}")
    })

    try {
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        val scanner = adapter?.bluetoothLeScanner ?: return display("Turn on Bluetooth and try again.")
        val settings = ScanSettings.Builder()
            .setLegacy(!adapter.isLeExtendedAdvertisingSupported)
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .build()
        scanner.startScan(emptyList(), settings, callback)
        val end = SystemClock.elapsedRealtime() + TEST_MS
        try {
            while (error == null) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) break
                report("Testing · ${(left + 999) / 1000}s left")
                delay(minOf(1000L, left))
            }
        } finally {
            active = false
            report(when {
                error != null -> "Scan error $error · Wait 30 seconds before retrying"
                SystemClock.elapsedRealtime() >= end -> "Test complete"
                else -> "Test stopped"
            })
            scanner.stopScan(callback)
        }
    } catch (_: SecurityException) {
        display("Android denied the scan. Check Nearby devices permission.")
    } catch (_: IllegalStateException) {
        display("Bluetooth is unavailable. Turn it on and try again.")
    }
}
