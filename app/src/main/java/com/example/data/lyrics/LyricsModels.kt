package com.example.data.lyrics

import kotlin.math.roundToLong

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class TrackLyrics(
    val trackId: String,
    val matchedTitle: String,
    val matchedArtist: String,
    val syncedLines: List<LyricLine>,
    val plainLines: List<String>,
    val instrumental: Boolean = false,
    val sourceLabel: String = "LRCLIB"
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasAnyLyrics: Boolean get() = syncedLines.isNotEmpty() || plainLines.isNotEmpty()
}

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data class Loading(val trackId: String) : LyricsUiState
    data class Success(val lyrics: TrackLyrics) : LyricsUiState
    data class Instrumental(
        val trackId: String,
        val matchedTitle: String,
        val matchedArtist: String
    ) : LyricsUiState
    data class NotFound(
        val trackId: String,
        val searchedQuery: String
    ) : LyricsUiState
    data class Error(
        val trackId: String,
        val message: String
    ) : LyricsUiState
}

/**
 * Parses standard and multi-timestamp LRC synchronized lyrics strings
 * (e.g. `[00:12.34] Line`, `[01:05.120] Line`, `[00:20.00][01:30.50] Chorus`)
 * including optional `[offset:+/-ms]` metadata tags.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)
    private val METADATA_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")

    fun parse(rawLrc: String?): List<LyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()

        var offsetMs = 0L
        val rawLines = rawLrc.replace("\r\n", "\n").replace('\r', '\n').split('\n')

        // First scan for optional LRC global offset tag
        for (line in rawLines) {
            val trimmed = line.trim()
            val offsetMatch = OFFSET_REGEX.matchEntire(trimmed)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                break
            }
        }

        val parsed = ArrayList<LyricLine>(rawLines.size)
        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (METADATA_TAG_REGEX.matches(trimmed)) continue
                continue
            }

            val lyricText = trimmed.replace(TIMESTAMP_REGEX, "").trim()
            if (lyricText.isEmpty()) continue

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                // LRC spec: positive offset shifts lyrics earlier (subtract offsetMs)
                val totalMs = ((minutes * 60_000L) + (seconds * 1_000L) + millis - offsetMs)
                    .coerceAtLeast(0L)
                parsed.add(LyricLine(timeMs = totalMs, text = lyricText))
            }
        }

        return parsed.sortedBy { it.timeMs }
    }

    fun parsePlain(rawPlain: String?): List<String> {
        if (rawPlain.isNullOrBlank()) return emptyList()
        return rawPlain
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    /**
     * Returns the index of the active lyric line for [positionMs], or -1 before the first line.
     * Uses a small +150ms visual lead compensation so highlight transitions land crisply on the beat.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = positionMs + 150L
        if (effectivePos < lines.first().timeMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= effectivePos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun durationSeconds(durationMs: Long): Int? {
        if (durationMs <= 0L) return null
        val sec = (durationMs / 1000.0).roundToLong().toInt()
        return sec.takeIf { it in 1..3600 }
    }
}
