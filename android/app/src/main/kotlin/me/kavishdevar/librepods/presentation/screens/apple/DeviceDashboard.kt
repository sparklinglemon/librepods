package me.kavishdevar.librepods.presentation.screens.apple

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.kavishdevar.librepods.presentation.icons.LocalIcons
import me.kavishdevar.librepods.presentation.overlays.ProximityCardContent
import me.kavishdevar.librepods.presentation.overlays.ProximityCardState
import androidx.compose.ui.unit.dp
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.bluetooth.aacp.types.ControlCommandIdentifier as Command
import me.kavishdevar.librepods.core.devices.AirPodsSpecs
import me.kavishdevar.librepods.core.devices.BaseCapability
import me.kavishdevar.librepods.data.app.visibleModes
import me.kavishdevar.librepods.presentation.components.apple.*
import me.kavishdevar.librepods.presentation.components.primitives.*
import me.kavishdevar.librepods.presentation.design.LocalAccessibilitySettings
import me.kavishdevar.librepods.presentation.design.step
import me.kavishdevar.librepods.presentation.design.tap
import me.kavishdevar.librepods.presentation.navigation.DeviceSection
import me.kavishdevar.librepods.presentation.viewmodel.AppleUiState
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun DeviceDashboard(
    ui: AppleUiState, top: Dp, bottom: Dp, rename: () -> Unit, open: (DeviceSection) -> Unit,
    setInt: (Command, Int) -> Unit, setBoolean: (Command, Boolean) -> Unit, disconnect: () -> Unit
) {
    val model = ui.metadata.model
    val spec = AirPodsSpecs.getSpec(model)
    val state = ui.state
    var preview by remember { mutableStateOf(false) }
    if (preview) {
        Dialog(onDismissRequest = { preview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            ProximityCardContent(
                name = ui.metadata.name, batteries = state.battery,
                settings = ui.appSettings.proximityCardSettings.copy(showCloseButton = true),
                primaryImageRes = spec.primaryImageRes, caseImageRes = spec.caseImageRes,
                videoResId = spec.videoResId, cardState = ProximityCardState.VISIBLE,
                onConnect = {}, onClosed = { preview = false }, airPodsConnected = true
            )
        }
    }
    val modes = state.visibleModes(model, LocalAccessibilitySettings.current)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = top + 16.dp, bottom = bottom + 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val haptics = LocalHapticFeedback.current
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).clickable { haptics.tap(); rename() }.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(ui.metadata.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Outlined.Edit, stringResource(R.string.name), Modifier.size(18.dp))
        }
        Row(
            Modifier.padding(top = 6.dp).height(28.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                .padding(start = 8.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val content = MaterialTheme.colorScheme.onPrimaryContainer
            Icon(LocalIcons.current.Bluetooth, null, Modifier.size(18.dp), tint = content)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.lp_connected), color = content, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(22.dp))
        DeviceBattery(spec.primaryImageRes, spec.caseImageRes, state.battery, previewCase = { haptics.tap(); preview = true })
        Spacer(Modifier.height(32.dp))
        if (modes.isNotEmpty()) {
            ListeningStrip(modes, state.controlStates[Command.LISTENING_MODE]?.firstOrNull()?.toInt()) {
                setInt(Command.LISTENING_MODE, it)
            }
            Spacer(Modifier.height(24.dp))
        }
        val awareness = stringResource(R.string.conversation_awareness)
        val sound = stringResource(R.string.lp_sound)
        val controls = stringResource(R.string.lp_controls)
        StyledList {
            if (BaseCapability.CONVERSATION_AWARENESS in spec.baseCapabilities) {
                styledToggle(
                    label = awareness,
                    checked = state.controlStates[Command.CONVERSATION_DETECT_CONFIG]?.firstOrNull()?.toInt() == 1,
                    onCheckedChange = { setBoolean(Command.CONVERSATION_DETECT_CONFIG, it) }
                )
            }
            styledListItem(
                contentText = sound, onClick = { open(DeviceSection.Sound) },
                leadingContent = { Icon(LocalIcons.current.SpeakerMax, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(LocalIcons.current.ChevronRight, null) }
            )
            styledListItem(
                contentText = controls, onClick = { open(DeviceSection.Controls) },
                leadingContent = { Icon(LocalIcons.current.Settings, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { Icon(LocalIcons.current.ChevronRight, null) }
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (spec.caseImageRes != null) {
                TextButton(onClick = { haptics.tap(); preview = true }) { Text(stringResource(R.string.lp_case_preview)) }
            }
            TextButton(onClick = { haptics.tap(); disconnect() }) { Text(stringResource(R.string.disconnect)) }
        }
    }
}

@Composable
internal fun AdaptiveAudioPanel(strength: Int?, send: (Int) -> Unit) {
    var pending by remember { mutableStateOf<Float?>(null) }
    val value = pending ?: (100 - (strength ?: 50)).coerceIn(0, 100).toFloat()
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var lastStep by remember { mutableIntStateOf(value.toInt() / 10) }
    val label = stringResource(R.string.adaptive_audio)
    Column(
        Modifier.padding(top = 20.dp).fillMaxWidth()
            .background(colors.surfaceContainerHigh, RoundedCornerShape(24.dp))
            .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text("${value.roundToInt()}%", color = colors.primary, style = MaterialTheme.typography.titleMedium)
        }
        Text(
            stringResource(R.string.adaptive_audio_description), Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
        )
        // The bars grow with the noise allowed, so the picture matches the setting.
        Canvas(Modifier.padding(top = 12.dp).fillMaxWidth().height(56.dp)) {
            val gain = 0.2f + 0.8f * value / 100f
            for (i in 0..44) {
                val x = size.width * i / 44
                val shape = 0.1f + 0.55f * sin(i * .21f) * sin(i * .21f) + 0.25f * sin(i * .83f) * sin(i * .83f)
                val h = maxOf(1.5.dp.toPx(), size.height / 2 * shape * gain)
                drawLine(
                    if (i * 100 <= value * 44) colors.primary else colors.outlineVariant,
                    Offset(x, center.y - h), Offset(x, center.y + h), 3.dp.toPx(), StrokeCap.Round
                )
            }
        }
        Slider(
            value = value, valueRange = 0f..100f,
            modifier = Modifier.padding(top = 4.dp).semantics { contentDescription = label },
            onValueChange = {
                pending = it
                val step = it.toInt() / 10
                if (step != lastStep) {
                    lastStep = step
                    haptics.step()
                }
            },
            onValueChangeFinished = {
                pending?.let {
                    val next = 100 - it.roundToInt()
                    if (next != strength) send(next)
                }
                pending = null
            }
        )
        Row {
            Text(stringResource(R.string.lp_less_noise), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(stringResource(R.string.lp_more_noise), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}
