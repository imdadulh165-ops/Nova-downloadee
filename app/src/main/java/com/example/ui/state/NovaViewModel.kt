package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.LikedSongEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongEntity
import com.example.data.model.AppSettings
import com.example.data.model.DownloadOption
import com.example.data.model.DownloadTask
import com.example.data.model.Episode
import com.example.data.model.HomeMusicFeed
import com.example.data.model.LyricsResult
import com.example.data.model.MediaKind
import com.example.data.model.MediaLinks
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSubject
import com.example.data.model.PlayerState
import com.example.data.model.PlaylistSummary
import com.example.data.model.Song
import com.example.data.model.SubtitleOption
import com.example.data.model.UiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.URI

data class VideoPlaybackRequest(
    val title: String,
    val subtitle: String,
    val url: String
)

data class WatchDetailState(
    val detail: MovieDetail? = null,
    val selectedEpisode: Episode? = null,
    val links: MediaLinks? = null,
    val selectedOption: DownloadOption? = null,
    val isLoadingDetail: Boolean = false,
    val isLoadingLinks: Boolean = false,
    val error: String? = null
)

class NovaViewModel(private val container: AppContainer) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settings: StateFlow<AppSettings> = container.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val savedWatchlistIds: StateFlow<Set<String>> = container.settingsStore.watchlistIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val downloads: StateFlow<List<DownloadTask>> = container.downloadEngine.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedSongs: StateFlow<List<Song>> = container.dao.observeLikedSongs()
        .map { list -> list.map { it.toSong() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedIds: StateFlow<Set<String>> = likedSongs
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playlists: StateFlow<List<PlaylistSummary>> = combine(
        container.dao.observePlaylists(),
        container.dao.observeAllPlaylistSongs()
    ) { playlistEntities, songEntities ->
        val byPlaylist = songEntities.groupBy { it.playlistId }
        playlistEntities.map { p ->
            val items = byPlaylist[p.id].orEmpty()
            PlaylistSummary(
                id = p.id,
                name = p.name,
                songCount = items.size,
                coverUrl = items.firstOrNull { it.imageUrl.isNotBlank() }?.imageUrl.orEmpty(),
                createdAt = p.createdAt
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylistSongs: StateFlow<Map<Long, List<Song>>> =
        container.dao.observeAllPlaylistSongs()
            .map { list ->
                list.groupBy { it.playlistId }.mapValues { entry -> entry.value.map { it.toSong() } }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val playerState: StateFlow<PlayerState> = container.audioPlayer.state

    // Music state
    private val _homeMusicFeed = MutableStateFlow<UiState<HomeMusicFeed>>(UiState.Loading)
    val homeMusicFeed: StateFlow<UiState<HomeMusicFeed>> = _homeMusicFeed.asStateFlow()

    private val _musicQuery = MutableStateFlow("")
    val musicQuery: StateFlow<String> = _musicQuery.asStateFlow()

    private val _musicSearchResults = MutableStateFlow<UiState<List<Song>>?>(null)
    val musicSearchResults: StateFlow<UiState<List<Song>>?> = _musicSearchResults.asStateFlow()

    private val _lyricsState = MutableStateFlow<UiState<LyricsResult>>(UiState.Loading)
    val lyricsState: StateFlow<UiState<LyricsResult>> = _lyricsState.asStateFlow()
    private var lastLyricsSongId: String? = null

    // Watch / OmniSave state
    private val _watchQuery = MutableStateFlow("")
    val watchQuery: StateFlow<String> = _watchQuery.asStateFlow()

    private val _watchFilter = MutableStateFlow("all")
    val watchFilter: StateFlow<String> = _watchFilter.asStateFlow()

    private val _watchResults = MutableStateFlow<UiState<List<MovieSubject>>>(UiState.Loading)
    val watchResults: StateFlow<UiState<List<MovieSubject>>> = _watchResults.asStateFlow()

    private val _watchDetail = MutableStateFlow<WatchDetailState?>(null)
    val watchDetail: StateFlow<WatchDetailState?> = _watchDetail.asStateFlow()

    private val _videoPlayback = MutableStateFlow<VideoPlaybackRequest?>(null)
    val videoPlayback: StateFlow<VideoPlaybackRequest?> = _videoPlayback.asStateFlow()

    // Local device audio
    private val _localSongs = MutableStateFlow<List<Song>>(emptyList())
    val localSongs: StateFlow<List<Song>> = _localSongs.asStateFlow()

    private val _isScanningLocal = MutableStateFlow(false)
    val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

    // Add-to-playlist modal helper
    private val _songForPlaylist = MutableStateFlow<Song?>(null)
    val songForPlaylist: StateFlow<Song?> = _songForPlaylist.asStateFlow()

    init {
        loadMusicFeed()
        viewModelScope.launch {
            val defaultFilter = container.settingsStore.settingsFlow.first().defaultWatchFilter
            _watchFilter.value = defaultFilter
            loadWatchCatalog(query = "", filter = defaultFilter)
        }
    }

    private fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    // ---------- Direct URL Downloader (Home) ----------
    fun downloadDirectUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            emitMessage("Please enter a valid http/https link.")
            return false
        }
        val lower = url.lowercase()
        val socialPageHosts = listOf("youtube.com", "youtu.be", "tiktok.com", "facebook.com", "fb.watch", "instagram.com", "x.com", "twitter.com")
        val uriHost = runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
        val looksLikeDirectMedia = listOf(".mp4", ".mp3", ".m4a", ".mkv", ".webm", ".aac", ".flac", ".wav", ".mov", ".pdf", ".zip")
            .any { lower.substringBefore("?").endsWith(it) }

        if (!looksLikeDirectMedia && socialPageHosts.any { uriHost.contains(it) }) {
            emitMessage("Direct page scraping isn't bundled on Android — use Music or Watch tabs for instant streams & downloads.")
            return false
        }

        val pathPart = runCatching { URI(url).path.orEmpty() }.getOrDefault("")
        val rawName = pathPart.substringAfterLast("/").ifBlank { "nova_download" }
        val ext = rawName.substringAfterLast(".", "").lowercase()
        val kind = when (ext) {
            "mp4", "mkv", "webm", "mov", "m4v" -> MediaKind.VIDEO
            "mp3", "m4a", "aac", "flac", "wav", "ogg" -> MediaKind.AUDIO
            else -> MediaKind.FILE
        }
        val title = rawName.substringBeforeLast(".").ifBlank { rawName }
        container.downloadEngine.enqueue(
            title = title,
            subtitle = uriHost.ifBlank { "Direct Link" },
            url = url,
            kind = kind,
            fileExtension = ext.ifBlank { if (kind == MediaKind.VIDEO) "mp4" else if (kind == MediaKind.AUDIO) "mp3" else "bin" }
        )
        emitMessage("Added \"$title\" to Downloads")
        return true
    }

    // ---------- Music ----------
    fun loadMusicFeed() {
        viewModelScope.launch {
            _homeMusicFeed.value = UiState.Loading
            runCatching {
                val quality = settings.value.audioQuality
                container.musicApi.loadHomeFeed(quality)
            }.onSuccess { feed ->
                val hasAny = feed.hindi.isNotEmpty() || feed.global.isNotEmpty() ||
                    feed.bangla.isNotEmpty() || feed.anime.isNotEmpty()
                if (hasAny) {
                    _homeMusicFeed.value = UiState.Success(feed)
                } else {
                    _homeMusicFeed.value = UiState.Error("Couldn't reach the music catalog. Check your connection.")
                }
            }.onFailure { err ->
                _homeMusicFeed.value = UiState.Error(err.message ?: "Failed to load music feed")
            }
        }
    }

    fun updateMusicQuery(query: String) {
        _musicQuery.value = query
        if (query.isBlank()) {
            _musicSearchResults.value = null
        }
    }

    fun searchMusic(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _musicQuery.value).trim()
        if (overrideQuery != null) _musicQuery.value = q
        if (q.isBlank()) {
            _musicSearchResults.value = null
            return
        }
        viewModelScope.launch {
            _musicSearchResults.value = UiState.Loading
            runCatching {
                container.musicApi.search(q, settings.value.audioQuality)
            }.onSuccess { results ->
                _musicSearchResults.value = UiState.Success(results)
            }.onFailure { err ->
                _musicSearchResults.value = UiState.Error(err.message ?: "Music search failed")
            }
        }
    }

    fun playSong(song: Song, queue: List<Song>) {
        container.audioPlayer.playSong(song, queue)
        if (song.source == "saavn") {
            loadLyrics(song)
        } else {
            lastLyricsSongId = song.id
            _lyricsState.value = UiState.Error("Lyrics unavailable for local files.")
        }
    }

    fun togglePlayPause() = container.audioPlayer.togglePlayPause()
    fun seekTo(ms: Long) = container.audioPlayer.seekTo(ms)
    fun skipNext() {
        container.audioPlayer.skipNext(false)
        container.audioPlayer.state.value.currentSong?.let { loadLyrics(it) }
    }
    fun skipPrevious() {
        container.audioPlayer.skipPrevious()
        container.audioPlayer.state.value.currentSong?.let { loadLyrics(it) }
    }
    fun toggleShuffle() = container.audioPlayer.toggleShuffle()
    fun cycleRepeatMode() = container.audioPlayer.cycleRepeatMode()

    fun loadLyrics(song: Song) {
        if (lastLyricsSongId == song.id && _lyricsState.value is UiState.Success) return
        lastLyricsSongId = song.id
        viewModelScope.launch {
            _lyricsState.value = UiState.Loading
            val res = runCatching { container.musicApi.fetchLyrics(song) }.getOrNull()
            if (res != null && res.found) {
                _lyricsState.value = UiState.Success(res)
            } else {
                _lyricsState.value = UiState.Error("No synced lyrics found for this track.")
            }
        }
    }

    fun downloadSong(song: Song) {
        if (song.source == "local") {
            emitMessage("This track is already stored on your device.")
            return
        }
        viewModelScope.launch {
            val quality = settings.value.audioQuality
            val streamUrl = runCatching { container.musicApi.resolveStreamUrl(song, quality) }
                .getOrDefault(song.streamUrl)
            if (streamUrl.isBlank()) {
                emitMessage("No audio stream URL found for this song.")
                return@launch
            }
            val ext = if (streamUrl.lowercase().contains(".m4a")) "m4a" else "mp3"
            container.downloadEngine.enqueue(
                title = "${song.name} - ${song.artist}",
                subtitle = "$quality • Music",
                url = streamUrl,
                kind = MediaKind.AUDIO,
                fileExtension = ext,
                coverUrl = song.imageUrl
            )
            emitMessage("Downloading \"${song.name}\"")
        }
    }

    // ---------- Likes & Playlists ----------
    fun toggleLike(song: Song) {
        viewModelScope.launch {
            val liked = likedIds.value.contains(song.id)
            if (liked) {
                container.dao.deleteLikedSong(song.id)
                emitMessage("Removed from Liked Songs")
            } else {
                container.dao.insertLikedSong(LikedSongEntity.fromSong(song))
                emitMessage("Saved to Liked Songs")
            }
        }
    }

    fun promptAddToPlaylist(song: Song?) {
        _songForPlaylist.value = song
    }

    fun createPlaylist(name: String, autoAddSong: Song? = null) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val newId = container.dao.insertPlaylist(PlaylistEntity(name = clean))
            if (autoAddSong != null) {
                container.dao.insertPlaylistSong(PlaylistSongEntity.from(newId, autoAddSong))
                emitMessage("Created \"$clean\" and added song")
            } else {
                emitMessage("Created playlist \"$clean\"")
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, playlistName: String, song: Song) {
        viewModelScope.launch {
            container.dao.insertPlaylistSong(PlaylistSongEntity.from(playlistId, song))
            _songForPlaylist.value = null
            emitMessage("Added to \"$playlistName\"")
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            container.dao.removePlaylistSong(playlistId, songId)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            container.dao.deletePlaylist(playlistId)
            emitMessage("Playlist deleted")
        }
    }

    // ---------- Watch / OmniSave ----------
    fun updateWatchQuery(q: String) {
        _watchQuery.value = q
    }

    fun setWatchFilter(filter: String) {
        _watchFilter.value = filter
        loadWatchCatalog(_watchQuery.value, filter)
    }

    fun loadWatchCatalog(query: String = _watchQuery.value, filter: String = _watchFilter.value) {
        val effectiveKeyword = when {
            query.isNotBlank() -> query.trim()
            filter == "anime" -> "anime"
            filter == "movie" -> "action movie"
            filter == "series" -> "trending series"
            else -> "2025"
        }
        val apiType = when (filter) {
            "movie" -> "movie"
            "series", "anime" -> "series"
            else -> "all"
        }
        viewModelScope.launch {
            _watchResults.value = UiState.Loading
            runCatching {
                container.omniSave.search(effectiveKeyword, apiType, page = 1, perPage = 24)
            }.onSuccess { list ->
                _watchResults.value = UiState.Success(list)
            }.onFailure { err ->
                _watchResults.value = UiState.Error(err.message ?: "Unable to load catalog")
            }
        }
    }

    fun openMovieDetail(subject: MovieSubject) {
        _watchDetail.value = WatchDetailState(
            detail = MovieDetail(subject = subject, episodes = emptyList()),
            isLoadingDetail = true,
            isLoadingLinks = false
        )
        viewModelScope.launch {
            runCatching {
                container.omniSave.getDetail(subject.detailPath)
            }.onSuccess { detail ->
                val defaultEp = if (detail.episodes.isNotEmpty()) detail.episodes.first() else null
                _watchDetail.value = WatchDetailState(
                    detail = detail,
                    selectedEpisode = defaultEp,
                    isLoadingDetail = false,
                    isLoadingLinks = true
                )
                fetchLinksFor(detail.subject, defaultEp)
            }.onFailure { err ->
                // Fall back to direct movie links if detail endpoint failed
                _watchDetail.value = _watchDetail.value?.copy(
                    isLoadingDetail = false,
                    isLoadingLinks = false,
                    error = err.message ?: "Could not load details"
                )
            }
        }
    }

    fun selectEpisode(episode: Episode) {
        val detail = _watchDetail.value?.detail ?: return
        _watchDetail.value = _watchDetail.value?.copy(
            selectedEpisode = episode,
            links = null,
            selectedOption = null,
            isLoadingLinks = true,
            error = null
        )
        viewModelScope.launch {
            fetchLinksFor(detail.subject, episode)
        }
    }

    fun selectVideoOption(option: DownloadOption) {
        _watchDetail.value = _watchDetail.value?.copy(selectedOption = option)
    }

    fun toggleWatchlist(subjectId: String, title: String) {
        if (subjectId.isBlank()) return
        viewModelScope.launch {
            val saved = container.settingsStore.toggleWatchlistId(subjectId)
            emitMessage(if (saved) "Saved \"$title\" to list" else "Removed \"$title\" from list")
        }
    }

    fun retryLoadWatchLinks() {
        val current = _watchDetail.value ?: return
        val detail = current.detail ?: return
        _watchDetail.value = current.copy(isLoadingLinks = true, error = null)
        viewModelScope.launch {
            fetchLinksFor(detail.subject, current.selectedEpisode)
        }
    }

    private suspend fun fetchLinksFor(subject: MovieSubject, episode: Episode?) {
        val se = episode?.season ?: 0
        val ep = episode?.episode ?: 0
        runCatching {
            container.omniSave.getMediaLinks(subject.subjectId, subject.detailPath, se, ep)
        }.onSuccess { links ->
            val preferred = links.downloads.firstOrNull { it.resolution in 480..720 }
                ?: links.downloads.firstOrNull()
            _watchDetail.value = _watchDetail.value?.copy(
                links = links,
                selectedOption = preferred,
                isLoadingLinks = false,
                error = if (links.downloads.isEmpty()) "No playable sources available right now." else null
            )
        }.onFailure { err ->
            _watchDetail.value = _watchDetail.value?.copy(
                isLoadingLinks = false,
                error = err.message ?: "Failed to load stream links"
            )
        }
    }

    fun closeMovieDetail() {
        _watchDetail.value = null
    }

    fun downloadSubtitle(subject: MovieSubject, episode: Episode?, subtitle: SubtitleOption) {
        val epTag = if (episode != null) " S${episode.season}E${episode.episode}" else ""
        container.downloadEngine.enqueue(
            title = "${subject.title}$epTag (${subtitle.languageName})",
            subtitle = "Subtitle • ${subtitle.language.uppercase()}",
            url = subtitle.url,
            kind = MediaKind.FILE,
            fileExtension = "srt",
            coverUrl = subject.coverUrl,
            referer = "https://videodownloader.site/"
        )
        emitMessage("Downloading ${subtitle.languageName} subtitles")
    }

    fun streamVideo(subject: MovieSubject, episode: Episode?, option: DownloadOption) {
        val epLabel = if (episode != null) " • S${episode.season}E${episode.episode}" else ""
        val resLabel = if (option.resolution > 0) " (${option.resolution}p)" else ""
        _videoPlayback.value = VideoPlaybackRequest(
            title = subject.title,
            subtitle = "${subject.genre.ifBlank { "Video" }}$epLabel$resLabel",
            url = option.url
        )
    }

    fun playLocalVideo(title: String, subtitle: String, uriOrPath: String) {
        _videoPlayback.value = VideoPlaybackRequest(title = title, subtitle = subtitle, url = uriOrPath)
    }

    fun closeVideoPlayer() {
        _videoPlayback.value = null
    }

    fun downloadMovieOption(subject: MovieSubject, episode: Episode?, option: DownloadOption) {
        val epTag = if (episode != null) " S${episode.season}E${episode.episode}" else ""
        viewModelScope.launch {
            val freshOption = runCatching {
                val links = container.omniSave.getMediaLinks(
                    subjectId = subject.subjectId,
                    detailPath = subject.detailPath,
                    season = episode?.season ?: 0,
                    episode = episode?.episode ?: 0
                )
                links.downloads.firstOrNull { it.resolution == option.resolution }
                    ?: links.downloads.firstOrNull { it.resolution < option.resolution }
                    ?: links.downloads.firstOrNull()
            }.getOrNull() ?: option

            val resTag = if (freshOption.resolution > 0) " ${freshOption.resolution}p" else ""
            container.downloadEngine.enqueue(
                title = "${subject.title}$epTag",
                subtitle = "${freshOption.format}$resTag • Watch",
                url = freshOption.url,
                kind = MediaKind.VIDEO,
                fileExtension = freshOption.format.lowercase().ifBlank { "mp4" },
                coverUrl = subject.coverUrl,
                referer = "https://videodownloader.site/"
            )
            emitMessage("Added \"${subject.title}$epTag\" to Downloads")
        }
    }

    // ---------- Downloads actions ----------
    fun retryDownload(task: DownloadTask) {
        container.downloadEngine.retry(task)
        emitMessage("Retrying \"${task.title}\"")
    }

    fun cancelDownload(taskId: String) {
        container.downloadEngine.cancel(taskId)
    }

    fun deleteDownload(task: DownloadTask) {
        container.downloadEngine.delete(task)
    }

    fun clearFinishedDownloads() {
        container.downloadEngine.clearFinished()
        emitMessage("Cleared finished download history")
    }

    // ---------- Local audio ----------
    fun scanLocalAudio() {
        viewModelScope.launch {
            _isScanningLocal.value = true
            val found = container.localScanner.scanDeviceAudio()
            _localSongs.value = found
            _isScanningLocal.value = false
            emitMessage("Found ${found.size} audio files on device")
        }
    }

    // ---------- Settings ----------
    fun setAudioQuality(quality: String) {
        viewModelScope.launch { container.settingsStore.setAudioQuality(quality) }
    }

    fun setAnimatedBackground(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setAnimatedBackground(enabled) }
    }

    fun setDefaultWatchFilter(filter: String) {
        viewModelScope.launch { container.settingsStore.setDefaultWatchFilter(filter) }
    }

    fun clearOmniSaveToken() {
        viewModelScope.launch {
            container.omniSave.clearTokenCache()
            emitMessage("OmniSave session token cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.audioPlayer.release()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = NovaViewModel(container) as T
    }
}
