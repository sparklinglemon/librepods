package me.kavishdevar.librepods.presentation.components.apple

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.app.*
import me.kavishdevar.librepods.presentation.design.LocalAccessibilitySettings
import me.kavishdevar.librepods.presentation.design.select
import me.kavishdevar.librepods.presentation.icons.LocalIcons
import kotlin.time.Duration.Companion.seconds

@Composable
fun ListeningStrip(
    modes: List<ListeningOption>, active: Int?, modifier: Modifier = Modifier,
    showHeading: Boolean = true, onSelect: (Int) -> Unit
) {
    if (modes.isEmpty()) return
    val settings = LocalAccessibilitySettings.current
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    // Moves on tap instead of waiting for the AirPods to confirm, and returns if they never do.
    var shown by remember(active) { mutableStateOf(active) }
    val confirmed by rememberUpdatedState(active)
    LaunchedEffect(shown) {
        if (shown != confirmed) {
            delay(2.seconds)
            shown = confirmed
        }
    }
    val selected = modes.indexOfFirst { it.command == shown }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showHeading) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.listening_mode), Modifier.weight(1f), color = colors.primary, style = MaterialTheme.typography.titleSmall)
                ListeningOption.entries.find { it.command == shown }?.let {
                    Text(stringResource(it.label), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().background(colors.surfaceContainerHighest, RoundedCornerShape(21.dp)).padding(4.dp)) {
            val width = maxWidth / modes.size
            val shape = RoundedCornerShape(17.dp)
            val x by animateDpAsState(width * selected.coerceAtLeast(0), MaterialTheme.motionScheme.fastSpatialSpec())
            if (selected >= 0) {
                Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }
                    .width(width).height(48.dp).background(colors.surface, shape))
            }
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                modes.forEach { mode ->
                    val checked = shown == mode.command
                    Box(
                        // The sliding indicator is the press feedback, so a ripple would draw a second highlight.
                        Modifier.weight(1f).height(48.dp).selectable(
                            checked, interactionSource = null, indication = null, role = Role.RadioButton
                        ) {
                            if (!checked) {
                                haptic.select()
                                shown = mode.command
                                onSelect(mode.command)
                            }
                        }, contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(mode.icon), stringResource(mode.label), Modifier.size(26.dp),
                            tint = if (checked) colors.primary else colors.onSurfaceVariant)
                        if (checked && settings.differentiateWithoutColor) {
                            Icon(LocalIcons.current.Check, null, Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 6.dp).size(12.dp))
                        }
                    }
                }
            }
        }
        if (showHeading && selected < 0 && active != null && settings.hiddenMode?.command == active) {
            Text(stringResource(R.string.mode_hidden_active), style = MaterialTheme.typography.bodySmall)
        }
    }
}
