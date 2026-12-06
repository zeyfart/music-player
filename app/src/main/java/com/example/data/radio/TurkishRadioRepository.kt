package com.example.data.radio

import com.example.data.model.RadioCategory
import com.example.data.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * Provides popular Turkish live radio stations using an instant curated catalog
 * enriched with live health-checked streams from the open Radio Browser directory.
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

    suspend fun fetchEnrichedTurkishStations(): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (mirror in directoryMirrors) {
            try {
                val url = "$mirror/json/stations/bycountrycodeexact/TR?order=clickcount&reverse=true&limit=70&hidebroken=true"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "RitimPlayerAndroid/1.0")
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val parsed = parseDirectoryJson(body)
                    if (parsed.isNotEmpty()) {
                        return@withContext Result.success(mergeCuratedAndLive(parsed))
                    }
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Radyo dizinine şu anda ulaşılamıyor."))
    }

    private fun parseDirectoryJson(rawJson: String): List<RadioStation> {
        val arr = JSONArray(rawJson)
        val result = mutableListOf<RadioStation>()
        val seenUrls = mutableSetOf<String>()
        val palette = listOf("#FF5E7E", "#F0A35E", "#2ED3C6", "#A78BFA", "#4B7BFF", "#F59E0B", "#34C759", "#EC4899")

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
            val bitrate = obj.optInt("bitrate", 128).takeIf { it > 0 } ?: 128
            val favicon = obj.optString("favicon").trim().takeIf { it.startsWith("https://") }
            val uuid = obj.optString("stationuuid").trim().ifBlank { "tr_dir_$i" }
            val category = inferRadioCategory(name, tags)
            val slogan = buildSlogan(tags, category)
            val location = state.ifBlank { "Türkiye • ${bitrate} kbps" }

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
                    isFromDirectory = true
                )
            )
        }
        return result
    }

    private fun mergeCuratedAndLive(liveStations: List<RadioStation>): List<RadioStation> {
        val normalizedLive = liveStations.groupBy { normalizeName(it.name) }
        val usedNormalizedNames = mutableSetOf<String>()

        // Enrich curated iconic Turkish stations with fresh health-checked URLs from Radio Browser
        val enrichedCurated = CURATED_TURKISH_STATIONS.map { curated ->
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

        // Append additional popular live Turkish stations not already in curated list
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
            s.contains("arabesk") || s.contains("fantezi") || s.contains("kralfm") || s.contains("baba") || s.contains("damar") -> RadioCategory.ARABESK
            s.contains("turku") || s.contains("halk") || s.contains("tsm") || s.contains("nagme") || s.contains("sanat") || s.contains("seymen") -> RadioCategory.TURKU
            s.contains("slow") || s.contains("love") || s.contains("akustik") || s.contains("romantic") || s.contains("joyturk") -> RadioCategory.SLOW
            s.contains("haber") || s.contains("news") || s.contains("spor") || s.contains("sport") || s.contains("ntv") || s.contains("cnn") || s.contains("a haber") -> RadioCategory.NEWS
            s.contains("rock") || s.contains("eksen") || s.contains("metal") || s.contains("indie") || s.contains("alternat") || s.contains("radyo3") || s.contains("jazz") -> RadioCategory.ROCK
            s.contains("fenomen") && !s.contains("turk") || s.contains("powerfm") || s.contains("metro") || s.contains("virgin") || s.contains("number1") || s.contains("foreign") || s.contains("dance") || s.contains("club") -> RadioCategory.FOREIGN
            else -> RadioCategory.POP
        }
    }

    private fun buildSlogan(tags: String, category: RadioCategory): String {
        val cleanTags = tags.split(",")
            .map { it.trim() }
            .filter { it.length in 2..20 && !it.equals("turkey", ignoreCase = true) && !it.equals("turkish", ignoreCase = true) }
            .take(2)
            .joinToString(" • ") { it.replaceFirstChar { c -> c.uppercase() } }
        return cleanTags.ifBlank { category.labelTr }
    }

    companion object {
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
    }
}
