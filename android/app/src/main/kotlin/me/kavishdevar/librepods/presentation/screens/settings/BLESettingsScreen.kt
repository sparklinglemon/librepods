package me.kavishdevar.librepods.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import me.kavishdevar.librepods.LibrePodsApplication
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.debounce
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.presentation.components.primitives.StyledList
import me.kavishdevar.librepods.presentation.components.primitives.StyledListItemOrientation
import me.kavishdevar.librepods.presentation.components.primitives.StyledScaffold
import me.kavishdevar.librepods.presentation.components.primitives.StyledSlider
import me.kavishdevar.librepods.presentation.components.primitives.styledListItem
import me.kavishdevar.librepods.presentation.viewmodel.AppSettingsViewModel
import kotlin.time.Duration.Companion.seconds

@Composable
fun BLESettingsScreenRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    BLESettingsScreen(
        navigateBack = navigateBack,
        scanMode = settings.bleScanMode,
        onScanModeChanged = { scanMode ->
            viewModel.updateSettings {
                it.copy(bleScanMode = scanMode)
            }
        },
        reportDelay = settings.bleReportDelay,
        onReportDelayChanged = { reportDelay ->
            viewModel.updateSettings {
                it.copy(bleReportDelay = reportDelay)
            }
        },
    )
}

@Composable
fun BLESettingsScreen(
    navigateBack: (() -> Unit)? = null,
    scanMode: Int,
    onScanModeChanged: (Int) -> Unit,
    reportDelay: Long,
    onReportDelayChanged: (Long) -> Unit,
) {
    val scrollState = rememberScrollState()

    StyledScaffold(
        title = stringResource(R.string.ble_settings),
        navigateBack = navigateBack
    ) { topPadding, bottomPadding ->
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(topPadding))

            NearbyStatus()
            NearbyScanTest()

            Text(
                text = stringResource(R.string.do_not_change),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )

            StyledList(title = stringResource(R.string.scanMode)) {
                styledListItem(
                    onClick = { onScanModeChanged(0) },
                    contentText = stringResource(R.string.low_power),
                    supportingText = stringResource(R.string.ble_scan_mode_low_power_description),
                    orientation = StyledListItemOrientation.Vertical,
                    selected = scanMode == 0
                )
                styledListItem(
                    onClick = { onScanModeChanged(1) },
                    contentText = stringResource(R.string.balanced),
                    supportingText = stringResource(R.string.ble_scan_mode_balanced_description),
                    orientation = StyledListItemOrientation.Vertical,
                    selected = scanMode == 1
                )
                styledListItem(
                    onClick = { onScanModeChanged(2) },
                    contentText = stringResource(R.string.low_latency),
                    supportingText = stringResource(R.string.ble_scan_mode_low_latency_description),
                    orientation = StyledListItemOrientation.Vertical,
                    selected = scanMode == 2
                )
            }

            val sliderValue = remember { mutableFloatStateOf(reportDelay.toFloat()) }

            LaunchedEffect(sliderValue) {
                snapshotFlow { sliderValue.floatValue }
                    .debounce(1.seconds)
                    .collect { newValue ->
                        onReportDelayChanged(newValue.toLong())
                    }
            }

            StyledSlider(
                label = stringResource(R.string.ble_report_delay),
                value = sliderValue.floatValue,
                onValueChange = { sliderValue.floatValue = it },
                valueRange = 0f..2500f,
                snapPoints = listOf(0f, 50f, 100f, 250f, 500f, 750f, 1000f, 1500f, 2000f, 2500f),
                description = sliderValue.floatValue.toString() + "ms",
                independent = true // i thought I got rid of all this lol <- TODO
            )

            Spacer(modifier = Modifier.height(bottomPadding))
        }
    }
}

@Composable
private fun NearbyStatus() {
    val app = LocalContext.current.applicationContext as? LibrePodsApplication ?: return
    val owner = LocalLifecycleOwner.current
    val summary by produceState("", owner, app) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val stats = app.nearbyDiagnostics
                val manager = app.getSystemService(android.app.NotificationManager::class.java)
                val blocked = !manager.areNotificationsEnabled() ||
                    manager.getNotificationChannel("nearby_airpods")?.importance == android.app.NotificationManager.IMPORTANCE_NONE
                val scan = when {
                    stats.scanning -> "Scanning"
                    stats.scanError != null -> "Scan error ${stats.scanError}"
                    else -> "Scan inactive"
                }
                val last = stats.lastMatchMs?.let {
                    val age = (android.os.SystemClock.elapsedRealtime() - it) / 1000
                    val ear = if (stats.inEar) "in ear" else "no in-ear signal"
                    "Last match ${age}s ago · ${stats.lastState} · $ear"
                }
                value = buildString {
                    appendLine("$scan · Paired identities ${stats.identities} · With battery key ${stats.identitiesWithBatteryKey}")
                    appendLine("Earbud broadcasts ${stats.broadcasts} · Matched ${stats.matched}")
                    if (last != null) appendLine(last)
                    append(when {
                        blocked -> "Notifications blocked"
                        stats.notificationSent -> "Notification sent"
                        else -> "No notification sent"
                    })
                    if (stats.connectionAttempted) append(" · Connection attempted")
                }
                delay(1000)
            }
        }
    }
    Text(stringResource(R.string.nearby_airpods), style = MaterialTheme.typography.titleMedium)
    Text(summary, style = MaterialTheme.typography.bodyMedium)
}
