package com.example.data.model

import androidx.annotation.StringRes
import com.example.R

enum class RadioCategory(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    ALL(R.string.radio_cat_all, "Tümü"),
    FAVORITES(R.string.radio_cat_favorites, "Favoriler"),
    POP(R.string.radio_cat_pop, "Türkçe Pop"),
    SLOW(R.string.radio_cat_slow, "Slow & Romantik"),
    ARABESK(R.string.radio_cat_arabesk, "Arabesk"),
    TURKU(R.string.radio_cat_turku, "Türkü & TSM"),
    FOREIGN(R.string.radio_cat_foreign, "Yabancı Hit"),
    ROCK(R.string.radio_cat_rock, "Rock & Alternatif"),
    NEWS(R.string.radio_cat_news, "Haber & Spor")
}

data class RadioStation(
    val id: String,
    val name: String,
    val slogan: String,
    val category: RadioCategory,
    val streamUrl: String,
    val fallbackStreamUrls: List<String> = emptyList(),
    val cityOrFrequency: String,
    val accentHex: String,
    val faviconUrl: String? = null,
    val bitrateKbps: Int = 128,
    val isFromDirectory: Boolean = false
) {
    fun allCandidateUrls(): List<String> =
        (listOf(streamUrl) + fallbackStreamUrls)
            .map { it.trim() }
            .filter { it.startsWith("http://") || it.startsWith("https://") }
            .distinct()

    fun toSyncedMediaItem(isFavorite: Boolean): SyncedMediaItem = SyncedMediaItem(
        id = "radio_$id",
        userId = "radio",
        title = name,
        artist = "$slogan • $cityOrFrequency",
        album = "Canlı Türkiye Radyosu",
        mediaType = MediaType.AUDIO.name,
        categoryId = "cat_general",
        favorite = isFavorite,
        durationMs = 0L,
        fileSizeBytes = 0L,
        mimeType = if (streamUrl.contains(".m3u8", ignoreCase = true)) {
            "application/x-mpegURL"
        } else {
            "audio/mpeg"
        },
        folderName = "Canlı Radyo • ${category.labelTr}",
        localUri = streamUrl,
        cloudProvider = CloudProvider.NONE.name,
        backedUp = false,
        cloudBackupPath = null,
        playCount = 0L
    )
}
