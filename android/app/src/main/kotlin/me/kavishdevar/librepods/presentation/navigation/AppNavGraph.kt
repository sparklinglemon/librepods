package me.kavishdevar.librepods.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import me.kavishdevar.librepods.data.app.DesignSystem
import me.kavishdevar.librepods.presentation.design.LocalDesign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import me.kavishdevar.librepods.LibrePodsApplication
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.ConnectionState
import me.kavishdevar.librepods.core.devices.Device

@Composable
fun AppNavGraph(
    backStack: NavBackStack<Screen>,
    devicesState: State<Map<MacAddress, Device<*, *, *>>>,
    showReleaseNotes: Boolean = false,
    updatesShown: () -> Unit = {},
    onboardingComplete: () -> Unit = {},
) {
    val backRequests = remember { Channel<CompletableDeferred<Unit>>(Channel.BUFFERED) }

    val devices by devicesState
    val context = LocalContext.current

    val appDataRepository by lazy { (context.applicationContext as LibrePodsApplication).appDataRepository }
    val recordingRepository by lazy { (context.applicationContext as LibrePodsApplication).recordingRepository }
    val heartRateRepository by lazy { (context.applicationContext as LibrePodsApplication).heartRateRepository }

    val currentDevice: Device<*, *, *>? = devices[backStack.lastOrNull()?.let { (it as? DeviceScreen)?.macAddress }]

    LaunchedEffect(currentDevice) {
        val device = currentDevice as? AppleDevice ?: return@LaunchedEffect

        var wasConnected = false

        device.connectionState.collect { state ->
            when (state) {
                ConnectionState.CONNECTED -> {
                    wasConnected = true
                }

                ConnectionState.DISCONNECTED, ConnectionState.AVAILABLE -> {
                    if (!wasConnected) return@collect

                    while (
                        backStack.size > 1 &&
                        backStack.lastOrNull() is DeviceScreen
                    ) {
                        val completed = CompletableDeferred<Unit>()
                        backRequests.send(completed)
                        completed.await()
                    }
                }

                else -> Unit
            }
        }
    }

    val appSettings by appDataRepository.settings.collectAsState()

    val sceneStrategy = remember(appSettings.swipeAnywhereForBack) {
        SwipeBackSceneStrategy<Screen>(
            enabled = appSettings.swipeAnywhereForBack,
            backRequests = backRequests,
            onDismiss = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                }
            }
        )
    }

    // Material 3 shared axis X: a short slide on the spatial spring with an effects fade.
    val material = LocalDesign.current.system == DesignSystem.Material
    val motion = MaterialTheme.motionScheme
    val shift = with(LocalDensity.current) { 30.dp.roundToPx() }
    val forward = if (!material) EnterTransition.None togetherWith ExitTransition.None
    else (slideInHorizontally(motion.defaultSpatialSpec()) { shift } + fadeIn(motion.defaultEffectsSpec())) togetherWith
        (slideOutHorizontally(motion.defaultSpatialSpec()) { -shift } + fadeOut(motion.fastEffectsSpec()))
    val backward = if (!material) EnterTransition.None togetherWith ExitTransition.None
    else (slideInHorizontally(motion.defaultSpatialSpec()) { -shift } + fadeIn(motion.defaultEffectsSpec())) togetherWith
        (slideOutHorizontally(motion.defaultSpatialSpec()) { shift } + fadeOut(motion.fastEffectsSpec()))

    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
        ) {
            NavDisplay(
                sharedTransitionScope = this,
                backStack = backStack,
                sceneStrategies = listOf(sceneStrategy),
                onBack = {
                    if (backStack.size > 1) {
                        backStack.removeAt(backStack.lastIndex)
                    }
                },
                entryProvider = { screen ->
                    NavEntry(screen) {
                        RenderScreenContent(
                            screen = screen,
                            backStack = backStack,
                            backRequests = backRequests,
                            devices = devices,
                            appDataRepository = appDataRepository,
                            recordingRepository = recordingRepository,
                            heartRateRepository = heartRateRepository,
                            showReleaseNotes = showReleaseNotes,
                            updatesShown = updatesShown,
                            onboardingComplete = onboardingComplete
                        )
                    }
                },
                transitionSpec = { forward },
                popTransitionSpec = { backward },
                predictivePopTransitionSpec = { backward }
            )
        }
    }
}
