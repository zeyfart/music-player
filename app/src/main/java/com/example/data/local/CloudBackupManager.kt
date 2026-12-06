package com.example.data.local

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.CloudProvider
import com.example.data.model.MediaCategory
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UserPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BatchBackupProgress(
    val completed: Int,
    val total: Int,
    val currentFileName: String
)

data class BatchBackupOutcome(
    val succeededItems: List<Pair<SyncedMediaItem, String>>,
    val failedCount: Int
)

data class RestoredCatalogPayload(
    val categories: List<MediaCategory>,
    val playlists: List<UserPlaylist>,
    val items: List<SyncedMediaItem>
)

class CloudBackupManager(private val context: Context) {

    fun detectProviderFromUri(uri: Uri, fallback: CloudProvider): CloudProvider {
        val raw = uri.toString().lowercase()
        val authority = uri.authority?.lowercase().orEmpty()
        return when {
            authority.contains("google") || authority.contains("docs") || raw.contains("drive") -> CloudProvider.GOOGLE_DRIVE
            authority.contains("dropbox") || raw.contains("dropbox") -> CloudProvider.DROPBOX
            authority.contains("onedrive") || authority.contains("skydrive") || raw.contains("onedrive") -> CloudProvider.ONEDRIVE
            else -> if (fallback == CloudProvider.NONE) CloudProvider.OTHER_CLOUD else fallback
        }
    }

    fun buildBackupFileName(item: SyncedMediaItem): String {
        val safeTitle = item.title
            .replace(Regex("[^\\p{L}\\p{N}_\\- ]"), "")
            .trim()
            .take(60)
            .ifBlank { item.id }
        val ext = when {
            item.mimeType.contains("mpeg") -> "mp3"
            item.mimeType.contains("mp4") -> "mp4"
            item.mimeType.contains("wav") -> "wav"
            item.mimeType.contains("flac") -> "flac"
            item.mimeType.contains("ogg") -> "ogg"
            item.mimeType.contains("webm") -> "webm"
            item.mimeType.contains("x-matroska") || item.mimeType.contains("mkv") -> "mkv"
            item.mimeType.startsWith("video/") -> "mp4"
            else -> "mp3"
        }
        return "$safeTitle.$ext"
    }

    suspend fun copyMediaToDocumentUri(
        sourceUriString: String,
        destinationUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val sourceUri = Uri.parse(sourceUriString)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(destinationUri, "w")?.use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                } ?: return@withContext Result.failure(IllegalStateException("Hedef bulut dosyasına yazılamadı."))
            } ?: return@withContext Result.failure(IllegalStateException("Yerel medya dosyası okunamadı."))
            Result.success(destinationUri.toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun batchBackupToFolderTree(
        items: List<SyncedMediaItem>,
        targetTreeUri: Uri,
        onProgress: (BatchBackupProgress) -> Unit
    ): Result<BatchBackupOutcome> = withContext(Dispatchers.IO) {
        try {
            val rootDir = DocumentFile.fromTreeUri(context, targetTreeUri)
                ?: return@withContext Result.failure(IllegalStateException("Seçili bulut klasörüne erişilemedi."))
            if (!rootDir.exists() || !rootDir.canWrite()) {
                return@withContext Result.failure(IllegalStateException("Seçili bulut klasörüne yazma izni bulunamadı."))
            }

            val succeeded = mutableListOf<Pair<SyncedMediaItem, String>>()
            var failed = 0
            val total = items.size

            items.forEachIndexed { index, item ->
                val targetName = buildBackupFileName(item)
                onProgress(BatchBackupProgress(index, total, targetName))

                val sourceUriStr = item.localUri
                if (sourceUriStr.isNullOrBlank()) {
                    failed++
                    return@forEachIndexed
                }

                try {
                    val existing = rootDir.findFile(targetName)
                    val destDoc = existing ?: rootDir.createFile(item.mimeType, targetName)
                    if (destDoc == null) {
                        failed++
                        return@forEachIndexed
                    }
                    val copyRes = copyMediaToDocumentUri(sourceUriStr, destDoc.uri)
                    if (copyRes.isSuccess) {
                        succeeded.add(item to destDoc.uri.toString())
                    } else {
                        failed++
                    }
                } catch (_: Exception) {
                    failed++
                }
            }

            onProgress(BatchBackupProgress(total, total, ""))
            Result.success(BatchBackupOutcome(succeeded, failed))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportCatalogJson(
        destinationUri: Uri,
        categories: List<MediaCategory>,
        playlists: List<UserPlaylist>,
        items: List<SyncedMediaItem>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject().apply {
                put("app", "Ritim")
                put("version", 1)
                put("exportedAtEpochMs", System.currentTimeMillis())

                put("categories", JSONArray().apply {
                    categories.forEach { cat ->
                        put(JSONObject().apply {
                            put("id", cat.id)
                            put("name", cat.name)
                            put("iconKey", cat.iconKey)
                            put("colorHex", cat.colorHex)
                        })
                    }
                })

                put("playlists", JSONArray().apply {
                    playlists.forEach { pl ->
                        put(JSONObject().apply {
                            put("id", pl.id)
                            put("name", pl.name)
                            put("description", pl.description)
                            put("accentHex", pl.accentHex)
                            put("trackIds", JSONArray(pl.trackIds))
                        })
                    }
                })

                put("mediaItems", JSONArray().apply {
                    items.forEach { item ->
                        put(JSONObject().apply {
                            put("id", item.id)
                            put("title", item.title)
                            put("artist", item.artist)
                            put("album", item.album)
                            put("mediaType", item.mediaType)
                            put("categoryId", item.categoryId)
                            put("favorite", item.favorite)
                            put("durationMs", item.durationMs)
                            put("fileSizeBytes", item.fileSizeBytes)
                            put("mimeType", item.mimeType)
                            put("folderName", item.folderName)
                            put("cloudProvider", item.cloudProvider)
                            put("backedUp", item.backedUp)
                            put("cloudBackupPath", item.cloudBackupPath ?: "")
                            put("playCount", item.playCount)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(destinationUri, "w")?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Yedek dosyasına yazılamadı."))

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importCatalogJson(
        sourceUri: Uri,
        userId: String
    ): Result<RestoredCatalogPayload> = withContext(Dispatchers.IO) {
        try {
            val rawText = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use {
                it.readText()
            } ?: return@withContext Result.failure(IllegalStateException("Yedek dosyası okunamadı."))

            val root = JSONObject(rawText)
            val categories = mutableListOf<MediaCategory>()
            val catArray = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArray.length()) {
                val obj = catArray.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isNotBlank()) {
                    categories.add(
                        MediaCategory(
                            id = obj.optString("id"),
                            userId = userId,
                            name = name.take(40),
                            iconKey = obj.optString("iconKey", "music_note").take(30),
                            colorHex = obj.optString("colorHex", "#F0A35E")
                        )
                    )
                }
            }

            val playlists = mutableListOf<UserPlaylist>()
            val plArray = root.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until plArray.length()) {
                val obj = plArray.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isNotBlank()) {
                    val trackIds = mutableListOf<String>()
                    val tracksJson = obj.optJSONArray("trackIds") ?: JSONArray()
                    for (t in 0 until tracksJson.length()) {
                        val tid = tracksJson.optString(t)
                        if (tid.isNotBlank()) trackIds.add(tid)
                    }
                    playlists.add(
                        UserPlaylist(
                            id = obj.optString("id"),
                            userId = userId,
                            name = name.take(60),
                            description = obj.optString("description").take(200),
                            trackIds = trackIds.take(200),
                            accentHex = obj.optString("accentHex", "#F0A35E")
                        )
                    )
                }
            }

            val items = mutableListOf<SyncedMediaItem>()
            val itemsArray = root.optJSONArray("mediaItems") ?: JSONArray()
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isNotBlank() && title.isNotBlank()) {
                    items.add(
                        SyncedMediaItem(
                            id = id,
                            userId = userId,
                            title = title.take(150),
                            artist = obj.optString("artist").take(100),
                            album = obj.optString("album").take(100),
                            mediaType = obj.optString("mediaType", "AUDIO"),
                            categoryId = obj.optString("categoryId", "cat_general").take(64),
                            favorite = obj.optBoolean("favorite", false),
                            durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                            fileSizeBytes = obj.optLong("fileSizeBytes", 0L).coerceAtLeast(0L),
                            mimeType = obj.optString("mimeType", "audio/mpeg").take(80),
                            folderName = obj.optString("folderName", "Bulut Yedeği").take(100),
                            localUri = null,
                            cloudProvider = obj.optString("cloudProvider", CloudProvider.OTHER_CLOUD.name),
                            backedUp = obj.optBoolean("backedUp", true),
                            cloudBackupPath = obj.optString("cloudBackupPath").takeIf { it.isNotBlank() },
                            playCount = obj.optLong("playCount", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }

            Result.success(RestoredCatalogPayload(categories, playlists, items))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
