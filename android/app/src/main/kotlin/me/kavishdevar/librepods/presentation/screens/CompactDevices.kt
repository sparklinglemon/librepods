package me.kavishdevar.librepods.presentation.screens

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.*
import me.kavishdevar.librepods.data.app.DeviceRecency
import me.kavishdevar.librepods.presentation.design.tap
import me.kavishdevar.librepods.presentation.icons.LocalIcons

@Composable
internal fun CompactDevices(
    devices: Map<MacAddress, Device<*, *, *>>, top: Dp, bottom: Dp, open: (MacAddress) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { DeviceRecency.preferences(context) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val ordered = remember(devices, revision) {
        devices.values.sortedByDescending { prefs.getLong(it.macAddress.value, 0L) }
    }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    LazyColumn(
        Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp, top + 16.dp, 16.dp, bottom + 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        itemsIndexed(ordered, key = { _, device -> device.macAddress.value }) { index, device ->
            val metadata by device.metadata.collectAsState()
            val connection by device.connectionState.collectAsState()
            val state by device.state.collectAsState()
            val busy = connection == ConnectionState.CONNECTING || connection == ConnectionState.DISCONNECTING
            val connected = connection == ConnectionState.CONNECTED
            val batteries = (state as? AppleState)?.battery.orEmpty()
            val charge = DeviceRecency.summary(batteries).ifEmpty {
                prefs.getString("charge:${device.macAddress.value}", null).orEmpty()
            }
            val start = if (index == 0) 24.dp else 6.dp
            val end = if (index == ordered.lastIndex) 24.dp else 6.dp
            Surface(
                modifier = Modifier.animateItem(),
                onClick = {
                    haptics.tap()
                    if (connected) open(device.macAddress)
                    else scope.launch(Dispatchers.IO) { device.connect() }
                }, enabled = !busy,
                shape = RoundedCornerShape(start, start, end, end),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(metadata.name, style = MaterialTheme.typography.titleMedium)
                        Text(when {
                            connected -> stringResource(R.string.lp_connected) + "  " + charge
                            connection == ConnectionState.AVAILABLE -> stringResource(R.string.available)
                            charge.isNotEmpty() -> stringResource(R.string.lp_last_charge) + "  " + charge
                            else -> stringResource(R.string.not_connected)
                        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when {
                        busy -> LoadingIndicator(Modifier.size(32.dp))
                        connected -> Icon(LocalIcons.current.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> Text(stringResource(R.string.connect), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
