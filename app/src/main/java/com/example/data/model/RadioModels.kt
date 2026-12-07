package com.example.data.model

import androidx.annotation.StringRes
import com.example.R
import com.example.ui.theme.AppLanguageOption

enum class RadioCategory(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    ALL(R.string.radio_cat_all, "Tümü"),
    FAVORITES(R.string.radio_cat_favorites, "Favoriler"),
    POP(R.string.radio_cat_pop, "Pop & Hit"),
    SLOW(R.string.radio_cat_slow, "Slow & Romantik"),
    ARABESK(R.string.radio_cat_arabesk, "Arabesk & Yerel"),
    TURKU(R.string.radio_cat_turku, "Halk & Klasik"),
    FOREIGN(R.string.radio_cat_foreign, "Global Hit"),
    ROCK(R.string.radio_cat_rock, "Rock & Caz"),
    NEWS(R.string.radio_cat_news, "Haber & Spor")
}

data class RadioCountryMeta(
    val languageOption: AppLanguageOption,
    val countryCodes: List<String>,
    val browserLanguages: List<String>
)

fun AppLanguageOption.toRadioCountryMeta(): RadioCountryMeta = when (this) {
    AppLanguageOption.ENGLISH -> RadioCountryMeta(this, listOf("US", "GB"), listOf("english"))
    AppLanguageOption.TURKISH -> RadioCountryMeta(this, listOf("TR"), listOf("turkish"))
    AppLanguageOption.SPANISH -> RadioCountryMeta(this, listOf("ES", "MX"), listOf("spanish"))
    AppLanguageOption.GERMAN -> RadioCountryMeta(this, listOf("DE", "AT"), listOf("german"))
    AppLanguageOption.FRENCH -> RadioCountryMeta(this, listOf("FR"), listOf("french"))
    AppLanguageOption.ITALIAN -> RadioCountryMeta(this, listOf("IT"), listOf("italian"))
    AppLanguageOption.PORTUGUESE -> RadioCountryMeta(this, listOf("BR", "PT"), listOf("portuguese"))
    AppLanguageOption.RUSSIAN -> RadioCountryMeta(this, listOf("RU"), listOf("russian"))
    AppLanguageOption.ARABIC -> RadioCountryMeta(this, listOf("SA", "EG", "AE"), listOf("arabic"))
    AppLanguageOption.CHINESE -> RadioCountryMeta(this, listOf("CN", "TW", "HK"), listOf("chinese", "mandarin"))
    AppLanguageOption.JAPANESE -> RadioCountryMeta(this, listOf("JP"), listOf("japanese"))
    AppLanguageOption.KOREAN -> RadioCountryMeta(this, listOf("KR"), listOf("korean"))
    AppLanguageOption.HINDI -> RadioCountryMeta(this, listOf("IN"), listOf("hindi"))
    AppLanguageOption.INDONESIAN -> RadioCountryMeta(this, listOf("ID"), listOf("indonesian"))
    AppLanguageOption.DUTCH -> RadioCountryMeta(this, listOf("NL", "BE"), listOf("dutch"))
    AppLanguageOption.POLISH -> RadioCountryMeta(this, listOf("PL"), listOf("polish"))
    AppLanguageOption.UKRAINIAN -> RadioCountryMeta(this, listOf("UA"), listOf("ukrainian"))
    AppLanguageOption.AZERBAIJANI -> RadioCountryMeta(this, listOf("AZ"), listOf("azerbaijani"))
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
    val isFromDirectory: Boolean = false,
    val languageCode: String = "tr",
    val countryCode: String = "TR",
    val countryFlag: String = "🇹🇷",
    val languageLabel: String = "Türkçe"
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
        album = "$countryFlag $languageLabel Radio",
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
        folderName = "$countryFlag $languageLabel • ${category.labelTr}",
        localUri = streamUrl,
        cloudProvider = CloudProvider.NONE.name,
        backedUp = false,
        cloudBackupPath = null,
        playCount = 0L
    )
}
