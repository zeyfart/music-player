package com.example.data

import com.example.data.model.CloudProvider
import com.example.data.model.MediaCategory
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UserPlaylist
import com.example.data.model.UserPreferences
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.RitimThemeOption
import kotlinx.coroutines.flow.Flow

interface RitimDataRepository {
    fun observeUserPreferences(userId: String): Flow<UserPreferences?>
    fun observeCategories(userId: String): Flow<List<MediaCategory>>
    fun observePlaylists(userId: String): Flow<List<UserPlaylist>>
    fun observeMediaItems(userId: String): Flow<List<SyncedMediaItem>>

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        initialTheme: RitimThemeOption,
        initialFont: AppFontOption,
        dynamicCoverTheme: Boolean = true
    ): Result<Unit>

    suspend fun updateAppearance(
        userId: String,
        themeOption: RitimThemeOption,
        fontOption: AppFontOption,
        dynamicCoverTheme: Boolean
    ): Result<Unit>

    suspend fun updateCloudSettings(
        userId: String,
        preferredProvider: CloudProvider,
        autoScanEnabled: Boolean
    ): Result<Unit>

    suspend fun createCategory(
        userId: String,
        name: String,
        iconKey: String,
        colorHex: String
    ): Result<String>

    suspend fun deleteCategory(userId: String, categoryId: String): Result<Unit>

    suspend fun createPlaylist(
        userId: String,
        name: String,
        description: String,
        trackIds: List<String>,
        accentHex: String
    ): Result<String>

    suspend fun updatePlaylistTracks(
        userId: String,
        playlistId: String,
        trackIds: List<String>
    ): Result<Unit>

    suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit>

    suspend fun upsertScannedMediaItems(
        userId: String,
        items: List<SyncedMediaItem>
    ): Result<Int>

    suspend fun updateMediaCategory(
        userId: String,
        itemId: String,
        categoryId: String
    ): Result<Unit>

    suspend fun toggleFavorite(
        userId: String,
        itemId: String,
        favorite: Boolean
    ): Result<Unit>

    suspend fun recordCloudBackup(
        userId: String,
        itemId: String,
        provider: CloudProvider,
        backupPath: String?
    ): Result<Unit>

    suspend fun incrementPlayCount(userId: String, itemId: String): Result<Unit>

    suspend fun deleteMediaItem(userId: String, itemId: String): Result<Unit>
}
