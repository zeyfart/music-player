package com.example.data.ai

import android.util.Log
import com.example.data.local.ListeningHistoryEntry
import com.example.data.model.RadioStation
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatDuration
import com.example.player.EqualizerPreset
import com.example.player.EqualizerUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Calendar

private const val TAG = "RitimAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ListeningProfileSummary(
    val recentHistory: List<ListeningHistoryEntry> = emptyList(),
    val topArtists: List<String> = emptyList(),
    val topGenres: List<String> = emptyList(),
    val totalPlayCount: Int = 0,
    val favoriteCount: Int = 0
)

data class AiForYouPlaylist(
    val id: String,
    val title: String,
    val reason: String,
    val vibeTag: String,
    val recommendedPreset: EqualizerPreset,
    val tracks: List<SyncedMediaItem>
)

data class AiForYouResult(
    val personaSummary: String,
    val playlists: List<AiForYouPlaylist>,
    val generatedAtEpochMs: Long = System.currentTimeMillis()
)

sealed interface AiForYouUiState {
    data object Idle : AiForYouUiState
    data object Loading : AiForYouUiState
    data class Streaming(val charsReceived: Int) : AiForYouUiState
    data class Success(val result: AiForYouResult) : AiForYouUiState
    data class Error(val message: String) : AiForYouUiState
}

data class AiCuratedMix(
    val title: String,
    val moodSummary: String,
    val djNote: String,
    val recommendedPreset: EqualizerPreset,
    val tracks: List<SyncedMediaItem>
)

sealed interface AiMixUiState {
    data object Idle : AiMixUiState
    data object Loading : AiMixUiState
    data class Streaming(val charsReceived: Int) : AiMixUiState
    data class Success(val mix: AiCuratedMix) : AiMixUiState
    data class Error(val message: String) : AiMixUiState
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

sealed interface AiChatUiState {
    data class Ready(val messages: List<AiChatMessage> = emptyList()) : AiChatUiState
    data class Loading(val messages: List<AiChatMessage>) : AiChatUiState
    data class Streaming(val messages: List<AiChatMessage>, val partialReply: String) : AiChatUiState
    data class Error(val message: String, val messages: List<AiChatMessage>) : AiChatUiState
}

class RitimAiRepository {

    private val eqPresetValues = listOf(
        "FLAT", "POP", "JAZZ", "ROCK", "BASS_BOOST", "VOCAL", "ACOUSTIC", "ELECTRONIC"
    )

    private val chatSystemInstruction: Content by lazy {
        content {
            text(
                "You are an expert AI DJ, sound engineer, and music discovery companion embedded inside a mobile Music Player app. " +
                    "Use the user's listening history, top artists/genres, active track, and equalizer settings when answering. " +
                    "Answer clearly, concisely, and accurately in the user's requested language. " +
                    "Give practical 5-band EQ advice (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz), track context, and listening ideas. " +
                    "Never invent local library tracks the user doesn't have."
            )
        }
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = chatSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel: GenerativeModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val forYouResponseSchema: Schema by lazy {
        val playlistItemSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Personalized playlist name in the user's language"),
                "reason" to Schema.string(description = "1-2 sentences explaining why this fits the user's listening history, top artists, or favorites"),
                "vibeTag" to Schema.string(description = "Short 1-3 word mood badge like 'Late Night' or 'Top Replay'"),
                "recommendedPreset" to Schema.enumeration(
                    values = eqPresetValues,
                    description = "Best matching 5-band EQ preset"
                ),
                "trackIds" to Schema.array(
                    items = Schema.string(),
                    description = "Ordered list of track IDs selected strictly from the user's catalog"
                )
            )
        )
        Schema.obj(
            properties = mapOf(
                "listeningPersonaSummary" to Schema.string(
                    description = "Concise 1-2 sentence personalized AI DJ overview of the user's listening habits and favorite moods"
                ),
                "playlists" to Schema.array(
                    items = playlistItemSchema,
                    description = "Up to 3 personalized playlist recommendations grounded in listening history and library"
                )
            )
        )
    }

    private fun createForYouConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = forYouResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryForYouModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = createForYouConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackForYouModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = createForYouConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val mixResponseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "playlistTitle" to Schema.string(description = "Short creative playlist title in user's language"),
                "moodSummary" to Schema.string(description = "Brief 1-sentence description of the sonic vibe"),
                "djNote" to Schema.string(description = "Helpful 1-2 sentence DJ mixing or EQ tip"),
                "recommendedPreset" to Schema.enumeration(
                    values = eqPresetValues,
                    description = "Best matching 5-band EQ preset from the allowed values"
                ),
                "trackIds" to Schema.array(
                    items = Schema.string(),
                    description = "Ordered list of matching track IDs selected strictly from the provided catalog"
                )
            )
        )
    }

    private fun createMixConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mixResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMixModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = createMixConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackMixModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = createMixConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generatePersonalizedHistoryRecommendations(
        libraryItems: List<SyncedMediaItem>,
        profile: ListeningProfileSummary,
        languageName: String,
        onStreamingProgress: (Int) -> Unit
    ): AiForYouResult {
        val candidateTracks = libraryItems
            .sortedWith(
                compareByDescending<SyncedMediaItem> { it.favorite }
                    .thenByDescending { it.playCount }
                    .thenBy { it.title.lowercase() }
            )
            .take(100)

        val recentHistoryLines = if (profile.recentHistory.isEmpty()) {
            "No chronological play events recorded yet; rely on favorites, play counts, and library variety."
        } else {
            profile.recentHistory.take(25).mapIndexed { idx, entry ->
                val kind = if (entry.isRadio) "LIVE_RADIO" else "LOCAL_MEDIA"
                val artist = entry.artist.ifBlank { "Unknown Artist" }
                val genre = entry.genre.ifBlank { "General" }
                "#${idx + 1} [$kind] id=${entry.itemId} | title=${entry.title} | artist=$artist | genre=$genre"
            }.joinToString(separator = "\n")
        }

        val mostPlayedLines = candidateTracks
            .filter { it.playCount > 0L }
            .sortedByDescending { it.playCount }
            .take(15)
            .joinToString(separator = "\n") { item ->
                "id=${item.id} | title=${item.title} | artist=${item.artist.ifBlank { "Unknown" }} | plays=${item.playCount} | fav=${item.favorite}"
            }
            .ifBlank { "None yet" }

        val catalogLines = candidateTracks.joinToString(separator = "\n") { item ->
            val artist = item.artist.ifBlank { "Unknown Artist" }
            val album = item.album.ifBlank { "Single" }
            val genre = item.genre.ifBlank { item.mediaType }
            "id=${item.id} | title=${item.title} | artist=$artist | album=$album | genre=$genre | plays=${item.playCount} | fav=${item.favorite} | duration=${formatDuration(item.durationMs)}"
        }

        val timeSlot = currentDayWindowLabel()
        val promptText = buildString {
            appendLine("Respond with ALL text fields written naturally in $languageName.")
            appendLine("You are the user's personal AI DJ. Current time of day: $timeSlot.")
            appendLine()
            appendLine("Listening Taste Profile:")
            appendLine("- Total recorded plays: ${profile.totalPlayCount}")
            appendLine("- Favorites count: ${profile.favoriteCount}")
            appendLine("- Top artists: ${profile.topArtists.joinToString(", ").ifBlank { "Mixed / Discovering" }}")
            appendLine("- Top genres: ${profile.topGenres.joinToString(", ").ifBlank { "General" }}")
            appendLine()
            appendLine("Chronological Recent Listening History (newest first):")
            appendLine(recentHistoryLines)
            appendLine()
            appendLine("Most Replayed Library Tracks:")
            appendLine(mostPlayedLines)
            appendLine()
            appendLine("Available Device Library Tracks (${candidateTracks.size} items):")
            appendLine(catalogLines)
            appendLine()
            appendLine("Instructions:")
            appendLine("1. Produce up to 3 distinct personalized playlist recommendations tailored to the user's listening history (e.g., Heavy Rotation / Replay Mix, Artist/Genre Discovery Blend, $timeSlot Mood Session).")
            appendLine("2. If the library is small (< 6 tracks), create 1 or 2 cohesive playlists using available tracks without duplicating the exact same track order.")
            appendLine("3. Every trackId in 'trackIds' MUST exactly match an 'id=...' from Available Device Library Tracks above (select 3 to 12 tracks per playlist, or all available tracks if fewer than 3 exist).")
            appendLine("4. Explain specifically in 'reason' how each playlist connects to their listening history, replayed artists, favorites, or time of day.")
            appendLine("5. Choose 'recommendedPreset' strictly from: FLAT, POP, JAZZ, ROCK, BASS_BOOST, VOCAL, ACOUSTIC, ELECTRONIC.")
        }

        val rawJson = runWithFallback(primaryForYouModel, fallbackForYouModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI DJ returned an empty recommendation response.")
        }

        val json = JSONObject(rawJson)
        val personaSummary = json.optString("listeningPersonaSummary")
        val playlistsArray = json.optJSONArray("playlists")
        val byId = candidateTracks.associateBy { it.id }

        val curatedPlaylists = mutableListOf<AiForYouPlaylist>()
        if (playlistsArray != null) {
            for (pIdx in 0 until playlistsArray.length()) {
                val obj = playlistsArray.optJSONObject(pIdx) ?: continue
                val title = obj.optString("title").ifBlank { "AI DJ Mix ${pIdx + 1}" }
                val reason = obj.optString("reason")
                val vibeTag = obj.optString("vibeTag").ifBlank { "For You" }
                val preset = EqualizerPreset.fromName(obj.optString("recommendedPreset"))
                val idsArray = obj.optJSONArray("trackIds")

                val matchedTracks = mutableListOf<SyncedMediaItem>()
                val seenIds = mutableSetOf<String>()
                if (idsArray != null) {
                    for (tIdx in 0 until idsArray.length()) {
                        val track = byId[idsArray.optString(tIdx)]
                        if (track != null && seenIds.add(track.id)) {
                            matchedTracks.add(track)
                        }
                    }
                }
                if (matchedTracks.isNotEmpty()) {
                    curatedPlaylists.add(
                        AiForYouPlaylist(
                            id = "ai_dj_${pIdx}_${System.currentTimeMillis()}",
                            title = title,
                            reason = reason,
                            vibeTag = vibeTag,
                            recommendedPreset = preset,
                            tracks = matchedTracks
                        )
                    )
                }
            }
        }

        if (curatedPlaylists.isEmpty()) {
            throw IllegalStateException("AI DJ recommendations did not match playable track IDs from your library.")
        }

        return AiForYouResult(
            personaSummary = personaSummary,
            playlists = curatedPlaylists
        )
    }

    suspend fun generateSmartMix(
        userPrompt: String,
        libraryItems: List<SyncedMediaItem>,
        profile: ListeningProfileSummary,
        languageName: String,
        onStreamingProgress: (Int) -> Unit
    ): AiCuratedMix {
        val candidateTracks = libraryItems.take(80)
        val catalogLines = candidateTracks.joinToString(separator = "\n") { item ->
            val artist = item.artist.ifBlank { "Unknown Artist" }
            val album = item.album.ifBlank { "Single" }
            val genre = item.genre.ifBlank { item.mediaType }
            "id=${item.id} | title=${item.title} | artist=$artist | album=$album | genre=$genre | plays=${item.playCount} | fav=${item.favorite} | duration=${formatDuration(item.durationMs)}"
        }

        val promptText = buildString {
            appendLine("Respond with text fields written in $languageName.")
            appendLine("User Mix Request: $userPrompt")
            if (profile.topArtists.isNotEmpty() || profile.topGenres.isNotEmpty()) {
                appendLine("User Listening Affinity: topArtists=${profile.topArtists.joinToString(", ")}, topGenres=${profile.topGenres.joinToString(", ")}")
            }
            appendLine()
            appendLine("Available Device Library Tracks (${candidateTracks.size} items):")
            appendLine(catalogLines)
            appendLine()
            appendLine("Rules:")
            appendLine("1. Select 3 to 15 trackIds strictly from the exact 'id=...' values above (if fewer than 3 exist, select all relevant tracks).")
            appendLine("2. Sequence them smoothly for listening flow.")
            appendLine("3. Choose the single best recommendedPreset from: FLAT, POP, JAZZ, ROCK, BASS_BOOST, VOCAL, ACOUSTIC, ELECTRONIC.")
        }

        val rawJson = runWithFallback(primaryMixModel, fallbackMixModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI model returned an empty mix response.")
        }

        val json = JSONObject(rawJson)
        val title = json.optString("playlistTitle").ifBlank { "AI Smart Mix" }
        val moodSummary = json.optString("moodSummary")
        val djNote = json.optString("djNote")
        val preset = EqualizerPreset.fromName(json.optString("recommendedPreset"))

        val idsArray = json.optJSONArray("trackIds")
        val byId = candidateTracks.associateBy { it.id }
        val selectedTracks = mutableListOf<SyncedMediaItem>()
        val seenIds = mutableSetOf<String>()
        if (idsArray != null) {
            for (i in 0 until idsArray.length()) {
                val track = byId[idsArray.optString(i)]
                if (track != null && seenIds.add(track.id)) {
                    selectedTracks.add(track)
                }
            }
        }

        if (selectedTracks.isEmpty()) {
            throw IllegalStateException("AI mix did not match any playable track IDs from your library.")
        }

        return AiCuratedMix(
            title = title,
            moodSummary = moodSummary,
            djNote = djNote,
            recommendedPreset = preset,
            tracks = selectedTracks
        )
    }

    suspend fun sendMusicChatStream(
        userPrompt: String,
        priorMessages: List<AiChatMessage>,
        currentTrack: SyncedMediaItem?,
        activeRadio: RadioStation?,
        eqState: EqualizerUiState,
        profile: ListeningProfileSummary,
        libraryCount: Int,
        languageName: String,
        onChunkAccumulated: (String) -> Unit
    ): String {
        val history = priorMessages.takeLast(8).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val contextHeader = buildString {
            appendLine("[App Context - Reply in $languageName]")
            appendLine("Library items count: $libraryCount")
            appendLine("Listening History: totalPlays=${profile.totalPlayCount}, topArtists=${profile.topArtists.joinToString(", ").ifBlank { "none" }}, topGenres=${profile.topGenres.joinToString(", ").ifBlank { "none" }}")
            if (profile.recentHistory.isNotEmpty()) {
                appendLine("Recent plays: ${profile.recentHistory.take(5).joinToString(" -> ") { "${it.title} (${it.artist.ifBlank { "Unknown" }})" }}")
            }
            appendLine("Equalizer: enabled=${eqState.enabled}, preset=${eqState.activePreset.name}, bassBoost=${(eqState.bassBoostStrength * 100).toInt()}%")
            if (activeRadio != null) {
                appendLine("Currently playing LIVE RADIO: ${activeRadio.name} (${activeRadio.cityOrFrequency}, ${activeRadio.languageLabel}, category=${activeRadio.category.name})")
            } else if (currentTrack != null) {
                appendLine("Currently playing TRACK: '${currentTrack.title}' by '${currentTrack.artist.ifBlank { "Unknown" }}', album='${currentTrack.album.ifBlank { "Unknown" }}', genre='${currentTrack.genre.ifBlank { currentTrack.mediaType }}', duration=${formatDuration(currentTrack.durationMs)}")
            } else {
                appendLine("Nothing is currently playing.")
            }
            appendLine()
            append("User question: ")
            append(userPrompt)
        }

        val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextHeader).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunkAccumulated(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (reply.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }
        return reply
    }

    private fun currentDayWindowLabel(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..21 -> "Evening"
            else -> "Late Night"
        }
    }
}
