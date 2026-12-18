package me.kavishdevar.librepods.presentation.components.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.NoiseControlMode
import me.kavishdevar.librepods.presentation.design.LibrePodsTheme

private data class Mode(val value: NoiseControlMode, val title: Int, val icon: Int)

private val modes = listOf(
    Mode(NoiseControlMode.OFF, R.string.off, R.drawable.ic_listening_off),
    Mode(NoiseControlMode.TRANSPARENCY, R.string.transparency, R.drawable.ic_transparency),
    Mode(NoiseControlMode.ADAPTIVE, R.string.adaptive, R.drawable.ic_adaptive),
    Mode(NoiseControlMode.NOISE_CANCELLATION, R.string.noise_cancellation, R.drawable.ic_noise_cancellation)
)

@Preview(name = "Three modes", group = "Material listening controls", widthDp = 360)
@Composable
private fun ThreeModePreview() = ListeningModesPreview(initialThree = true)

@Preview(name = "Four modes", group = "Material listening controls", widthDp = 360)
@Composable
private fun FourModePreview() = ListeningModesPreview(initialThree = false)

// Interactive design sample. Shares one selection and never sends Bluetooth commands.
@Composable
private fun ListeningModesPreview(initialThree: Boolean) {
    var three by remember { mutableStateOf(initialThree) }
    var hidden by remember { mutableStateOf(NoiseControlMode.OFF) }
    var active by remember { mutableStateOf(NoiseControlMode.ADAPTIVE) }
    val visible = modes.filterNot { three && it.value == hidden }
    LibrePodsTheme {
        Column(
            Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val title = stringResource(modes.single { it.value == active }.title)
            Text("Listening modes", style = MaterialTheme.typography.headlineMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(4, 3).forEach { count ->
                    FilterChip(
                        selected = three == (count == 3),
                        onClick = { three = count == 3 },
                        label = { Text("$count modes") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text("AirPods Pro 2 · $title")
            ModeStrip(visible, active) { active = it }
            Text("Persistent notification", color = MaterialTheme.colorScheme.primary)
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LibrePods", style = MaterialTheme.typography.labelMedium)
                    Text("AirPods Pro 2 · $title")
                    ModeStrip(visible, active) { active = it }
                }
            }
            if (three) {
                if (active == hidden) Text("The current mode is hidden. Audio is unchanged.")
                Text("Mode to hide", color = MaterialTheme.colorScheme.primary)
                Column(Modifier.selectableGroup()) {
                    modes.forEach { mode ->
                        val selected = hidden == mode.value
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected, role = Role.RadioButton) { hidden = mode.value },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(mode.title), Modifier.weight(1f))
                            RadioButton(selected = selected, onClick = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeStrip(visible: List<Mode>, active: NoiseControlMode, onSelect: (NoiseControlMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().selectableGroup()
            .background(colors.surfaceContainerHighest, RoundedCornerShape(21.dp)).padding(4.dp)
    ) {
        visible.forEach { mode ->
            val selected = mode.value == active
            Surface(
                selected = selected,
                onClick = { onSelect(mode.value) },
                modifier = Modifier.weight(1f).height(48.dp),
                color = if (selected) colors.surface else colors.surfaceContainerHighest,
                shape = RoundedCornerShape(17.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painterResource(mode.icon), stringResource(mode.title), Modifier.size(26.dp),
                        tint = if (selected) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
