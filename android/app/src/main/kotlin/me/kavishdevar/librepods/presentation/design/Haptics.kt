package me.kavishdevar.librepods.presentation.design

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/*
 * The UI's haptic vocabulary. Every pattern is a short, light system effect, so the whole app
 * feels consistent. LibrePodsTheme provides silent feedback when the Haptic feedback setting is off.
 */

fun HapticFeedback.tap() = performHapticFeedback(HapticFeedbackType.ContextClick)

fun HapticFeedback.select() = performHapticFeedback(HapticFeedbackType.SegmentTick)

fun HapticFeedback.step() = performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)

fun HapticFeedback.toggle(on: Boolean) =
    performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)

fun HapticFeedback.confirm() = performHapticFeedback(HapticFeedbackType.Confirm)

fun HapticFeedback.reject() = performHapticFeedback(HapticFeedbackType.Reject)
