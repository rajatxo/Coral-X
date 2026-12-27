package com.rajatxo.coral.ui.screens.sections

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.rajatxo.coral.data.prefs.PlaybackHistory
import com.rajatxo.coral.domain.model.Song
import com.rajatxo.coral.ui.icons.CoralXIcons
import com.rajatxo.coral.ui.theme.CalSansFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ★ TodaysTopSection — 3 capsule stories with colors extracted from album art.
 *
 * Ported from old Coral. Reads from PlaybackHistory.dailyPlays to show the
 * 6 most-played songs today. Each capsule's border color is extracted from
 * the album art of the songs inside it.
 *
 * ★ Each cover is independently clickable — tapping cover 1 opens song1's
 *   TodaysTopCard, tapping cover 2 opens song2's TodaysTopCard. The capsule
 *   background + border is not clickable itself (covers handle the taps).
 */
@Composable
fun TodaysTopSection(
    modifier: Modifier = Modifier,
    songs: List<Song> = emptyList(),
    onCapsuleClick: (Song) -> Unit = {}
) {
    val dailyPlays by PlaybackHistory.dailyPlays.collectAsState()

    val topSongs: List<Song> = remember(dailyPlays, songs) {
        dailyPlays.take(6).mapNotNull { entry ->
            songs.find { it.id == entry.songId }
        }
    }

    val placeholderColors = listOf(
        Color(0xFFFF6B6B), Color(0xFFFFD166), Color(0xFF6B9EFF),
        Color(0xFFFF8FAB), Color(0xFF51CF66), Color(0xFFB197FC)
    )

    // ★ Extract dominant color from each song's album art
    val context = LocalContext.current
    var slotColors by remember { mutableStateOf(placeholderColors) }

    LaunchedEffect(topSongs) {
        val colors = withContext(Dispatchers.IO) {
            val result = mutableListOf<Color>()
            for (i in 0 until 6) {
                val song = topSongs.getOrNull(i)
                val artUri = song?.albumArtUri
                if (artUri != null) {
                    val color = extractDominantColor(context, artUri)
                    result.add(color)
                } else {
                    result.add(getVibrantFallbackColor(i))
                }
            }
            result
        }
        slotColors = colors
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Today's Top",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CalSansFamily
            )
            Icon(
                imageVector = CoralXIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3 capsules — each has 2 independently-clickable covers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0 until 3) {
                val song1 = topSongs.getOrNull(i * 2)
                val song2 = topSongs.getOrNull(i * 2 + 1)

                // ★ Border colors from album art (or fallback)
                val color1 = slotColors.getOrNull(i * 2) ?: placeholderColors[i * 2]
                val color2 = slotColors.getOrNull(i * 2 + 1) ?: placeholderColors[i * 2 + 1]

                val capsuleShape = RoundedCornerShape(28.dp)
                val borderBrush = Brush.horizontalGradient(listOf(color1, color2))
                val bgBrush = Brush.horizontalGradient(
                    listOf(color1.copy(alpha = 0.25f), color2.copy(alpha = 0.25f))
                )
                // ★ NO clickable on the outer Box — each cover handles its own tap.
                //   This fixes the bug where tapping cover 2 always opened song 1.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(capsuleShape)
                        .background(bgBrush)
                        .border(2.5.dp, borderBrush, capsuleShape)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // ★ Cover 1 — independently clickable, opens song1's capsule
                        AlbumArtCircle(
                            artUri = song1?.albumArtUri,
                            placeholderColor = color1,
                            onClick = { song1?.let { onCapsuleClick(it) } }
                        )
                        // ★ Cover 2 — independently clickable, opens song2's capsule
                        AlbumArtCircle(
                            artUri = song2?.albumArtUri,
                            placeholderColor = color2,
                            onClick = { song2?.let { onCapsuleClick(it) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumArtCircle(
    artUri: Uri?,
    placeholderColor: Color,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(placeholderColor.copy(alpha = 0.7f))
            .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false)
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (artUri != null) {
            val request = remember(artUri) {
                ImageRequest.Builder(context)
                    .data(artUri)
                    .size(Size(120, 120))
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(
                text = "+",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val dominantColorCache = java.util.concurrent.ConcurrentHashMap<String, Color>()

/**
 * Extract dominant color from album art — takes center pixel, boosts saturation.
 * Decodes a small downsampled bitmap and caches the result per art URI.
 */
private fun extractDominantColor(context: android.content.Context, uri: Uri): Color {
    val key = uri.toString()
    dominantColorCache[key]?.let { return it }
    val color = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            getVibrantFallbackColor(0)
        } else {
            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= 64 && bounds.outHeight / (sampleSize * 2) >= 64) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
            if (bitmap == null) {
                getVibrantFallbackColor(0)
            } else {
                try {
                    val pixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
                    val r = android.graphics.Color.red(pixel) / 255f
                    val g = android.graphics.Color.green(pixel) / 255f
                    val b = android.graphics.Color.blue(pixel) / 255f

                    val hsv = FloatArray(3)
                    android.graphics.Color.RGBToHSV(
                        (r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt(), hsv
                    )
                    hsv[1] = (hsv[1] * 1.3f).coerceAtMost(1f)
                    val boosted = android.graphics.Color.HSVToColor(hsv)
                    Color(
                        red = android.graphics.Color.red(boosted) / 255f,
                        green = android.graphics.Color.green(boosted) / 255f,
                        blue = android.graphics.Color.blue(boosted) / 255f
                    )
                } finally {
                    bitmap.recycle()
                }
            }
        }
    } catch (_: Exception) {
        getVibrantFallbackColor(0)
    }
    dominantColorCache[key] = color
    return color
}

private fun getVibrantFallbackColor(index: Int): Color {
    val vibrantColors = listOf(
        Color(0xFFFF6B6B),
        Color(0xFFFFD166),
        Color(0xFF6B9EFF),
        Color(0xFFFF8FAB),
        Color(0xFF51CF66),
        Color(0xFFB197FC)
    )
    return vibrantColors[index % vibrantColors.size]
}
