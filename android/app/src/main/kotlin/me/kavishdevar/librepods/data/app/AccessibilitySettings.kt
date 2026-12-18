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
)
