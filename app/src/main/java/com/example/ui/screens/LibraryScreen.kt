package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PlaylistSummary
import com.example.data.model.Song
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaEmptyState
import com.example.ui.theme.NovaPink
import com.example.ui.theme.NovaSurface
import com.example.ui.theme.NovaViolet
import com.example.ui.theme.NovaVioletDeep

@Composable
fun LibraryScreen(
    likedSongs: List<Song>,
    playlists: List<PlaylistSummary>,
    playlistSongsMap: Map<Long, List<Song>>,
    localSongs: List<Song>,
    isScanningLocal: Boolean,
    likedIds: Set<String>,
    currentSongId: String?,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onScanLocal: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableStateOf("liked") }
    var activePlaylistId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) onScanLocal()
    }

    if (activePlaylistId != null) {
        BackHandler { activePlaylistId = null }
        val summary = playlists.firstOrNull { it.id == activePlaylistId }
        val songs = playlistSongsMap[activePlaylistId].orEmpty()
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { activePlaylistId = null }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = summary?.name ?: "Playlist",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${songs.size} songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (songs.isNotEmpty()) {
                        Button(
                            onClick = { onPlaySong(songs.first(), songs) },
                            colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Play All")
                        }
                    }
                }
            }
            if (songs.isEmpty()) {
                item {
                    NovaEmptyState(
                        title = "Playlist is empty",
                        subtitle = "Tap the add-to-playlist icon on any song to collect tracks here."
                    )
                }
            } else {
                items(songs, key = { it.id }) { song ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SongListRow(
                            song = song,
                            isPlaying = song.id == currentSongId,
                            isLiked = likedIds.contains(song.id),
                            onPlay = { onPlaySong(song, songs) },
                            onToggleLike = { onToggleLike(song) },
                            onDownload = { onDownloadSong(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onRemoveFromPlaylist(activePlaylistId!!, song.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_library),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Liked songs, playlists & device audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (tab == "playlists") {
                        IconButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("create_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_create_playlist),
                                tint = NovaPink
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "liked" to "Liked (${likedSongs.size})",
                    "playlists" to "Playlists (${playlists.size})",
                    "local" to "Local Audio"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = tab == key,
                        onClick = { tab = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("library_tab_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NovaVioletDeep,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        when (tab) {
            "liked" -> {
                if (likedSongs.isEmpty()) {
                    item {
                        NovaEmptyState(
                            title = "No liked songs yet",
                            subtitle = "Tap the heart icon on any track in Music to keep it here."
                        )
                    }
                } else {
                    items(likedSongs, key = { it.id }) { song ->
                        SongListRow(
                            song = song,
                            isPlaying = song.id == currentSongId,
                            isLiked = true,
                            onPlay = { onPlaySong(song, likedSongs) },
                            onToggleLike = { onToggleLike(song) },
                            onDownload = { onDownloadSong(song) },
                            onAddToPlaylist = { onAddToPlaylist(song) }
                        )
                    }
                }
            }
            "playlists" -> {
                item {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create New Playlist")
                    }
                }
                if (playlists.isEmpty()) {
                    item {
                        NovaEmptyState(
                            title = "No playlists yet",
                            subtitle = "Create a playlist for gym, anime OSTs, or late-night Bangla vibes."
                        )
                    }
                } else {
                    items(playlists, key = { it.id }) { p ->
                        GlassCard(onClick = { activePlaylistId = p.id }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(NovaVioletDeep.copy(alpha = 0.28f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (p.coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = p.coverUrl,
                                            contentDescription = p.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = null,
                                            tint = NovaViolet
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${p.songCount} songs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeletePlaylist(p.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            "local" -> {
                if (!hasAudioPermission) {
                    item {
                        GlassCard(strong = true) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = NovaViolet)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Scan offline music on device",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Allow audio access to discover MP3/M4A files stored on your phone and play them offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = { permissionLauncher.launch(audioPermission) },
                                colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep),
                                modifier = Modifier.testTag("grant_audio_permission_button")
                            ) {
                                Text("Allow & Scan")
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${localSongs.size} local tracks",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = onScanLocal,
                                colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep),
                                enabled = !isScanningLocal
                            ) {
                                if (isScanningLocal) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Scan")
                            }
                        }
                    }
                    if (localSongs.isEmpty()) {
                        item {
                            NovaEmptyState(
                                title = "No local audio scanned yet",
                                subtitle = "Tap Scan to find MP3, M4A, and FLAC files on this device."
                            )
                        }
                    } else {
                        items(localSongs, key = { it.id }) { song ->
                            SongListRow(
                                song = song,
                                isPlaying = song.id == currentSongId,
                                isLiked = likedIds.contains(song.id),
                                onPlay = { onPlaySong(song, localSongs) },
                                onToggleLike = { onToggleLike(song) },
                                onDownload = {},
                                onAddToPlaylist = { onAddToPlaylist(song) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = NovaSurface,
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("e.g. Late Night Anime") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
