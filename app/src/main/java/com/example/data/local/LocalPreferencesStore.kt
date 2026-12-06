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

private val Context.ritimDataStore: DataStore<Preferences> by preferencesDataStore(name = "ritim_local_prefs")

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
    val favoriteRadioIds: Set<String> = emptySet()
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
    }

    val settingsFlow: Flow<LocalAppSettings> = dataStore.data.map { prefs ->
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
            favoriteRadioIds = prefs[Keys.FAVORITE_RADIOS] ?: emptySet()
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
}
