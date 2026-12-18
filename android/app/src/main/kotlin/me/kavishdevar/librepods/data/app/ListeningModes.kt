package me.kavishdevar.librepods.data.app

import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.*

/** Display order differs from the AACP wire values. Never send a list index. */
enum class ListeningOption(val command: Int, val label: Int, val icon: Int) {
    OFF(1, R.string.off, R.drawable.ic_listening_off),
    TRANSPARENCY(3, R.string.transparency, R.drawable.ic_transparency),
    ADAPTIVE(4, R.string.adaptive, R.drawable.ic_adaptive),
    CANCELLATION(2, R.string.noise_cancellation, R.drawable.ic_noise_cancellation)
}

fun visibleModes(off: Boolean, adaptive: Boolean, hidden: ListeningOption?): List<ListeningOption> =
    ListeningOption.entries.filter {
        (off || it != ListeningOption.OFF) && (adaptive || it != ListeningOption.ADAPTIVE) &&
            (!(off && adaptive) || it != hidden)
    }

fun AppleState.visibleModes(model: AirPodsModel, settings: AccessibilitySettings): List<ListeningOption> {
    val capabilities = AirPodsSpecs.getSpec(model).baseCapabilities
    if (BaseCapability.LISTENING_MODE !in capabilities) return emptyList()
    return visibleModes(showOffListeningMode(model), BaseCapability.ADAPTIVE_AUDIO in capabilities, settings.hiddenMode)
}
