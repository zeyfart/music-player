package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Size
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.CloudProvider
import com.example.data.model.DefaultCategories
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class ScanResult(
    val items: List<SyncedMediaItem>,
    val scannedFolderName: String,
    val audioCount: Int,
    val videoCount: Int
)

class LocalMediaScanner(private val context: Context) {

    private val audioExtensions = setOf("mp3", "wav", "flac", "m4a", "aac", "ogg", "opus", "wma")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "3gp", "avi", "m4v")

    private val thumbDir: File by lazy {
        File(context.cacheDir, "ritim_thumbs").apply { if (!exists()) mkdirs() }
    }

    fun getCachedThumbnailFile(itemId: String): File? {
        val file = File(thumbDir, "$itemId.jpg")
        return if (file.exists() && file.length() > 0L) file else null
    }

    /**
     * Automatically pulls music (MP3, FLAC, WAV, M4A, AAC, OGG, etc.) and videos
     * (MP4, MKV, WEBM, MOV, etc.) directly from Android's MediaStore across device folders.
     */
    suspend fun scanDeviceMediaStore(
        userId: String,
        includeAudio: Boolean,
        includeVideo: Boolean,
        maxAudio: Int = 300,
        maxVideo: Int = 200
    ): ScanResult = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<SyncedMediaItem>()
        var thumbBudget = 48

        if (includeAudio) {
            val audioItems = queryMediaStoreAudio(userId, maxAudio) { docId, contentUri, albumId ->
                if (thumbBudget > 0) {
                    if (cacheMediaStoreThumbnail(docId, contentUri, albumId, MediaType.AUDIO)) {
                        thumbBudget--
                    }
                }
            }
            discovered.addAll(audioItems)
        }

        if (includeVideo) {
            val videoItems = queryMediaStoreVideo(userId, maxVideo) { docId, contentUri ->
                if (thumbBudget > 0) {
                    if (cacheMediaStoreThumbnail(docId, contentUri, -1L, MediaType.VIDEO)) {
                        thumbBudget--
                    }
                }
            }
            discovered.addAll(videoItems)
        }

        val audioCount = discovered.count { it.resolvedMediaType() == MediaType.AUDIO }
        val videoCount = discovered.count { it.resolvedMediaType() == MediaType.VIDEO }
        ScanResult(
            items = discovered,
            scannedFolderName = "Telefon Depolaması",
            audioCount = audioCount,
            videoCount = videoCount
        )
    }

    private fun queryMediaStoreAudio(
        userId: String,
        maxItems: Int,
        onCacheThumbnail: (docId: String, contentUri: Uri, albumId: Long) -> Unit
    ): List<SyncedMediaItem> {
        val results = mutableListOf<SyncedMediaItem>()
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val genreMap = queryAudioGenreMap()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.SIZE} > 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "(${MediaStore.Audio.Media.DURATION} >= 3000 OR ${MediaStore.Audio.Media.DURATION} IS NULL OR ${MediaStore.Audio.Media.DURATION} = 0)"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(collectionUri, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else {
                    -1
                }
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }

                while (cursor.moveToNext() && results.size < maxItems) {
                    val mediaId = cursor.getLong(idCol)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val rawMime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val rawGenre = if (genreCol >= 0) cursor.getString(genreCol) else null

                    val folderName = resolveFolderFromMediaStore(bucketName, relPath, "Müzikler")
                    val cleanBaseTitle = displayName.substringBeforeLast('.').ifBlank { rawTitle.ifBlank { "Müzik" } }
                    val title = rawTitle.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: cleanBaseTitle
                    val artist = rawArtist.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Bilinmeyen Sanatçı"
                    val album = rawAlbum.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: folderName
                    val resolvedMime = rawMime.lowercase().takeIf { it.startsWith("audio/") } ?: "audio/mpeg"

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val docId = computeDeterministicId(cleanBaseTitle, sizeBytes, MediaType.AUDIO.name)
                    val normalizedGenre = normalizeGenreName(rawGenre ?: genreMap[mediaId])
                    val inferredCategory = DefaultCategories.inferCategoryId(normalizedGenre, "$folderName $album", MediaType.AUDIO)
                    val finalGenre = normalizedGenre
                        ?: DefaultCategories.builtIn.firstOrNull { it.id == inferredCategory }?.name
                        ?: "Genel"

                    onCacheThumbnail(docId, contentUri, albumId)

                    results.add(
                        SyncedMediaItem(
                            id = docId,
                            userId = userId,
                            title = title.take(150),
                            artist = artist.take(100),
                            album = album.take(100),
                            genre = finalGenre.take(80),
                            mediaType = MediaType.AUDIO.name,
                            categoryId = inferredCategory,
                            favorite = false,
                            durationMs = durationMs.coerceIn(0L, 86_400_000L),
                            fileSizeBytes = sizeBytes,
                            mimeType = resolvedMime.take(80),
                            folderName = folderName.take(100),
                            localUri = contentUri.toString().take(600),
                            cloudProvider = CloudProvider.NONE.name,
                            backedUp = false,
                            cloudBackupPath = null,
                            playCount = 0L
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked or missing
        } catch (_: Exception) {
            // Ignore malformed rows
        }
        return results
    }

    private fun queryMediaStoreVideo(
        userId: String,
        maxItems: Int,
        onCacheThumbnail: (docId: String, contentUri: Uri) -> Unit
    ): List<SyncedMediaItem> {
        val results = mutableListOf<SyncedMediaItem>()
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.ARTIST)
            add(MediaStore.Video.Media.ALBUM)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Video.Media.SIZE} > 0"
        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        try {
            context.contentResolver.query(collectionUri, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Video.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Video.Media.ALBUM)
                val durationCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext() && results.size < maxItems) {
                    val mediaId = cursor.getLong(idCol)
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val rawMime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val bucketName = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""

                    val folderName = resolveFolderFromMediaStore(bucketName, relPath, "Videolar")
                    val cleanBaseTitle = displayName.substringBeforeLast('.').ifBlank { rawTitle.ifBlank { "Video" } }
                    val title = rawTitle.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: cleanBaseTitle
                    val artist = rawArtist.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Video Dosyası"
                    val album = rawAlbum.trim().takeIf { it.isNotBlank() && it != "<unknown>" } ?: folderName
                    val resolvedMime = rawMime.lowercase().takeIf { it.startsWith("video/") } ?: "video/mp4"

                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, mediaId)
                    val docId = computeDeterministicId(cleanBaseTitle, sizeBytes, MediaType.VIDEO.name)
                    val inferredCategory = DefaultCategories.inferCategoryId(null, "$folderName $title", MediaType.VIDEO)
                    val videoGenre = DefaultCategories.builtIn.firstOrNull { it.id == inferredCategory }?.name
                        ?: "Video"

                    onCacheThumbnail(docId, contentUri)

                    results.add(
                        SyncedMediaItem(
                            id = docId,
                            userId = userId,
                            title = title.take(150),
                            artist = artist.take(100),
                            album = album.take(100),
                            genre = videoGenre.take(80),
                            mediaType = MediaType.VIDEO.name,
                            categoryId = inferredCategory,
                            favorite = false,
                            durationMs = durationMs.coerceIn(0L, 86_400_000L),
                            fileSizeBytes = sizeBytes,
                            mimeType = resolvedMime.take(80),
                            folderName = folderName.take(100),
                            localUri = contentUri.toString().take(600),
                            cloudProvider = CloudProvider.NONE.name,
                            backedUp = false,
                            cloudBackupPath = null,
                            playCount = 0L
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked or missing
        } catch (_: Exception) {
            // Ignore malformed rows
        }
        return results
    }

    private fun resolveFolderFromMediaStore(bucket: String, relativePath: String, fallback: String): String {
        val cleanBucket = bucket.trim()
        if (cleanBucket.isNotBlank()) return cleanBucket
        val trimmedPath = relativePath.trim().trimEnd('/')
        if (trimmedPath.isNotBlank()) {
            val lastSeg = trimmedPath.substringAfterLast('/').trim()
            if (lastSeg.isNotBlank()) return lastSeg
        }
        return fallback
    }

    private fun cacheMediaStoreThumbnail(
        docId: String,
        contentUri: Uri,
        albumId: Long,
        mediaType: MediaType
    ): Boolean {
        val targetFile = File(thumbDir, "$docId.jpg")
        if (targetFile.exists() && targetFile.length() > 0L) return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bitmap = context.contentResolver.loadThumbnail(contentUri, Size(256, 256), null)
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                }
                bitmap.recycle()
                true
            } else if (mediaType == MediaType.AUDIO && albumId > 0L) {
                val artUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId
                )
                context.contentResolver.openInputStream(artUri)?.use { input ->
                    FileOutputStream(targetFile).use { out -> input.copyTo(out) }
                    true
                } ?: false
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, contentUri)
                    cacheThumbnail(docId, mediaType, retriever)
                    targetFile.exists() && targetFile.length() > 0L
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun scanDocumentTree(
        userId: String,
        treeUri: Uri,
        maxFiles: Int = 250
    ): ScanResult = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
        val rootName = rootDoc?.name?.takeIf { it.isNotBlank() } ?: "Seçili Klasör"
        val discovered = mutableListOf<SyncedMediaItem>()

        if (rootDoc != null && rootDoc.exists()) {
            traverseDirectory(
                userId = userId,
                dir = rootDoc,
                folderLabel = rootName,
                output = discovered,
                maxFiles = maxFiles,
                depth = 0
            )
        }

        val audioCount = discovered.count { it.resolvedMediaType() == MediaType.AUDIO }
        val videoCount = discovered.count { it.resolvedMediaType() == MediaType.VIDEO }
        ScanResult(
            items = discovered,
            scannedFolderName = rootName,
            audioCount = audioCount,
            videoCount = videoCount
        )
    }

    suspend fun scanSelectedUris(
        userId: String,
        uris: List<Uri>,
        defaultFolderLabel: String = "İçe Aktarılanlar",
        markCloudProvider: CloudProvider = CloudProvider.NONE
    ): ScanResult = withContext(Dispatchers.IO) {
        val discovered = mutableListOf<SyncedMediaItem>()
        for (uri in uris) {
            val item = extractMediaItem(
                userId = userId,
                uri = uri,
                fallbackName = queryDisplayName(uri),
                fallbackSize = queryFileSize(uri),
                fallbackMime = context.contentResolver.getType(uri),
                folderName = defaultFolderLabel,
                cloudProvider = markCloudProvider
            )
            if (item != null) {
                discovered.add(item)
            }
        }
        val audioCount = discovered.count { it.resolvedMediaType() == MediaType.AUDIO }
        val videoCount = discovered.count { it.resolvedMediaType() == MediaType.VIDEO }
        ScanResult(
            items = discovered,
            scannedFolderName = defaultFolderLabel,
            audioCount = audioCount,
            videoCount = videoCount
        )
    }

    private fun traverseDirectory(
        userId: String,
        dir: DocumentFile,
        folderLabel: String,
        output: MutableList<SyncedMediaItem>,
        maxFiles: Int,
        depth: Int
    ) {
        if (depth > 6 || output.size >= maxFiles) return
        val children = try {
            dir.listFiles()
        } catch (_: Exception) {
            emptyArray()
        }
        for (child in children) {
            if (output.size >= maxFiles) break
            if (child.isDirectory) {
                val subName = child.name?.takeIf { it.isNotBlank() } ?: folderLabel
                traverseDirectory(userId, child, subName, output, maxFiles, depth + 1)
            } else if (child.isFile) {
                val item = extractMediaItem(
                    userId = userId,
                    uri = child.uri,
                    fallbackName = child.name,
                    fallbackSize = child.length(),
                    fallbackMime = child.type,
                    folderName = folderLabel,
                    cloudProvider = CloudProvider.NONE
                )
                if (item != null) {
                    output.add(item)
                }
            }
        }
    }

    private fun extractMediaItem(
        userId: String,
        uri: Uri,
        fallbackName: String?,
        fallbackSize: Long,
        fallbackMime: String?,
        folderName: String,
        cloudProvider: CloudProvider
    ): SyncedMediaItem? {
        val fileName = fallbackName?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment ?: "Medya"
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = fallbackMime?.lowercase().orEmpty()

        val mediaType = when {
            mime.startsWith("video/") || ext in videoExtensions -> MediaType.VIDEO
            mime.startsWith("audio/") || ext in audioExtensions -> MediaType.AUDIO
            else -> return null
        }

        val resolvedMime = when {
            mime.isNotBlank() -> mime
            mediaType == MediaType.VIDEO -> "video/${ext.ifBlank { "mp4" }}"
            else -> "audio/${if (ext == "mp3" || ext.isBlank()) "mpeg" else ext}"
        }

        var metaTitle: String? = null
        var metaArtist: String? = null
        var metaAlbum: String? = null
        var metaGenre: String? = null
        var durationMs = 0L

        val cleanBaseTitle = fileName.substringBeforeLast('.').ifBlank { fileName }
        val docId = computeDeterministicId(cleanBaseTitle, fallbackSize, mediaType.name)

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            metaGenre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

            cacheThumbnail(docId, mediaType, retriever)
        } catch (_: Exception) {
            // Fall back cleanly to filename metadata when a codec cannot extract tags
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // ignore release failure
            }
        }

        val title = metaTitle?.trim()?.takeIf { it.isNotBlank() } ?: cleanBaseTitle
        val artist = metaArtist?.trim()?.takeIf { it.isNotBlank() }
            ?: if (mediaType == MediaType.VIDEO) "Video Dosyası" else "Bilinmeyen Sanatçı"
        val album = metaAlbum?.trim()?.takeIf { it.isNotBlank() } ?: folderName
        val normalizedGenre = normalizeGenreName(metaGenre)
        val inferredCategory = DefaultCategories.inferCategoryId(normalizedGenre, folderName, mediaType)
        val finalGenre = normalizedGenre
            ?: DefaultCategories.builtIn.firstOrNull { it.id == inferredCategory }?.name
            ?: if (mediaType == MediaType.VIDEO) "Video" else "Genel"

        return SyncedMediaItem(
            id = docId,
            userId = userId,
            title = title.take(150),
            artist = artist.take(100),
            album = album.take(100),
            genre = finalGenre.take(80),
            mediaType = mediaType.name,
            categoryId = inferredCategory,
            favorite = false,
            durationMs = durationMs.coerceIn(0L, 86_400_000L),
            fileSizeBytes = fallbackSize.coerceAtLeast(0L),
            mimeType = resolvedMime.take(80),
            folderName = folderName.take(100),
            localUri = uri.toString().take(600),
            cloudProvider = cloudProvider.name,
            backedUp = cloudProvider != CloudProvider.NONE,
            cloudBackupPath = if (cloudProvider != CloudProvider.NONE) uri.toString().take(600) else null,
            playCount = 0L
        )
    }

    private fun cacheThumbnail(
        docId: String,
        mediaType: MediaType,
        retriever: MediaMetadataRetriever
    ) {
        val targetFile = File(thumbDir, "$docId.jpg")
        if (targetFile.exists() && targetFile.length() > 0L) return
        try {
            if (mediaType == MediaType.AUDIO) {
                val pictureBytes = retriever.embeddedPicture
                if (pictureBytes != null && pictureBytes.isNotEmpty()) {
                    FileOutputStream(targetFile).use { it.write(pictureBytes) }
                }
            } else {
                val frame = retriever.getFrameAtTime(
                    1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                if (frame != null) {
                    FileOutputStream(targetFile).use { out ->
                        frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    frame.recycle()
                }
            }
        } catch (_: Exception) {
            // Fallback placeholder drawable will render automatically
        }
    }

    private fun computeDeterministicId(name: String, sizeBytes: Long, type: String): String {
        val seed = "${name.lowercase().trim()}|$sizeBytes|$type"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "media_$hex"
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getLong(0) else 0L
                } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun resolveFolderDisplayName(treeUriString: String): String {
        return try {
            val uri = Uri.parse(treeUriString)
            DocumentFile.fromTreeUri(context, uri)?.name?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')
                ?: "Klasör"
        } catch (_: Exception) {
            "Klasör"
        }
    }

    private fun queryAudioGenreMap(): Map<Long, String> {
        val map = mutableMapOf<Long, String>()
        try {
            val genresUri = MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI
            val genreProjection = arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME)
            context.contentResolver.query(genresUri, genreProjection, null, null, null)?.use { genreCursor ->
                val gidCol = genreCursor.getColumnIndex(MediaStore.Audio.Genres._ID)
                val gNameCol = genreCursor.getColumnIndex(MediaStore.Audio.Genres.NAME)
                if (gidCol < 0 || gNameCol < 0) return map
                while (genreCursor.moveToNext()) {
                    val genreId = genreCursor.getLong(gidCol)
                    val cleanName = normalizeGenreName(genreCursor.getString(gNameCol)) ?: continue
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    context.contentResolver.query(
                        membersUri,
                        arrayOf(MediaStore.Audio.Genres.Members._ID),
                        null,
                        null,
                        null
                    )?.use { memberCursor ->
                        val midCol = memberCursor.getColumnIndex(MediaStore.Audio.Genres.Members._ID)
                        if (midCol >= 0) {
                            while (memberCursor.moveToNext()) {
                                val audioId = memberCursor.getLong(midCol)
                                map.putIfAbsent(audioId, cleanName)
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Best-effort lookup; fall back gracefully
        }
        return map
    }

    private fun normalizeGenreName(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank() || trimmed.equals("<unknown>", ignoreCase = true)) return null
        val parenMatch = Regex("^\\((\\d{1,3})\\)(.*)$").find(trimmed)
        if (parenMatch != null) {
            val code = parenMatch.groupValues[1].toIntOrNull()
            val trailing = parenMatch.groupValues[2].trim()
            if (trailing.isNotBlank()) return trailing.take(80)
            if (code != null) return id3v1GenreLabel(code)
        }
        trimmed.toIntOrNull()?.let { code ->
            return id3v1GenreLabel(code)
        }
        return trimmed.take(80)
    }

    private fun id3v1GenreLabel(code: Int): String? = when (code) {
        0 -> "Blues"
        1 -> "Classic Rock"
        2 -> "Country"
        3 -> "Dance"
        4 -> "Disco"
        5 -> "Funk"
        6 -> "Grunge"
        7 -> "Hip-Hop"
        8 -> "Jazz"
        9 -> "Metal"
        12 -> "Other"
        13 -> "Pop"
        14 -> "R&B"
        15 -> "Rap"
        16 -> "Reggae"
        17 -> "Rock"
        18 -> "Techno"
        20 -> "Alternative"
        24 -> "Soundtrack"
        26 -> "Ambient"
        31 -> "Trance"
        32 -> "Klasik"
        35 -> "House"
        42 -> "Soul"
        52 -> "Electronic"
        57 -> "Comedy"
        101 -> "Speech"
        else -> null
    }
}
