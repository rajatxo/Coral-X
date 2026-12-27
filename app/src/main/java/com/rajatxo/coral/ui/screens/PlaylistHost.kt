package com.rajatxo.coral.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.rajatxo.coral.data.model.Playlist
import com.rajatxo.coral.data.prefs.PlaylistStyleManager
import com.rajatxo.coral.data.scanner.MusicScanner
import com.rajatxo.coral.data.store.PlaylistStore
import com.rajatxo.coral.data.store.SongEditStore
import com.rajatxo.coral.domain.model.Song
import com.rajatxo.coral.playback.PlaybackConnection
import com.rajatxo.coral.ui.components.CalSansFamily
import com.rajatxo.coral.ui.util.LuteaTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Library tab — Lutea's playlist wheel. */
@Composable
fun LibraryWheelContent(
    onOpenPlaylist: (Playlist) -> Unit,
) {
    val playlistStyle by PlaylistStyleManager.state
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        LuteaArc(
            modifier = Modifier.fillMaxSize(),
            onOpenPlaylist = onOpenPlaylist,
            titleFontSize = 37,
            playlistStyle = playlistStyle,
        )
    }
}

/** New Playlist dialog (opened from the Library gooey menu). */
@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
) {
    var playlistName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "New Playlist",
                color = Color.White,
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            OutlinedTextField(
                value = playlistName,
                onValueChange = { playlistName = it.trimStart() },
                placeholder = { Text("Playlist name") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (playlistName.isNotBlank()) {
                        PlaylistStore.createPlaylist(playlistName.trim())
                    }
                    onDismiss()
                },
                enabled = playlistName.isNotBlank(),
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Full-screen playlist detail page (copied from Lutea) plus its dialogs and
 * the stable photo picker for changing the cover.
 */
@Composable
fun PlaylistDetailHost(
    playlist: Playlist,
    activeTab: LuteaTab,
    onBack: () -> Unit,
    onTabSelected: (LuteaTab) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var songs by remember(playlist.id) { mutableStateOf<List<Song>>(emptyList()) }
    val editOverrides by SongEditStore.overrides.collectAsState()
    LaunchedEffect(playlist.id, playlist.songIds) {
        val allSongs = withContext(Dispatchers.IO) { MusicScanner.scanMusic(context) }
        val byId = allSongs.associateBy { it.id }
        songs = playlist.songIds.mapNotNull { id ->
            byId[id]?.let { SongEditStore.applyTo(it) }
        }
    }
    val displaySongs = remember(songs, editOverrides) {
        songs.map { SongEditStore.applyTo(it) }
    }

    var pendingCoverPlaylistId by remember { mutableStateOf<Long?>(null) }
    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val pid = pendingCoverPlaylistId
        if (uri != null && pid != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    copyCoverToInternal(context.applicationContext, uri, pid)
                }
                if (saved != null) {
                    PlaylistStore.setPlaylistCover(pid, saved)
                }
            }
        }
        pendingCoverPlaylistId = null
    }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf(playlist.name) }
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text("Rename playlist", color = Color.White, fontFamily = CalSansFamily, fontWeight = FontWeight.SemiBold)
            },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameValue.isNotBlank()) {
                            PlaylistStore.renamePlaylist(playlist.id, renameValue.trim())
                        }
                        showRenameDialog = false
                    },
                    enabled = renameValue.isNotBlank() && renameValue.trim() != playlist.name,
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } },
        )
    }

    var showAddSongsDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var addSongToPlaylistsTarget by remember { mutableStateOf<Song?>(null) }
    addSongToPlaylistsTarget?.let { target ->
        AddSongToPlaylistsDialog(
            song = target,
            currentPlaylistId = playlist.id,
            onDismiss = { addSongToPlaylistsTarget = null },
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(
                    "Delete \"${playlist.name}\"?",
                    color = Color.White,
                    fontFamily = CalSansFamily,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    "This playlist and its ${playlist.songIds.size} song${if (playlist.songIds.size != 1) "s" else ""} will be removed. The songs themselves stay in your library.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    PlaylistStore.deletePlaylist(playlist.id)
                    onBack()
                }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } },
        )
    }
    if (showAddSongsDialog) {
        AddSongsToPlaylistDialog(
            playlist = playlist,
            context = context,
            onDismiss = { showAddSongsDialog = false },
            onSongsAdded = { showAddSongsDialog = false },
        )
    }

    PlaylistDetailScreen(
        playlist = playlist,
        songs = displaySongs,
        onBack = onBack,
        onPlayAll = {
            displaySongs.firstOrNull()?.let { PlaybackConnection.playSong(it, displaySongs) }
        },
        onShuffle = {
            val shuffled = displaySongs.shuffled()
            shuffled.firstOrNull()?.let { PlaybackConnection.playSong(it, shuffled) }
        },
        onSongClick = { _, song -> PlaybackConnection.playSong(song, displaySongs) },
        songArt = { song ->
            SongEditStore.coverUriFor(song)?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
        },
        onRename = {
            renameValue = playlist.name
            showRenameDialog = true
        },
        onChangeCover = {
            pendingCoverPlaylistId = playlist.id
            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onAddSongs = { showAddSongsDialog = true },
        onDelete = { showDeleteDialog = true },
        onAddSongToPlaylists = { song ->
            addSongToPlaylistsTarget = song
        },
        insets = WindowInsets(
            top = with(LocalDensity.current) { WindowInsets.systemBars.getTop(this).toDp() },
            bottom = with(LocalDensity.current) { WindowInsets.systemBars.getBottom(this).toDp() },
        ),
        activeTab = activeTab,
        onTabSelected = onTabSelected,
    )
}

@Composable
private fun AddSongsToPlaylistDialog(
    playlist: Playlist,
    context: Context,
    onDismiss: () -> Unit,
    onSongsAdded: () -> Unit,
) {
    var allSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }

    LaunchedEffect(Unit) {
        allSongs = withContext(Dispatchers.IO) { MusicScanner.scanMusic(context) }
            .filter { it.id !in playlist.songIds }
            .sortedBy { it.title.lowercase() }
        loaded = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Add songs to \"${playlist.name}\"",
                color = Color.White,
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            if (!loaded) {
                Text("Scanning your music...", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
            } else if (allSongs.isEmpty()) {
                Text("All your songs are already in this playlist.", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(allSongs) { song ->
                        val isChecked = song.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isChecked) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable {
                                    if (isChecked) selected.remove(song.id)
                                    else selected.add(song.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = song.albumArtUri,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    song.artist,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isChecked) Color.White else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isChecked) Color.Transparent else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isChecked) {
                                    Text("✓", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selected.forEach { PlaylistStore.addSongToPlaylist(playlist.id, it) }
                    onSongsAdded()
                },
                enabled = loaded && selected.isNotEmpty(),
            ) { Text("Add ${selected.size} song${if (selected.size != 1) "s" else ""}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddSongToPlaylistsDialog(
    song: Song,
    currentPlaylistId: Long,
    onDismiss: () -> Unit,
) {
    val allPlaylists by PlaylistStore.playlists.collectAsState()
    val candidates = allPlaylists.filter { it.id != currentPlaylistId }
    val selected = remember { mutableStateListOf<Long>() }
    LaunchedEffect(song.id) {
        selected.clear()
        candidates.forEach { if (song.id in it.songIds) selected.add(it.id) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Add \"${song.title}\" to",
                color = Color.White,
                fontFamily = CalSansFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    "No other playlists yet. Create one from the Library tab first.",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 13.sp,
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(candidates) { pl ->
                        val isChecked = pl.id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isChecked) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable {
                                    if (isChecked) selected.remove(pl.id)
                                    else selected.add(pl.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val thumb = pl.coverUri
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (thumb != null) {
                                    AsyncImage(
                                        model = runCatching { android.net.Uri.parse(thumb) }.getOrNull(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Text("♫", color = Color.White.copy(alpha = 0.5f), fontSize = 16.sp)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pl.name,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${pl.songIds.size} song${if (pl.songIds.size != 1) "s" else ""}",
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (isChecked) Color.White else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isChecked) Color.Transparent else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isChecked) {
                                    Text("✓", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    candidates.forEach { pl ->
                        if (pl.id in selected && song.id !in pl.songIds) {
                            PlaylistStore.addSongToPlaylist(pl.id, song.id)
                        } else if (pl.id !in selected && song.id in pl.songIds) {
                            PlaylistStore.removeSongFromPlaylist(pl.id, song.id)
                        }
                    }
                    onDismiss()
                },
                enabled = candidates.isNotEmpty(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun copyCoverToInternal(context: Context, source: android.net.Uri, playlistId: Long): String? {
    return try {
        val dir = java.io.File(context.filesDir, "playlist_covers").apply { mkdirs() }
        val target = java.io.File(dir, "$playlistId-${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(source)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        dir.listFiles()?.forEach { old ->
            if (old != target && (old.name == "$playlistId.jpg" || old.name.startsWith("$playlistId-"))) {
                old.delete()
            }
        }
        target.toURI().toString()
    } catch (e: Exception) {
        null
    }
}
