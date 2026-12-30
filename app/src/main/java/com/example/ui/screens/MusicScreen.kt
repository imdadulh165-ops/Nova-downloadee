package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.HomeMusicFeed
import com.example.data.model.Song
import com.example.data.model.UiState
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaEmptyState
import com.example.ui.components.formatDuration
import com.example.ui.theme.NovaGlassBorder
import com.example.ui.theme.NovaPink
import com.example.ui.theme.NovaViolet
import com.example.ui.theme.NovaVioletDeep

@Composable
fun MusicScreen(
    feedState: UiState<HomeMusicFeed>,
    searchQuery: String,
    searchResults: UiState<List<Song>>?,
    likedIds: Set<String>,
    currentSongId: String?,
    onQueryChange: (String) -> Unit,
    onSearch: (String?) -> Unit,
    onRetryFeed: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleLike: (Song) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quickMoods = listOf(
        "Bangla Trending",
        "Anime OST",
        "Hindi Hits",
        "Lo-fi Chill",
        "Phonk",
        "Global Pop"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_music),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "JioSaavn 320kbps & LRCLIB Lyrics",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("music_search_input"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.music_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = NovaViolet
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(null) }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NovaViolet,
                    unfocusedBorderColor = NovaGlassBorder,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickMoods) { mood ->
                    FilterChip(
                        selected = searchQuery.equals(mood, ignoreCase = true),
                        onClick = { onSearch(mood) },
                        label = { Text(mood) },
                        modifier = Modifier.testTag("music_mood_${mood.lowercase().replace(" ", "_")}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NovaVioletDeep,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        if (searchResults != null) {
            when (searchResults) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = NovaViolet)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        NovaEmptyState(
                            title = "Search failed",
                            subtitle = searchResults.message
                        )
                    }
                }
                is UiState.Success -> {
                    if (searchResults.data.isEmpty()) {
                        item {
                            NovaEmptyState(
                                title = "No songs found",
                                subtitle = "Try another song title, artist, or anime OST."
                            )
                        }
                    } else {
                        item {
                            Text(
                                text = "Results (${searchResults.data.size})",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        items(searchResults.data, key = { it.id }) { song ->
                            SongListRow(
                                song = song,
                                isPlaying = song.id == currentSongId,
                                isLiked = likedIds.contains(song.id),
                                onPlay = { onPlaySong(song, searchResults.data) },
                                onToggleLike = { onToggleLike(song) },
                                onDownload = { onDownloadSong(song) },
                                onAddToPlaylist = { onAddToPlaylist(song) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        } else {
            when (feedState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = NovaViolet)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Loading trending music…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            NovaEmptyState(
                                title = "Music feed unavailable",
                                subtitle = feedState.message
                            )
                            Button(
                                onClick = onRetryFeed,
                                colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val feed = feedState.data
                    if (feed.bangla.isNotEmpty()) {
                        item {
                            MusicCarouselSection(
                                title = "Bangla Trending",
                                songs = feed.bangla,
                                currentSongId = currentSongId,
                                onPlaySong = { onPlaySong(it, feed.bangla) }
                            )
                        }
                    }
                    if (feed.hindi.isNotEmpty()) {
                        item {
                            MusicCarouselSection(
                                title = "Latest Hindi Hits",
                                songs = feed.hindi,
                                currentSongId = currentSongId,
                                onPlaySong = { onPlaySong(it, feed.hindi) }
                            )
                        }
                    }
                    if (feed.anime.isNotEmpty()) {
                        item {
                            MusicCarouselSection(
                                title = "Anime OST & Openings",
                                songs = feed.anime,
                                currentSongId = currentSongId,
                                onPlaySong = { onPlaySong(it, feed.anime) }
                            )
                        }
                    }
                    if (feed.global.isNotEmpty()) {
                        item {
                            MusicCarouselSection(
                                title = "Global Top Hits",
                                songs = feed.global,
                                currentSongId = currentSongId,
                                onPlaySong = { onPlaySong(it, feed.global) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicCarouselSection(
    title: String,
    songs: List<Song>,
    currentSongId: String?,
    onPlaySong: (Song) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(songs, key = { it.id }) { song ->
                val active = song.id == currentSongId
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPlaySong(song) }
                        .padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(142.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(NovaVioletDeep.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (song.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = song.imageUrl,
                                contentDescription = song.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = NovaViolet,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = song.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (active) NovaPink else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SongListRow(
    song: Song,
    isPlaying: Boolean,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onPlay
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NovaVioletDeep.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center
            ) {
                if (song.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = song.imageUrl,
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = NovaViolet
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isPlaying) NovaPink else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(song.artist)
                        if (song.durationSec > 0) {
                            append(" • ")
                            append(formatDuration(song.durationSec))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_like),
                    tint = if (isLiked) NovaPink else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = stringResource(R.string.cd_add_to_playlist),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            if (song.source == "saavn") {
                IconButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.cd_download),
                        tint = NovaViolet,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
