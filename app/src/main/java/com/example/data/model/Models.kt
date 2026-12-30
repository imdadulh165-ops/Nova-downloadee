package com.example.data.model

data class Song(
    val id: String,
    val name: String,
    val artist: String,
    val album: String = "",
    val imageUrl: String = "",
    val streamUrl: String = "",
    val durationSec: Long = 0,
    val year: String = "",
    val language: String = "",
    val hasLyrics: Boolean = false,
    val source: String = "saavn", // "saavn" or "local"
    val localUri: String = ""
)

data class MovieSubject(
    val subjectId: String,
    val subjectType: Int, // 1 = movie, 2 = series
    val title: String,
    val description: String = "",
    val releaseDate: String = "",
    val durationSec: Long = 0,
    val genre: String = "",
    val country: String = "",
    val imdb: String = "",
    val coverUrl: String = "",
    val subtitles: String = "",
    val hasResource: Boolean = true,
    val detailPath: String = ""
)

data class Episode(
    val season: Int,
    val episode: Int,
    val title: String = ""
)

data class MovieDetail(
    val subject: MovieSubject,
    val episodes: List<Episode>
)

data class DownloadOption(
    val id: String,
    val url: String,
    val resolution: Int,
    val sizeBytes: Long,
    val format: String = "MP4",
    val codec: String = ""
)

data class SubtitleOption(
    val id: String,
    val language: String,
    val languageName: String,
    val url: String,
    val sizeBytes: Long
)

data class MediaLinks(
    val downloads: List<DownloadOption>,
    val captions: List<SubtitleOption>,
    val hasResource: Boolean
)

data class SyncLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val plainLyrics: String = "",
    val syncedLines: List<SyncLine> = emptyList(),
    val found: Boolean = false
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class MediaKind {
    VIDEO,
    AUDIO,
    FILE
}

data class DownloadTask(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val fileName: String,
    val kind: MediaKind,
    val coverUrl: String = "",
    val mimeType: String = "application/octet-stream",
    val localPath: String = "",
    val mediaStoreUri: String = "",
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val speedBytesPerSec: Long = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val songCount: Int,
    val coverUrl: String,
    val createdAt: Long
)

data class AppSettings(
    val audioQuality: String = "320kbps",
    val animatedBackground: Boolean = true,
    val defaultWatchFilter: String = "all"
)

data class HomeMusicFeed(
    val hindi: List<Song> = emptyList(),
    val global: List<Song> = emptyList(),
    val bangla: List<Song> = emptyList(),
    val anime: List<Song> = emptyList()
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlayerState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val errorMessage: String? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
