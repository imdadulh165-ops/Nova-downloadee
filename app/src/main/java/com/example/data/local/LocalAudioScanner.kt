package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalAudioScanner(private val context: Context) {
    suspend fun scanDeviceAudio(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.YEAR
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val albumArtBase = android.net.Uri.parse("content://media/external/audio/albumart")

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" }
                    val artist = cursor.getString(artistCol).orEmpty()
                        .let { if (it == "<unknown>" || it.isBlank()) "Unknown Artist" else it }
                    val album = cursor.getString(albumCol).orEmpty()
                    val durationSec = (cursor.getLong(durCol) / 1000L).coerceAtLeast(0L)
                    val albumId = cursor.getLong(albumIdCol)
                    val year = cursor.getInt(yearCol).takeIf { it > 0 }?.toString().orEmpty()

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val artUri = ContentUris.withAppendedId(albumArtBase, albumId)

                    songs.add(
                        Song(
                            id = "local_$id",
                            name = title,
                            artist = artist,
                            album = album,
                            imageUrl = artUri.toString(),
                            streamUrl = "",
                            durationSec = durationSec,
                            year = year,
                            source = "local",
                            localUri = contentUri.toString()
                        )
                    )
                }
            }
        }
        songs
    }
}
