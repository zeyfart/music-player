package com.example.data

import android.net.Uri
import androidx.annotation.StringRes
import com.example.R
import com.example.data.local.LocalMediaScanner
import com.example.data.model.CategoryOption
import com.example.data.model.CloudProvider
import com.example.data.model.DefaultCategories
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class MediaGroupingMode(
    @StringRes val labelRes: Int,
    val labelTr: String
) {
    ARTIST(R.string.group_by_artist, "Sanatçı"),
    ALBUM(R.string.group_by_album, "Albüm"),
    GENRE(R.string.group_by_genre, "Tür")
}

data class MediaGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val mode: MediaGroupingMode,
    val items: List<SyncedMediaItem>,
    val audioCount: Int,
    val videoCount: Int,
    val totalDurationMs: Long,
    val coverItemId: String?,
    val accentHex: String
)

data class MediaScanSummary(
    val sourceName: String,
    val detectedAudioCount: Int,
    val detectedVideoCount: Int,
    val upsertedCount: Int,
    val newAudioCount: Int,
    val newVideoCount: Int,
    val scannedAtMs: Long
)

data class MediaPopulationOutcome(
    val summary: MediaScanSummary,
    val alreadyUpToDate: Boolean
)

/**
 * Coordinates local device audio/video detection via [LocalMediaScanner] and populates
 * the active [RitimDataRepository] (local guest store or cloud-synced Firestore),
 * while providing grouped collections by Artist, Album, or Genre.
 */
class MediaRepository(
    private val scanner: LocalMediaScanner,
    private val dataRepository: RitimDataRepository
) {
    private val _lastScanSummary = MutableStateFlow<MediaScanSummary?>(null)
    val lastScanSummary: StateFlow<MediaScanSummary?> = _lastScanSummary.asStateFlow()

    fun observeMediaItems(userId: String): Flow<List<SyncedMediaItem>> =
        dataRepository.observeMediaItems(userId)

    fun getCachedThumbnailFile(itemId: String): File? =
        scanner.getCachedThumbnailFile(itemId)

    fun resolveFolderDisplayName(uriString: String): String =
        scanner.resolveFolderDisplayName(uriString)

    suspend fun scanDeviceStorageAndPopulate(
        userId: String,
        includeAudio: Boolean,
        includeVideo: Boolean,
        existingItems: List<SyncedMediaItem>
    ): Result<MediaPopulationOutcome> {
        val scanResult = scanner.scanDeviceMediaStore(
            userId = userId,
            includeAudio = includeAudio,
            includeVideo = includeVideo
        )
        if (scanResult.items.isEmpty()) {
            val emptySummary = MediaScanSummary(
                sourceName = scanResult.scannedFolderName,
                detectedAudioCount = 0,
                detectedVideoCount = 0,
                upsertedCount = 0,
                newAudioCount = 0,
                newVideoCount = 0,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = emptySummary
            return Result.success(MediaPopulationOutcome(emptySummary, alreadyUpToDate = true))
        }

        val existingById = existingItems.associateBy { it.id }
        val itemsToUpsert = scanResult.items.filter { scanned ->
            val existing = existingById[scanned.id]
            existing == null ||
                existing.localUri != scanned.localUri ||
                existing.title != scanned.title ||
                existing.artist != scanned.artist ||
                existing.album != scanned.album ||
                existing.genre != scanned.genre ||
                existing.folderName != scanned.folderName ||
                existing.fileSizeBytes != scanned.fileSizeBytes
        }

        val newAudioCount = itemsToUpsert.count {
            existingById[it.id] == null && it.resolvedMediaType() == MediaType.AUDIO
        }
        val newVideoCount = itemsToUpsert.count {
            existingById[it.id] == null && it.resolvedMediaType() == MediaType.VIDEO
        }

        if (itemsToUpsert.isEmpty()) {
            val summary = MediaScanSummary(
                sourceName = scanResult.scannedFolderName,
                detectedAudioCount = scanResult.audioCount,
                detectedVideoCount = scanResult.videoCount,
                upsertedCount = 0,
                newAudioCount = 0,
                newVideoCount = 0,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = summary
            return Result.success(MediaPopulationOutcome(summary, alreadyUpToDate = true))
        }

        return dataRepository.upsertScannedMediaItems(userId, itemsToUpsert).map { syncedCount ->
            val summary = MediaScanSummary(
                sourceName = scanResult.scannedFolderName,
                detectedAudioCount = scanResult.audioCount,
                detectedVideoCount = scanResult.videoCount,
                upsertedCount = syncedCount,
                newAudioCount = newAudioCount,
                newVideoCount = newVideoCount,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = summary
            MediaPopulationOutcome(summary, alreadyUpToDate = false)
        }
    }

    suspend fun scanFolderAndPopulate(
        userId: String,
        treeUri: Uri
    ): Result<MediaPopulationOutcome> {
        val scanResult = scanner.scanDocumentTree(userId, treeUri)
        if (scanResult.items.isEmpty()) {
            val emptySummary = MediaScanSummary(
                sourceName = scanResult.scannedFolderName,
                detectedAudioCount = 0,
                detectedVideoCount = 0,
                upsertedCount = 0,
                newAudioCount = 0,
                newVideoCount = 0,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = emptySummary
            return Result.success(MediaPopulationOutcome(emptySummary, alreadyUpToDate = true))
        }

        return dataRepository.upsertScannedMediaItems(userId, scanResult.items).map { count ->
            val summary = MediaScanSummary(
                sourceName = scanResult.scannedFolderName,
                detectedAudioCount = scanResult.audioCount,
                detectedVideoCount = scanResult.videoCount,
                upsertedCount = count,
                newAudioCount = scanResult.audioCount,
                newVideoCount = scanResult.videoCount,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = summary
            MediaPopulationOutcome(summary, alreadyUpToDate = false)
        }
    }

    suspend fun importUrisAndPopulate(
        userId: String,
        uris: List<Uri>,
        folderLabel: String,
        cloudProvider: CloudProvider
    ): Result<MediaPopulationOutcome> {
        val scanResult = scanner.scanSelectedUris(
            userId = userId,
            uris = uris,
            defaultFolderLabel = folderLabel,
            markCloudProvider = cloudProvider
        )
        if (scanResult.items.isEmpty()) {
            val emptySummary = MediaScanSummary(
                sourceName = folderLabel,
                detectedAudioCount = 0,
                detectedVideoCount = 0,
                upsertedCount = 0,
                newAudioCount = 0,
                newVideoCount = 0,
                scannedAtMs = System.currentTimeMillis()
            )
            return Result.success(MediaPopulationOutcome(emptySummary, alreadyUpToDate = true))
        }

        return dataRepository.upsertScannedMediaItems(userId, scanResult.items).map { count ->
            val summary = MediaScanSummary(
                sourceName = folderLabel,
                detectedAudioCount = scanResult.audioCount,
                detectedVideoCount = scanResult.videoCount,
                upsertedCount = count,
                newAudioCount = scanResult.audioCount,
                newVideoCount = scanResult.videoCount,
                scannedAtMs = System.currentTimeMillis()
            )
            _lastScanSummary.value = summary
            MediaPopulationOutcome(summary, alreadyUpToDate = false)
        }
    }

    fun groupMediaItems(
        items: List<SyncedMediaItem>,
        mode: MediaGroupingMode,
        categories: List<CategoryOption>,
        query: String = ""
    ): List<MediaGroup> {
        if (items.isEmpty()) return emptyList()
        val categoryMap = categories.associateBy { it.id }
        val normalizedQuery = query.trim().lowercase()

        val grouped = items.groupBy { item ->
            rawGroupLabel(item, mode, categories).lowercase()
        }

        return grouped.entries.map { (normalizedKey, groupItems) ->
            val sortedItems = groupItems.sortedWith(
                compareBy<SyncedMediaItem> { it.album.lowercase() }
                    .thenBy { it.title.lowercase() }
            )
            val displayTitle = rawGroupLabel(sortedItems.first(), mode, categories)
            val audioCount = sortedItems.count { it.resolvedMediaType() == MediaType.AUDIO }
            val videoCount = sortedItems.count { it.resolvedMediaType() == MediaType.VIDEO }
            val totalDurationMs = sortedItems.sumOf { it.durationMs }
            val coverItemId = sortedItems.firstOrNull {
                scanner.getCachedThumbnailFile(it.id) != null
            }?.id ?: sortedItems.firstOrNull()?.id

            val subtitle = when (mode) {
                MediaGroupingMode.ARTIST -> {
                    val albumCount = sortedItems.map { it.album.ifBlank { it.folderName } }.distinct().size
                    "$albumCount • ${sortedItems.size} items"
                }
                MediaGroupingMode.ALBUM -> {
                    val leadArtist = sortedItems
                        .map { it.artist.trim() }
                        .firstOrNull { it.isNotBlank() && it != "Unknown Artist" && it != "Bilinmeyen Sanatçı" }
                        ?: sortedItems.first().artist.ifBlank { "Various Artists" }
                    "$leadArtist • ${sortedItems.size}"
                }
                MediaGroupingMode.GENRE -> {
                    val artistCount = sortedItems.map { it.artist.trim().lowercase() }.distinct().size
                    "$artistCount • ${sortedItems.size} items"
                }
            }

            val firstMatchedCat = sortedItems.firstNotNullOfOrNull { categoryMap[it.categoryId] }
            val fallbackPalette = listOf("#A69DF6", "#788FF5", "#E882CE", "#2ED3C6", "#F0A35E")
            val accentHex = firstMatchedCat?.colorHex
                ?: fallbackPalette[Math.abs(normalizedKey.hashCode()) % fallbackPalette.size]

            MediaGroup(
                key = "${mode.name.lowercase()}_$normalizedKey",
                title = displayTitle,
                subtitle = subtitle,
                mode = mode,
                items = sortedItems,
                audioCount = audioCount,
                videoCount = videoCount,
                totalDurationMs = totalDurationMs,
                coverItemId = coverItemId,
                accentHex = accentHex
            )
        }.filter { group ->
            normalizedQuery.isEmpty() ||
                group.title.lowercase().contains(normalizedQuery) ||
                group.subtitle.lowercase().contains(normalizedQuery) ||
                group.items.any { item ->
                    item.title.lowercase().contains(normalizedQuery) ||
                        item.artist.lowercase().contains(normalizedQuery) ||
                        item.album.lowercase().contains(normalizedQuery) ||
                        item.resolvedGenre(categories).lowercase().contains(normalizedQuery)
                }
        }.sortedWith(
            compareByDescending<MediaGroup> { it.items.size }
                .thenBy { it.title.lowercase() }
        )
    }

    private fun rawGroupLabel(
        item: SyncedMediaItem,
        mode: MediaGroupingMode,
        categories: List<CategoryOption>
    ): String {
        return when (mode) {
            MediaGroupingMode.ARTIST -> {
                item.artist.trim()
                    .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                    ?: if (item.resolvedMediaType() == MediaType.VIDEO) "Video" else "Unknown Artist"
            }
            MediaGroupingMode.ALBUM -> {
                item.album.trim()
                    .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                    ?: item.folderName.trim().ifBlank { "Singles" }
            }
            MediaGroupingMode.GENRE -> {
                item.resolvedGenre(categories.ifEmpty { DefaultCategories.builtIn })
            }
        }
    }
}
