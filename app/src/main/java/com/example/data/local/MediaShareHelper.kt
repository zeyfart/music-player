package com.example.data.local

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.MediaType
import com.example.data.model.RadioStation
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaShareHelper(private val context: Context) {

    private val shareCacheDir: File by lazy {
        File(context.cacheDir, "ritim_shares").apply { if (!exists()) mkdirs() }
    }

    suspend fun shareMediaItem(
        item: SyncedMediaItem,
        categoryName: String,
        preferCloudUploadTitle: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val typeEmoji = if (item.resolvedMediaType() == MediaType.VIDEO) "🎬" else "🎵"
            val summaryText = buildString {
                append("$typeEmoji ${item.title}")
                if (item.artist.isNotBlank()) append(" — ${item.artist}")
                append("\nKategori: $categoryName")
                if (item.durationMs > 0L) append(" • Süre: ${formatDuration(item.durationMs)}")
                append("\nMusic Player ile paylaşıldı")
            }

            val shareUri = resolveShareableUri(item)
            val intent = if (shareUri != null) {
                Intent(Intent.ACTION_SEND).apply {
                    type = item.mimeType.ifBlank {
                        if (item.resolvedMediaType() == MediaType.VIDEO) "video/*" else "audio/*"
                    }
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, item.title)
                    putExtra(Intent.EXTRA_TEXT, summaryText)
                    clipData = ClipData.newUri(context.contentResolver, item.title, shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, item.title)
                    putExtra(Intent.EXTRA_TEXT, summaryText)
                }
            }

            val chooserTitle = if (preferCloudUploadTitle) {
                "Bulut Uygulamasına Gönder (Drive / Dropbox)"
            } else {
                "Arkadaşlarınla Paylaş"
            }

            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sharePlaylistSummary(
        playlistTitle: String,
        items: List<SyncedMediaItem>
    ): Result<Unit> {
        return try {
            val totalDurationMs = items.sumOf { it.durationMs }
            val text = buildString {
                append("🎧 Music Player Çalma Listesi: $playlistTitle\n")
                append("${items.size} medya • Toplam ${formatDuration(totalDurationMs)}\n\n")
                items.take(25).forEachIndexed { idx, item ->
                    val tag = if (item.resolvedMediaType() == MediaType.VIDEO) "[Video]" else "[Müzik]"
                    append("${idx + 1}. ${item.title}")
                    if (item.artist.isNotBlank()) append(" - ${item.artist}")
                    append(" $tag (${formatDuration(item.durationMs)})\n")
                }
                if (items.size > 25) {
                    append("… ve ${items.size - 25} medya daha.")
                }
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Music Player Listesi: $playlistTitle")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(intent, "Çalma Listesini Paylaş").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareRadioStation(station: RadioStation): Result<Unit> {
        return try {
            val text = buildString {
                append("📻 Canlı Radyo Önerisi: ${station.name}\n")
                append("${station.slogan} • ${station.cityOrFrequency}\n")
                append("Tür: ${station.category.labelTr}\n")
                append("Music Player ile canlı dinliyorum!")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${station.name} — Canlı Radyo")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(intent, "Radyo İstasyonunu Paylaş").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveShareableUri(item: SyncedMediaItem): Uri? {
        val localStr = item.localUri ?: return null
        val sourceUri = Uri.parse(localStr)
        // Copy small-to-medium files (< 35 MB) into FileProvider cache so WhatsApp/Telegram/Instagram always get clean read permission
        val maxCopyBytes = 35L * 1024L * 1024L
        if (item.fileSizeBytes in 1L..maxCopyBytes) {
            try {
                val safeExt = when {
                    item.mimeType.contains("mp4") -> "mp4"
                    item.mimeType.contains("wav") -> "wav"
                    item.mimeType.contains("flac") -> "flac"
                    item.mimeType.contains("ogg") -> "ogg"
                    item.mimeType.startsWith("video/") -> "mp4"
                    else -> "mp3"
                }
                val cleanName = item.title
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .take(40)
                    .ifBlank { item.id }
                val cached = File(shareCacheDir, "${cleanName}.$safeExt")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(cached).use { out ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                }
                if (cached.exists() && cached.length() > 0L) {
                    return FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        cached
                    )
                }
            } catch (_: Exception) {
                // Fall back directly to original content URI
            }
        }
        return sourceUri
    }
}
