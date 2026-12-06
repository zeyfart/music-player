package com.example.data.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MediaType(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    AUDIO(R.string.media_type_audio, "Müzik"),
    VIDEO(R.string.media_type_video, "Video");

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CloudProvider(
    val displayName: String,
    @StringRes val displayNameRes: Int?,
    @StringRes val descriptionRes: Int,
    val descriptionTr: String,
    val accentHex: String
) {
    NONE("Not Backed Up", R.string.cloud_provider_none, R.string.cloud_provider_none_desc, "Yalnızca cihazda", "#787885"),
    GOOGLE_DRIVE("Google Drive", null, R.string.cloud_provider_gdrive_desc, "Google Drive klasörüne güvenli dosya yedekleme", "#4285F4"),
    DROPBOX("Dropbox", null, R.string.cloud_provider_dropbox_desc, "Dropbox bulut alanına senkronize yedekleme", "#0061FF"),
    ONEDRIVE("OneDrive", null, R.string.cloud_provider_onedrive_desc, "Microsoft OneDrive ile çapraz cihaz erişimi", "#0078D4"),
    OTHER_CLOUD("Other Cloud", R.string.cloud_provider_other, R.string.cloud_provider_other_desc, "Android Dosya Sağlayıcısı üzerinden yedekleme", "#0EDAA5");

    companion object {
        fun fromRaw(raw: String?): CloudProvider =
            entries.firstOrNull { it.name == raw } ?: NONE

        fun selectableProviders(): List<CloudProvider> =
            listOf(GOOGLE_DRIVE, DROPBOX, ONEDRIVE, OTHER_CLOUD)
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Music Player User",
    val themeId: String = "mint_studio",
    val fontId: String = "manrope",
    val dynamicCoverTheme: Boolean = true,
    val preferredCloudProvider: String = CloudProvider.GOOGLE_DRIVE.name,
    val autoScanEnabled: Boolean = true,
    val lastSyncDevice: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MediaCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = "music_note",
    val colorHex: String = "#F0A35E",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val trackIds: List<String> = emptyList(),
    val accentHex: String = "#F0A35E",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedMediaItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val genre: String = "",
    val mediaType: String = MediaType.AUDIO.name,
    val categoryId: String = "cat_general",
    val favorite: Boolean = false,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "audio/mpeg",
    val folderName: String = "Cihaz",
    val localUri: String? = null,
    val cloudProvider: String = CloudProvider.NONE.name,
    val backedUp: Boolean = false,
    val cloudBackupPath: String? = null,
    val playCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedMediaType(): MediaType = MediaType.fromRaw(mediaType)
    fun resolvedCloudProvider(): CloudProvider = CloudProvider.fromRaw(cloudProvider)
    fun hasPlayableLocalUri(): Boolean = !localUri.isNullOrBlank()
    fun resolvedGenre(categories: List<CategoryOption> = DefaultCategories.builtIn): String {
        val clean = genre.trim()
        if (clean.isNotBlank() && !clean.equals("<unknown>", ignoreCase = true)) {
            return clean
        }
        val matched = categories.firstOrNull { it.id == categoryId }?.name
        if (!matched.isNullOrBlank()) return matched
        return if (resolvedMediaType() == MediaType.VIDEO) "Video" else "Genel"
    }
}

data class CategoryOption(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: String,
    val custom: Boolean = false
)

enum class SmartPlaylistKind(
    @StringRes val badgeRes: Int,
    val badgeTr: String
) {
    ALL_AUDIO(R.string.smart_kind_audio, "Otomatik • Müzik"),
    ALL_VIDEO(R.string.smart_kind_video, "Otomatik • Video"),
    FAVORITES(R.string.smart_kind_favorites, "Otomatik • Favoriler"),
    RECENT(R.string.smart_kind_recent, "Otomatik • Son Eklenen"),
    FOLDER(R.string.smart_kind_folder, "Otomatik • Klasör"),
    CATEGORY(R.string.smart_kind_category, "Otomatik • Kategori"),
    ARTIST(R.string.smart_kind_artist, "Otomatik • Sanatçı"),
    DURATION(R.string.smart_kind_duration, "Otomatik • Süre")
}

data class SmartPlaylist(
    val id: String,
    val title: String,
    val subtitle: String,
    val kind: SmartPlaylistKind,
    val accentHex: String,
    val items: List<SyncedMediaItem>
)

object DefaultCategories {
    val builtIn: List<CategoryOption> = listOf(
        CategoryOption("cat_pop", "Pop", "music_note", "#FF5E7E"),
        CategoryOption("cat_rock", "Rock", "graphic_eq", "#F0A35E"),
        CategoryOption("cat_lofi", "Lo-Fi & Odak", "headphones", "#2ED3C6"),
        CategoryOption("cat_electronic", "Elektronik", "bolt", "#A78BFA"),
        CategoryOption("cat_acoustic", "Akustik", "album", "#34C759"),
        CategoryOption("cat_workout", "Spor & Enerji", "fitness", "#F59E0B"),
        CategoryOption("cat_podcast", "Podcast", "mic", "#4B7BFF"),
        CategoryOption("cat_video_clip", "Video Klip", "movie", "#EC4899"),
        CategoryOption("cat_cinema", "Film & Belgesel", "theaters", "#38BDF8"),
        CategoryOption("cat_general", "Genel", "folder", "#94A3B8")
    )

    fun inferCategoryId(genre: String?, folderName: String, mediaType: MediaType): String {
        val signal = "${genre.orEmpty()} $folderName".lowercase()
        return when {
            mediaType == MediaType.VIDEO && (signal.contains("film") || signal.contains("movie") || signal.contains("belgesel")) -> "cat_cinema"
            mediaType == MediaType.VIDEO -> "cat_video_clip"
            signal.contains("pop") || signal.contains("hit") -> "cat_pop"
            signal.contains("rock") || signal.contains("metal") || signal.contains("indie") -> "cat_rock"
            signal.contains("lofi") || signal.contains("lo-fi") || signal.contains("chill") || signal.contains("odak") || signal.contains("study") -> "cat_lofi"
            signal.contains("electro") || signal.contains("edm") || signal.contains("techno") || signal.contains("house") || signal.contains("dance") -> "cat_electronic"
            signal.contains("akustik") || signal.contains("acoustic") || signal.contains("jazz") || signal.contains("klasik") || signal.contains("classic") -> "cat_acoustic"
            signal.contains("spor") || signal.contains("gym") || signal.contains("workout") || signal.contains("run") -> "cat_workout"
            signal.contains("podcast") || signal.contains("sesli") || signal.contains("talk") -> "cat_podcast"
            else -> "cat_general"
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb.coerceAtLeast(1.0))
    }
}
