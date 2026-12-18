package me.kavishdevar.librepods.presentation.overlays

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.view.TextureView
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.R
import me.kavishdevar.librepods.core.devices.Battery
import me.kavishdevar.librepods.core.devices.BatteryComponent
import me.kavishdevar.librepods.data.app.OverlayBackgroundColor
import me.kavishdevar.librepods.data.app.ProximityCardSettings
import me.kavishdevar.librepods.data.app.resolve
import me.kavishdevar.librepods.presentation.components.apple.BatteryIndicator
import me.kavishdevar.librepods.presentation.components.apple.DeviceBattery
import me.kavishdevar.librepods.presentation.components.apple.ChargeGauge
import me.kavishdevar.librepods.presentation.components.apple.pairedReading
import me.kavishdevar.librepods.presentation.components.apple.reading
import me.kavishdevar.librepods.presentation.design.LocalAccessibilitySettings
import me.kavishdevar.librepods.presentation.components.primitives.MaterialButtonStyle
import me.kavishdevar.librepods.presentation.components.primitives.StyledButton
import me.kavishdevar.librepods.presentation.icons.LocalIcons
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import android.view.Surface as AndroidSurface
import me.kavishdevar.librepods.core.R as coreR

@SuppressLint("LocalContextResourcesRead", "LocalContextConfigurationRead")
@Composable
fun ProximityCardContent(
    name: String,
    batteries: Set<Battery>,
    settings: ProximityCardSettings,

    @DrawableRes primaryImageRes: Int = coreR.drawable.img_airpods_pro_3_buds,
    @DrawableRes caseImageRes: Int? = null,
    @RawRes videoResId: Int = coreR.raw.airpods_pro_2_prox_loop,

    cardState: ProximityCardState,
    onConnect: () -> Unit,
    onClosed: () -> Unit,
    airPodsConnected: Boolean = false
) {
    val reduceMotion = LocalAccessibilitySettings.current.reduceMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()
    val visibilityState = remember {
        MutableTransitionState(false)
    }

    LaunchedEffect(cardState) {
        visibilityState.targetState = cardState == ProximityCardState.VISIBLE
    }

    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState) {
        if (cardState == ProximityCardState.CLOSED && visibilityState.isIdle && !visibilityState.currentState) {
            onClosed()
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }

    val backgroundColor = settings.backgroundColor.resolve().copy(alpha = settings.backgroundAlpha)

    val darkTheme = backgroundColor.luminance() < 0.5f
    val textColor = if (settings.backgroundColor is OverlayBackgroundColor.Default) if (darkTheme) Color.White else Color.Black else contentColorFor(backgroundColor)

    val context = LocalContext.current

    val themedVideo = remember(darkTheme, videoResId) {
        val config = Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (darkTheme) Configuration.UI_MODE_NIGHT_YES
                else Configuration.UI_MODE_NIGHT_NO
        }

        val themedContext = context.createConfigurationContext(config)

        themedContext.resources.getIdentifier(
            context.resources.getResourceEntryName(videoResId),
            "raw",
            context.packageName
        )
    }

    val draggableState = rememberDraggableState { delta ->
        coroutineScope.launch {
            val newOffset = (offsetY.value + delta).coerceAtLeast(0f)
            offsetY.snapTo(newOffset)
        }
    }

    val density = LocalDensity.current

    val widthDp = with(density) { settings.width.toDp() }
    val heightDp = with(density) { settings.height.toDp() }
    val borderRadiusDp = with(density) { settings.borderRadius.toDp() }

    val shape = RoundedCornerShape(borderRadiusDp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visibleState = visibilityState,
            enter = if (reduceMotion) androidx.compose.animation.EnterTransition.None else slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 300)
            ),
            exit = if (reduceMotion) androidx.compose.animation.ExitTransition.None else slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 250)
            )
        ) {
            Surface(
                modifier = Modifier
                    .width(widthDp)
                    .height(heightDp)
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = draggableState,
                        onDragStopped = { velocity ->
                            coroutineScope.launch {
                                if (offsetY.value > 120f || velocity > 1000f) {
                                    if (!reduceMotion) offsetY.animateTo(600f, tween(150))
                                    onClosed()
                                } else {
                                    offsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                                }
                            }
                        }
                    )
                    .clip(shape)
                    .background(backgroundColor)
                    .then(
                        if (settings.borderWidth > 0f) {
                            Modifier.border(settings.borderWidth.dp, textColor.copy(0.2f), shape)
                        } else {
                            Modifier
                        }
                    ),
                color = backgroundColor,
                shape = shape
            ) {
                if (settings.showCloseButton){
                    Box(Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = LocalIcons.current.Close,
                            contentDescription = stringResource(R.string.hide_prox_card),
                            tint = textColor,
                            modifier = Modifier
                                .clickable(
                                    onClick = {
                                        coroutineScope.launch {
                                            if (!reduceMotion) offsetY.animateTo(600f, tween(150))
                                            onClosed()
                                        }
                                    }
                                )
                                .align(Alignment.TopEnd)
                                .offset(x = (-24).dp, y = 24.dp)
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(textColor.copy(alpha = 0.2f))
                                .padding(10.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor,
                        maxLines = 2,
                        softWrap = true,
                        modifier = Modifier.padding(horizontal = 32.dp),
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (settings.useVideo && !reduceMotion) {
                            VideoBatteryLayout(batteries, themedVideo, textColor)
                        } else {
                            DeviceBattery(primaryImageRes, caseImageRes, batteries, paired = true, text = textColor)
                        }
                    }

                    AnimatedVisibility(settings.showConnectButton && !airPodsConnected) {
                        StyledButton(
                            onClick = onConnect,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            materialButtonStyle = MaterialButtonStyle.Outlined
                        ) {
                            Text(
                                text = stringResource(R.string.connect),
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoBatteryLayout(
    batteryList: Set<Battery>,
    @RawRes videoResId: Int,
    textColor: Color
) {
    val headsetBattery = batteryList.find { it.component == BatteryComponent.HEADSET }

    Column(
        modifier = Modifier
            .widthIn(max = 350.dp)
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            LoopingVideoView(
                videoResId = videoResId,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (headsetBattery != null) {
            ChargeGauge(headsetBattery, textColor)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                ChargeGauge(batteryList.pairedReading(), textColor)
                ChargeGauge(batteryList.reading(BatteryComponent.CASE), textColor)
            }
        }
    }
}

@Composable
fun LoopingVideoView(
    @RawRes videoResId: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isVideoReady by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableFloatStateOf(16f / 9f) }

    LaunchedEffect(videoResId) {
        val retriever = MediaMetadataRetriever()
        try {
            val afd = context.resources.openRawResourceFd(videoResId)
            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull()
            if (w != null && h != null && h > 0f) {
                aspectRatio = w / h
            }
        } catch (_: Exception) {
        } finally {
            retriever.release()
        }
    }

    AndroidView(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .alpha(if (isVideoReady) 1f else 0f),
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var mediaPlayer: MediaPlayer? = null

                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val surface = AndroidSurface(surfaceTexture)
                        mediaPlayer = MediaPlayer().apply {
                            val uri = Uri.parse("android.resource://${ctx.packageName}/$videoResId")
                            setDataSource(ctx, uri)
                            setSurface(surface)
                            surface.release()
                            isLooping = true
                            setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    isVideoReady = true
                                }
                                false
                            }
                            setOnPreparedListener { mp ->
                                mp.start()
                            }
                            prepareAsync()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        mediaPlayer?.release()
                        mediaPlayer = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                        if (!isVideoReady) isVideoReady = true
                    }
                }
            }
        }
    )
}
