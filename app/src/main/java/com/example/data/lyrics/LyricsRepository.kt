package com.example.data.lyrics

import android.content.Context
import android.util.Log
import com.example.data.model.SyncedMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Fetches synchronized (LRC) and plain lyrics from the public LRCLIB REST API
 * (`https://lrclib.net/api/get` and `https://lrclib.net/api/search`) with
 * local MP3 filename normalization, candidate duration scoring, and disk/memory caching.
 */
class LyricsRepository(context: Context) {

    private val cacheDir: File = File(context.applicationContext.cacheDir, "lyrics_cache").apply {
        if (!exists()) mkdirs()
    }

    private val memoryCache = ConcurrentHashMap<String, TrackLyrics>()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLyricsForTrack(
        item: SyncedMediaItem,
        forceRefresh: Boolean = false
    ): LyricsUiState = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            memoryCache[item.id]?.let { cached ->
                return@withContext cached.toUiState()
            }
            readFromDiskCache(item.id)?.let { diskCached ->
                memoryCache[item.id] = diskCached
                return@withContext diskCached.toUiState()
            }
        }

        val normalized = normalizeTrackQuery(item)
        if (normalized.trackName.isBlank()) {
            return@withContext LyricsUiState.NotFound(item.id, item.title)
        }

        val durationSec = LrcParser.durationSeconds(item.durationMs)
        var bestFallback: TrackLyrics? = null
        var encounteredNetworkError: String? = null

        // Stage 1: Exact metadata match via GET /api/get when artist & track are available
        if (normalized.artistName.isNotBlank()) {
            val exactResult = requestExactGet(
                trackId = item.id,
                trackName = normalized.trackName,
                artistName = normalized.artistName,
                albumName = normalized.albumName,
                durationSec = durationSec
            )
            exactResult.onSuccess { lyrics ->
                if (lyrics != null) {
                    if (lyrics.isSynced) {
                        saveToCache(lyrics)
                        return@withContext lyrics.toUiState()
                    }
                    bestFallback = lyrics
                }
            }.onFailure { err ->
                encounteredNetworkError = err.localizedMessage
            }
        }

        // Stage 2: Search API via GET /api/search (structured track + artist, then free-form q)
        val searchQueries = buildList {
            if (normalized.artistName.isNotBlank()) {
                add(SearchParams(trackName = normalized.trackName, artistName = normalized.artistName))
                add(SearchParams(q = "${normalized.artistName} ${normalized.trackName}"))
            } else {
                add(SearchParams(q = normalized.trackName))
            }
            if (normalized.simplifiedTitle.isNotBlank() &&
                !normalized.simplifiedTitle.equals(normalized.trackName, ignoreCase = true)
            ) {
                add(
                    SearchParams(
                        q = if (normalized.artistName.isNotBlank()) {
                            "${normalized.artistName} ${normalized.simplifiedTitle}"
                        } else {
                            normalized.simplifiedTitle
                        }
                    )
                )
            }
        }.distinct()

        for (params in searchQueries) {
            val searchRes = requestSearch(
                trackId = item.id,
                params = params,
                targetDurationSec = durationSec
            )
            searchRes.onSuccess { candidate ->
                if (candidate != null) {
                    if (candidate.isSynced) {
                        saveToCache(candidate)
                        return@withContext candidate.toUiState()
                    }
                    if (bestFallback == null || (!bestFallback!!.hasAnyLyrics && candidate.hasAnyLyrics)) {
                        bestFallback = candidate
                    }
                }
            }.onFailure { err ->
                if (encounteredNetworkError == null) {
                    encounteredNetworkError = err.localizedMessage
                }
            }
        }

        val resolvedFallback = bestFallback
        if (resolvedFallback != null) {
            saveToCache(resolvedFallback)
            return@withContext resolvedFallback.toUiState()
        }

        if (encounteredNetworkError != null) {
            LyricsUiState.Error(
                trackId = item.id,
                message = "Şarkı sözü sunucusuna bağlanılamadı. İnternet bağlantını kontrol edip tekrar dene."
            )
        } else {
            val displayQuery = listOf(normalized.artistName, normalized.trackName)
                .filter { it.isNotBlank() }
                .joinToString(" - ")
            LyricsUiState.NotFound(trackId = item.id, searchedQuery = displayQuery)
        }
    }

    suspend fun searchLyricsManually(
        trackId: String,
        query: String,
        targetDurationMs: Long
    ): LyricsUiState = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) {
            return@withContext LyricsUiState.NotFound(trackId, "")
        }

        val durationSec = LrcParser.durationSeconds(targetDurationMs)
        val searchRes = requestSearch(
            trackId = trackId,
            params = SearchParams(q = cleaned),
            targetDurationSec = durationSec
        )

        searchRes.fold(
            onSuccess = { candidate ->
                if (candidate != null) {
                    saveToCache(candidate)
                    candidate.toUiState()
                } else {
                    LyricsUiState.NotFound(trackId = trackId, searchedQuery = cleaned)
                }
            },
            onFailure = {
                LyricsUiState.Error(
                    trackId = trackId,
                    message = "Arama sırasında bağlantı hatası oluştu. Lütfen tekrar dene."
                )
            }
        )
    }

    private fun requestExactGet(
        trackId: String,
        trackName: String,
        artistName: String,
        albumName: String?,
        durationSec: Int?
    ): Result<TrackLyrics?> {
        val urlBuilder = "$BASE_URL/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", trackName)
            .addQueryParameter("artist_name", artistName)
        if (!albumName.isNullOrBlank()) {
            urlBuilder.addQueryParameter("album_name", albumName)
        }
        if (durationSec != null) {
            urlBuilder.addQueryParameter("duration", durationSec.toString())
        }

        return executeJsonRequest(urlBuilder.build()).map { body ->
            if (body == null) null else parseRecord(trackId, JSONObject(body))
        }
    }

    private fun requestSearch(
        trackId: String,
        params: SearchParams,
        targetDurationSec: Int?
    ): Result<TrackLyrics?> {
        val urlBuilder = "$BASE_URL/search".toHttpUrl().newBuilder()
        if (!params.q.isNullOrBlank()) {
            urlBuilder.addQueryParameter("q", params.q)
        } else {
            if (!params.trackName.isNullOrBlank()) {
                urlBuilder.addQueryParameter("track_name", params.trackName)
            }
            if (!params.artistName.isNullOrBlank()) {
                urlBuilder.addQueryParameter("artist_name", params.artistName)
            }
        }

        return executeJsonRequest(urlBuilder.build()).map { body ->
            if (body.isNullOrBlank()) return@map null
            val arr = JSONArray(body)
            if (arr.length() == 0) return@map null

            var bestRecord: TrackLyrics? = null
            var bestScore = Int.MIN_VALUE

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseRecord(trackId, obj) ?: continue
                val recordDuration = obj.optDouble("duration", -1.0).toInt()
                val score = scoreCandidate(parsed, recordDuration, targetDurationSec)
                if (score > bestScore) {
                    bestScore = score
                    bestRecord = parsed
                }
            }
            bestRecord
        }
    }

    private fun scoreCandidate(
        candidate: TrackLyrics,
        candidateDurationSec: Int,
        targetDurationSec: Int?
    ): Int {
        var score = 0
        if (candidate.isSynced) score += 1000
        else if (candidate.plainLines.isNotEmpty()) score += 250
        else if (candidate.instrumental) score += 100

        if (targetDurationSec != null && candidateDurationSec > 0) {
            val diff = abs(candidateDurationSec - targetDurationSec)
            score += when {
                diff <= 2 -> 300
                diff <= 5 -> 200
                diff <= 12 -> 100
                diff <= 25 -> 30
                else -> -diff.coerceAtMost(150)
            }
        }
        return score
    }

    private fun executeJsonRequest(url: HttpUrl): Result<String?> {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> Result.success(null)
                    response.isSuccessful -> Result.success(response.body?.string())
                    else -> {
                        Log.w(TAG, "LRCLIB HTTP ${response.code} for $url")
                        Result.failure(IllegalStateException("HTTP ${response.code}"))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "LRCLIB request failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun parseRecord(trackId: String, obj: JSONObject): TrackLyrics? {
        val syncedRaw = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val plainRaw = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
        val instrumental = obj.optBoolean("instrumental", false)

        val syncedLines = LrcParser.parse(syncedRaw)
        val plainLines = LrcParser.parsePlain(plainRaw)
        if (!instrumental && syncedLines.isEmpty() && plainLines.isEmpty()) {
            return null
        }

        return TrackLyrics(
            trackId = trackId,
            matchedTitle = obj.optString("trackName", "").trim(),
            matchedArtist = obj.optString("artistName", "").trim(),
            syncedLines = syncedLines,
            plainLines = plainLines,
            instrumental = instrumental,
            sourceLabel = "LRCLIB"
        )
    }

    private fun TrackLyrics.toUiState(): LyricsUiState = when {
        instrumental && !hasAnyLyrics -> LyricsUiState.Instrumental(
            trackId = trackId,
            matchedTitle = matchedTitle,
            matchedArtist = matchedArtist
        )
        hasAnyLyrics -> LyricsUiState.Success(this)
        else -> LyricsUiState.NotFound(
            trackId = trackId,
            searchedQuery = listOf(matchedArtist, matchedTitle).filter { it.isNotBlank() }.joinToString(" - ")
        )
    }

    private fun saveToCache(lyrics: TrackLyrics) {
        memoryCache[lyrics.trackId] = lyrics
        try {
            val json = JSONObject().apply {
                put("trackId", lyrics.trackId)
                put("matchedTitle", lyrics.matchedTitle)
                put("matchedArtist", lyrics.matchedArtist)
                put("instrumental", lyrics.instrumental)
                put("sourceLabel", lyrics.sourceLabel)
                put("syncedLines", JSONArray().apply {
                    lyrics.syncedLines.forEach { line ->
                        put(JSONObject().apply {
                            put("t", line.timeMs)
                            put("l", line.text)
                        })
                    }
                })
                put("plainLines", JSONArray(lyrics.plainLines))
            }
            cacheFileFor(lyrics.trackId).writeText(json.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing lyrics cache: ${e.message}")
        }
    }

    private fun readFromDiskCache(trackId: String): TrackLyrics? {
        val file = cacheFileFor(trackId)
        if (!file.exists()) return null
        return try {
            val json = JSONObject(file.readText())
            val syncedArr = json.optJSONArray("syncedLines") ?: JSONArray()
            val synced = buildList {
                for (i in 0 until syncedArr.length()) {
                    val o = syncedArr.optJSONObject(i) ?: continue
                    val text = o.optString("l", "")
                    if (text.isNotBlank()) {
                        add(LyricLine(timeMs = o.optLong("t", 0L), text = text))
                    }
                }
            }
            val plainArr = json.optJSONArray("plainLines") ?: JSONArray()
            val plain = buildList {
                for (i in 0 until plainArr.length()) {
                    val s = plainArr.optString(i, "")
                    if (s.isNotBlank()) add(s)
                }
            }
            TrackLyrics(
                trackId = json.optString("trackId", trackId),
                matchedTitle = json.optString("matchedTitle", ""),
                matchedArtist = json.optString("matchedArtist", ""),
                syncedLines = synced,
                plainLines = plain,
                instrumental = json.optBoolean("instrumental", false),
                sourceLabel = json.optString("sourceLabel", "LRCLIB")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheFileFor(trackId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trackId.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(28)
        return File(cacheDir, "$digest.json")
    }

    private fun normalizeTrackQuery(item: SyncedMediaItem): NormalizedQuery {
        var title = cleanMediaText(item.title)
        var artist = cleanArtistText(item.artist)
        val album = cleanAlbumText(item.album)

        // Handle local MP3 filenames like "Tarkan - Kuzu Kuzu" when artist metadata is missing
        if (artist.isBlank()) {
            val split = splitArtistAndTitle(title)
            if (split != null) {
                artist = cleanArtistText(split.first)
                title = cleanMediaText(split.second)
            }
        } else if (title.startsWith("$artist - ", ignoreCase = true)) {
            title = title.substring(artist.length + 3).trim()
        }

        val simplified = title
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\[[^]]*]"""), " ")
            .replace(Regex("""\b(feat|ft|featuring)\.?\s+.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        return NormalizedQuery(
            trackName = title,
            artistName = artist,
            albumName = album,
            simplifiedTitle = simplified
        )
    }

    private fun cleanMediaText(raw: String): String {
        return raw
            .replace(FILE_EXT_REGEX, "")
            .replace('_', ' ')
            .replace(LEADING_TRACK_NUM_REGEX, "")
            .replace(NOISE_BRACKETS_REGEX, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanArtistText(raw: String): String {
        val cleaned = raw.trim()
        val lower = cleaned.lowercase()
        return if (
            cleaned.isBlank() ||
            lower == "<unknown>" ||
            lower == "unknown" ||
            lower == "unknown artist" ||
            lower == "bilinmeyen sanatçı" ||
            lower == "bilinmeyen" ||
            lower == "müzik" ||
            lower == "video"
        ) {
            ""
        } else {
            cleaned.replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "").trim()
        }
    }

    private fun cleanAlbumText(raw: String): String? {
        val cleaned = raw.trim()
        val lower = cleaned.lowercase()
        return if (
            cleaned.isBlank() ||
            lower == "<unknown>" ||
            lower == "unknown" ||
            lower == "download" ||
            lower == "downloads" ||
            lower == "music" ||
            lower == "whatsapp audio" ||
            lower.contains("bilinmeyen")
        ) {
            null
        } else {
            cleaned
        }
    }

    private fun splitArtistAndTitle(text: String): Pair<String, String>? {
        val separators = listOf(" - ", " – ", " — ")
        for (sep in separators) {
            val idx = text.indexOf(sep)
            if (idx in 2 until (text.length - sep.length - 1)) {
                val left = text.substring(0, idx).trim()
                val right = text.substring(idx + sep.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    return left to right
                }
            }
        }
        return null
    }

    private data class NormalizedQuery(
        val trackName: String,
        val artistName: String,
        val albumName: String?,
        val simplifiedTitle: String
    )

    private data class SearchParams(
        val q: String? = null,
        val trackName: String? = null,
        val artistName: String? = null
    )

    private companion object {
        const val TAG = "LyricsRepository"
        const val BASE_URL = "https://lrclib.net/api"
        const val USER_AGENT = "RitimPlayer/1.0 (https://ritim.app)"

        val FILE_EXT_REGEX = Regex("""\.(mp3|m4a|flac|wav|ogg|opus|aac|mp4|mkv|webm)$""", RegexOption.IGNORE_CASE)
        val LEADING_TRACK_NUM_REGEX = Regex("""^\d{1,3}\s*[.\-)]\s*""")
        val NOISE_BRACKETS_REGEX = Regex(
            """[\[(]\s*(official\s*(music\s*)?(video|audio|lyric\s*video)|lyrics?|hd|hq|4k|320\s*kbps|audio|video\s*clip|klip|remastered)\s*[\])]""",
            RegexOption.IGNORE_CASE
        )
    }
}
