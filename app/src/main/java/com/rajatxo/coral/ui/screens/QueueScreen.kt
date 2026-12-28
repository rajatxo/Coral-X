package com.rajatxo.coral.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.rajatxo.coral.R
import com.rajatxo.coral.data.prefs.CrossfadeManager
import com.rajatxo.coral.data.store.FavouriteStore
import com.rajatxo.coral.data.store.PlaylistStore
import com.rajatxo.coral.domain.model.Song
import com.rajatxo.coral.playback.LoopMode
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.icons.CoralXIcons
import com.rajatxo.coral.ui.theme.CalSansFamily
import com.rajatxo.coral.ui.util.rememberCoverThemeColor

/**
 * Luma-style panel header shared by the queue and lyrics panels.
 *
 * 72dp cover thumbnail (tap closes the panel) + title/artist + favourite star
 * + overflow menu, aligned with Luma's `.lyricsHeader` track block.
 */
@Composable
fun PlayerPanelHeader(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentSong by PlaybackConnection.currentSong.collectAsState()
    val favourites by FavouriteStore.favourites.collectAsState()
    val playlists by PlaylistStore.playlists.collectAsState()
    val isFavourite = currentSong?.let { it.id in favourites } == true
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 26.dp)
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF2A2A2A))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val artUri = currentSong?.albumArtUri
            if (artUri != null) {
                AsyncImage(
                    model = artUri,
                    contentDescription = "Now Playing",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = currentSong?.title ?: "Not playing",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CalSansFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(initialDelayMillis = 1_200, velocity = 40.dp),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = currentSong?.artist.orEmpty(),
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = CalSansFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { currentSong?.let { FavouriteStore.toggle(it.id) } },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFavourite) CoralXIcons.StarFilled else CoralXIcons.Star,
                contentDescription = if (isFavourite) {
                    "Remove from favourites"
                } else {
                    "Add to favourites"
                },
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        var menuOpen by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (currentSong != null) menuOpen = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CoralXIcons.Ellipsis,
                contentDescription = "More options",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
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
                        menuOpen = false
                    },
                )
                playlists.forEach { playlist ->
                    DropdownMenuItem(
                        text = { Text("Add to ${playlist.name}", color = Color.White) },
                        onClick = {
                            currentSong?.let {
                                PlaylistStore.addSongToPlaylist(playlist.id, it.id)
                            }
                            menuOpen = false
                        },
                    )
                }
            }
        }
    }
}

/**
 * Luma-style queue surface: mode pills + History / Continue Playing sections.
 *
 * When [embedded] is true it renders only the pills and list inside the full
 * player's shared panel (Spiral2Player draws the background and panel header).
 * Otherwise it is a standalone page with its own cover-gradient background
 * and header (used from the playlist detail player).
 */
@Composable
fun QueueScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    bottomContentPadding: Dp = 120.dp,
) {
    if (embedded) {
        QueuePanelContent(
            modifier = modifier.fillMaxSize(),
            bottomContentPadding = bottomContentPadding,
        )
    } else {
        val currentSong by PlaybackConnection.currentSong.collectAsState()
        val coverUriStr = currentSong?.albumArtUri?.toString()
        val seamColor by rememberCoverThemeColor(
            coverUri = coverUriStr,
            fallbackSeed = currentSong?.id?.toString(),
        )
        val gradientBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to seamColor,
                0.5f to seamColor.darken(0.3f),
                1.0f to Color.Black,
            )
        )
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(gradientBrush),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Spacer(Modifier.height(28.dp))
                PlayerPanelHeader(onClose = onClose)
                QueuePanelContent(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    bottomContentPadding = bottomContentPadding,
                )
            }
        }
    }
}

@Composable
private fun QueuePanelContent(
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
) {
    val currentSong by PlaybackConnection.currentSong.collectAsState()
    val loopMode by PlaybackConnection.loopMode.collectAsState()
    val shuffleEnabled by PlaybackConnection.shuffleEnabled.collectAsState()
    val crossfadeSeconds by CrossfadeManager.crossfadeDuration.collectAsState()
    val queueVersion by PlaybackConnection.queueVersion.collectAsState()
    // Touch the queue version so additions / replacements recompose the list.
    @Suppress("UNUSED_VARIABLE")
    val version = queueVersion
    val queue = PlaybackConnection.currentQueue

    val idx = PlaybackConnection.currentIndex
    val history = if (idx > 0) {
        queue.subList(0, idx.coerceAtMost(queue.size))
    } else {
        emptyList()
    }
    val continueStart = if (idx in queue.indices) idx + 1 else 0
    val continuing = if (continueStart < queue.size) {
        queue.subList(continueStart, queue.size)
    } else {
        emptyList()
    }
    val currentAlbum = currentSong?.album?.takeIf { it.isNotBlank() }
    val queueAlbum = currentAlbum?.takeIf { album ->
        queue.isNotEmpty() && queue.all { it.album == album && it.artist == currentSong?.artist }
    }

    Column(modifier = modifier) {
        // ── Mode pills: Shuffle · Repeat · Auto-extend · Crossfade ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, end = 32.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            QueuePill(
                modifier = Modifier.weight(1f),
                isActive = shuffleEnabled,
                enabled = true,
                onClick = { PlaybackConnection.toggleShuffle() },
            ) { ink ->
                Icon(
                    imageVector = CoralXIcons.Shuffle,
                    contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                    tint = ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            QueuePill(
                modifier = Modifier.weight(1f),
                isActive = loopMode != LoopMode.OFF,
                enabled = true,
                onClick = { PlaybackConnection.cycleLoopMode() },
            ) { ink ->
                Icon(
                    painter = painterResource(
                        if (loopMode == LoopMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat
                    ),
                    contentDescription = when (loopMode) {
                        LoopMode.OFF -> "Repeat off"
                        LoopMode.ALL -> "Repeat queue"
                        LoopMode.ONE -> "Repeat this song"
                    },
                    tint = ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            // Coral-X has no auto-extend / smart shuffle backend yet; keep the
            // Luma pill slot visible but dimmed and non-interactive.
            QueuePill(
                modifier = Modifier.weight(1f),
                isActive = false,
                enabled = false,
                onClick = {},
            ) { ink ->
                Icon(
                    imageVector = CoralXIcons.Infinity,
                    contentDescription = "Auto-extend with Smart Shuffle unavailable",
                    tint = ink,
                    modifier = Modifier.size(20.dp),
                )
            }
            QueuePill(
                modifier = Modifier.weight(1f),
                isActive = crossfadeSeconds > 0,
                enabled = true,
                onClick = {
                    CrossfadeManager.setCrossfadeDuration(
                        if (crossfadeSeconds > 0) 0 else 6
                    )
                },
            ) { ink ->
                CrossfadeGlyph(tint = ink)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 3.dp),
        ) {
            when {
                queue.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "There’s no music in the queue.",
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 15.sp,
                            fontFamily = CalSansFamily,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                history.isEmpty() && continuing.isEmpty() && loopMode != LoopMode.ONE -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = CoralXIcons.Logs,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Nothing up next",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CalSansFamily,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tracks you add to the queue appear here.",
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 15.sp,
                            fontFamily = CalSansFamily,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 40.dp),
                        )
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    val continueHeaderIndex = if (history.isNotEmpty()) 1 + history.size else 0
                    LaunchedEffect(idx) {
                        listState.scrollToItem(continueHeaderIndex)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                if (size.height > 0f) {
                                    val fadeTop = 24.dp.toPx().coerceAtMost(size.height / 2f)
                                    val fadeBottom = 40.dp.toPx().coerceAtMost(size.height / 2f)
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            fadeTop / size.height to Color.Black,
                                            1f - fadeBottom / size.height to Color.Black,
                                            1f to Color.Transparent,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            },
                        contentPadding = PaddingValues(bottom = bottomContentPadding),
                    ) {
                        if (history.isNotEmpty()) {
                            item(key = "history_header") {
                                QueueSectionHeader(title = "History")
                            }
                            itemsIndexed(
                                items = history,
                                key = { i, song -> "history_${i}_${song.id}" },
                            ) { i, song ->
                                QueueRow(
                                    song = song,
                                    onClick = { PlaybackConnection.playQueueItem(i) },
                                )
                            }
                        }
                        item(key = "continue_header") {
                            QueueSectionHeader(
                                title = "Continue Playing",
                                subtitle = queueAlbum?.let { "Provided by: $it" },
                            )
                        }
                        if (continuing.isEmpty()) {
                            item(key = "continue_empty") {
                                Text(
                                    text = if (loopMode == LoopMode.ONE) {
                                        "Repeating this song"
                                    } else {
                                        "Nothing up next"
                                    },
                                    color = Color.White.copy(alpha = 0.70f),
                                    fontSize = 13.sp,
                                    fontFamily = CalSansFamily,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 12.dp),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = continuing,
                                key = { i, song -> "continue_${i}_${song.id}" },
                            ) { i, song ->
                                QueueRow(
                                    song = song,
                                    onClick = { PlaybackConnection.playQueueItem(continueStart + i) },
                                )
                            }
                        }
                        if (loopMode != LoopMode.OFF) {
                            item(key = "repeat_footer") {
                                RepeatCaption(
                                    text = if (loopMode == LoopMode.ONE) {
                                        "Repeating one"
                                    } else {
                                        "Repeating ${queue.size} songs"
                                    },
                                    repeatOne = loopMode == LoopMode.ONE,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuePill(
    modifier: Modifier = Modifier,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    glyph: @Composable (Color) -> Unit,
) {
    val ink = if (isActive) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.94f)
    val fill = if (isActive) Color.White.copy(alpha = 0.60f) else Color.White.copy(alpha = 0.12f)
    Box(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(CircleShape)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(CircleShape)
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            glyph(ink)
        }
    }
}

@Composable
private fun CrossfadeGlyph(tint: Color) {
    Canvas(modifier = Modifier.size(width = 24.dp, height = 16.dp)) {
        val strokeWidth = 1.8.dp.toPx()
        val inset = strokeWidth
        val rising = Path().apply {
            moveTo(inset, size.height - inset)
            cubicTo(
                size.width * 0.55f, size.height - inset,
                size.width * 0.45f, inset,
                size.width - inset, inset,
            )
        }
        drawPath(
            path = rising,
            color = tint,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
        val falling = Path().apply {
            moveTo(inset, inset)
            cubicTo(
                size.width * 0.55f, inset,
                size.width * 0.45f, size.height - inset,
                size.width - inset, size.height - inset,
            )
        }
        drawPath(
            path = falling,
            color = tint.copy(alpha = tint.alpha * 0.45f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun QueueSectionHeader(
    title: String,
    subtitle: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CalSansFamily,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.70f * 0.78f),
                fontSize = 15.sp,
                fontFamily = CalSansFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QueueRow(
    song: Song,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 61.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(4.dp)),
        ) {
            AsyncImage(
                model = song.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 18.sp,
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artist,
                color = Color.White.copy(alpha = 0.70f),
                fontSize = 15.sp,
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RepeatCaption(
    text: String,
    repeatOne: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(
                if (repeatOne) R.drawable.ic_repeat_one else R.drawable.ic_repeat
            ),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.70f),
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.70f),
            fontSize = 13.sp,
            fontFamily = CalSansFamily,
        )
    }
}

/** Darken a color by [fraction] (0..1) toward black. */
private fun Color.darken(fraction: Float): Color =
    Color(
        red = red * (1f - fraction),
        green = green * (1f - fraction),
        blue = blue * (1f - fraction),
        alpha = alpha,
    )
