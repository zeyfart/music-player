package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CloudProvider
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.RitimThemeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.ritimDataStore: DataStore<Preferences> by preferencesDataStore(name = "ritim_local_prefs")

data class ListeningHistoryEntry(
    val itemId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val categoryId: String,
    val isRadio: Boolean,
    val playedAtEpochMs: Long
)

data class LocalAppSettings(
    val themeOption: RitimThemeOption = RitimThemeOption.MINT_STUDIO,
    val fontOption: AppFontOption = AppFontOption.MANROPE,
    val languageOption: AppLanguageOption = AppLanguageOption.ENGLISH,
    val dynamicCoverTheme: Boolean = true,
    val linkedFolderUris: Set<String> = emptySet(),
    val cloudBackupFolderUri: String? = null,
    val preferredCloudProvider: CloudProvider = CloudProvider.GOOGLE_DRIVE,
    val autoScanEnabled: Boolean = true,
    val guestModeEnabled: Boolean = false,
    val hasAutoPromptedMediaPermission: Boolean = false,
    val favoriteRadioIds: Set<String> = emptySet(),
    val eqEnabled: Boolean = true,
    val eqPresetName: String = "FLAT",
    val eqBandLevels: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val eqBassBoost: Float = 0f,
    val listeningHistory: List<ListeningHistoryEntry> = emptyList()
)

class LocalPreferencesStore(context: Context) {
    private val dataStore = context.applicationContext.ritimDataStore

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val FONT_ID = stringPreferencesKey("font_id")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DYNAMIC_COVER_THEME = booleanPreferencesKey("dynamic_cover_theme")
        val LINKED_FOLDERS = stringSetPreferencesKey("linked_folder_uris")
        val CLOUD_BACKUP_FOLDER = stringPreferencesKey("cloud_backup_folder_uri")
        val PREFERRED_CLOUD = stringPreferencesKey("preferred_cloud_provider")
        val AUTO_SCAN = booleanPreferencesKey("auto_scan_enabled")
        val GUEST_MODE = booleanPreferencesKey("guest_mode_enabled")
        val AUTO_PROMPTED_MEDIA_PERM = booleanPreferencesKey("auto_prompted_media_permission")
        val FAVORITE_RADIOS = stringSetPreferencesKey("favorite_radio_ids")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
        val EQ_BASS_BOOST = stringPreferencesKey("eq_bass_boost")
        val LISTENING_HISTORY = stringPreferencesKey("listening_history_json")
    }

    val settingsFlow: Flow<LocalAppSettings> = dataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BAND_LEVELS]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull()?.coerceIn(-1f, 1f) }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(0f, 0f, 0f, 0f, 0f)
        val rawBass = prefs[Keys.EQ_BASS_BOOST]?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0f
        val history = parseListeningHistory(prefs[Keys.LISTENING_HISTORY])

        LocalAppSettings(
            themeOption = RitimThemeOption.fromId(prefs[Keys.THEME_ID]),
            fontOption = AppFontOption.fromId(prefs[Keys.FONT_ID]),
            languageOption = AppLanguageOption.fromCode(prefs[Keys.LANGUAGE_CODE]),
            dynamicCoverTheme = prefs[Keys.DYNAMIC_COVER_THEME] ?: true,
            linkedFolderUris = prefs[Keys.LINKED_FOLDERS] ?: emptySet(),
            cloudBackupFolderUri = prefs[Keys.CLOUD_BACKUP_FOLDER],
            preferredCloudProvider = CloudProvider.fromRaw(prefs[Keys.PREFERRED_CLOUD])
                .let { if (it == CloudProvider.NONE) CloudProvider.GOOGLE_DRIVE else it },
            autoScanEnabled = prefs[Keys.AUTO_SCAN] ?: true,
            guestModeEnabled = prefs[Keys.GUEST_MODE] ?: false,
            hasAutoPromptedMediaPermission = prefs[Keys.AUTO_PROMPTED_MEDIA_PERM] ?: false,
            favoriteRadioIds = prefs[Keys.FAVORITE_RADIOS] ?: emptySet(),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqPresetName = prefs[Keys.EQ_PRESET] ?: "FLAT",
            eqBandLevels = rawBands,
            eqBassBoost = rawBass,
            listeningHistory = history
        )
    }

    suspend fun saveTheme(themeOption: RitimThemeOption) {
        dataStore.edit { it[Keys.THEME_ID] = themeOption.id }
    }

    suspend fun saveFont(fontOption: AppFontOption) {
        dataStore.edit { it[Keys.FONT_ID] = fontOption.id }
    }

    suspend fun saveLanguage(languageOption: AppLanguageOption) {
        dataStore.edit { it[Keys.LANGUAGE_CODE] = languageOption.code }
    }

    suspend fun saveDynamicCoverTheme(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COVER_THEME] = enabled }
    }

    suspend fun addLinkedFolderUri(uriString: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_FOLDERS] ?: emptySet()
            prefs[Keys.LINKED_FOLDERS] = current + uriString
        }
    }

    suspend fun removeLinkedFolderUri(uriString: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_FOLDERS] ?: emptySet()
            prefs[Keys.LINKED_FOLDERS] = current - uriString
        }
    }

    suspend fun saveCloudBackupFolderUri(uriString: String?) {
        dataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.CLOUD_BACKUP_FOLDER)
            } else {
                prefs[Keys.CLOUD_BACKUP_FOLDER] = uriString
            }
        }
    }

    suspend fun savePreferredCloudProvider(provider: CloudProvider) {
        dataStore.edit { prefs ->
            val safe = if (provider == CloudProvider.NONE) CloudProvider.GOOGLE_DRIVE else provider
            prefs[Keys.PREFERRED_CLOUD] = safe.name
        }
    }

    suspend fun saveAutoScanEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SCAN] = enabled }
    }

    suspend fun saveGuestModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun markAutoPromptedMediaPermission() {
        dataStore.edit { it[Keys.AUTO_PROMPTED_MEDIA_PERM] = true }
    }

    suspend fun toggleFavoriteRadio(stationId: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_RADIOS] ?: emptySet()
            prefs[Keys.FAVORITE_RADIOS] = if (stationId in current) {
                current - stationId
            } else {
                current + stationId
            }
        }
    }

    suspend fun saveEqualizerSettings(
        enabled: Boolean,
        presetName: String,
        bandLevels: List<Float>,
        bassBoost: Float
    ) {
        val safeBands = bandLevels.take(8).joinToString(",") { level ->
            String.format(java.util.Locale.US, "%.3f", level.coerceIn(-1f, 1f))
        }
        val safeBass = String.format(java.util.Locale.US, "%.3f", bassBoost.coerceIn(0f, 1f))
        dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_PRESET] = presetName
            prefs[Keys.EQ_BAND_LEVELS] = safeBands
            prefs[Keys.EQ_BASS_BOOST] = safeBass
        }
    }

    suspend fun recordListeningHistory(entry: ListeningHistoryEntry) {
        dataStore.edit { prefs ->
            val current = parseListeningHistory(prefs[Keys.LISTENING_HISTORY])
            val latestSame = current.firstOrNull()?.let { prev ->
                prev.itemId == entry.itemId && (entry.playedAtEpochMs - prev.playedAtEpochMs) < 15_000L
            } == true
            if (latestSame) return@edit

            val updated = (listOf(entry) + current).take(MAX_LISTENING_HISTORY_ENTRIES)
            prefs[Keys.LISTENING_HISTORY] = serializeListeningHistory(updated)
        }
    }

    suspend fun clearListeningHistory() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.LISTENING_HISTORY)
        }
    }

    private fun parseListeningHistory(rawJson: String?): List<ListeningHistoryEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val itemId = obj.optString("itemId")
                    val title = obj.optString("title")
                    if (itemId.isBlank() || title.isBlank()) continue
                    add(
                        ListeningHistoryEntry(
                            itemId = itemId,
                            title = title,
                            artist = obj.optString("artist"),
                            album = obj.optString("album"),
                            genre = obj.optString("genre"),
                            categoryId = obj.optString("categoryId", "cat_general"),
                            isRadio = obj.optBoolean("isRadio", false),
                            playedAtEpochMs = obj.optLong("playedAtEpochMs", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeListeningHistory(entries: List<ListeningHistoryEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("itemId", entry.itemId)
                    put("title", entry.title)
                    put("artist", entry.artist)
                    put("album", entry.album)
                    put("genre", entry.genre)
                    put("categoryId", entry.categoryId)
                    put("isRadio", entry.isRadio)
                    put("playedAtEpochMs", entry.playedAtEpochMs)
                }
            )
        }
        return array.toString()
    }

    private companion object {
        const val MAX_LISTENING_HISTORY_ENTRIES = 40
    }
}
