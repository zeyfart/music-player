package com.example.data.radio

import com.example.data.model.RadioCategory
import com.example.data.model.RadioStation
import com.example.data.model.toRadioCountryMeta
import com.example.ui.theme.AppLanguageOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Provides instant curated live radio stations for all 18 supported world languages/countries
 * and enriches each country/language with live health-checked streams from Radio Browser.
 */
class TurkishRadioRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val directoryMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info"
    )

    fun curatedTurkishStations(): List<RadioStation> = CURATED_TURKISH_STATIONS

    fun curatedWorldStations(): List<RadioStation> = CURATED_TURKISH_STATIONS + CURATED_WORLD_STATIONS

    suspend fun fetchEnrichedTurkishStations(): Result<List<RadioStation>> =
        fetchEnrichedStationsForLanguage(AppLanguageOption.TURKISH)

    suspend fun fetchEnrichedStationsForLanguage(
        languageOption: AppLanguageOption
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val meta = languageOption.toRadioCountryMeta()
        val curatedForLang = curatedWorldStations().filter {
            it.languageCode.equals(languageOption.code, ignoreCase = true)
        }
        val fetched = mutableListOf<RadioStation>()
        var lastError: Exception? = null

        for (countryCode in meta.countryCodes) {
            val path = "/json/stations/bycountrycodeexact/$countryCode?order=clickcount&reverse=true&limit=45&hidebroken=true"
            val result = queryMirrorList(path, languageOption, countryCode)
            result.onSuccess { list ->
                fetched += list
            }.onFailure { err ->
                if (err is Exception) lastError = err
            }
            if (fetched.size >= 25) break
        }

        if (fetched.size < 10) {
            for (langName in meta.browserLanguages) {
                val encoded = URLEncoder.encode(langName, "UTF-8")
                val path = "/json/stations/bylanguageexact/$encoded?order=clickcount&reverse=true&limit=35&hidebroken=true"
                val result = queryMirrorList(path, languageOption, meta.countryCodes.first())
                result.onSuccess { list ->
                    fetched += list
                }.onFailure { err ->
                    if (err is Exception) lastError = err
                }
                if (fetched.size >= 25) break
            }
        }

        if (fetched.isNotEmpty()) {
            Result.success(mergeCuratedAndLive(curatedForLang, fetched))
        } else {
            Result.failure(lastError ?: IllegalStateException("Radio directory currently unreachable."))
        }
    }

    private fun queryMirrorList(
        relativePath: String,
        languageOption: AppLanguageOption,
        fallbackCountryCode: String
    ): Result<List<RadioStation>> {
        var lastError: Exception? = null
        for (mirror in directoryMirrors) {
            try {
                val request = Request.Builder()
                    .url("$mirror$relativePath")
                    .header("User-Agent", "MusicPlayerAndroid/1.0")
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val parsed = parseDirectoryJson(body, languageOption, fallbackCountryCode)
                    if (parsed.isNotEmpty()) {
                        return Result.success(parsed)
                    }
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        return Result.failure(lastError ?: IllegalStateException("No stations returned"))
    }

    private fun parseDirectoryJson(
        rawJson: String,
        languageOption: AppLanguageOption,
        fallbackCountryCode: String
    ): List<RadioStation> {
        val arr = JSONArray(rawJson)
        val result = mutableListOf<RadioStation>()
        val seenUrls = mutableSetOf<String>()
        val palette = listOf("#14C89E", "#F0A35E", "#38BDF8", "#8B5CF6", "#3B82F6", "#F59E0B", "#EC4899", "#EF4444")

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val resolved = obj.optString("url_resolved").trim().ifBlank { obj.optString("url").trim() }
            val lastCheckOk = obj.optInt("lastcheckok", 1) == 1
            if (name.length < 2 || resolved.isBlank() || !lastCheckOk) continue
            if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) continue
            if (resolved.endsWith(".pls", ignoreCase = true) || resolved.endsWith(".asx", ignoreCase = true)) continue
            if (!seenUrls.add(resolved.lowercase())) continue

            val tags = obj.optString("tags").lowercase()
            val state = obj.optString("state").trim()
            val country = obj.optString("countrycode").trim().ifBlank { fallbackCountryCode }
            val bitrate = obj.optInt("bitrate", 128).takeIf { it > 0 } ?: 128
            val favicon = obj.optString("favicon").trim().takeIf { it.startsWith("https://") }
            val uuid = obj.optString("stationuuid").trim().ifBlank { "${languageOption.code}_dir_$i" }
            val category = inferRadioCategory(name, tags)
            val slogan = buildSlogan(tags, category, languageOption)
            val location = state.ifBlank { "${languageOption.nativeName} • $bitrate kbps" }

            result.add(
                RadioStation(
                    id = uuid,
                    name = name.take(44),
                    slogan = slogan,
                    category = category,
                    streamUrl = resolved,
                    cityOrFrequency = location,
                    accentHex = palette[result.size % palette.size],
                    faviconUrl = favicon,
                    bitrateKbps = bitrate,
                    isFromDirectory = true,
                    languageCode = languageOption.code,
                    countryCode = country,
                    countryFlag = languageOption.flagEmoji,
                    languageLabel = languageOption.nativeName
                )
            )
        }
        return result
    }

    private fun mergeCuratedAndLive(
        curatedList: List<RadioStation>,
        liveStations: List<RadioStation>
    ): List<RadioStation> {
        val normalizedLive = liveStations.groupBy { normalizeName(it.name) }
        val usedNormalizedNames = mutableSetOf<String>()

        val enrichedCurated = curatedList.map { curated ->
            val key = normalizeName(curated.name)
            usedNormalizedNames.add(key)
            val liveMatches = normalizedLive[key].orEmpty()
                .ifEmpty {
                    liveStations.filter { live ->
                        val liveKey = normalizeName(live.name)
                        liveKey == key || (key.length >= 6 && liveKey.contains(key))
                    }
                }

            val bestLive = liveMatches.firstOrNull()
            if (bestLive != null) {
                val combinedFallbacks = (
                    listOf(curated.streamUrl) +
                        curated.fallbackStreamUrls +
                        liveMatches.map { it.streamUrl }
                    ).filter { it != bestLive.streamUrl }.distinct()
                curated.copy(
                    streamUrl = bestLive.streamUrl,
                    fallbackStreamUrls = combinedFallbacks,
                    faviconUrl = curated.faviconUrl ?: bestLive.faviconUrl,
                    bitrateKbps = bestLive.bitrateKbps
                )
            } else {
                curated
            }
        }

        val extras = liveStations.filter { live ->
            val key = normalizeName(live.name)
            val alreadyIncluded = usedNormalizedNames.any { existing ->
                existing == key || (existing.length >= 6 && key.contains(existing))
            }
            if (!alreadyIncluded) {
                usedNormalizedNames.add(key)
                true
            } else {
                false
            }
        }.take(24)

        return enrichedCurated + extras
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase()
            .replace("ı", "i")
            .replace("ğ", "g")
            .replace("ü", "u")
            .replace("ş", "s")
            .replace("ö", "o")
            .replace("ç", "c")
            .replace(Regex("[^a-z0-9]"), "")

    private fun inferRadioCategory(name: String, tags: String): RadioCategory {
        val s = "${normalizeName(name)} $tags"
        return when {
            s.contains("arabesk") || s.contains("fantezi") || s.contains("kralfm") || s.contains("baba") || s.contains("damar") || s.contains("schlager") || s.contains("sertanejo") -> RadioCategory.ARABESK
            s.contains("turku") || s.contains("halk") || s.contains("tsm") || s.contains("nagme") || s.contains("sanat") || s.contains("classic") || s.contains("klassik") || s.contains("folk") -> RadioCategory.TURKU
            s.contains("slow") || s.contains("love") || s.contains("akustik") || s.contains("romantic") || s.contains("chill") || s.contains("lounge") || s.contains("ambient") -> RadioCategory.SLOW
            s.contains("haber") || s.contains("news") || s.contains("talk") || s.contains("spor") || s.contains("sport") || s.contains("info") || s.contains("npr") || s.contains("bbc") -> RadioCategory.NEWS
            s.contains("rock") || s.contains("eksen") || s.contains("metal") || s.contains("indie") || s.contains("alternat") || s.contains("radyo3") || s.contains("jazz") -> RadioCategory.ROCK
            s.contains("dance") || s.contains("club") || s.contains("electronic") || s.contains("edm") || s.contains("hits") || s.contains("top 40") -> RadioCategory.FOREIGN
            else -> RadioCategory.POP
        }
    }

    private fun buildSlogan(tags: String, category: RadioCategory, lang: AppLanguageOption): String {
        val cleanTags = tags.split(",")
            .map { it.trim() }
            .filter {
                it.length in 2..20 &&
                    !it.equals(lang.englishName, ignoreCase = true) &&
                    !it.equals("turkey", ignoreCase = true)
            }
            .take(2)
            .joinToString(" • ") { it.replaceFirstChar { c -> c.uppercase() } }
        return cleanTags.ifBlank { "${lang.nativeName} • ${category.labelTr}" }
    }

    companion object {
        private fun worldStation(
            id: String,
            name: String,
            slogan: String,
            category: RadioCategory,
            streamUrl: String,
            fallbackStreamUrls: List<String> = emptyList(),
            cityOrFrequency: String,
            accentHex: String,
            language: AppLanguageOption,
            countryCode: String
        ) = RadioStation(
            id = id,
            name = name,
            slogan = slogan,
            category = category,
            streamUrl = streamUrl,
            fallbackStreamUrls = fallbackStreamUrls,
            cityOrFrequency = cityOrFrequency,
            accentHex = accentHex,
            languageCode = language.code,
            countryCode = countryCode,
            countryFlag = language.flagEmoji,
            languageLabel = language.nativeName
        )

        val CURATED_TURKISH_STATIONS: List<RadioStation> = listOf(
            RadioStation(
                id = "powerturk",
                name = "PowerTürk",
                slogan = "Önce Müzik • En Hit Türkçe Pop",
                category = RadioCategory.POP,
                streamUrl = "https://listen.powerapp.com.tr/powerturk/abr/playlist.m3u8",
                fallbackStreamUrls = listOf(
                    "https://live.powerapp.com.tr/powerturk/abr/powerturk/128/chunks.m3u8",
                    "http://icast.powergroup.com.tr/PowerTurk/mpeg/128/home"
                ),
                cityOrFrequency = "99.8 FM • İstanbul",
                accentHex = "#FF4D6D"
            ),
            RadioStation(
                id = "radyo_fenomen",
                name = "Radyo Fenomen",
                slogan = "Maximum Hit Music",
                category = RadioCategory.FOREIGN,
                streamUrl = "https://listen.radyofenomen.com/fenomen/128/icecast.audio",
                fallbackStreamUrls = listOf(
                    "https://listen.radyofenomen.com/fenomen/256/icecast.audio",
                    "https://listen.radyofenomen.com/fenomen/96/icecast.audio"
                ),
                cityOrFrequency = "100.4 FM • Ulusal",
                accentHex = "#A78BFA"
            ),
            RadioStation(
                id = "fenomen_turk",
                name = "Fenomen Türk",
                slogan = "Türkçe Pop & Club Hitleri",
                category = RadioCategory.POP,
                streamUrl = "https://listen.radyofenomen.com/fenomenturk/128/icecast.audio",
                fallbackStreamUrls = listOf("https://listen.radyofenomen.com/fenomenturk/256/icecast.audio"),
                cityOrFrequency = "Dijital • Ulusal",
                accentHex = "#EC4899"
            ),
            RadioStation(
                id = "kral_pop",
                name = "Kral Pop Radyo",
                slogan = "Türkçe Pop'un Kralı",
                category = RadioCategory.POP,
                streamUrl = "https://ssldyg.radyotvonline.com/smil/smil:kralpop.smil/playlist.m3u8",
                fallbackStreamUrls = listOf("http://46.20.3.201:80/"),
                cityOrFrequency = "94.7 FM • Ulusal",
                accentHex = "#F59E0B"
            ),
            RadioStation(
                id = "kral_fm",
                name = "Kral FM",
                slogan = "Arabesk & Fantezi Müziğin Kalbi",
                category = RadioCategory.ARABESK,
                streamUrl = "https://ssldyg.radyotvonline.com/smil/smil:kralfm.smil/playlist.m3u8",
                fallbackStreamUrls = listOf("http://46.20.3.204:80/"),
                cityOrFrequency = "92.0 FM • Ulusal",
                accentHex = "#EF4444"
            ),
            RadioStation(
                id = "trt_fm",
                name = "TRT FM",
                slogan = "Türkiye'nin Sesi • Seçkin Türkçe Müzik",
                category = RadioCategory.POP,
                streamUrl = "https://trt.radyotvonline.net/trtfm",
                fallbackStreamUrls = listOf("https://rd-trtfm.medya.trt.com.tr/master.m3u8"),
                cityOrFrequency = "91.4 FM • Ulusal",
                accentHex = "#E11D48"
            ),
            RadioStation(
                id = "trt_turku",
                name = "TRT Türkü",
                slogan = "Anadolu'nun Türküleri",
                category = RadioCategory.TURKU,
                streamUrl = "https://trt.radyotvonline.net/trtturku",
                fallbackStreamUrls = listOf("https://rd-trtturku.medya.trt.com.tr/master.m3u8"),
                cityOrFrequency = "Ulusal • TRT",
                accentHex = "#F0A35E"
            ),
            RadioStation(
                id = "trt_nagme",
                name = "TRT Nağme",
                slogan = "Türk Sanat Müziği Klasikleri",
                category = RadioCategory.TURKU,
                streamUrl = "https://trt.radyotvonline.net/trtnagme",
                fallbackStreamUrls = listOf("https://rd-trtnagme.medya.trt.com.tr/master.m3u8"),
                cityOrFrequency = "Ulusal • TRT",
                accentHex = "#10B981"
            ),
            RadioStation(
                id = "joyturk",
                name = "JoyTürk",
                slogan = "Türkçe Slow & Akustik",
                category = RadioCategory.SLOW,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURK_SC",
                fallbackStreamUrls = listOf("https://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURKAAC.aac"),
                cityOrFrequency = "89.0 FM • Ulusal",
                accentHex = "#2ED3C6"
            ),
            RadioStation(
                id = "slow_turk",
                name = "Slow Türk",
                slogan = "Aşkın Frekansı",
                category = RadioCategory.SLOW,
                streamUrl = "https://radyo.duhnet.tv/slowturk",
                cityOrFrequency = "95.3 FM • Ulusal",
                accentHex = "#F472B6"
            ),
            RadioStation(
                id = "super_fm",
                name = "Süper FM",
                slogan = "Türkiye'nin En Süper Radyosu",
                category = RadioCategory.POP,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/SUPER_FM_SC",
                fallbackStreamUrls = listOf("https://playerservices.streamtheworld.com/api/livestream-redirect/SUPER_FMAAC.aac"),
                cityOrFrequency = "90.8 FM • Ulusal",
                accentHex = "#3B82F6"
            ),
            RadioStation(
                id = "power_fm",
                name = "Power FM",
                slogan = "Yabancı Pop & Dans Hitleri",
                category = RadioCategory.FOREIGN,
                streamUrl = "https://listen.powerapp.com.tr/powerfm/abr/playlist.m3u8",
                fallbackStreamUrls = listOf("http://powerfm.listenpowerapp.com.tr/powerfm/mpeg/icecast.audio"),
                cityOrFrequency = "100.0 FM • İstanbul",
                accentHex = "#6366F1"
            ),
            RadioStation(
                id = "power_pop",
                name = "Power Pop",
                slogan = "Sadece En İyi Pop Şarkılar",
                category = RadioCategory.POP,
                streamUrl = "https://listen.powerapp.com.tr/powerpop/abr/playlist.m3u8",
                cityOrFrequency = "101.0 FM • İstanbul",
                accentHex = "#FB7185"
            ),
            RadioStation(
                id = "power_love",
                name = "Power Love",
                slogan = "Romantik Yabancı & Slow",
                category = RadioCategory.SLOW,
                streamUrl = "https://listen.powerapp.com.tr/powerlove/abr/playlist.m3u8",
                cityOrFrequency = "100.2 FM • İstanbul",
                accentHex = "#E879F9"
            ),
            RadioStation(
                id = "metro_fm",
                name = "Metro FM",
                slogan = "Dünya Listelerinin Nabzı",
                category = RadioCategory.FOREIGN,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/METRO_FM_SC",
                fallbackStreamUrls = listOf("https://playerservices.streamtheworld.com/api/livestream-redirect/METRO_FMAAC.aac"),
                cityOrFrequency = "97.2 FM • Ulusal",
                accentHex = "#38BDF8"
            ),
            RadioStation(
                id = "virgin_radio_tr",
                name = "Virgin Radio Türkiye",
                slogan = "Yabancı Hit & Rock Enerjisi",
                category = RadioCategory.FOREIGN,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/VIRGIN_RADIO_SC",
                cityOrFrequency = "106.2 FM • Ulusal",
                accentHex = "#DC2626"
            ),
            RadioStation(
                id = "radyo_d",
                name = "Radyo D",
                slogan = "Türkiye'nin En Çok Dinlenen Pop Radyosu",
                category = RadioCategory.POP,
                streamUrl = "https://radyo.duhnet.tv/radyod",
                cityOrFrequency = "104.0 FM • Ulusal",
                accentHex = "#0EA5E9"
            ),
            RadioStation(
                id = "alem_fm",
                name = "Alem FM",
                slogan = "Türkiye'nin Radyosu",
                category = RadioCategory.POP,
                streamUrl = "https://turkmedya.radyotvonline.net/alemfmaac",
                cityOrFrequency = "89.2 FM • Ulusal",
                accentHex = "#F97316"
            ),
            RadioStation(
                id = "joyturk_akustik",
                name = "JoyTürk Akustik",
                slogan = "Sade Akustik Canlı Performanslar",
                category = RadioCategory.SLOW,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/JOYTURK_AKUSTIK_SC",
                cityOrFrequency = "Dijital • Ulusal",
                accentHex = "#14B8A6"
            ),
            RadioStation(
                id = "radyo_eksen",
                name = "Radyo Eksen",
                slogan = "Modern Rock & Bağımsız Müzik",
                category = RadioCategory.ROCK,
                streamUrl = "https://ssldyg.radyotvonline.com/smil/smil:radyoeksen.smil/playlist.m3u8",
                cityOrFrequency = "96.2 FM • İstanbul",
                accentHex = "#8B5CF6"
            ),
            RadioStation(
                id = "trt_radyo3",
                name = "TRT Radyo 3",
                slogan = "Klasik, Caz, Çok Sesli & Rock",
                category = RadioCategory.ROCK,
                streamUrl = "https://trt.radyotvonline.net/trtradyo3",
                fallbackStreamUrls = listOf("https://rd-trtradyo3.medya.trt.com.tr/master.m3u8"),
                cityOrFrequency = "88.2 FM • Ulusal",
                accentHex = "#22C55E"
            ),
            RadioStation(
                id = "best_fm",
                name = "Best FM",
                slogan = "Türkiye'nin En İyi Radyosu",
                category = RadioCategory.POP,
                streamUrl = "http://46.20.7.126/bestfmmp3",
                cityOrFrequency = "98.4 FM • Ulusal",
                accentHex = "#F59E0B"
            ),
            RadioStation(
                id = "baba_radyo",
                name = "Baba Radyo",
                slogan = "Arabesk & Taverna Klasikleri",
                category = RadioCategory.ARABESK,
                streamUrl = "http://37.247.98.7/babaradyomp3",
                cityOrFrequency = "105.6 FM • İstanbul",
                accentHex = "#B45309"
            ),
            RadioStation(
                id = "trt_haber_radyo",
                name = "TRT Radyo Haber",
                slogan = "Güncel Haberler & Canlı Yayınlar",
                category = RadioCategory.NEWS,
                streamUrl = "https://trt.radyotvonline.net/trthaber",
                fallbackStreamUrls = listOf("https://rd-trtradyohaber.medya.trt.com.tr/master.m3u8"),
                cityOrFrequency = "Ulusal • TRT",
                accentHex = "#2563EB"
            )
        )

        val CURATED_WORLD_STATIONS: List<RadioStation> = listOf(
            // English (US / UK)
            worldStation(
                id = "en_kexp",
                name = "KEXP 90.3 FM Seattle",
                slogan = "Where the Music Matters • Indie & Alt",
                category = RadioCategory.ROCK,
                streamUrl = "https://kexp-mp3-128.streamguys1.com/kexp128.mp3",
                cityOrFrequency = "90.3 FM • Seattle",
                accentHex = "#F97316",
                language = AppLanguageOption.ENGLISH,
                countryCode = "US"
            ),
            worldStation(
                id = "en_somafm_groove",
                name = "SomaFM Groove Salad",
                slogan = "Ambient & Downtempo Beats",
                category = RadioCategory.SLOW,
                streamUrl = "https://ice2.somafm.com/groovesalad-128-mp3",
                fallbackStreamUrls = listOf("https://ice1.somafm.com/groovesalad-128-aac"),
                cityOrFrequency = "San Francisco • Digital",
                accentHex = "#14C89E",
                language = AppLanguageOption.ENGLISH,
                countryCode = "US"
            ),
            worldStation(
                id = "en_npr_news",
                name = "NPR Live Program Stream",
                slogan = "National Public Radio • News & Culture",
                category = RadioCategory.NEWS,
                streamUrl = "https://npr-ice.streamguys1.com/live.mp3",
                cityOrFrequency = "Washington D.C. • National",
                accentHex = "#2563EB",
                language = AppLanguageOption.ENGLISH,
                countryCode = "US"
            ),
            worldStation(
                id = "en_bbc_world",
                name = "BBC World Service",
                slogan = "Global News & Features in English",
                category = RadioCategory.NEWS,
                streamUrl = "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service",
                cityOrFrequency = "London • Global",
                accentHex = "#DC2626",
                language = AppLanguageOption.ENGLISH,
                countryCode = "GB"
            ),

            // Spanish (ES)
            worldStation(
                id = "es_los40",
                name = "LOS40 España",
                slogan = "Todos los Éxitos • Spanish Pop",
                category = RadioCategory.POP,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40.mp3",
                fallbackStreamUrls = listOf("https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40AAC.aac"),
                cityOrFrequency = "93.9 FM • Madrid",
                accentHex = "#EF4444",
                language = AppLanguageOption.SPANISH,
                countryCode = "ES"
            ),
            worldStation(
                id = "es_cadena_dial",
                name = "Cadena Dial",
                slogan = "Lo Mejor de la Música en Español",
                category = RadioCategory.SLOW,
                streamUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/CADENADIAL.mp3",
                cityOrFrequency = "91.7 FM • España",
                accentHex = "#F59E0B",
                language = AppLanguageOption.SPANISH,
                countryCode = "ES"
            ),
            worldStation(
                id = "es_rne_1",
                name = "RNE Radio Nacional",
                slogan = "Información y Música en Directo",
                category = RadioCategory.NEWS,
                streamUrl = "https://dispatcher.rndfnk.com/crtve/rne1/main/mp3/high",
                cityOrFrequency = "Nacional • España",
                accentHex = "#2563EB",
                language = AppLanguageOption.SPANISH,
                countryCode = "ES"
            ),

            // German (DE)
            worldStation(
                id = "de_antenne_bayern",
                name = "Antenne Bayern",
                slogan = "Alle aktuellen Hits für Bayern",
                category = RadioCategory.POP,
                streamUrl = "https://stream.antenne.de/antenne/stream/mp3",
                cityOrFrequency = "103.8 FM • München",
                accentHex = "#0EA5E9",
                language = AppLanguageOption.GERMAN,
                countryCode = "DE"
            ),
            worldStation(
                id = "de_dlf_kultur",
                name = "Deutschlandfunk Kultur",
                slogan = "Kultur, Feuilleton & Klassik",
                category = RadioCategory.TURKU,
                streamUrl = "https://st02.sslstream.dlf.de/dlf/02/128/mp3/stream.mp3",
                cityOrFrequency = "National • Deutschland",
                accentHex = "#F97316",
                language = AppLanguageOption.GERMAN,
                countryCode = "DE"
            ),
            worldStation(
                id = "de_rock_antenne",
                name = "Rock Antenne",
                slogan = "Bester Rock Nonstop",
                category = RadioCategory.ROCK,
                streamUrl = "https://stream.rockantenne.de/rockantenne/stream/mp3",
                cityOrFrequency = "94.5 FM • Deutschland",
                accentHex = "#8B5CF6",
                language = AppLanguageOption.GERMAN,
                countryCode = "DE"
            ),

            // French (FR)
            worldStation(
                id = "fr_fip",
                name = "FIP Radio France",
                slogan = "Éclectique, Jazz, Soul & Groove",
                category = RadioCategory.ROCK,
                streamUrl = "https://icecast.radiofrance.fr/fip-midfi.mp3",
                fallbackStreamUrls = listOf("https://icecast.radiofrance.fr/fip-hifi.aac"),
                cityOrFrequency = "105.1 FM • Paris",
                accentHex = "#EC4899",
                language = AppLanguageOption.FRENCH,
                countryCode = "FR"
            ),
            worldStation(
                id = "fr_france_inter",
                name = "France Inter",
                slogan = "Première Radio de France",
                category = RadioCategory.NEWS,
                streamUrl = "https://icecast.radiofrance.fr/franceinter-midfi.mp3",
                cityOrFrequency = "87.8 FM • Paris",
                accentHex = "#EF4444",
                language = AppLanguageOption.FRENCH,
                countryCode = "FR"
            ),
            worldStation(
                id = "fr_cherie_fm",
                name = "Chérie FM",
                slogan = "Le Meilleur de la Musique Pop & Love",
                category = RadioCategory.POP,
                streamUrl = "https://scdn.nrjaudio.fm/adwz2/fr/30201/mp3_128.mp3",
                cityOrFrequency = "91.3 FM • France",
                accentHex = "#A78BFA",
                language = AppLanguageOption.FRENCH,
                countryCode = "FR"
            ),

            // Italian (IT)
            worldStation(
                id = "it_rtl_1025",
                name = "RTL 102.5",
                slogan = "Very Normal People • Hit Italiane",
                category = RadioCategory.POP,
                streamUrl = "https://streamingv2.shoutcast.com/rtl-1025",
                cityOrFrequency = "102.5 FM • Milano",
                accentHex = "#10B981",
                language = AppLanguageOption.ITALIAN,
                countryCode = "IT"
            ),
            worldStation(
                id = "it_rds",
                name = "RDS 100% Grandi Successi",
                slogan = "Musica e Intrattenimento Italiano",
                category = RadioCategory.POP,
                streamUrl = "https://icstream.rds.radio/rds",
                cityOrFrequency = "103.0 FM • Roma",
                accentHex = "#EC4899",
                language = AppLanguageOption.ITALIAN,
                countryCode = "IT"
            ),
            worldStation(
                id = "it_rai_radio1",
                name = "RAI Radio 1",
                slogan = "Informazione e Sport in Diretta",
                category = RadioCategory.NEWS,
                streamUrl = "https://icestreaming.rai.it/1.mp3",
                cityOrFrequency = "Nazionale • Italia",
                accentHex = "#2563EB",
                language = AppLanguageOption.ITALIAN,
                countryCode = "IT"
            ),

            // Portuguese (BR / PT)
            worldStation(
                id = "pt_jovem_pan",
                name = "Jovem Pan FM",
                slogan = "Os Maiores Sucessos do Brasil",
                category = RadioCategory.POP,
                streamUrl = "https://r13.ciclano.io:15035/stream",
                cityOrFrequency = "100.9 FM • São Paulo",
                accentHex = "#F59E0B",
                language = AppLanguageOption.PORTUGUESE,
                countryCode = "BR"
            ),
            worldStation(
                id = "pt_antena1",
                name = "Antena 1 Brasil",
                slogan = "Música Suave & Clássicos",
                category = RadioCategory.SLOW,
                streamUrl = "https://antenaone.crossradio.com.br/stream/1;",
                cityOrFrequency = "94.7 FM • São Paulo",
                accentHex = "#14B8A6",
                language = AppLanguageOption.PORTUGUESE,
                countryCode = "BR"
            ),
            worldStation(
                id = "pt_rtp_antena1",
                name = "RTP Antena 1 Portugal",
                slogan = "A Rádio Pública Portuguesa",
                category = RadioCategory.NEWS,
                streamUrl = "https://streaming-live.rtp.pt/liveradio/antena180a/playlist.m3u8",
                cityOrFrequency = "95.7 FM • Lisboa",
                accentHex = "#22C55E",
                language = AppLanguageOption.PORTUGUESE,
                countryCode = "PT"
            ),

            // Russian (RU)
            worldStation(
                id = "ru_europa_plus",
                name = "Europa Plus Russia",
                slogan = "Топ-Хит Музыка • Russian & Global",
                category = RadioCategory.POP,
                streamUrl = "https://ep128.hostingradio.ru:8030/ep128",
                cityOrFrequency = "106.2 FM • Москва",
                accentHex = "#3B82F6",
                language = AppLanguageOption.RUSSIAN,
                countryCode = "RU"
            ),
            worldStation(
                id = "ru_retro_fm",
                name = "Retro FM",
                slogan = "Золотые Хиты 70х, 80х и 90х",
                category = RadioCategory.SLOW,
                streamUrl = "https://retroserver.streamr.ru:8043/retro128",
                cityOrFrequency = "88.3 FM • Москва",
                accentHex = "#F97316",
                language = AppLanguageOption.RUSSIAN,
                countryCode = "RU"
            ),
            worldStation(
                id = "ru_nashe",
                name = "Наше Радио (Nashe Radio)",
                slogan = "Русский Рок",
                category = RadioCategory.ROCK,
                streamUrl = "https://nashe1.hostingradio.ru:80/nashe-128.mp3",
                cityOrFrequency = "101.7 FM • Россия",
                accentHex = "#EF4444",
                language = AppLanguageOption.RUSSIAN,
                countryCode = "RU"
            ),

            // Arabic (SA / EG / AE)
            worldStation(
                id = "ar_mbc_fm",
                name = "MBC FM Arabia",
                slogan = "أجمل الأغاني العربية والخليجية",
                category = RadioCategory.POP,
                streamUrl = "https://shls-mbcfm-prod-dub.shahid.net/out/v1/68e688c3b9724e4c9f8b5bb0f17e0d2e/index.m3u8",
                cityOrFrequency = "103.0 FM • Riyadh",
                accentHex = "#10B981",
                language = AppLanguageOption.ARABIC,
                countryCode = "SA"
            ),
            worldStation(
                id = "ar_nogoum_fm",
                name = "Nogoum FM 100.6",
                slogan = "نجوم إف إم • Cairo Hits",
                category = RadioCategory.POP,
                streamUrl = "https://audio.nrpstream.com/listen/nogoumfm/radio.mp3",
                cityOrFrequency = "100.6 FM • Cairo",
                accentHex = "#F59E0B",
                language = AppLanguageOption.ARABIC,
                countryCode = "EG"
            ),
            worldStation(
                id = "ar_monte_carlo",
                name = "Monte Carlo Doualiya",
                slogan = "أخبار وموسيقى عربية مباشرة",
                category = RadioCategory.NEWS,
                streamUrl = "https://montecarlodoualiya128k.ice.infomaniak.ch/mc-doualiya.mp3",
                cityOrFrequency = "Arabic World • News",
                accentHex = "#2563EB",
                language = AppLanguageOption.ARABIC,
                countryCode = "SA"
            ),

            // Chinese (CN / TW / HK)
            worldStation(
                id = "zh_rthk_1",
                name = "RTHK Radio 1 香港電台",
                slogan = "新聞、時事與華語金曲",
                category = RadioCategory.NEWS,
                streamUrl = "https://rthkaudio1-lh.akamaihd.net/i/radio1_1@355864/master.m3u8",
                cityOrFrequency = "92.6 FM • Hong Kong",
                accentHex = "#EF4444",
                language = AppLanguageOption.CHINESE,
                countryCode = "HK"
            ),
            worldStation(
                id = "zh_rthk_2",
                name = "RTHK Radio 2 中文流行",
                slogan = "華語流行音樂與文化",
                category = RadioCategory.POP,
                streamUrl = "https://rthkaudio2-lh.akamaihd.net/i/radio2_1@355865/master.m3u8",
                cityOrFrequency = "94.8 FM • Hong Kong",
                accentHex = "#EC4899",
                language = AppLanguageOption.CHINESE,
                countryCode = "HK"
            ),
            worldStation(
                id = "zh_hit_fm",
                name = "Hit FM 聯播網",
                slogan = "華語流行音樂第一台",
                category = RadioCategory.POP,
                streamUrl = "https://stream.rcs.revma.com/aw9uqybc1g8uv",
                cityOrFrequency = "107.7 FM • Taipei",
                accentHex = "#F59E0B",
                language = AppLanguageOption.CHINESE,
                countryCode = "TW"
            ),

            // Japanese (JP)
            worldStation(
                id = "ja_jpop_sakura",
                name = "J-Pop Sakura 懐かしい",
                slogan = "日本の名曲・シティポップ",
                category = RadioCategory.POP,
                streamUrl = "https://cast1.torontocast.com:2170/;",
                cityOrFrequency = "Tokyo • J-Pop",
                accentHex = "#F472B6",
                language = AppLanguageOption.JAPANESE,
                countryCode = "JP"
            ),
            worldStation(
                id = "ja_shonan_beach",
                name = "Shonan Beach FM",
                slogan = "湘南ジャズ & ビーチミュージック",
                category = RadioCategory.ROCK,
                streamUrl = "https://shonanbeachfm.out.airtime.pro/shonanbeachfm_a",
                cityOrFrequency = "78.9 FM • Kanagawa",
                accentHex = "#0EA5E9",
                language = AppLanguageOption.JAPANESE,
                countryCode = "JP"
            ),
            worldStation(
                id = "ja_ottava",
                name = "OTTAVA Classical Japan",
                slogan = "クラシック音楽専門局",
                category = RadioCategory.TURKU,
                streamUrl = "https://stream.ottava.jp/ottava",
                cityOrFrequency = "Tokyo • Classical",
                accentHex = "#8B5CF6",
                language = AppLanguageOption.JAPANESE,
                countryCode = "JP"
            ),

            // Korean (KR)
            worldStation(
                id = "ko_kpop_bigb",
                name = "Big B Radio K-Pop",
                slogan = "최신 K-POP & 아시안 히트",
                category = RadioCategory.POP,
                streamUrl = "https://antares.dribbcast.com/proxy/kpop?mp=/s",
                cityOrFrequency = "Seoul • K-Pop",
                accentHex = "#EC4899",
                language = AppLanguageOption.KOREAN,
                countryCode = "KR"
            ),
            worldStation(
                id = "ko_tbs_efm",
                name = "TBS 95.1 FM Seoul",
                slogan = "서울의 음악과 정보",
                category = RadioCategory.NEWS,
                streamUrl = "https://cdnfm.tbs.seoul.kr/tbs/_definst_/tbs_fm_web_360.smil/playlist.m3u8",
                cityOrFrequency = "95.1 FM • Seoul",
                accentHex = "#3B82F6",
                language = AppLanguageOption.KOREAN,
                countryCode = "KR"
            ),
            worldStation(
                id = "ko_gugak",
                name = "Gugak FM 국악방송",
                slogan = "한국 전통 음악과 클래식",
                category = RadioCategory.TURKU,
                streamUrl = "https://mgugaklive.nowcdn.co.kr/gugakradio/gugakradio.stream/playlist.m3u8",
                cityOrFrequency = "99.1 FM • Korea",
                accentHex = "#14B8A6",
                language = AppLanguageOption.KOREAN,
                countryCode = "KR"
            ),

            // Hindi (IN)
            worldStation(
                id = "hi_air_vividh",
                name = "AIR Vividh Bharati",
                slogan = "विविध भारती • Classic Bollywood",
                category = RadioCategory.POP,
                streamUrl = "https://air.pc.cdn.bitgravity.com/air/live/pbaudio001/playlist.m3u8",
                cityOrFrequency = "102.8 FM • Mumbai",
                accentHex = "#F97316",
                language = AppLanguageOption.HINDI,
                countryCode = "IN"
            ),
            worldStation(
                id = "hi_air_fm_gold",
                name = "AIR FM Gold Delhi",
                slogan = "बॉलीवुड और समाचार",
                category = RadioCategory.SLOW,
                streamUrl = "https://airhlspush.pc.cdn.bitgravity.com/httppush/hlspbaudio005/hlspbaudio00564kbps.m3u8",
                cityOrFrequency = "100.1 FM • New Delhi",
                accentHex = "#F59E0B",
                language = AppLanguageOption.HINDI,
                countryCode = "IN"
            ),
            worldStation(
                id = "hi_bollywood_hits",
                name = "Radio City Hindi",
                slogan = "सुपरहिट हिंदी गाने",
                category = RadioCategory.POP,
                streamUrl = "https://prclive1.listenon.in/",
                cityOrFrequency = "91.1 FM • India",
                accentHex = "#EC4899",
                language = AppLanguageOption.HINDI,
                countryCode = "IN"
            ),

            // Indonesian (ID)
            worldStation(
                id = "id_prambors",
                name = "Prambors FM Jakarta",
                slogan = "Indonesia's #1 Hit Music Station",
                category = RadioCategory.POP,
                streamUrl = "https://22253.live.streamtheworld.com/PRAMBORS_FMAAC.aac",
                cityOrFrequency = "102.2 FM • Jakarta",
                accentHex = "#F59E0B",
                language = AppLanguageOption.INDONESIAN,
                countryCode = "ID"
            ),
            worldStation(
                id = "id_rri_pro2",
                name = "RRI Pro 2 Jakarta",
                slogan = "Musik & Kreativitas Anak Muda",
                category = RadioCategory.POP,
                streamUrl = "https://stream-node0.rri.co.id/streaming/14/9014/rrijakartapro2.mp3",
                cityOrFrequency = "105.0 FM • Jakarta",
                accentHex = "#10B981",
                language = AppLanguageOption.INDONESIAN,
                countryCode = "ID"
            ),
            worldStation(
                id = "id_delta_fm",
                name = "Delta FM Indonesia",
                slogan = "Lagu Terenak • Easy Listening",
                category = RadioCategory.SLOW,
                streamUrl = "https://22283.live.streamtheworld.com/DELTA_FMAAC.aac",
                cityOrFrequency = "99.1 FM • Jakarta",
                accentHex = "#38BDF8",
                language = AppLanguageOption.INDONESIAN,
                countryCode = "ID"
            ),

            // Dutch (NL)
            worldStation(
                id = "nl_npo_radio2",
                name = "NPO Radio 2",
                slogan = "De Beste Pop & Klassiekers",
                category = RadioCategory.POP,
                streamUrl = "https://icecast.omroep.nl/radio2-bb-mp3",
                cityOrFrequency = "92.6 FM • Nederland",
                accentHex = "#EF4444",
                language = AppLanguageOption.DUTCH,
                countryCode = "NL"
            ),
            worldStation(
                id = "nl_qmusic",
                name = "Qmusic Nederland",
                slogan = "You Make Us Q • Top Hits",
                category = RadioCategory.POP,
                streamUrl = "https://icecast-qmusicnl-cdp.triple-it.nl/Qmusic_nl_live_96.mp3",
                cityOrFrequency = "100.7 FM • Amsterdam",
                accentHex = "#EC4899",
                language = AppLanguageOption.DUTCH,
                countryCode = "NL"
            ),
            worldStation(
                id = "nl_radio538",
                name = "Radio 538",
                slogan = "De Hits van Nu • Dance & Pop",
                category = RadioCategory.FOREIGN,
                streamUrl = "https://25333.live.streamtheworld.com/RADIO538.mp3",
                cityOrFrequency = "102.1 FM • Hilversum",
                accentHex = "#F97316",
                language = AppLanguageOption.DUTCH,
                countryCode = "NL"
            ),

            // Polish (PL)
            worldStation(
                id = "pl_rmf_fm",
                name = "RMF FM Polska",
                slogan = "Najlepsza Muzyka w Polsce",
                category = RadioCategory.POP,
                streamUrl = "https://rs9-krk2.rmfstream.pl/RMFFM48",
                fallbackStreamUrls = listOf("https://195.150.20.242:8000/rmf_fm"),
                cityOrFrequency = "96.0 FM • Kraków",
                accentHex = "#F59E0B",
                language = AppLanguageOption.POLISH,
                countryCode = "PL"
            ),
            worldStation(
                id = "pl_radio_zet",
                name = "Radio ZET",
                slogan = "Siła Muzyki • Polish Hits",
                category = RadioCategory.POP,
                streamUrl = "https://r.dcs.redcdn.pl/sc/o2/Eurozet/live/audio.livx",
                cityOrFrequency = "107.5 FM • Warszawa",
                accentHex = "#EF4444",
                language = AppLanguageOption.POLISH,
                countryCode = "PL"
            ),
            worldStation(
                id = "pl_antyradio",
                name = "Antyradio Rock",
                slogan = "Najlepszy Rock w Polsce",
                category = RadioCategory.ROCK,
                streamUrl = "https://an.cdn.eurozet.pl/ant-web.mp3",
                cityOrFrequency = "94.0 FM • Warszawa",
                accentHex = "#8B5CF6",
                language = AppLanguageOption.POLISH,
                countryCode = "PL"
            ),

            // Ukrainian (UK)
            worldStation(
                id = "uk_hit_fm",
                name = "Хіт FM Україна",
                slogan = "Тільки Хіти • Ukrainian Pop",
                category = RadioCategory.POP,
                streamUrl = "https://online.hitfm.ua/HitFM",
                cityOrFrequency = "96.4 FM • Київ",
                accentHex = "#3B82F6",
                language = AppLanguageOption.UKRAINIAN,
                countryCode = "UA"
            ),
            worldStation(
                id = "uk_radio_roks",
                name = "Radio ROKS Україна",
                slogan = "Тільки Рок • Ukrainian Rock",
                category = RadioCategory.ROCK,
                streamUrl = "https://online.radioroks.ua/RadioROKS",
                cityOrFrequency = "103.6 FM • Київ",
                accentHex = "#F59E0B",
                language = AppLanguageOption.UKRAINIAN,
                countryCode = "UA"
            ),
            worldStation(
                id = "uk_lux_fm",
                name = "Люкс ФМ (Lux FM)",
                slogan = "Заряджайся Позитивом!",
                category = RadioCategory.POP,
                streamUrl = "https://icecast.luxnet.ua/lux",
                cityOrFrequency = "103.1 FM • Україна",
                accentHex = "#EC4899",
                language = AppLanguageOption.UKRAINIAN,
                countryCode = "UA"
            ),

            // Azerbaijani (AZ)
            worldStation(
                id = "az_ictimai",
                name = "İctimai Radio 90 FM",
                slogan = "Azərbaycanın İctimai Radiosu",
                category = RadioCategory.POP,
                streamUrl = "https://streaming.radio.az/ictimai",
                fallbackStreamUrls = listOf("http://85.132.71.10:8000/ictimai"),
                cityOrFrequency = "90.0 FM • Bakı",
                accentHex = "#0EA5E9",
                language = AppLanguageOption.AZERBAIJANI,
                countryCode = "AZ"
            ),
            worldStation(
                id = "az_asan",
                name = "ASAN Radio 100 FM",
                slogan = "Azərbaycanın Xəbər və Musiqi Radiosu",
                category = RadioCategory.NEWS,
                streamUrl = "https://streaming.radio.az/asan",
                fallbackStreamUrls = listOf("http://94.20.74.206:8000/asan"),
                cityOrFrequency = "100.0 FM • Bakı",
                accentHex = "#14C89E",
                language = AppLanguageOption.AZERBAIJANI,
                countryCode = "AZ"
            ),
            worldStation(
                id = "az_xezer",
                name = "Xəzər FM 103.0",
                slogan = "Azərbaycan Pop və Milli Musiqi",
                category = RadioCategory.POP,
                streamUrl = "https://streaming.radio.az/xezer",
                fallbackStreamUrls = listOf("http://85.132.71.10:8000/xezer"),
                cityOrFrequency = "103.0 FM • Bakı",
                accentHex = "#EF4444",
                language = AppLanguageOption.AZERBAIJANI,
                countryCode = "AZ"
            )
        )
    }
}
