package me.kavishdevar.librepods.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation3.runtime.NavBackStack
import kotlinx.serialization.serializer
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.ConnectionState
import me.kavishdevar.librepods.core.devices.Device

@Composable
fun rememberScreenNavBackStack(vararg elements: Screen): NavBackStack<Screen> {
    return rememberSerializable(serializer = serializer()) {
        NavBackStack(*elements)
    }
}

@Composable
fun NavigationRoot(
    showReleaseNotes: Boolean = false,
    updatesShown: () -> Unit = {},
    showOnboarding: Boolean = false,
    onboardingComplete: () -> Unit = {},
    serviceReady: Boolean,
    devicesState: State<Map<MacAddress, Device<*, *, *>>>
) {
    val backStack = rememberScreenNavBackStack(
        when {
            showOnboarding -> Screen.Onboarding
//            showReleaseNotes -> Screen.ReleaseNotes // disabled until I figure out better way to present updates WITH NEW CONFIGS so users don't have to go to settings and find out what's new
            else -> Screen.DeviceList
        }
    )

    // Preserve Back across recreation, but check again when reopening the app.
    var pendingDeviceOpen by rememberSaveable { mutableStateOf(true) }
    var startedBefore by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (startedBefore) pendingDeviceOpen = true
        startedBefore = true
    }

    // The service loads bonded devices before binding. Ignore the temporary empty map.
    LaunchedEffect(serviceReady, pendingDeviceOpen) {
        if (!serviceReady || !pendingDeviceOpen) return@LaunchedEffect
        pendingDeviceOpen = false
        if (backStack.singleOrNull() != Screen.DeviceList) return@LaunchedEffect

        val connectedDevice = devicesState.value.values.firstOrNull {
            it is AppleDevice && it.connectionState.value == ConnectionState.CONNECTED
        } ?: return@LaunchedEffect
        backStack.add(Screen.AppleScreen(connectedDevice.macAddress))
    }

    AppNavGraph(
        backStack = backStack,
        devicesState = devicesState,
        showReleaseNotes = showReleaseNotes,
        updatesShown = updatesShown,
        onboardingComplete = onboardingComplete,
    )
}
