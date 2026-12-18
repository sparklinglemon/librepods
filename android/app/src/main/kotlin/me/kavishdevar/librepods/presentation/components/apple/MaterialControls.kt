package me.kavishdevar.librepods.presentation.components.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.data.StemAction
import me.kavishdevar.librepods.data.app.ListeningOption
import me.kavishdevar.librepods.presentation.design.reject
import me.kavishdevar.librepods.presentation.design.select

/** Bits of LISTENING_MODE_CONFIGS, which differ from the LISTENING_MODE wire values. */
private val ListeningOption.cycleBit: Int
    get() = when (this) {
        ListeningOption.OFF -> 0x01
        ListeningOption.CANCELLATION -> 0x02
        ListeningOption.TRANSPARENCY -> 0x04
        ListeningOption.ADAPTIVE -> 0x08
    }

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMediumEmphasized
    )
}

/** A label followed by a single-choice segmented button. Selection shows by color only. */
@Composable
private fun ChoiceRow(label: String, labelWidth: Dp, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(labelWidth), style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = index == selected,
                    onClick = {
                        if (index != selected) {
                            haptics.select()
                            onSelect(index)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    icon = {},
                    label = { Text(option, maxLines = 1) }
                )
            }
        }
    }
}

@Composable
fun PressAndHoldControls(
    left: StemAction,
    right: StemAction,
    modes: Int,
    showOff: Boolean,
    setAction: (side: String, action: StemAction) -> Unit,
    toggleMode: (bit: Int) -> Unit
) {
    val actions = listOf(StemAction.CYCLE_listening_mode_MODES, StemAction.DIGITAL_ASSISTANT)
    val labels = listOf(stringResource(R.string.lp_cycle_listening_modes), stringResource(R.string.lp_assistant))
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    var warn by remember { mutableStateOf(false) }
    val noteColor by animateColorAsState(
        if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        motion.defaultEffectsSpec()
    )
    LaunchedEffect(warn) {
        if (warn) {
            delay(1200)
            warn = false
        }
    }

    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.press_and_hold_airpods))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for ((side, action) in listOf("left" to left, "right" to right)) {
                ChoiceRow(
                    stringResource(if (side == "left") R.string.left else R.string.right), 56.dp,
                    labels, actions.indexOf(action).coerceAtLeast(0)
                ) { setAction(side, actions[it]) }
            }
        }
        AnimatedVisibility(
            visible = StemAction.CYCLE_listening_mode_MODES in listOf(left, right),
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
        ) {
            val options = ListeningOption.entries.filter { showOff || it != ListeningOption.OFF }
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(
                    stringResource(R.string.lp_modes_to_cycle), Modifier.padding(start = 8.dp, top = 20.dp, bottom = 10.dp),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMediumEmphasized
                )
                MultiChoiceSegmentedButtonRow(
                    Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value.dp.toPx() }
                ) {
                    options.forEachIndexed { index, mode ->
                        val checked = modes and mode.cycleBit != 0
                        SegmentedButton(
                            checked = checked,
                            onCheckedChange = {
                                val enabled = options.count { modes and it.cycleBit != 0 }
                                if (checked && enabled <= 2) {
                                    haptics.reject()
                                    warn = true
                                    scope.launch { for (x in listOf(-5f, 5f, -3f, 0f)) shake.animateTo(x, motion.fastSpatialSpec()) }
                                } else {
                                    haptics.select()
                                    toggleMode(mode.cycleBit)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                            icon = {},
                            label = { Icon(painterResource(mode.icon), stringResource(mode.label), Modifier.size(20.dp)) }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clearAndSetSemantics {}) {
                    options.forEach {
                        Text(
                            stringResource(it.label), Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    stringResource(R.string.lp_modes_to_cycle_note), Modifier.padding(start = 8.dp, top = 10.dp),
                    style = MaterialTheme.typography.bodySmall, color = noteColor
                )
            }
        }
    }
}

/** Answer is fixed to one press. Mute and Hang up swap between one and two presses. */
@Composable
fun CallControls(flipped: Boolean, setFlipped: (Boolean) -> Unit) {
    val presses = listOf(stringResource(R.string.press_once), stringResource(R.string.press_twice))
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.call_controls))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.answer_call), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(presses[0], color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            ChoiceRow(stringResource(R.string.lp_mute), 84.dp, presses, if (flipped) 1 else 0) { setFlipped(it == 1) }
            ChoiceRow(stringResource(R.string.hang_up), 84.dp, presses, if (flipped) 0 else 1) { setFlipped(it == 0) }
        }
        Text(
            stringResource(R.string.mute_unmute_notice), Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
