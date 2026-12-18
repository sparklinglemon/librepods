/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package me.kavishdevar.librepods.presentation.components.apple

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.data.app.ColorStyle
import me.kavishdevar.librepods.data.app.Design
import me.kavishdevar.librepods.data.app.DesignSystem
import me.kavishdevar.librepods.data.app.FontFamilyOption
import me.kavishdevar.librepods.data.app.FontSettings
import me.kavishdevar.librepods.data.app.ListeningOption
import me.kavishdevar.librepods.data.app.visibleModes
import me.kavishdevar.librepods.presentation.components.primitives.StyledButton
import me.kavishdevar.librepods.presentation.components.primitives.StyledSlider
import me.kavishdevar.librepods.presentation.design.LibrePodsTheme
import me.kavishdevar.librepods.presentation.design.LocalDesign
import me.kavishdevar.librepods.presentation.icons.LocalIcons
import me.kavishdevar.librepods.presentation.utils.LocalDebugMode
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun NoiseControlSettings(
    modifier: Modifier = Modifier,
    modes: List<ListeningOption>,
    noiseControlModeValue: Int,
    onNoiseControlModeChanged: (Int) -> Unit,
    adaptiveStrength: Int = 0,
    onAdaptiveStrengthChanged: (Int) -> Unit,
    showLabels: Boolean = true
) {
    val design = LocalDesign.current

    when (design.system) {
        DesignSystem.Material -> {
            Column(modifier = modifier) {
                if (showLabels) {
                    Text(
                        text = stringResource(R.string.listening_mode),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 12.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    modes.forEachIndexed { index, option ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            ToggleButton(
                                checked = noiseControlModeValue == option.command,
                                onCheckedChange = {
                                    if (it) {
                                        onNoiseControlModeChanged(option.command)
                                    }
                                },
                                shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                colors = ToggleButtonDefaults.colors(containerColor = if (showLabels) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    painter = painterResource(option.icon),
                                    contentDescription = if (showLabels) null else stringResource(option.label),
                                    modifier = Modifier.size(42.dp),
                                    tint = if (noiseControlModeValue == option.command) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (showLabels) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(option.label),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }

        DesignSystem.Apple -> {
            val backgroundColor = if (showLabels) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow

            val density = LocalDensity.current

            val backdrop = rememberLayerBackdrop()

            val iconRowHeight = remember { mutableStateOf(0.dp) }
            val width = remember { mutableStateOf(0.dp) }

            val currentMode by rememberUpdatedState(noiseControlModeValue)
            val currentStrength by rememberUpdatedState(adaptiveStrength)
            val currentModes by rememberUpdatedState(modes)
            val currentWidth by rememberUpdatedState(width.value.value)

            val offset = remember { Animatable(-1f) }
            var isInitialized by remember { mutableStateOf(false) }

            // Adaptive widens to three slots while active so its strength can be dragged.
            val adaptiveActive = currentMode == ListeningOption.ADAPTIVE.command && ListeningOption.ADAPTIVE in modes
            val slots = modes.size + if (adaptiveActive) 2 else 0
            val targetModeWidth = if (slots == 0) 0f else currentWidth / slots
            val targetWidthOf = { option: ListeningOption ->
                when {
                    option !in modes -> 0f
                    option == ListeningOption.ADAPTIVE && adaptiveActive -> targetModeWidth * 3f
                    else -> targetModeWidth
                }
            }
            val startsOf = { widthOf: (ListeningOption) -> Float ->
                var start = 0f
                ListeningOption.entries.associateWith { option -> start.also { start += widthOf(option) } }
            }

            val modeWidth by animateFloatAsState(
                targetValue = targetModeWidth,
                animationSpec = if (!isInitialized) snap() else spring(),
            )
            val widths = ListeningOption.entries.associateWith { option ->
                animateFloatAsState(
                    targetValue = targetWidthOf(option),
                    animationSpec = if (!isInitialized) snap() else spring(),
                ).value
            }
            val starts = startsOf { widths.getValue(it) }
            val targetStarts = startsOf(targetWidthOf)
            val targetAdaptiveTravel = targetWidthOf(ListeningOption.ADAPTIVE) - targetModeWidth
            val offsetFor = { command: Int, strength: Int ->
                val option = ListeningOption.entries.firstOrNull { it.command == command && it in modes }
                when (option) {
                    null -> 0f
                    ListeningOption.ADAPTIVE -> targetStarts.getValue(option) + strength * targetAdaptiveTravel / 100f
                    else -> targetStarts.getValue(option)
                }
            }

            val currentModeWidth by rememberUpdatedState(modeWidth)
            val currentWidths by rememberUpdatedState(widths)
            val currentStarts by rememberUpdatedState(starts)
            val currentTargetModeWidth by rememberUpdatedState(targetModeWidth)
            val currentTargetAdaptiveTravel by rememberUpdatedState(targetAdaptiveTravel)
            val currentOffsetFor by rememberUpdatedState(offsetFor)

            val velocityTracker = VelocityTracker()
            val tapProgress = remember { Animatable(0f) }
            val stretch = remember { Animatable(0f) }

            val animationCoroutineScope = rememberCoroutineScope()

            var isDragging by remember { mutableStateOf(false) }
            val currentIsDragging by rememberUpdatedState(isDragging)

            LaunchedEffect(width.value, noiseControlModeValue, adaptiveStrength, modes) {
                if (!isDragging && width.value > 0.dp) {
                    val targetOffset = offsetFor(noiseControlModeValue, adaptiveStrength)
                    if (!isInitialized) {
                        offset.snapTo(targetOffset)
                    } else {
                        offset.animateTo(targetOffset)
                    }
                }
            }

            LaunchedEffect(width.value) {
                if (width.value > 0.dp && !isInitialized) {
                    delay(50.milliseconds)
                    isInitialized = true
                }
            }

            val targetMode = remember { mutableIntStateOf(0) }
            val targetStrength = remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                launch {
                    snapshotFlow { offset.value }
                        .map { currentOffset ->
                            if (currentWidth == 0f) return@map null
                            val thumbCenter = currentOffset + (currentModeWidth / 2f)
                            (currentModes.lastOrNull { currentStarts.getValue(it) <= thumbCenter } ?: currentModes.firstOrNull())?.command
                        }
                        .distinctUntilChanged()
                        .collect { mode ->
                            mode?.let {
                                targetMode.intValue = it
                                if (currentIsDragging) {
                                    onNoiseControlModeChanged(it)
                                }
                            }
                        }
                }

                launch {
                    snapshotFlow { offset.value }
                        .map { currentOffset ->
                            if (currentMode == ListeningOption.ADAPTIVE.command) {
                                val maxTravel = currentWidths.getValue(ListeningOption.ADAPTIVE) - currentModeWidth
                                if (maxTravel <= 0f) 0 else {
                                    ((currentOffset - currentStarts.getValue(ListeningOption.ADAPTIVE)) / maxTravel * 100f)
                                        .roundToInt()
                                        .coerceIn(0, 100)
                                }
                            } else null
                        }
                        .distinctUntilChanged()
                        .collect { currentAdaptiveStrength ->
                            targetStrength.intValue = currentAdaptiveStrength ?: -1
                            if (currentIsDragging && currentAdaptiveStrength != null) {
                                onAdaptiveStrengthChanged(currentAdaptiveStrength)
                            }
                        }
                }
            }

            val shapeOf = { option: ListeningOption ->
                val leading = if (option == modes.firstOrNull()) 100 else 0
                val trailing = if (option == modes.lastOrNull()) 100 else 0
                RoundedCornerShape(
                    topStartPercent = leading, bottomStartPercent = leading,
                    topEndPercent = trailing, bottomEndPercent = trailing
                )
            }

            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .alpha(if (width.value > 0.dp) 1f else 0f)
            ) {
                if (LocalDebugMode.current) {
                    Text(
                        text = "[$noiseControlModeValue][${targetMode.intValue}][strength = ${targetStrength.intValue}]\nmodeWidth = ${modeWidth}\noffset = ${offset.value}\nstarts = $starts",
                        color = Color.Red.copy(0.85f),
                        modifier = Modifier.zIndex(999f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layerBackdrop(backdrop)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onGloballyPositioned {
                                with(density) {
                                    iconRowHeight.value = it.size.height.toDp()
                                    width.value = it.size.width.toDp()
                                }
                            }
                    ) {
                        ListeningOption.entries.forEach { option ->
                            if (option == ListeningOption.ADAPTIVE) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(widths.getValue(option).dp)
                                        .pointerInput(Unit) {
                                            detectTapGestures { tapOffset ->
                                                if (currentMode != option.command) {
                                                    onNoiseControlModeChanged(option.command)
                                                } else if (currentTargetAdaptiveTravel > 0f) {
                                                    val tapXInDp = with(density) { tapOffset.x.toDp().value }
                                                    val thumbLeftEdge = tapXInDp - (currentTargetModeWidth / 2f)
                                                    onAdaptiveStrengthChanged(
                                                        ((thumbLeftEdge / currentTargetAdaptiveTravel) * 100f)
                                                            .roundToInt()
                                                            .coerceIn(0, 100)
                                                    )
                                                }
                                            }
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(backgroundColor, shapeOf(option))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .background(
                                                if (noiseControlModeValue == option.command) MaterialTheme.colorScheme.surfaceBright else Color.Transparent,
                                                RoundedCornerShape(percent = 100)
                                            )
                                            .zIndex(999f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AnimatedVisibility(
                                            visible = noiseControlModeValue == option.command,
                                            enter = fadeIn(),
                                            exit = fadeOut(),
                                            modifier = Modifier.padding(start = 16.dp)
                                        ) {
                                            Icon(
                                                imageVector = LocalIcons.current.CircleDotted,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        AnimatedVisibility(
                                            visible = noiseControlModeValue != option.command,
                                            enter = fadeIn(),
                                            exit = fadeOut(),
                                        ) {
                                            Icon(
                                                painter = painterResource(option.icon),
                                                contentDescription = if (showLabels) null else stringResource(option.label),
                                                modifier = Modifier.size(36.dp),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }

                                        Spacer(modifier = Modifier.weight(1f))

                                        AnimatedVisibility(
                                            visible = noiseControlModeValue == option.command,
                                            enter = fadeIn(),
                                            exit = fadeOut(),
                                            modifier = Modifier.padding(end = 16.dp)
                                        ) {
                                            Icon(
                                                imageVector = LocalIcons.current.Circle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(widths.getValue(option).dp)
                                        .background(backgroundColor, shapeOf(option))
                                        .pointerInput(Unit) {
                                            detectTapGestures {
                                                onNoiseControlModeChanged(option.command)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    this@Row.AnimatedVisibility(
                                        visible = noiseControlModeValue != option.command,
                                        enter = fadeIn(),
                                        exit = fadeOut()
                                    ) {
                                        Icon(
                                            painter = painterResource(option.icon),
                                            contentDescription = if (showLabels) null else stringResource(option.label),
                                            modifier = Modifier.size(36.dp),
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showLabels) {
                        Row (
                            modifier = Modifier
                                .background(
                                    if (design.colorStyle == ColorStyle.Custom) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer
                                ), // else backdrop doesn't work
                        ) {
                            ListeningOption.entries.forEach { option ->
                                Text(
                                    text = stringResource(option.label),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(widths.getValue(option).dp),
                                    minLines = if (option == ListeningOption.CANCELLATION) 2 else 1,
                                    maxLines = if (option == ListeningOption.CANCELLATION) 2 else 1,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = with(density) { offset.value.coerceAtLeast(0f).dp.toPx() }
                            scaleX = 1f + tapProgress.value * 0.3f + (stretch.value * 0.6f)
                            scaleY = 1f + tapProgress.value * 0.3f - (stretch.value * 0.3f)
                        }
                        .width(modeWidth.dp)
                        .height(iconRowHeight.value)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    isDragging = true
                                    velocityTracker.resetTracking()
                                    animationCoroutineScope.launch {
                                        tapProgress.animateTo(1f)
                                    }
                                },
                                onDragEnd = {
                                    isDragging = false

                                    val finalTarget = currentOffsetFor(currentMode, currentStrength)

                                    animationCoroutineScope.launch {
                                        stretch.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioHighBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    animationCoroutineScope.launch { tapProgress.animateTo(0f) }
                                    animationCoroutineScope.launch { offset.animateTo(finalTarget) }
                                    velocityTracker.resetTracking()
                                },
                                onDragCancel = {
                                    isDragging = false
                                    animationCoroutineScope.launch {
                                        stretch.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioHighBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    animationCoroutineScope.launch { offset.animateTo(0f) }
                                    animationCoroutineScope.launch { tapProgress.animateTo(0f) }
                                    velocityTracker.resetTracking()
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                val velocityPx = velocityTracker.calculateVelocity().x
                                val rawSensitivity = sqrt(abs(velocityPx) / 50f)

                                val targetStretch = (rawSensitivity / 10f).coerceIn(0f, 1f)

                                animationCoroutineScope.launch {
                                    stretch.animateTo(
                                        targetValue = targetStretch,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }

                                val newOffset = offset.value + dragAmount.toDp().value
                                val maxTravel = (currentWidth - currentModeWidth).coerceAtLeast(0f)
                                val safeOffset = newOffset.coerceIn(0f, maxTravel)

                                animationCoroutineScope.launch {
                                    offset.snapTo(safeOffset)
                                }
                            }
                        }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { RoundedCornerShape(percent = 100) },
                            effects = {
                                lens(
                                    refractionHeight = 12.dp.toPx(),
                                    refractionAmount = 36.dp.toPx(),
                                    depthEffect = true,
                                    chromaticAberration = true
                                )
                            },
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(noiseControlModeValue) { mode ->
                        val option = ListeningOption.entries.firstOrNull { it.command == mode } ?: ListeningOption.ADAPTIVE
                        Icon(
                            painter = painterResource(option.icon),
                            contentDescription = stringResource(option.label),
                            modifier = Modifier
                                .size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
fun NoiseControlSettingsPreview() {
    val showOffListeningMode = remember { mutableStateOf(false) }
    val mode = remember { mutableIntStateOf(2) }
    val strength = remember { mutableIntStateOf(30) }
    val debug = remember { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalDebugMode provides debug.value
    ) {
        LibrePodsTheme(
            darkTheme = true,
            design = Design(
                system = DesignSystem.Apple,
            ),
            fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.Inter)
        ) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .fillMaxSize()
                    .padding(vertical = 32.dp, horizontal = 16.dp)
            ) {
                Box(
                    modifier = Modifier.align(Alignment.Center)
                ){
                    NoiseControlSettings(
                        modifier = Modifier.height(120.dp),
                        modes = visibleModes(showOffListeningMode.value, true, null),
                        noiseControlModeValue = mode.intValue,
                        onNoiseControlModeChanged = { mode.intValue = it },
                        adaptiveStrength = strength.intValue,
                        onAdaptiveStrengthChanged = { strength.intValue = it }
                    )
                }

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row {
                        StyledButton(onClick = { debug.value = !debug.value }) {
                            Text(
                                text = "debug (${debug.value})",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StyledButton(onClick = {
                            showOffListeningMode.value = !showOffListeningMode.value
                        }) {
                            Text(
                                text = "allow off (${showOffListeningMode.value})",
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(text = "trigger external changes (other device or stem press):", color = MaterialTheme.colorScheme.onSurface)

                    Spacer(modifier = Modifier.height(4.dp))

                    Row {
                        AnimatedVisibility(
                            visible = showOffListeningMode.value,
                            enter = expandHorizontally { 0 } + fadeIn(),
                            exit = fadeOut() + shrinkHorizontally { 0 }
                        ) {
                            StyledButton(onClick = { mode.intValue = 1 }) {
                                Text(text = "off", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        StyledButton(onClick = { mode.intValue = 3 }) {
                            Text(text = "transparency", color = MaterialTheme.colorScheme.onSurface)
                        }
                        StyledButton(onClick = { mode.intValue = 4 }) {
                            Text(text = "adaptive", color = MaterialTheme.colorScheme.onSurface)
                        }
                        StyledButton(onClick = { mode.intValue = 2 }) {
                            Text(text = "anc", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val sliderValue = remember { mutableFloatStateOf(strength.intValue.toFloat()) }

                    LaunchedEffect(strength.intValue) {
                        sliderValue.floatValue = strength.intValue.toFloat()
                    }

                    LaunchedEffect(Unit) {
                        snapshotFlow { sliderValue.floatValue.toInt() }
                            .debounce(50.milliseconds)
                            .collect {
                                sliderValue.floatValue = it.toFloat()
                                strength.intValue = it
                            }
                    }

                    StyledSlider(
                        label = "adaptive strength",
                        value = sliderValue.floatValue,
                        onValueChange = { sliderValue.floatValue = it },
                        valueRange = 0f..100f,
                        independent = true
                    )
                }
            }
        }
    }
}
