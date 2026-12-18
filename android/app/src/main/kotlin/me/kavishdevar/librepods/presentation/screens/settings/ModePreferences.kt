package me.kavishdevar.librepods.presentation.screens.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.app.*
import me.kavishdevar.librepods.presentation.components.apple.ListeningStrip
import me.kavishdevar.librepods.presentation.components.primitives.StyledListItem
import me.kavishdevar.librepods.presentation.design.select
import me.kavishdevar.librepods.presentation.design.tap

@Composable
fun ModePreferences(settings: AccessibilitySettings, update: (ListeningOption?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    // Local copy so the dialog responds before the stored setting round-trips.
    var hidden by remember(settings.hiddenMode) { mutableStateOf(settings.hiddenMode) }
    val choose = { mode: ListeningOption? -> hidden = mode; update(mode) }
    val haptics = LocalHapticFeedback.current
    StyledListItem(
        contentText = stringResource(R.string.mode_visibility),
        supportingText = stringResource(R.string.mode_count, if (hidden == null) 4 else 3),
        onClick = { open = true }
    )
    if (!open) return
    var sample by remember { mutableIntStateOf(ListeningOption.ADAPTIVE.command) }
    val motion = MaterialTheme.motionScheme
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.mode_visibility)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.mode_visibility_help))
                val counts = listOf(4, 3)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    counts.forEachIndexed { index, count ->
                        val selected = (hidden == null) == (count == 4)
                        SegmentedButton(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    haptics.select()
                                    choose(if (count == 4) null else settings.hiddenMode ?: ListeningOption.OFF)
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, counts.size),
                            icon = {},
                            label = { Text(stringResource(R.string.mode_count, count)) }
                        )
                    }
                }
                Text(stringResource(R.string.lp_notification_preview), color = MaterialTheme.colorScheme.primary)
                ListeningStrip(visibleModes(true, true, hidden), sample, showHeading = false) { sample = it }
                // Resizing a dialog window per frame stutters, so the list keeps its space and fades instead.
                val enabled = hidden != null
                val opacity by animateFloatAsState(if (enabled) 1f else 0.38f, motion.fastEffectsSpec())
                Column(Modifier.alpha(opacity)) {
                    Text(stringResource(R.string.mode_hide), color = MaterialTheme.colorScheme.primary)
                    Column(Modifier.selectableGroup()) {
                        ListeningOption.entries.forEach { mode ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .selectable(mode == hidden, enabled = enabled, role = Role.RadioButton) {
                                        if (mode != hidden) {
                                            haptics.select()
                                            choose(mode)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(mode.label), Modifier.weight(1f))
                                RadioButton(mode == hidden, onClick = null, enabled = enabled)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { haptics.tap(); open = false }) { Text(stringResource(android.R.string.ok)) }
        }
    )
}
