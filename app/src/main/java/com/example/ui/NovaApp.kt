package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaKind
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaAmbientBackground
import com.example.ui.components.NovaMiniPlayer
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoDetailPlayerPage
import com.example.ui.screens.VideoPlayerOverlay
import com.example.ui.screens.WatchScreen
import com.example.data.model.UiState
import com.example.ui.state.NovaViewModel
import com.example.ui.theme.NovaGlassFillStrong
import com.example.ui.theme.NovaPink
import com.example.ui.theme.NovaSurface
import com.example.ui.theme.NovaViolet
import com.example.ui.theme.NovaVioletDeep

private enum class NovaTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    WATCH(R.string.nav_watch, Icons.Rounded.Movie, Icons.Outlined.Movie, "nav_watch"),
    MUSIC(R.string.nav_music, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_music"),
    DOWNLOADS(R.string.nav_downloads, Icons.Rounded.Download, Icons.Outlined.Download, "nav_downloads"),
    LIBRARY(R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library")
}

@Composable
fun NovaApp(viewModel: NovaViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistSongsMap by viewModel.allPlaylistSongs.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val musicFeed by viewModel.homeMusicFeed.collectAsStateWithLifecycle()
    val musicQuery by viewModel.musicQuery.collectAsStateWithLifecycle()
    val musicSearch by viewModel.musicSearchResults.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val watchQuery by viewModel.watchQuery.collectAsStateWithLifecycle()
    val watchFilter by viewModel.watchFilter.collectAsStateWithLifecycle()
    val watchResults by viewModel.watchResults.collectAsStateWithLifecycle()
    val watchDetail by viewModel.watchDetail.collectAsStateWithLifecycle()
    val savedWatchlistIds by viewModel.savedWatchlistIds.collectAsStateWithLifecycle()
    val videoPlayback by viewModel.videoPlayback.collectAsStateWithLifecycle()
    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle()
    val isScanningLocal by viewModel.isScanningLocal.collectAsStateWithLifecycle()
    val songForPlaylist by viewModel.songForPlaylist.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(NovaTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeDownloadCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = !showSettings && !showNowPlaying && videoPlayback == null && watchDetail == null && currentTab != NovaTab.HOME) {
        currentTab = NovaTab.HOME
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NovaAmbientBackground(animated = settings.animatedBackground)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showSettings) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            NovaMiniPlayer(
                                playerState = playerState,
                                onOpenNowPlaying = { showNowPlaying = true },
                                onTogglePlay = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext
                            )
                            NavigationBar(
                                containerColor = NovaGlassFillStrong,
                                tonalElevation = 0.dp
                            ) {
                                NovaTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        modifier = Modifier.testTag(tab.tag),
                                        icon = {
                                            TabIconWithBadge(
                                                tab = tab,
                                                selected = selected,
                                                badgeCount = if (tab == NovaTab.DOWNLOADS) activeDownloadCount else 0
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = NovaViolet,
                                            indicatorColor = NovaVioletDeep,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !showSettings) {
                        NavigationRail(
                            containerColor = NovaGlassFillStrong,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            NovaTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    modifier = Modifier.testTag(tab.tag),
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            badgeCount = if (tab == NovaTab.DOWNLOADS) activeDownloadCount else 0
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = NovaViolet,
                                        indicatorColor = NovaVioletDeep,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 920.dp)

                        if (showSettings) {
                            SettingsScreen(
                                settings = settings,
                                onAudioQualityChange = viewModel::setAudioQuality,
                                onAnimatedBgChange = viewModel::setAnimatedBackground,
                                onDefaultWatchFilterChange = viewModel::setDefaultWatchFilter,
                                onClearToken = viewModel::clearOmniSaveToken,
                                onClearHistory = viewModel::clearFinishedDownloads,
                                onBack = { showSettings = false },
                                modifier = contentModifier
                            )
                        } else {
                            when (currentTab) {
                                NovaTab.HOME -> HomeScreen(
                                    downloads = downloads,
                                    onDownloadUrl = viewModel::downloadDirectUrl,
                                    onNavigateWatch = { currentTab = NovaTab.WATCH },
                                    onNavigateMusic = { currentTab = NovaTab.MUSIC },
                                    onNavigateLibrary = { currentTab = NovaTab.LIBRARY },
                                    onNavigateDownloads = { currentTab = NovaTab.DOWNLOADS },
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier
                                )
                                NovaTab.WATCH -> WatchScreen(
                                    query = watchQuery,
                                    filter = watchFilter,
                                    resultsState = watchResults,
                                    onQueryChange = viewModel::updateWatchQuery,
                                    onFilterChange = viewModel::setWatchFilter,
                                    onSearch = { viewModel.loadWatchCatalog() },
                                    onOpenDetail = viewModel::openMovieDetail,
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier
                                )
                                NovaTab.MUSIC -> MusicScreen(
                                    feedState = musicFeed,
                                    searchQuery = musicQuery,
                                    searchResults = musicSearch,
                                    likedIds = likedIds,
                                    currentSongId = playerState.currentSong?.id,
                                    onQueryChange = viewModel::updateMusicQuery,
                                    onSearch = viewModel::searchMusic,
                                    onRetryFeed = viewModel::loadMusicFeed,
                                    onPlaySong = viewModel::playSong,
                                    onToggleLike = viewModel::toggleLike,
                                    onDownloadSong = viewModel::downloadSong,
                                    onAddToPlaylist = viewModel::promptAddToPlaylist,
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier
                                )
                                NovaTab.DOWNLOADS -> DownloadsScreen(
                                    downloads = downloads,
                                    onRetry = viewModel::retryDownload,
                                    onCancel = viewModel::cancelDownload,
                                    onDelete = viewModel::deleteDownload,
                                    onClearFinished = viewModel::clearFinishedDownloads,
                                    onOpenTask = { task ->
                                        val targetUri = task.mediaStoreUri.ifBlank { task.localPath }
                                        if (task.kind == MediaKind.VIDEO && targetUri.isNotBlank()) {
                                            viewModel.playLocalVideo(task.title, task.subtitle, targetUri)
                                        } else if (task.mediaStoreUri.isNotBlank()) {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(Uri.parse(task.mediaStoreUri), task.mimeType)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(intent)
                                            }
                                        }
                                    },
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier
                                )
                                NovaTab.LIBRARY -> LibraryScreen(
                                    likedSongs = likedSongs,
                                    playlists = playlists,
                                    playlistSongsMap = playlistSongsMap,
                                    localSongs = localSongs,
                                    isScanningLocal = isScanningLocal,
                                    likedIds = likedIds,
                                    currentSongId = playerState.currentSong?.id,
                                    onPlaySong = viewModel::playSong,
                                    onToggleLike = viewModel::toggleLike,
                                    onDownloadSong = viewModel::downloadSong,
                                    onAddToPlaylist = viewModel::promptAddToPlaylist,
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRemoveFromPlaylist = viewModel::removeSongFromPlaylist,
                                    onScanLocal = viewModel::scanLocalAudio,
                                    onOpenSettings = { showSettings = true },
                                    modifier = contentModifier
                                )
                            }
                        }

                        if (useRail && !showSettings && playerState.currentSong != null) {
                            NovaMiniPlayer(
                                playerState = playerState,
                                onOpenNowPlaying = { showNowPlaying = true },
                                onTogglePlay = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .widthIn(max = 620.dp)
                                    .padding(bottom = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showNowPlaying && playerState.currentSong != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingSheet(
                playerState = playerState,
                lyricsState = lyricsState,
                isLiked = playerState.currentSong?.let { likedIds.contains(it.id) } ?: false,
                onDismiss = { showNowPlaying = false },
                onTogglePlay = viewModel::togglePlayPause,
                onSeek = viewModel::seekTo,
                onPrevious = viewModel::skipPrevious,
                onNext = viewModel::skipNext,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleLike = viewModel::toggleLike,
                onDownload = viewModel::downloadSong,
                onAddToPlaylist = viewModel::promptAddToPlaylist
            )
        }

        watchDetail?.let { detailState ->
            val currentSubjectId = detailState.detail?.subject?.subjectId.orEmpty()
            val related = (watchResults as? UiState.Success)?.data.orEmpty()
            VideoDetailPlayerPage(
                state = detailState,
                relatedSubjects = related,
                isSavedInList = savedWatchlistIds.contains(currentSubjectId),
                onClose = viewModel::closeMovieDetail,
                onSelectEpisode = viewModel::selectEpisode,
                onSelectOption = viewModel::selectVideoOption,
                onToggleSave = { subj -> viewModel.toggleWatchlist(subj.subjectId, subj.title) },
                onDownloadOption = viewModel::downloadMovieOption,
                onDownloadSubtitle = viewModel::downloadSubtitle,
                onOpenRelated = viewModel::openMovieDetail,
                onRetryLinks = viewModel::retryLoadWatchLinks
            )
        }

        videoPlayback?.let { req ->
            VideoPlayerOverlay(
                request = req,
                onClose = viewModel::closeVideoPlayer
            )
        }

        songForPlaylist?.let { song ->
            var newName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { viewModel.promptAddToPlaylist(null) },
                containerColor = NovaSurface,
                title = { Text("Add to Playlist") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { p ->
                            GlassCard(onClick = { viewModel.addSongToPlaylist(p.id, p.name, song) }) {
                                Text(
                                    text = "${p.name} (${p.songCount})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("Create new playlist…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    if (newName.isNotBlank()) {
                        Button(
                            onClick = {
                                viewModel.createPlaylist(newName, autoAddSong = song)
                                viewModel.promptAddToPlaylist(null)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NovaVioletDeep)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("Create & Add")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.promptAddToPlaylist(null) }) {
                        Text("Close")
                    }
                }
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NovaTab,
    selected: Boolean,
    badgeCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = NovaPink, contentColor = Color.Black) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
