package com.rajatxo.coral.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.rajatxo.coral.R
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

    var dragDirection: Int? by remember { mutableStateOf(null) }
    var totalDragX by remember { mutableStateOf(0f) }
    var totalDragY by remember { mutableStateOf(0f) }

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
                detectDragGestures(
                    onDragStart = {
                        dragDirection = null
                        totalDragX = 0f
                        totalDragY = 0f
                        scope.launch { scale.snapTo(0.96f) }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y

                        if (dragDirection == null) {
                            if (abs(totalDragX) > 20f || abs(totalDragY) > 20f) {
                                dragDirection = if (abs(totalDragX) > abs(totalDragY)) 0 else 1
                            }
                        }

                        when (dragDirection) {
                            0 -> scope.launch { offsetX.snapTo(totalDragX) }
                            1 -> {
                                if (totalDragY < 0) {
                                    scope.launch { offsetY.snapTo(totalDragY * 0.4f) }
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        scope.launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                        when (dragDirection) {
                            0 -> {
                                if (abs(totalDragX) > screenWidthPx * 0.4f) {
                                    val target = if (totalDragX < 0) -screenWidthPx else screenWidthPx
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
                                if (totalDragY < -30f) {
                                    scope.launch {
                                        offsetY.animateTo(-maxSwipeUpPx * 2f, tween(200))
                                        onExpand()
                                        // Reset so the capsule is visible again when the player closes.
                                        offsetY.snapTo(0f)
                                    }
                                } else {
                                    scope.launch {
                                        offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                            offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                            offsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                    }
                )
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
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpand,
                    onLongClick = onLongPress
                )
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
                    iconRes = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = { playback.playPause() }
                )
                Spacer(Modifier.width(8.dp))
                MiniButton(
                    iconRes = R.drawable.ic_next,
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
    iconRes: Int,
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
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = MiniInk,
            modifier = Modifier.size(20.dp),
        )
    }
}
