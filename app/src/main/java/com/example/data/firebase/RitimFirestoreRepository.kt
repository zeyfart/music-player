package com.example.data.firebase

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.RitimDataRepository
import com.example.data.model.CloudProvider
import com.example.data.model.MediaCategory
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UserPlaylist
import com.example.data.model.UserPreferences
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.RitimThemeOption
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class RitimFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : RitimDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Firestore erişimi için Google hesabı ile giriş yapılmalıdır.")

    private fun checkMatchingUser(expectedUserId: String): String {
        val uid = requireUserId()
        check(uid == expectedUserId) { "Oturum açmış kullanıcı değişti; işlem reddedildi." }
        return uid
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "id_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
    }

    private fun sanitizeHex(hex: String, fallback: String = "#F0A35E"): String {
        val trimmed = hex.trim()
        return if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(trimmed)) trimmed else fallback
    }

    private fun deviceLabel(): String =
        "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80).ifBlank { "Android Cihaz" }

    // --- REALTIME OBSERVATION STREAMS ---

    override fun observeUserPreferences(userId: String): Flow<UserPreferences?> = flow {
        val uid = checkMatchingUser(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeCategories(userId: String): Flow<List<MediaCategory>> = flow {
        val uid = checkMatchingUser(userId)
        val path = "users/$uid/categories"
        emitAll(
            db.collection("users").document(uid).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MediaCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observePlaylists(userId: String): Flow<List<UserPlaylist>> = flow {
        val uid = checkMatchingUser(userId)
        val path = "users/$uid/playlists"
        emitAll(
            db.collection("users").document(uid).collection("playlists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserPlaylist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMediaItems(userId: String): Flow<List<SyncedMediaItem>> = flow {
        val uid = checkMatchingUser(userId)
        val path = "users/$uid/mediaItems"
        emitAll(
            db.collection("users").document(uid).collection("mediaItems")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedMediaItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- USER PROFILE & APPEARANCE PREFERENCES ---

    override suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        initialTheme: RitimThemeOption,
        initialFont: AppFontOption,
        dynamicCoverTheme: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = checkMatchingUser(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().take(80).ifBlank { "Music Player Kullanıcısı" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "themeId" to initialTheme.id,
                    "fontId" to initialFont.id,
                    "dynamicCoverTheme" to dynamicCoverTheme,
                    "preferredCloudProvider" to CloudProvider.GOOGLE_DRIVE.name,
                    "autoScanEnabled" to true,
                    "lastSyncDevice" to deviceLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "lastSyncDevice" to deviceLabel(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateAppearance(
        userId: String,
        themeOption: RitimThemeOption,
        fontOption: AppFontOption,
        dynamicCoverTheme: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = checkMatchingUser(userId)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                ensureUserProfile(
                    userId = uid,
                    displayName = auth.currentUser?.displayName ?: "Music Player Kullanıcısı",
                    initialTheme = themeOption,
                    initialFont = fontOption,
                    dynamicCoverTheme = dynamicCoverTheme
                )
            } else {
                docRef.update(
                    mapOf(
                        "themeId" to themeOption.id,
                        "fontId" to fontOption.id,
                        "dynamicCoverTheme" to dynamicCoverTheme,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateCloudSettings(
        userId: String,
        preferredProvider: CloudProvider,
        autoScanEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = checkMatchingUser(userId)
            val safeProvider = if (preferredProvider == CloudProvider.NONE) {
                CloudProvider.GOOGLE_DRIVE
            } else {
                preferredProvider
            }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (auth.currentUser?.displayName?.trim()?.take(80)?.ifBlank { "Music Player Kullanıcısı" } ?: "Music Player Kullanıcısı"),
                    "themeId" to RitimThemeOption.MINT_STUDIO.id,
                    "fontId" to AppFontOption.MANROPE.id,
                    "preferredCloudProvider" to safeProvider.name,
                    "autoScanEnabled" to autoScanEnabled,
                    "lastSyncDevice" to deviceLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "preferredCloudProvider" to safeProvider.name,
                        "autoScanEnabled" to autoScanEnabled,
                        "lastSyncDevice" to deviceLabel(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOM CATEGORIES ---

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
        val docId = sanitizeDocId("cat_${UUID.randomUUID().toString().replace("-", "").take(12)}")
        val path = "users/$userId/categories/$docId"
        return try {
            val uid = checkMatchingUser(userId)
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "iconKey" to iconKey.trim().take(30).ifBlank { "music_note" },
                "colorHex" to sanitizeHex(colorHex),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("categories").document(docId)
                .set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategory(userId: String, categoryId: String): Result<Unit> {
        val safeId = sanitizeDocId(categoryId)
        val path = "users/$userId/categories/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("categories").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOM PLAYLISTS ---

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
        val docId = sanitizeDocId("pl_${UUID.randomUUID().toString().replace("-", "").take(12)}")
        val path = "users/$userId/playlists/$docId"
        return try {
            val uid = checkMatchingUser(userId)
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(200),
                "trackIds" to trackIds.distinct().take(200),
                "accentHex" to sanitizeHex(accentHex),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("playlists").document(docId)
                .set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePlaylistTracks(
        userId: String,
        playlistId: String,
        trackIds: List<String>
    ): Result<Unit> {
        val safeId = sanitizeDocId(playlistId)
        val path = "users/$userId/playlists/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("playlists").document(safeId)
                .update(
                    mapOf(
                        "trackIds" to trackIds.distinct().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> {
        val safeId = sanitizeDocId(playlistId)
        val path = "users/$userId/playlists/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("playlists").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- SYNCED MEDIA LIBRARY ITEMS ---

    override suspend fun upsertScannedMediaItems(
        userId: String,
        items: List<SyncedMediaItem>
    ): Result<Int> {
        if (items.isEmpty()) return Result.success(0)
        val basePath = "users/$userId/mediaItems"
        return try {
            val uid = checkMatchingUser(userId)
            val collection = db.collection("users").document(uid).collection("mediaItems")
            var syncedCount = 0

            for (item in items) {
                val docId = sanitizeDocId(item.id)
                val docRef = collection.document(docId)
                val existing = docRef.get().await()

                val safeTitle = item.title.trim().take(150).ifBlank { "Adsız Medya" }
                val safeArtist = item.artist.trim().take(100)
                val safeAlbum = item.album.trim().take(100)
                val safeGenre = item.genre.trim().take(80)
                val safeMediaType = MediaType.fromRaw(item.mediaType).name
                val safeCategory = item.categoryId.trim().take(64).ifBlank { "cat_general" }
                val safeDuration = item.durationMs.coerceIn(0L, 86_400_000L)
                val safeSize = item.fileSizeBytes.coerceAtLeast(0L)
                val safeMime = item.mimeType.trim().take(80).ifBlank {
                    if (safeMediaType == MediaType.VIDEO.name) "video/mp4" else "audio/mpeg"
                }
                val safeFolder = item.folderName.trim().take(100)
                val safeLocalUri = item.localUri?.trim()?.take(600)?.takeIf { it.isNotBlank() }

                if (!existing.exists()) {
                    val createMap = linkedMapOf<String, Any?>(
                        "userId" to uid,
                        "title" to safeTitle,
                        "artist" to safeArtist,
                        "album" to safeAlbum,
                        "genre" to safeGenre,
                        "mediaType" to safeMediaType,
                        "categoryId" to safeCategory,
                        "favorite" to item.favorite,
                        "durationMs" to safeDuration,
                        "fileSizeBytes" to safeSize,
                        "mimeType" to safeMime,
                        "folderName" to safeFolder,
                        "localUri" to safeLocalUri,
                        "cloudProvider" to CloudProvider.fromRaw(item.cloudProvider).name,
                        "backedUp" to item.backedUp,
                        "cloudBackupPath" to item.cloudBackupPath?.trim()?.take(600)?.takeIf { it.isNotBlank() },
                        "playCount" to item.playCount.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    docRef.set(createMap).await()
                } else {
                    // Refresh local URI & scanned metadata while keeping user's chosen category, favorite & cloud backup status!
                    val updateMap = linkedMapOf<String, Any?>(
                        "title" to safeTitle,
                        "artist" to safeArtist,
                        "album" to safeAlbum,
                        "genre" to safeGenre,
                        "durationMs" to safeDuration,
                        "fileSizeBytes" to safeSize,
                        "mimeType" to safeMime,
                        "folderName" to safeFolder,
                        "localUri" to safeLocalUri,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    docRef.update(updateMap).await()
                }
                syncedCount++
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    override suspend fun updateMediaCategory(
        userId: String,
        itemId: String,
        categoryId: String
    ): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            val safeCategory = categoryId.trim().take(64).ifBlank { "cat_general" }
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .update(
                    mapOf(
                        "categoryId" to safeCategory,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleFavorite(
        userId: String,
        itemId: String,
        favorite: Boolean
    ): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .update(
                    mapOf(
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordCloudBackup(
        userId: String,
        itemId: String,
        provider: CloudProvider,
        backupPath: String?
    ): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            val safeProvider = if (provider == CloudProvider.NONE) CloudProvider.OTHER_CLOUD else provider
            val updateMap = linkedMapOf<String, Any?>(
                "cloudProvider" to safeProvider.name,
                "backedUp" to true,
                "cloudBackupPath" to backupPath?.trim()?.take(600)?.takeIf { it.isNotBlank() },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun incrementPlayCount(userId: String, itemId: String): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .update(
                    mapOf(
                        "playCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMediaItem(userId: String, itemId: String): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = checkMatchingUser(userId)
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
