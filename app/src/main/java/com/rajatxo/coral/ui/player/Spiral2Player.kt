package com.rajatxo.coral.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.rajatxo.coral.data.store.FavouriteStore
import com.rajatxo.coral.data.store.PlaylistStore
import com.rajatxo.coral.domain.model.Song
import com.rajatxo.coral.playback.LoopMode
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.icons.CoralXIcons
import com.rajatxo.coral.ui.screens.LyricsScreen
import com.rajatxo.coral.ui.screens.PlayerPanelHeader
import com.rajatxo.coral.ui.screens.QueueScreen
import com.rajatxo.coral.ui.theme.CalSansFamily
import com.rajatxo.coral.util.CoralPalette
import com.rajatxo.coral.util.PaletteCache
import com.rajatxo.coral.util.extractPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * ★ Spiral2Player — Luma-style immersive Now Playing.
 *
 * Visual language adapted from GimGyumin/Luma-Music's iOS Now Playing screen
 * (ported to native Compose, no code shared):
 *   1. Full-bleed square sleeve at the top, fading into a blurred artwork
 *      backdrop and a dark control shade.
 *   2. Grip handle at top centre; drag down anywhere or press back to dismiss.
 *   3. Track info row at 54.65% height: title + artist, favourite star and menu.
 *   4. Progress scrubber + elapsed / −remaining labels at 63.2%.
 *   5. Large plain-white transport (prev · play/pause · next) at 74.65%.
 *   6. System media volume slider at 85.2%.
 *   7. Bottom toolbar (lyrics · loop · queue) at 91%.
 *
 * All vertical positions derive from viewport fractions and collapse toward
 * the bottom on short windows (same min() chain as Luma's player metrics), so
 * the rows never collide in a floating window.
 *
 * Lutea lyrics page (word-by-word, no extra controls), queue page and the
 * system back handling are preserved.
 */
@Composable
fun Spiral2Player(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val playback = PlaybackConnection
    val song by playback.currentSong.collectAsState()
    val isPlaying by playback.isPlaying.collectAsState()
    val positionMs by playback.positionMs.collectAsState()
    val durationMs by playback.durationMs.collectAsState()
    val loopMode by playback.loopMode.collectAsState()
    val shuffleEnabled by playback.shuffleEnabled.collectAsState()
    val favourites by FavouriteStore.favourites.collectAsState()
    val playlists by PlaylistStore.playlists.collectAsState()
    val currentSong = song
    val isFavourite = currentSong != null && currentSong.id in favourites

    // ─── Poll playback position every 200ms while playing ───────────
    LaunchedEffect(isPlaying) {
        while (true) {
            playback.pollPosition()
            delay(if (isPlaying) 200L else 1000L)
        }
    }

    PlayerLightSystemBars()

    // ─── Palette fallback behind the blurred sleeve (instant from cache) ───
    val artUri = currentSong?.albumArtUri
    var palette by remember(artUri) {
        mutableStateOf(PaletteCache.get(artUri) ?: CoralPalette.Default)
    }
    LaunchedEffect(artUri) {
        if (artUri != null && PaletteCache.get(artUri) == null) {
            extractPalette(context, artUri)?.let {
                palette = it
                PaletteCache.put(artUri, it)
            }
        }
    }

    // ─── Drag-down-to-dismiss (15% threshold, bg fades with drag) ──
    val dismissDragY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    // ─── Lyrics / queue overlay state ───────────────────────────────
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }

    // System back closes lyrics/queue first, then the player — never the app.
    BackHandler {
        when {
            showLyrics -> showLyrics = false
            showQueue -> showQueue = false
            else -> onDismiss()
        }
    }

    // ─── System media volume ────────────────────────────────────────
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumeFraction by remember {
        mutableFloatStateOf(
            (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
                .coerceIn(0f, 1f)
        )
    }
    DisposableEffect(audioManager, context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                volumeFraction = (
                    audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                ).coerceIn(0f, 1f)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val dismissThreshold = screenHeightPx * 0.15f

        val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        // Luma's portrait metric chain: bottom-anchored rows lift each row above
        // it, and every row is capped by its nominal viewport fraction.
        val footerCenter = minOf(maxHeight * 0.9105f, maxHeight - bottomInset - 32.dp)
        val volumeCenter = minOf(maxHeight * 0.852f, footerCenter - 46.dp)
        val transportCenter = minOf(maxHeight * 0.7465f, volumeCenter - 70.dp)
        val scrubberTop = minOf(maxHeight * 0.632f, transportCenter - 92.dp)
        val infoTop = minOf(maxHeight * 0.5465f, scrubberTop - 56.dp).coerceAtLeast(0.dp)
        val coverSide = minOf(maxWidth, infoTop)

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Whole player translates + fades during drag-down.
                .graphicsLayer {
                    translationY = dismissDragY.value
                    alpha = (1f - (dismissDragY.value / dismissThreshold)).coerceIn(0f, 1f)
                }
                .drawWithContent {
                    drawRect(Color.Black)
                    drawContent()
                }
                .pointerInput(showLyrics, showQueue, screenHeightPx) {
                    if (!showLyrics && !showQueue) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dismissDragY.value > dismissThreshold) {
                                    coroutineScope.launch {
                                        dismissDragY.animateTo(
                                            targetValue = screenHeightPx,
                                            animationSpec = tween(200)
                                        )
                                        onDismiss()
                                    }
                                } else {
                                    coroutineScope.launch {
                                        dismissDragY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(150)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    dismissDragY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(150)
                                    )
                                }
                            },
                            onVerticalDrag = { _, dragAmount ->
                                coroutineScope.launch {
                                    dismissDragY.snapTo(
                                        (dismissDragY.value + dragAmount).coerceAtLeast(0f)
                                    )
                                }
                            }
                        )
                    }
                }
        ) {
            // ─── (1) Blurred artwork backdrop + palette + control shade ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.secondary, palette.tertiary, Color.Black)
                        )
                    )
            )
            if (artUri != null) {
                val blurRequest = remember(artUri) {
                    ImageRequest.Builder(context)
                        .data(artUri)
                        .size(Size(540, 540))
                        .build()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                        }
                        .blur(96.dp)
                ) {
                    AsyncImage(
                        model = blurRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            // Darker lower field so white controls stay readable on bright art.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.08f),
                            0.45f to Color.Black.copy(alpha = 0.20f),
                            0.55f to Color.Black.copy(alpha = 0.48f),
                            0.62f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.78f),
                        )
                    )
            )

            if (!showLyrics && !showQueue) {
                // ─── (2) Sharp full-bleed square sleeve with bottom fade ──
                if (artUri != null && coverSide > 0.dp) {
                    val coverRequest = remember(artUri) {
                        ImageRequest.Builder(context)
                            .data(artUri)
                            .size(Size(1080, 1080))
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .size(coverSide)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                // Same fade stops as Luma's sleeve mask.
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Black,
                                        0.72f to Color.Black,
                                        0.82f to Color.Black.copy(alpha = 0.85f),
                                        0.96f to Color.Black.copy(alpha = 0.15f),
                                        1f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                    ) {
                        AsyncImage(
                            model = coverRequest,
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // ─── (3) Title / artist + favourite star + more menu ──
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .offset(y = infoTop)
                        .padding(start = 32.dp, end = 26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong?.title ?: "Not playing",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontFamily = CalSansFamily,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .basicMarquee(initialDelayMillis = 1_200, velocity = 40.dp)
                        )
                        Text(
                            text = currentSong?.artist.orEmpty(),
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 20.sp,
                            fontFamily = CalSansFamily,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    currentSong?.let { FavouriteStore.toggle(it.id) }
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFavourite) CoralXIcons.StarFull else CoralXIcons.StarOutline,
                            contentDescription = if (isFavourite) {
                                "Remove from favourites"
                            } else {
                                "Add to favourites"
                            },
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    var trackMenuOpen by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { if (currentSong != null) trackMenuOpen = true }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CoralXIcons.MoreHorizontal,
                            contentDescription = "More options",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        DropdownMenu(
                            expanded = trackMenuOpen,
                            onDismissRequest = { trackMenuOpen = false },
                            modifier = Modifier.background(Color(0xFF1F1F1F)),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isFavourite) "Remove from favourites" else "Add to favourites",
                                        color = Color.White,
                                    )
                                },
                                onClick = {
                                    currentSong?.let { FavouriteStore.toggle(it.id) }
                                    trackMenuOpen = false
                                },
                            )
                            playlists.forEach { playlist ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Add to ${playlist.name}",
                                            color = Color.White,
                                        )
                                    },
                                    onClick = {
                                        currentSong?.let {
                                            PlaylistStore.addSongToPlaylist(playlist.id, it.id)
                                        }
                                        trackMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ─── (4) Scrubber + time / format / −remaining ──
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset(y = scrubberTop.coerceAtLeast(0.dp))
                    .padding(horizontal = 32.dp),
            ) {
                    val progress = if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    } else 0f
                    var isDragging by remember { mutableStateOf(false) }
                    var dragFraction by remember { mutableFloatStateOf(0f) }
                    var seekBarWidthPx by remember { mutableFloatStateOf(1f) }
                    val displayProgress = if (isDragging) dragFraction else progress
                    val trackHeight by animateDpAsState(
                        targetValue = if (isDragging) 12.dp else 7.dp,
                        animationSpec = tween(180),
                        label = "seekTrackHeight",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .onSizeChanged {
                                seekBarWidthPx = it.width.toFloat().coerceAtLeast(1f)
                            }
                            .pointerInput(durationMs) {
                                if (durationMs <= 0L) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        dragFraction = (offset.x / seekBarWidthPx).coerceIn(0f, 1f)
                                    },
                                    onDragEnd = {
                                        if (isDragging) {
                                            playback.seekTo((dragFraction * durationMs).toLong())
                                            isDragging = false
                                        }
                                    },
                                    onDragCancel = { isDragging = false },
                                    onDrag = { change, _ ->
                                        dragFraction = (change.position.x / seekBarWidthPx).coerceIn(0f, 1f)
                                    }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(trackHeight)
                                .clip(RoundedCornerShape(trackHeight / 2))
                                .align(Alignment.CenterStart)
                                .background(Color.White.copy(alpha = 0.16f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(displayProgress)
                                .height(trackHeight)
                                .clip(RoundedCornerShape(trackHeight / 2))
                                .align(Alignment.CenterStart)
                                .background(Color.White)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val elapsedMs = if (isDragging) {
                        (dragFraction * durationMs).toLong()
                    } else {
                        positionMs
                    }
                    val remainingMs = (durationMs - elapsedMs).coerceAtLeast(0L)
                    val hasDuration = durationMs > 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (hasDuration) formatTime(elapsedMs) else "--:--",
                            style = ClockTextStyle,
                            color = Color.White.copy(alpha = 0.62f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasDuration) {
                                val label = audioFormatLabel(currentSong)
                                if (label != null) {
                                    FormatPill(label)
                                }
                            }
                        }
                        Text(
                            text = if (hasDuration) "−" + formatTime(remainingMs) else "--:--",
                            style = ClockTextStyle,
                            color = Color.White.copy(alpha = 0.62f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // ─── (5) Transport: prev · play/pause · next ──
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.73f)
                        .offset(y = (transportCenter - 44.dp).coerceAtLeast(0.dp))
                        .height(88.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportButton(
                        size = 64.dp,
                        icon = CoralXIcons.BackwardFill,
                        iconSize = 28.dp,
                        contentDescription = "Previous",
                        onClick = {
                            playback.prev()
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                    )
                    TransportButton(
                        size = 88.dp,
                        icon = if (isPlaying) CoralXIcons.PauseFill else CoralXIcons.PlayFill,
                        iconSize = 46.dp,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        onClick = {
                            playback.playPause()
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                    )
                    TransportButton(
                        size = 64.dp,
                        icon = CoralXIcons.ForwardFill,
                        iconSize = 28.dp,
                        contentDescription = "Next",
                        onClick = {
                            playback.next()
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        },
                    )
                }

                // ─── (6) System media volume ──
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .offset(y = (volumeCenter - 18.dp).coerceAtLeast(0.dp))
                        .padding(horizontal = 32.dp)
                        .height(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CoralXIcons.VolumeDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    var isVolumeDragging by remember { mutableStateOf(false) }
                    var volumeWidthPx by remember { mutableFloatStateOf(1f) }
                    val volumeTrackHeight by animateDpAsState(
                        targetValue = if (isVolumeDragging) 14.dp else 7.dp,
                        animationSpec = tween(180),
                        label = "volumeTrackHeight",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .onSizeChanged {
                                volumeWidthPx = it.width.toFloat().coerceAtLeast(1f)
                            }
                            .pointerInput(maxVolume) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        isVolumeDragging = true
                                        val fraction = (offset.x / volumeWidthPx).coerceIn(0f, 1f)
                                        volumeFraction = fraction
                                        audioManager.setStreamVolume(
                                            AudioManager.STREAM_MUSIC,
                                            (fraction * maxVolume).roundToInt().coerceIn(0, maxVolume),
                                            0,
                                        )
                                    },
                                    onDragEnd = { isVolumeDragging = false },
                                    onDragCancel = { isVolumeDragging = false },
                                    onDrag = { change, _ ->
                                        val fraction = (change.position.x / volumeWidthPx).coerceIn(0f, 1f)
                                        volumeFraction = fraction
                                        audioManager.setStreamVolume(
                                            AudioManager.STREAM_MUSIC,
                                            (fraction * maxVolume).roundToInt().coerceIn(0, maxVolume),
                                            0,
                                        )
                                    }
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(volumeTrackHeight)
                                .clip(RoundedCornerShape(volumeTrackHeight / 2))
                                .align(Alignment.CenterStart)
                                .background(Color.White.copy(alpha = 0.13f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(volumeFraction.coerceIn(0f, 1f))
                                .height(volumeTrackHeight)
                                .clip(RoundedCornerShape(volumeTrackHeight / 2))
                                .align(Alignment.CenterStart)
                                .background(Color.White.copy(alpha = 0.60f))
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = CoralXIcons.VolumeUp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // ─── Panel header + lyrics/queue content (upper field) ──
                if (showLyrics || showQueue) {
                    PlayerPanelHeader(
                        onClose = {
                            showLyrics = false
                            showQueue = false
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(top = 28.dp),
                    )
                    val panelTop = topInset + 100.dp
                    val panelBottom = scrubberTop - (if (showQueue) 0.dp else 16.dp)
                    val panelHeight = (panelBottom - panelTop).coerceAtLeast(0.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .offset(y = panelTop)
                            .height(panelHeight),
                    ) {
                        if (showLyrics) {
                            LyricsScreen(
                                onClose = { showLyrics = false },
                                embedded = true,
                                bottomContentPadding = 8.dp,
                            )
                        }
                        if (showQueue) {
                            QueueScreen(
                                onClose = { showQueue = false },
                                embedded = true,
                                bottomContentPadding = 12.dp,
                            )
                        }
                    }
                }

                // ─── (7) Bottom toolbar: lyrics · output · queue ──
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .offset(y = (footerCenter - 27.dp).coerceAtLeast(0.dp))
                        .padding(horizontal = 30.dp)
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FooterButton(
                        modifier = Modifier.weight(1f),
                        active = showLyrics,
                        onClick = {
                            if (showLyrics) {
                                showLyrics = false
                            } else {
                                showQueue = false
                                showLyrics = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = CoralXIcons.QuoteBubble,
                            contentDescription = "Lyrics",
                            tint = if (showLyrics) Color.Black.copy(alpha = 0.72f)
                            else Color.White.copy(alpha = 0.60f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    FooterButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showLyrics = false
                            showQueue = false
                        },
                    ) {
                        Icon(
                            imageVector = CoralXIcons.MusicNote,
                            contentDescription = "Player",
                            tint = Color.White.copy(alpha = 0.68f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    FooterButton(
                        modifier = Modifier.weight(1f),
                        active = showQueue,
                        onClick = {
                            if (showQueue) {
                                showQueue = false
                            } else {
                                showLyrics = false
                                showQueue = true
                            }
                        },
                    ) {
                        Box(
                            modifier = Modifier.size(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CoralXIcons.QueueList,
                                contentDescription = "Queue",
                                tint = if (showQueue) Color.Black.copy(alpha = 0.72f)
                                else Color.White.copy(alpha = 0.60f),
                                modifier = Modifier.size(20.dp),
                            )
                            if (loopMode != LoopMode.OFF || shuffleEnabled) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 6.dp, y = (-6).dp)
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.56f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (loopMode != LoopMode.OFF) {
                                        Icon(
                                            imageVector = if (loopMode == LoopMode.ONE) {
                                                CoralXIcons.RepeatOneArrows
                                            } else {
                                                CoralXIcons.RepeatArrows
                                            },
                                            contentDescription = null,
                                            tint = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier.size(10.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = CoralXIcons.ShuffleArrows,
                                            contentDescription = null,
                                            tint = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier.size(10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ─── Grip handle (tap to close, same affordance as Luma) ──
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 4.dp)
                        .width(160.dp)
                        .height(44.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .width(60.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.60f))
                    )
                }
        }
    }
}

@Composable
private fun TransportButton(
    size: Dp,
    icon: ImageVector,
    iconSize: Dp,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glyphScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 90 else 260),
        label = "transportScale",
    )
    val discScale by animateFloatAsState(
        targetValue = if (pressed) 1f else 0.7f,
        animationSpec = tween(durationMillis = if (pressed) 90 else 260),
        label = "transportDisc",
    )
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .graphicsLayer {
                scaleX = glyphScale
                scaleY = glyphScale
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = discScale
                    scaleY = discScale
                }
                .background(
                    color = Color.White.copy(alpha = if (pressed) 0.14f else 0f),
                    shape = CircleShape,
                )
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun FooterButton(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.56f))
            )
        }
        content()
    }
}

/** Light status/nav bar icons while this always-dark player is up. */
@Composable
private fun PlayerLightSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        if (window == null) return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNav
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** Tabular clock style used by the 3-column scrubber time row. */
private val ClockTextStyle = TextStyle(
    fontFamily = CalSansFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    fontFeatureSettings = "tnum",
)

/** Centered file-format capsule shown between elapsed and remaining time. */
@Composable
private fun FormatPill(label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(width = 13.dp, height = 10.dp)) {
            val barWidth = 1.6.dp.toPx()
            val gap = 2.2.dp.toPx()
            val heights = listOf(0.45f, 1f, 0.7f, 0.55f)
            heights.forEachIndexed { i, fraction ->
                val h = size.height * fraction
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.72f),
                    topLeft = androidx.compose.ui.geometry.Offset(i * (barWidth + gap), size.height - h),
                    size = androidx.compose.ui.geometry.Size(barWidth, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f),
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CalSansFamily,
            maxLines = 1,
        )
    }
}

/** Derive a short file-format label from the song's URI extension. */
private fun audioFormatLabel(song: Song?): String? {
    val segment = song?.uri?.lastPathSegment ?: return null
    val ext = segment.substringAfterLast('.', "").uppercase()
    if (!Regex("[A-Z0-9]{2,5}").matches(ext)) return null
    return when (ext) {
        "M4A", "MP4" -> "AAC"
        else -> ext
    }
}

/** m:ss formatter — used for both elapsed and remaining times. */
private fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
