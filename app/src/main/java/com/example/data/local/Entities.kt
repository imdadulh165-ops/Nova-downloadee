package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.DownloadStatus
import com.example.data.model.DownloadTask
import com.example.data.model.MediaKind
import com.example.data.model.Song

@Entity(tableName = "liked_songs")
data class LikedSongEntity(
    @PrimaryKey val id: String,
    val name: String,
    val artist: String,
    val album: String,
    val imageUrl: String,
    val streamUrl: String,
    val durationSec: Long,
    val year: String,
    val language: String,
    val hasLyrics: Boolean,
    val source: String,
    val localUri: String,
    val likedAt: Long = System.currentTimeMillis()
) {
    fun toSong() = Song(
        id = id,
        name = name,
        artist = artist,
        album = album,
        imageUrl = imageUrl,
        streamUrl = streamUrl,
        durationSec = durationSec,
        year = year,
        language = language,
        hasLyrics = hasLyrics,
        source = source,
        localUri = localUri
    )

    companion object {
        fun fromSong(song: Song) = LikedSongEntity(
            id = song.id,
            name = song.name,
            artist = song.artist,
            album = song.album,
            imageUrl = song.imageUrl,
            streamUrl = song.streamUrl,
            durationSec = song.durationSec,
            year = song.year,
            language = song.language,
            hasLyrics = song.hasLyrics,
            source = song.source,
            localUri = song.localUri
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: String,
    val name: String,
    val artist: String,
    val album: String,
    val imageUrl: String,
    val streamUrl: String,
    val durationSec: Long,
    val year: String,
    val language: String,
    val hasLyrics: Boolean,
    val source: String,
    val localUri: String,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toSong() = Song(
        id = songId,
        name = name,
        artist = artist,
        album = album,
        imageUrl = imageUrl,
        streamUrl = streamUrl,
        durationSec = durationSec,
        year = year,
        language = language,
        hasLyrics = hasLyrics,
        source = source,
        localUri = localUri
    )

    companion object {
        fun from(playlistId: Long, song: Song) = PlaylistSongEntity(
            playlistId = playlistId,
            songId = song.id,
            name = song.name,
            artist = song.artist,
            album = song.album,
            imageUrl = song.imageUrl,
            streamUrl = song.streamUrl,
            durationSec = song.durationSec,
            year = song.year,
            language = song.language,
            hasLyrics = song.hasLyrics,
            source = song.source,
            localUri = song.localUri
        )
    }
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val fileName: String,
    val kind: String,
    val coverUrl: String,
    val mimeType: String,
    val localPath: String,
    val mediaStoreUri: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: String,
    val errorMessage: String,
    val createdAt: Long
) {
    fun toTask(speedBytesPerSec: Long = 0) = DownloadTask(
        id = id,
        title = title,
        subtitle = subtitle,
        url = url,
        fileName = fileName,
        kind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.FILE),
        coverUrl = coverUrl,
        mimeType = mimeType,
        localPath = localPath,
        mediaStoreUri = mediaStoreUri,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.FAILED),
        errorMessage = errorMessage,
        createdAt = createdAt
    )

    companion object {
        fun fromTask(task: DownloadTask) = DownloadEntity(
            id = task.id,
            title = task.title,
            subtitle = task.subtitle,
            url = task.url,
            fileName = task.fileName,
            kind = task.kind.name,
            coverUrl = task.coverUrl,
            mimeType = task.mimeType,
            localPath = task.localPath,
            mediaStoreUri = task.mediaStoreUri,
            downloadedBytes = task.downloadedBytes,
            totalBytes = task.totalBytes,
            status = task.status.name,
            errorMessage = task.errorMessage,
            createdAt = task.createdAt
        )
    }
}
