package com.example.data.local

import android.content.Context
import com.example.data.RitimDataRepository
import com.example.data.model.CloudProvider
import com.example.data.model.MediaCategory
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UserPlaylist
import com.example.data.model.UserPreferences
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.RitimThemeOption
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class GuestDataSnapshot(
    val categories: List<MediaCategory>,
    val playlists: List<UserPlaylist>,
    val items: List<SyncedMediaItem>
) {
    fun hasData(): Boolean = categories.isNotEmpty() || playlists.isNotEmpty() || items.isNotEmpty()
}

/**
 * Fully local on-device repository for Guest Mode.
 * Never instantiates or queries Firebase Firestore while the user is unauthenticated.
 */
class LocalGuestRepository(context: Context) : RitimDataRepository {

    private val storeFile = File(context.applicationContext.filesDir, "ritim_guest_store.json")
    private val mutex = Mutex()

    private val preferencesFlow = MutableStateFlow<UserPreferences?>(null)
    private val categoriesFlow = MutableStateFlow<List<MediaCategory>>(emptyList())
    private val playlistsFlow = MutableStateFlow<List<UserPlaylist>>(emptyList())
    private val mediaItemsFlow = MutableStateFlow<List<SyncedMediaItem>>(emptyList())

    init {
        loadFromDiskSync()
    }

    override fun observeUserPreferences(userId: String): Flow<UserPreferences?> = preferencesFlow

    override fun observeCategories(userId: String): Flow<List<MediaCategory>> =
        categoriesFlow.map { list -> list.sortedBy { it.name.lowercase() } }

    override fun observePlaylists(userId: String): Flow<List<UserPlaylist>> =
        playlistsFlow.map { list -> list.sortedByDescending { it.updatedAt?.seconds ?: 0L } }

    override fun observeMediaItems(userId: String): Flow<List<SyncedMediaItem>> =
        mediaItemsFlow.map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    override suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        initialTheme: RitimThemeOption,
        initialFont: AppFontOption,
        dynamicCoverTheme: Boolean
    ): Result<Unit> = mutateAndPersist {
        if (preferencesFlow.value == null) {
            val now = Timestamp.now()
            preferencesFlow.value = UserPreferences(
                id = GUEST_USER_ID,
                userId = GUEST_USER_ID,
                displayName = displayName.ifBlank { "Misafir Kullanıcı" },
                themeId = initialTheme.id,
                fontId = initialFont.id,
                dynamicCoverTheme = dynamicCoverTheme,
                preferredCloudProvider = CloudProvider.GOOGLE_DRIVE.name,
                autoScanEnabled = true,
                lastSyncDevice = "Yerel Cihaz",
                createdAt = now,
                updatedAt = now
            )
        }
    }

    override suspend fun updateAppearance(
        userId: String,
        themeOption: RitimThemeOption,
        fontOption: AppFontOption,
        dynamicCoverTheme: Boolean
    ): Result<Unit> = mutateAndPersist {
        val current = preferencesFlow.value ?: UserPreferences(
            id = GUEST_USER_ID,
            userId = GUEST_USER_ID,
            displayName = "Misafir Kullanıcı",
            createdAt = Timestamp.now()
        )
        preferencesFlow.value = current.copy(
            themeId = themeOption.id,
            fontId = fontOption.id,
            dynamicCoverTheme = dynamicCoverTheme,
            updatedAt = Timestamp.now()
        )
    }

    override suspend fun updateCloudSettings(
        userId: String,
        preferredProvider: CloudProvider,
        autoScanEnabled: Boolean
    ): Result<Unit> = mutateAndPersist {
        val current = preferencesFlow.value ?: UserPreferences(
            id = GUEST_USER_ID,
            userId = GUEST_USER_ID,
            displayName = "Misafir Kullanıcı",
            createdAt = Timestamp.now()
        )
        val safeProvider = if (preferredProvider == CloudProvider.NONE) {
            CloudProvider.GOOGLE_DRIVE
        } else {
            preferredProvider
        }
        preferencesFlow.value = current.copy(
            preferredCloudProvider = safeProvider.name,
            autoScanEnabled = autoScanEnabled,
            updatedAt = Timestamp.now()
        )
    }

    override suspend fun createCategory(
        userId: String,
        name: String,
        iconKey: String,
        colorHex: String
    ): Result<String> {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Kategori adı boş olamaz."))
        }
        val docId = "cat_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val res = mutateAndPersist {
            val now = Timestamp.now()
            val next = MediaCategory(
                id = docId,
                userId = GUEST_USER_ID,
                name = cleanName,
                iconKey = iconKey.trim().take(30).ifBlank { "music_note" },
                colorHex = colorHex.ifBlank { "#F0A35E" },
                createdAt = now,
                updatedAt = now
            )
            categoriesFlow.value = categoriesFlow.value + next
        }
        return res.map { docId }
    }

    override suspend fun deleteCategory(userId: String, categoryId: String): Result<Unit> =
        mutateAndPersist {
            categoriesFlow.value = categoriesFlow.value.filterNot { it.id == categoryId }
        }

    override suspend fun createPlaylist(
        userId: String,
        name: String,
        description: String,
        trackIds: List<String>,
        accentHex: String
    ): Result<String> {
        val cleanName = name.trim().take(60)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Çalma listesi adı boş olamaz."))
        }
        val docId = "pl_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val res = mutateAndPersist {
            val now = Timestamp.now()
            val next = UserPlaylist(
                id = docId,
                userId = GUEST_USER_ID,
                name = cleanName,
                description = description.trim().take(200),
                trackIds = trackIds.distinct().take(200),
                accentHex = accentHex.ifBlank { "#F0A35E" },
                createdAt = now,
                updatedAt = now
            )
            playlistsFlow.value = playlistsFlow.value + next
        }
        return res.map { docId }
    }

    override suspend fun updatePlaylistTracks(
        userId: String,
        playlistId: String,
        trackIds: List<String>
    ): Result<Unit> = mutateAndPersist {
        val now = Timestamp.now()
        playlistsFlow.value = playlistsFlow.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(trackIds = trackIds.distinct().take(200), updatedAt = now)
            } else {
                pl
            }
        }
    }

    override suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> =
        mutateAndPersist {
            playlistsFlow.value = playlistsFlow.value.filterNot { it.id == playlistId }
        }

    override suspend fun upsertScannedMediaItems(
        userId: String,
        items: List<SyncedMediaItem>
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        var count = 0
        val res = mutateAndPersist {
            val existingById = mediaItemsFlow.value.associateBy { it.id }.toMutableMap()
            val now = Timestamp.now()
            for (item in items) {
                val existing = existingById[item.id]
                if (existing == null) {
                    existingById[item.id] = item.copy(
                        userId = GUEST_USER_ID,
                        createdAt = item.createdAt ?: now,
                        updatedAt = now
                    )
                } else {
                    existingById[item.id] = existing.copy(
                        title = item.title,
                        artist = item.artist,
                        album = item.album,
                        genre = item.genre,
                        durationMs = item.durationMs,
                        fileSizeBytes = item.fileSizeBytes,
                        mimeType = item.mimeType,
                        folderName = item.folderName,
                        localUri = item.localUri ?: existing.localUri,
                        updatedAt = now
                    )
                }
                count++
            }
            mediaItemsFlow.value = existingById.values.toList()
        }
        return res.map { count }
    }

    override suspend fun updateMediaCategory(
        userId: String,
        itemId: String,
        categoryId: String
    ): Result<Unit> = mutateAndPersist {
        val now = Timestamp.now()
        mediaItemsFlow.value = mediaItemsFlow.value.map { item ->
            if (item.id == itemId) item.copy(categoryId = categoryId, updatedAt = now) else item
        }
    }

    override suspend fun toggleFavorite(
        userId: String,
        itemId: String,
        favorite: Boolean
    ): Result<Unit> = mutateAndPersist {
        val now = Timestamp.now()
        mediaItemsFlow.value = mediaItemsFlow.value.map { item ->
            if (item.id == itemId) item.copy(favorite = favorite, updatedAt = now) else item
        }
    }

    override suspend fun recordCloudBackup(
        userId: String,
        itemId: String,
        provider: CloudProvider,
        backupPath: String?
    ): Result<Unit> = mutateAndPersist {
        val now = Timestamp.now()
        val safeProvider = if (provider == CloudProvider.NONE) CloudProvider.OTHER_CLOUD else provider
        mediaItemsFlow.value = mediaItemsFlow.value.map { item ->
            if (item.id == itemId) {
                item.copy(
                    cloudProvider = safeProvider.name,
                    backedUp = true,
                    cloudBackupPath = backupPath,
                    updatedAt = now
                )
            } else {
                item
            }
        }
    }

    override suspend fun incrementPlayCount(userId: String, itemId: String): Result<Unit> =
        mutateAndPersist {
            val now = Timestamp.now()
            mediaItemsFlow.value = mediaItemsFlow.value.map { item ->
                if (item.id == itemId) {
                    item.copy(playCount = item.playCount + 1L, updatedAt = now)
                } else {
                    item
                }
            }
        }

    override suspend fun deleteMediaItem(userId: String, itemId: String): Result<Unit> =
        mutateAndPersist {
            mediaItemsFlow.value = mediaItemsFlow.value.filterNot { it.id == itemId }
        }

    suspend fun readGuestSnapshot(): GuestDataSnapshot = mutex.withLock {
        GuestDataSnapshot(
            categories = categoriesFlow.value,
            playlists = playlistsFlow.value,
            items = mediaItemsFlow.value
        )
    }

    suspend fun clearGuestStore() {
        mutex.withLock {
            categoriesFlow.value = emptyList()
            playlistsFlow.value = emptyList()
            mediaItemsFlow.value = emptyList()
            preferencesFlow.value = null
            withContext(Dispatchers.IO) {
                try {
                    if (storeFile.exists()) storeFile.delete()
                } catch (_: Exception) {
                }
            }
        }
    }

    private suspend fun mutateAndPersist(block: () -> Unit): Result<Unit> {
        return try {
            mutex.withLock {
                block()
                persistToDisk()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadFromDiskSync() {
        if (!storeFile.exists()) return
        try {
            val raw = storeFile.readText(Charsets.UTF_8)
            val root = JSONObject(raw)

            val loadedCats = mutableListOf<MediaCategory>()
            val catsArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catsArr.length()) {
                val o = catsArr.optJSONObject(i) ?: continue
                val ts = Timestamp(o.optLong("createdSec", 0L), 0)
                loadedCats.add(
                    MediaCategory(
                        id = o.optString("id"),
                        userId = GUEST_USER_ID,
                        name = o.optString("name"),
                        iconKey = o.optString("iconKey", "music_note"),
                        colorHex = o.optString("colorHex", "#F0A35E"),
                        createdAt = ts,
                        updatedAt = Timestamp(o.optLong("updatedSec", ts.seconds), 0)
                    )
                )
            }
            categoriesFlow.value = loadedCats

            val loadedPlaylists = mutableListOf<UserPlaylist>()
            val plsArr = root.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until plsArr.length()) {
                val o = plsArr.optJSONObject(i) ?: continue
                val ids = mutableListOf<String>()
                val idsArr = o.optJSONArray("trackIds") ?: JSONArray()
                for (j in 0 until idsArr.length()) {
                    ids.add(idsArr.optString(j))
                }
                val ts = Timestamp(o.optLong("createdSec", 0L), 0)
                loadedPlaylists.add(
                    UserPlaylist(
                        id = o.optString("id"),
                        userId = GUEST_USER_ID,
                        name = o.optString("name"),
                        description = o.optString("description"),
                        trackIds = ids,
                        accentHex = o.optString("accentHex", "#F0A35E"),
                        createdAt = ts,
                        updatedAt = Timestamp(o.optLong("updatedSec", ts.seconds), 0)
                    )
                )
            }
            playlistsFlow.value = loadedPlaylists

            val loadedItems = mutableListOf<SyncedMediaItem>()
            val itemsArr = root.optJSONArray("mediaItems") ?: JSONArray()
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.optJSONObject(i) ?: continue
                val ts = Timestamp(o.optLong("createdSec", 0L), 0)
                loadedItems.add(
                    SyncedMediaItem(
                        id = o.optString("id"),
                        userId = GUEST_USER_ID,
                        title = o.optString("title"),
                        artist = o.optString("artist"),
                        album = o.optString("album"),
                        genre = o.optString("genre", ""),
                        mediaType = o.optString("mediaType", MediaType.AUDIO.name),
                        categoryId = o.optString("categoryId", "cat_general"),
                        favorite = o.optBoolean("favorite", false),
                        durationMs = o.optLong("durationMs", 0L),
                        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                        mimeType = o.optString("mimeType", "audio/mpeg"),
                        folderName = o.optString("folderName", "Cihaz"),
                        localUri = o.optString("localUri").takeIf { it.isNotBlank() },
                        cloudProvider = o.optString("cloudProvider", CloudProvider.NONE.name),
                        backedUp = o.optBoolean("backedUp", false),
                        cloudBackupPath = o.optString("cloudBackupPath").takeIf { it.isNotBlank() },
                        playCount = o.optLong("playCount", 0L),
                        createdAt = ts,
                        updatedAt = Timestamp(o.optLong("updatedSec", ts.seconds), 0)
                    )
                )
            }
            mediaItemsFlow.value = loadedItems
        } catch (_: Exception) {
            // Corrupt local guest cache resets safely to empty
        }
    }

    private suspend fun persistToDisk() = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("categories", JSONArray().apply {
                categoriesFlow.value.forEach { cat ->
                    put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("iconKey", cat.iconKey)
                        put("colorHex", cat.colorHex)
                        put("createdSec", cat.createdAt?.seconds ?: 0L)
                        put("updatedSec", cat.updatedAt?.seconds ?: 0L)
                    })
                }
            })
            put("playlists", JSONArray().apply {
                playlistsFlow.value.forEach { pl ->
                    put(JSONObject().apply {
                        put("id", pl.id)
                        put("name", pl.name)
                        put("description", pl.description)
                        put("trackIds", JSONArray(pl.trackIds))
                        put("accentHex", pl.accentHex)
                        put("createdSec", pl.createdAt?.seconds ?: 0L)
                        put("updatedSec", pl.updatedAt?.seconds ?: 0L)
                    })
                }
            })
            put("mediaItems", JSONArray().apply {
                mediaItemsFlow.value.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("album", item.album)
                        put("genre", item.genre)
                        put("mediaType", item.mediaType)
                        put("categoryId", item.categoryId)
                        put("favorite", item.favorite)
                        put("durationMs", item.durationMs)
                        put("fileSizeBytes", item.fileSizeBytes)
                        put("mimeType", item.mimeType)
                        put("folderName", item.folderName)
                        put("localUri", item.localUri.orEmpty())
                        put("cloudProvider", item.cloudProvider)
                        put("backedUp", item.backedUp)
                        put("cloudBackupPath", item.cloudBackupPath.orEmpty())
                        put("playCount", item.playCount)
                        put("createdSec", item.createdAt?.seconds ?: 0L)
                        put("updatedSec", item.updatedAt?.seconds ?: 0L)
                    })
                }
            })
        }
        storeFile.writeText(root.toString(), Charsets.UTF_8)
    }

    companion object {
        const val GUEST_USER_ID = "guest_local_user"
    }
}
