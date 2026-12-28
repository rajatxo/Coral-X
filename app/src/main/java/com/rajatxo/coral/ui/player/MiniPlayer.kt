package com.rajatxo.coral.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.rajatxo.coral.ui.icons.CoralXIcons
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.foundation.LocalGlassBackdrop
import com.rajatxo.coral.ui.theme.CalSansFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val MiniInk = Color(0xFF1C1C1E)

private val MiniFallbackSurface = Brush.verticalGradient(
    colors = listOf(Color.White, Color(0xFFD8D8DC))
)

private val MiniSurfaceSheen = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.30f),
    0.55f to Color.Transparent,
    1f to Color.Transparent,
)

private val MiniRimLight = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.95f),
    0.5f to Color.White.copy(alpha = 0.18f),
    1f to Color.White.copy(alpha = 0.55f),
)

/**
 * ★ MiniPlayer — Lutea-style white frosted-glass capsule.
 *
 * Layout: [circular cover art] [title + artist] [play/pause] [next]
 *
 * Gestures:
 *   - Tap → opens FullPlayer (onExpand callback)
 *   - Swipe UP → opens FullPlayer
 *   - Swipe LEFT/RIGHT → dismisses (pauses + hides)
 *
 * Uses PlaybackConnection for playback state — no params needed.
 *
 * @param onExpand Called when the user taps or swipes up to open the full player.
 * @param onDismiss Called when the user swipes the mini player away.
 */
@Composable
fun MiniPlayer(
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val playback = PlaybackConnection
    val song by playback.currentSong.collectAsState()
    val isPlaying by playback.isPlaying.collectAsState()

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenWidthPx = with(density) {
        LocalConfiguration.current.screenWidthDp.dp.toPx()
    }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }

    val maxSwipeUpPx = with(density) { 60.dp.toPx() }
    val swipeUpThresholdPx = with(density) { 24.dp.toPx() }

    // ★ Read Cynthia customization prefs — arc dial changes apply LIVE
    val miniPlayerCustom by com.rajatxo.coral.data.prefs.CynthiaMiniPlayerCustomization
        .customization.collectAsState()
    val pillShape: Shape = miniPlayerCustom.shape.toComposeShape(miniPlayerCustom.cornerRadiusDp, miniPlayerCustom.widthDp)

    // ★ Read the glass backdrop from the scaffold (for real frosted-glass blur)
    val backdrop = LocalGlassBackdrop.current
    val context = LocalContext.current

    val glassSurface = if (backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { pillShape },
            effects = { blur(16.dp.toPx()) },
            onDrawSurface = {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.80f),
                            Color.White.copy(alpha = 0.64f),
                        )
                    )
                )
                drawRect(brush = MiniSurfaceSheen)
            },
        )
    } else {
        Modifier.background(brush = MiniFallbackSurface, shape = pillShape)
    }

    // ★ Wrap the mini player in CountdownLongPress for the 3-2-1 timer.
    // Bubble appears ABOVE the mini player (TopStart) since it's on the left side.
    com.rajatxo.coral.ui.components.CountdownLongPress(
        onLongPressComplete = onLongPress,
        bubblePosition = com.rajatxo.coral.ui.components.BubblePosition.TopStart
    ) {
    Box(
        modifier = Modifier
            .padding(vertical = 4.dp)
            .graphicsLayer {
                // ★ Base position from Cynthia prefs + drag offset on top
                val baseX = miniPlayerCustom.offsetX
                val baseY = miniPlayerCustom.offsetY
                translationX = baseX + offsetX.value
                translationY = baseY + offsetY.value.coerceAtLeast(-maxSwipeUpPx)
                val s = scale.value
                scaleX = s
                scaleY = s
                alpha = (1f - abs(offsetX.value) / screenWidthPx).coerceIn(0f, 1f) *
                    (1f - (abs(offsetY.value) / maxSwipeUpPx)).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                // One pointer handler for tap / swipe-up / swipe-away. Child
                // play/next buttons consume their own events, so only an
                // unconsumed short press expands the player.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downConsumed = down.isConsumed
                    val downTime = down.uptimeMillis
                    var totalX = 0f
                    var totalY = 0f
                    var dragAxis: Int? = null // 0 = horizontal, 1 = vertical
                    var upChange: androidx.compose.ui.input.pointer.PointerInputChange? = null
                    var canceled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            canceled = true
                            break
                        }
                        if (!change.pressed) {
                            upChange = change
                            break
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        if (dragAxis == null &&
                            (abs(totalX) > viewConfiguration.touchSlop || abs(totalY) > viewConfiguration.touchSlop)
                        ) {
                            dragAxis = if (abs(totalX) > abs(totalY)) 0 else 1
                            scope.launch { scale.animateTo(0.96f, tween(90)) }
                        }
                        when (dragAxis) {
                            0 -> {
                                change.consume()
                                scope.launch { offsetX.snapTo(totalX) }
                            }
                            1 -> {
                                change.consume()
                                if (totalY < 0f) {
                                    scope.launch { offsetY.snapTo(totalY * 0.4f) }
                                }
                            }
                        }
                    }
                    if (canceled) {
                        scope.launch {
                            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                            offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                            offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                        return@awaitEachGesture
                    }
                    when (dragAxis) {
                        null -> {
                            val up = upChange
                            val isTap = !downConsumed && up != null && !up.isConsumed &&
                                up.uptimeMillis - downTime <= viewConfiguration.longPressTimeoutMillis
                            if (isTap) onExpand()
                        }
                        0 -> {
                            scope.launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            if (abs(totalX) > screenWidthPx * 0.4f) {
                                val target = if (totalX < 0) -screenWidthPx else screenWidthPx
                                scope.launch {
                                    offsetX.animateTo(target, tween(200))
                                    onDismiss()
                                    delay(100)
                                    offsetX.snapTo(0f)
                                }
                            } else {
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                }
                            }
                        }
                        1 -> {
                            scope.launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            if (totalY < -swipeUpThresholdPx) {
                                scope.launch {
                                    offsetY.animateTo(-maxSwipeUpPx * 2f, tween(180))
                                    onExpand()
                                    // Keep the capsule hidden while the full player slides in,
                                    // then reset so it is visible as soon as the player closes.
                                    delay(350)
                                    offsetY.snapTo(0f)
                                }
                            } else {
                                scope.launch {
                                    offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .width(miniPlayerCustom.widthDp.dp)
                .height(miniPlayerCustom.heightDp.dp)
                .shadow(elevation = 6.dp, shape = pillShape, clip = true)
                .clip(pillShape)
                .then(glassSurface)
                .border(width = 0.8.dp, brush = MiniRimLight, shape = pillShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // --- Circular cover art ---
                val artUri = song?.albumArtUri
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2A2A2A))
                        .border(0.8.dp, MiniInk.copy(alpha = 0.10f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (artUri != null) {
                        val request = remember(artUri) {
                            ImageRequest.Builder(context)
                                .data(artUri)
                                .size(Size(160, 160))
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // --- Title + artist ---
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "",
                        color = MiniInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = CalSansFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song?.artist ?: "",
                        color = MiniInk.copy(alpha = 0.68f),
                        fontSize = 12.sp,
                        fontFamily = CalSansFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                MiniButton(
                    icon = if (isPlaying) CoralXIcons.PauseFilled else CoralXIcons.PlayFilled,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = { playback.playPause() }
                )
                Spacer(Modifier.width(8.dp))
                MiniButton(
                    icon = CoralXIcons.ForwardFill,
                    contentDescription = "Next",
                    onClick = { playback.next() }
                )
            }
        }
    }
    }
}

@Composable
private fun MiniButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MiniInk.copy(alpha = 0.06f))
            .border(0.6.dp, MiniInk.copy(alpha = 0.10f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MiniInk,
            modifier = Modifier.size(20.dp),
        )
    }
}
