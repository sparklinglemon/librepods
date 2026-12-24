package me.kavishdevar.librepods.data.app

import kotlinx.serialization.Serializable

@Serializable
data class AccessibilitySettings(
    val hiddenMode: ListeningOption? = null,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val differentiateWithoutColor: Boolean = false,

    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val showBorders: Boolean = false,
    // Absent in backups and CBOR settings from before beta 7.
    val connectionFeedback: ConnectionFeedback? = null,
)

@Serializable
enum class ConnectionFeedback {
    SYSTEM, POPUPS, OFF, LIVE;

    fun forSdk(sdk: Int): ConnectionFeedback = if (this == LIVE && sdk < 36) SYSTEM else this

    companion object {
        fun migrate(existingInstall: Boolean, switches: List<Pair<Boolean, Boolean>>): ConnectionFeedback =
            when {
                switches.any { (island, card) -> island || card } -> POPUPS
                switches.isNotEmpty() -> OFF
                existingInstall -> POPUPS
                else -> SYSTEM
            }
    }
}

val AccessibilitySettings.feedback: ConnectionFeedback
    get() = connectionFeedback ?: ConnectionFeedback.SYSTEM
