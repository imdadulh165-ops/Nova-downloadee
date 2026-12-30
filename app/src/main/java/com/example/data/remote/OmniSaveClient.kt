package com.example.data.remote

import com.example.data.local.SettingsDataStore
import com.example.data.model.DownloadOption
import com.example.data.model.Episode
import com.example.data.model.MediaLinks
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSubject
import com.example.data.model.SubtitleOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class OmniSaveClient(
    private val settingsStore: SettingsDataStore,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        const val API_HOST = "h5-api.aoneroom.com"
        const val API_BASE = "https://$API_HOST"
        const val SITE_ORIGIN = "https://videodownloader.site"
        const val BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        fun applyBrowserMediaHeaders(builder: Request.Builder): Request.Builder =
            builder
                .removeHeader("User-Agent")
                .removeHeader("Icy-MetaData")
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "*/*")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Origin", SITE_ORIGIN)
                .header("Referer", "$SITE_ORIGIN/")
                .header("Sec-Fetch-Dest", "video")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Site", "cross-site")
                .header("sec-ch-ua", "\"Not/A)Brand\";v=\"8\", \"Chromium\";v=\"126\", \"Google Chrome\";v=\"126\"")
                .header("sec-ch-ua-mobile", "?0")
                .header("sec-ch-ua-platform", "\"Windows\"")
    }

    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val tokenMutex = Mutex()
    private var cachedToken: String? = null

    private fun clientInfoJson(): String {
        val tz = runCatching { TimeZone.getDefault().id }.getOrDefault("UTC")
        return JSONObject().put("timezone", tz).toString()
    }

    private fun baseHeadersBuilder(token: String? = null): Headers.Builder =
        Headers.Builder()
            .add("User-Agent", BROWSER_UA)
            .add("Accept", "application/json")
            .add("x-request-lang", "en")
            .add("x-client-info", clientInfoJson())
            .add("Origin", SITE_ORIGIN)
            .add("Referer", "$SITE_ORIGIN/")
            .apply {
                if (!token.isNullOrBlank()) {
                    add("Authorization", "Bearer $token")
                }
            }

    private suspend fun ensureToken(forceRefresh: Boolean = false): String = tokenMutex.withLock {
        if (!forceRefresh) {
            cachedToken?.let { return@withLock it }
            settingsStore.getOmniSaveToken()?.takeIf { it.isNotBlank() }?.let {
                cachedToken = it
                return@withLock it
            }
        }
        val bodyJson = JSONObject().put("keyword", "a").put("perPage", 1).toString()
        val req = Request.Builder()
            .url("$API_BASE/wefeed-h5api-bff/subject/search-suggest")
            .post(bodyJson.toRequestBody(jsonType))
            .headers(baseHeadersBuilder().build())
            .build()

        client.newCall(req).execute().use { res ->
            val rawHeader = res.header("x-user")
                ?: throw IOException("OmniSave did not issue a guest token.")
            val token = JSONObject(rawHeader).optString("token")
            if (token.isBlank()) throw IOException("OmniSave guest token was empty.")
            cachedToken = token
            settingsStore.saveOmniSaveToken(token)
            token
        }
    }

    suspend fun clearTokenCache() {
        tokenMutex.withLock {
            cachedToken = null
            settingsStore.clearOmniSaveToken()
        }
    }

    private fun parseApiEnvelope(statusCode: Int, rawBody: String): JSONObject {
        if (statusCode !in 200..299) {
            val msg = runCatching { JSONObject(rawBody).optString("message") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "HTTP $statusCode"
            throw IOException("OmniSave API: $msg")
        }
        val root = JSONObject(rawBody)
        val code = root.optInt("code", 0)
        if (code != 0) {
            throw IOException("OmniSave API: ${root.optString("message", "error $code")}")
        }
        return root.optJSONObject("data") ?: root
    }

    // OkHttp's Headers.Builder calls Kotlin's String.trim(), which strips U+00A0 (NBSP).
    // OmniSave's /subject/download endpoint requires the literal trailing NBSP byte on
    // x-fetch-thief1 (otherwise it returns a 23s "Update now" promo video), so write the
    // HTTP/1.1 request directly over SSLSocket.
    private fun rawTlsGet(path: String, token: String): Pair<Int, String> {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val socket = factory.createSocket(API_HOST, 443) as SSLSocket
        socket.use { tls ->
            tls.soTimeout = 20_000
            tls.startHandshake()

            val out = tls.outputStream
            val headerBytes = buildString {
                append("GET ").append(path).append(" HTTP/1.1\r\n")
                append("Host: ").append(API_HOST).append("\r\n")
                append("Connection: close\r\n")
                append("Accept-Encoding: identity\r\n")
                append("User-Agent: ").append(BROWSER_UA).append("\r\n")
                append("Accept: application/json\r\n")
                append("x-request-lang: en\r\n")
                append("x-client-info: ").append(clientInfoJson()).append("\r\n")
                append("Origin: ").append(SITE_ORIGIN).append("\r\n")
                append("Referer: ").append(SITE_ORIGIN).append("/\r\n")
                append("Authorization: Bearer ").append(token).append("\r\n")
            }.toByteArray(Charsets.UTF_8)

            out.write(headerBytes)
            out.write("x-fetc-url: h5sec".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0xC2.toByte(), 0xA0.toByte(), '\r'.code.toByte(), '\n'.code.toByte()))
            out.write("x-fetch-thief: everyday".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0xC2.toByte(), 0xA0.toByte(), '\r'.code.toByte(), '\n'.code.toByte()))
            out.write("x-fetch-thief1: everyday1".toByteArray(Charsets.US_ASCII))
            out.write(byteArrayOf(0xC2.toByte(), 0xA0.toByte(), '\r'.code.toByte(), '\n'.code.toByte()))
            out.write("\r\n".toByteArray(Charsets.US_ASCII))
            out.flush()

            val baos = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            val inp = tls.inputStream
            while (true) {
                val n = inp.read(buf)
                if (n == -1) break
                baos.write(buf, 0, n)
            }
            val all = baos.toByteArray()
            val sep = findHeaderEnd(all)
            if (sep < 0) throw IOException("Malformed HTTP response from OmniSave.")

            val headStr = String(all, 0, sep, Charsets.ISO_8859_1)
            val statusLine = headStr.lineSequence().firstOrNull().orEmpty()
            val statusCode = Regex("HTTP/\\S+\\s+(\\d+)").find(statusLine)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val isChunked = headStr.contains("transfer-encoding:", ignoreCase = true) &&
                headStr.contains("chunked", ignoreCase = true)
            val bodyStart = sep + 4
            val rawBodyBytes = if (isChunked) {
                decodeChunked(all, bodyStart)
            } else {
                all.copyOfRange(bodyStart, all.size)
            }
            return statusCode to String(rawBodyBytes, Charsets.UTF_8)
        }
    }

    private fun findHeaderEnd(bytes: ByteArray): Int {
        for (i in 0 until bytes.size - 3) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) return i
        }
        return -1
    }

    private fun decodeChunked(bytes: ByteArray, start: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var pos = start
        while (pos < bytes.size) {
            var lineEnd = -1
            for (i in pos until bytes.size - 1) {
                if (bytes[i] == '\r'.code.toByte() && bytes[i + 1] == '\n'.code.toByte()) {
                    lineEnd = i
                    break
                }
            }
            if (lineEnd < 0) break
            val sizeToken = String(bytes, pos, lineEnd - pos, Charsets.US_ASCII).substringBefore(';').trim()
            val chunkSize = sizeToken.toIntOrNull(16) ?: break
            if (chunkSize == 0) break
            val dataStart = lineEnd + 2
            val dataEnd = (dataStart + chunkSize).coerceAtMost(bytes.size)
            out.write(bytes, dataStart, dataEnd - dataStart)
            pos = dataEnd + 2 // skip trailing CRLF
        }
        return out.toByteArray()
    }

    private suspend fun callApi(
        path: String,
        body: JSONObject? = null,
        includeAntiDecoy: Boolean = false,
        retried: Boolean = false
    ): JSONObject = withContext(Dispatchers.IO) {
        val token = ensureToken(forceRefresh = false)
        if (includeAntiDecoy && body == null) {
            val (statusCode, raw) = rawTlsGet(path, token)
            if (statusCode == 401 && !retried) {
                clearTokenCache()
                return@withContext callApi(path, body = null, includeAntiDecoy = true, retried = true)
            }
            return@withContext parseApiEnvelope(statusCode, raw)
        }

        val builder = Request.Builder()
            .url("$API_BASE$path")
            .headers(baseHeadersBuilder(token = token).build())

        if (body != null) {
            builder.post(body.toString().toRequestBody(jsonType))
        } else {
            builder.get()
        }

        client.newCall(builder.build()).execute().use { res ->
            if (res.code == 401 && !retried) {
                clearTokenCache()
                return@withContext callApi(path, body, includeAntiDecoy = includeAntiDecoy, retried = true)
            }
            val raw = res.body?.string().orEmpty()
            parseApiEnvelope(res.code, raw)
        }
    }

    suspend fun search(
        keyword: String,
        filterType: String = "all",
        page: Int = 1,
        perPage: Int = 20
    ): List<MovieSubject> {
        val body = JSONObject()
            .put("keyword", keyword.trim())
            .put("page", page)
            .put("perPage", perPage)
        when (filterType) {
            "movie" -> body.put("subjectType", 1)
            "series" -> body.put("subjectType", 2)
        }
        val data = callApi("/wefeed-h5api-bff/subject/search", body)
        val items = data.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<MovieSubject>(items.length())
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            out.add(parseSubject(it))
        }
        return out
    }

    suspend fun getDetail(detailPath: String): MovieDetail {
        val encoded = URLEncoder.encode(detailPath, "UTF-8")
        val data = callApi("/wefeed-h5api-bff/detail?detailPath=$encoded")
        val subjectObj = data.optJSONObject("subject")
            ?: if (data.has("subjectId")) data else throw IOException("No subject in detail response.")
        val subject = parseSubject(subjectObj, fallbackDetailPath = detailPath)

        val episodes = mutableListOf<Episode>()
        val seen = mutableSetOf<String>()
        fun addEp(se: Int, ep: Int, title: String = "") {
            if (ep <= 0) return
            val seasonSafe = if (se <= 0) 1 else se
            val key = "$seasonSafe:$ep"
            if (seen.add(key)) {
                episodes.add(Episode(seasonSafe, ep, title))
            }
        }

        val roots = listOfNotNull(data, data.optJSONObject("resource"))
        for (root in roots) {
            val seasonLists = listOfNotNull(root.optJSONArray("seasonList"), root.optJSONArray("seasons"))
            for (seasons in seasonLists) {
                for (i in 0 until seasons.length()) {
                    val s = seasons.optJSONObject(i) ?: continue
                    val se = s.optInt("se", s.optInt("season", s.optInt("seasonNum", i + 1)))
                    val eps = s.optJSONArray("episodes")
                        ?: s.optJSONArray("episodeList")
                        ?: s.optJSONArray("list")
                    if (eps != null) {
                        for (j in 0 until eps.length()) {
                            val e = eps.optJSONObject(j) ?: continue
                            val epNum = e.optInt("ep", e.optInt("episode", e.optInt("episodeNum", 0)))
                            val epTitle = e.optString("title").ifBlank { e.optString("name") }
                            addEp(se, epNum, epTitle)
                        }
                    } else {
                        val allEp = s.optString("allEp").trim()
                        val rangeMatch = Regex("^(\\d+)\\s*-\\s*(\\d+)$").matchEntire(allEp)
                        if (rangeMatch != null) {
                            val from = rangeMatch.groupValues[1].toIntOrNull() ?: 1
                            val to = rangeMatch.groupValues[2].toIntOrNull() ?: 0
                            for (e in from..to) addEp(se, e)
                        } else {
                            val maxEp = s.optInt("maxEp", 0)
                            for (e in 1..maxEp) addEp(se, e)
                        }
                    }
                }
            }
            for (key in listOf("episodeList", "episodes", "videoList", "videos")) {
                val arr: JSONArray = root.optJSONArray(key) ?: continue
                for (j in 0 until arr.length()) {
                    val e = arr.optJSONObject(j) ?: continue
                    val epNum = e.optInt("ep", e.optInt("episode", e.optInt("episodeNum", 0)))
                    val epTitle = e.optString("title").ifBlank { e.optString("name") }
                    addEp(1, epNum, epTitle)
                }
            }
        }
        episodes.sortWith(compareBy({ it.season }, { it.episode }))
        return MovieDetail(subject = subject, episodes = episodes)
    }

    suspend fun getMediaLinks(
        subjectId: String,
        detailPath: String,
        season: Int = 0,
        episode: Int = 0
    ): MediaLinks {
        val q = buildString {
            append("subjectId=").append(URLEncoder.encode(subjectId, "UTF-8"))
            append("&se=").append(season)
            append("&ep=").append(episode)
            append("&detailPath=").append(URLEncoder.encode(detailPath, "UTF-8"))
            append("&link=download")
            append("&").append(URLEncoder.encode("supportCodecs[h264]", "UTF-8")).append("=1")
        }
        val data = callApi("/wefeed-h5api-bff/subject/download?$q", includeAntiDecoy = true)
        val dlArr = data.optJSONArray("downloads") ?: JSONArray()
        val downloads = mutableListOf<DownloadOption>()
        for (i in 0 until dlArr.length()) {
            val d = dlArr.optJSONObject(i) ?: continue
            val id = d.optString("id")
            val url = d.optString("url")
            val resolution = d.optInt("resolution", 0)
            val duration = d.optLong("duration", 0L)
            val vipLocked = d.optBoolean("vipLocked", false) || d.optBoolean("vip_locked", false)
            if (url.isBlank() || vipLocked) continue
            // Skip OmniSave/MovieBox's 23s "Update now" decoy promo clip.
            val isDecoyPromo = url.contains("macdn.aoneroom.com/other/", ignoreCase = true) ||
                (id == "1" && resolution == 0 && duration in 1L..35L)
            if (isDecoyPromo) continue
            downloads.add(
                DownloadOption(
                    id = id,
                    url = url,
                    resolution = resolution,
                    sizeBytes = d.optLong("size", 0L),
                    format = d.optString("format", "MP4"),
                    codec = d.optString("codecName", "")
                )
            )
        }
        downloads.sortByDescending { it.resolution }

        val capArr = data.optJSONArray("captions") ?: JSONArray()
        val captions = mutableListOf<SubtitleOption>()
        for (i in 0 until capArr.length()) {
            val c = capArr.optJSONObject(i) ?: continue
            val url = c.optString("url")
            if (url.isBlank()) continue
            captions.add(
                SubtitleOption(
                    id = c.optString("id"),
                    language = c.optString("lan"),
                    languageName = c.optString("lanName").ifBlank { c.optString("lan") },
                    url = url,
                    sizeBytes = c.optLong("size", 0L)
                )
            )
        }
        return MediaLinks(
            downloads = downloads,
            captions = captions,
            hasResource = data.optBoolean("hasResource", downloads.isNotEmpty())
        )
    }

    private fun parseSubject(it: JSONObject, fallbackDetailPath: String = ""): MovieSubject {
        val cover = it.optJSONObject("cover")?.optString("url").orEmpty()
        return MovieSubject(
            subjectId = it.optString("subjectId"),
            subjectType = it.optInt("subjectType", 1),
            title = it.optString("title", "Untitled"),
            description = it.optString("description", ""),
            releaseDate = it.optString("releaseDate", ""),
            durationSec = it.optLong("duration", 0L),
            genre = it.optString("genre", ""),
            country = it.optString("countryName", ""),
            imdb = it.optString("imdbRatingValue", ""),
            coverUrl = cover,
            subtitles = it.optString("subtitles", ""),
            hasResource = it.optBoolean("hasResource", true),
            detailPath = it.optString("detailPath").ifBlank { fallbackDetailPath }
        )
    }
}
