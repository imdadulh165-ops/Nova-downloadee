package com.example.data.remote

import android.text.Html
import com.example.data.model.HomeMusicFeed
import com.example.data.model.LyricsResult
import com.example.data.model.Song
import com.example.data.model.SyncLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MusicApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val saavnBase = "https://api-nova-music.vercel.app"
    private val lrcLibBase = "https://lrclib.net/api"

    suspend fun loadHomeFeed(preferredQuality: String = "320kbps"): HomeMusicFeed = coroutineScope {
        val hindi = async { runCatching { search("Latest Hindi Hits 2025", preferredQuality) }.getOrDefault(emptyList()) }
        val global = async { runCatching { search("Top Global English Hits", preferredQuality) }.getOrDefault(emptyList()) }
        val bangla = async { runCatching { search("Bangla Popular Trending Songs", preferredQuality) }.getOrDefault(emptyList()) }
        val anime = async { runCatching { search("Anime Japanese OST Opening", preferredQuality) }.getOrDefault(emptyList()) }
        HomeMusicFeed(
            hindi = hindi.await().take(12),
            global = global.await().take(12),
            bangla = bangla.await().take(12),
            anime = anime.await().take(12)
        )
    }

    suspend fun search(query: String, preferredQuality: String = "320kbps"): List<Song> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val body = getJson("$saavnBase/api/search?query=$encoded") ?: return@withContext emptyList()
            parseSongList(body, preferredQuality)
        }

    suspend fun resolveStreamUrl(song: Song, preferredQuality: String = "320kbps"): String =
        withContext(Dispatchers.IO) {
            if (song.source == "local" && song.localUri.isNotBlank()) return@withContext song.localUri
            if (song.streamUrl.isNotBlank() && preferredQuality == "320kbps") return@withContext song.streamUrl

            val cleanId = song.id.removePrefix("saavn_")
            val body = getJson("$saavnBase/api/songs/${URLEncoder.encode(cleanId, "UTF-8")}")
            if (body != null) {
                val refreshed = parseSongList(body, preferredQuality).firstOrNull()
                if (!refreshed?.streamUrl.isNullOrBlank()) {
                    return@withContext refreshed!!.streamUrl
                }
            }
            song.streamUrl
        }

    suspend fun fetchLyrics(song: Song): LyricsResult = withContext(Dispatchers.IO) {
        val qs = buildString {
            append("track_name=").append(URLEncoder.encode(song.name, "UTF-8"))
            if (song.artist.isNotBlank()) {
                val primaryArtist = song.artist.substringBefore(",").trim()
                append("&artist_name=").append(URLEncoder.encode(primaryArtist, "UTF-8"))
            }
            if (song.durationSec > 0) {
                append("&duration=").append(song.durationSec)
            }
        }
        val body = getJson("$lrcLibBase/get?$qs") ?: return@withContext LyricsResult(found = false)
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext LyricsResult(found = false)
        val syncedRaw = root.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        val plainRaw = root.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }.orEmpty()

        val synced = parseLrc(syncedRaw)
        if (synced.isEmpty() && plainRaw.isBlank()) {
            LyricsResult(found = false)
        } else {
            LyricsResult(plainLyrics = plainRaw, syncedLines = synced, found = true)
        }
    }

    private fun getJson(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) NovaDownloader/1.0")
            .header("Accept", "application/json")
            .build()
        return runCatching {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) null else res.body?.string()
            }
        }.getOrNull()
    }

    private fun parseSongList(rawJson: String, preferredQuality: String): List<Song> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val dataNode = root.opt("data") ?: root
        val array: JSONArray? = when (dataNode) {
            is JSONArray -> dataNode
            is JSONObject -> dataNode.optJSONArray("results")
                ?: dataNode.optJSONObject("songs")?.optJSONArray("results")
                ?: dataNode.optJSONArray("data")
            else -> null
        }
        if (array == null) return emptyList()
        val out = ArrayList<Song>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val song = normalizeSong(obj, preferredQuality)
            if (song != null && song.streamUrl.isNotBlank()) out.add(song)
        }
        return out
    }

    private fun normalizeSong(s: JSONObject, preferredQuality: String): Song? {
        val id = s.optString("id").takeIf { it.isNotBlank() } ?: return null
        val imageUrl = pickBestImage(s.opt("image"))
        val streamUrl = pickDownloadUrl(s.optJSONArray("downloadUrl"), preferredQuality)
        val artist = extractArtists(s)
        val albumObj = s.optJSONObject("album")
        val albumName = albumObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: s.optString("album", "")
        val rawTitle = s.optString("name").ifBlank { s.optString("title") }.ifBlank { "Untitled" }
        return Song(
            id = "saavn_$id",
            name = unescapeHtml(rawTitle),
            artist = unescapeHtml(artist.ifBlank { "Unknown Artist" }),
            album = unescapeHtml(albumName),
            imageUrl = imageUrl,
            streamUrl = streamUrl,
            durationSec = s.optLong("duration", 0L),
            year = s.optString("year", ""),
            language = s.optString("language", ""),
            hasLyrics = s.optBoolean("hasLyrics", false) || s.optString("has_lyrics") == "true",
            source = "saavn"
        )
    }

    private fun pickBestImage(node: Any?): String {
        if (node is String) return node.trim()
        if (node is JSONArray && node.length() > 0) {
            var fallback = ""
            for (i in 0 until node.length()) {
                val obj = node.optJSONObject(i) ?: continue
                val url = obj.optString("url").ifBlank { obj.optString("link") }
                if (url.isNotBlank()) fallback = url
                if (obj.optString("quality") == "500x500" && url.isNotBlank()) return url
            }
            return fallback
        }
        return ""
    }

    private fun pickDownloadUrl(arr: JSONArray?, preferredQuality: String): String {
        if (arr == null || arr.length() == 0) return ""
        val fallbackOrder = when (preferredQuality) {
            "96kbps" -> listOf("96kbps", "160kbps", "320kbps")
            "160kbps" -> listOf("160kbps", "320kbps", "96kbps")
            else -> listOf("320kbps", "160kbps", "96kbps")
        }
        val map = mutableMapOf<String, String>()
        var lastUrl = ""
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val q = item.optString("quality")
            val url = item.optString("url").ifBlank { item.optString("link") }
            if (url.isNotBlank()) {
                map[q] = url
                lastUrl = url
            }
        }
        for (q in fallbackOrder) {
            map[q]?.let { return it }
        }
        return lastUrl
    }

    private fun extractArtists(s: JSONObject): String {
        val artistsObj = s.optJSONObject("artists")
        val primary = artistsObj?.optJSONArray("primary")
        if (primary != null && primary.length() > 0) {
            val names = mutableListOf<String>()
            for (i in 0 until primary.length()) {
                val name = primary.optJSONObject(i)?.optString("name").orEmpty()
                if (name.isNotBlank()) names.add(name)
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return s.optString("primaryArtists").ifBlank { s.optString("singers") }
    }

    private fun parseLrc(lrc: String): List<SyncLine> {
        if (lrc.isBlank()) return emptyList()
        val regex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)")
        val lines = mutableListOf<SyncLine>()
        lrc.lineSequence().forEach { raw ->
            val match = regex.matchEntire(raw.trim()) ?: return@forEach
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = match.groupValues[3]
            val ms = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                lines.add(SyncLine(timeMs = (min * 60 + sec) * 1000 + ms, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    private fun unescapeHtml(input: String): String {
        if (!input.contains('&')) return input
        return Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
    }
}
