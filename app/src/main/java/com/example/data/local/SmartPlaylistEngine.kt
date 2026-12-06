package com.example.data.local

import com.example.data.model.CategoryOption
import com.example.data.model.MediaType
import com.example.data.model.SmartPlaylist
import com.example.data.model.SmartPlaylistKind
import com.example.data.model.SyncedMediaItem

object SmartPlaylistEngine {

    fun generateSmartPlaylists(
        items: List<SyncedMediaItem>,
        categories: List<CategoryOption>
    ): List<SmartPlaylist> {
        if (items.isEmpty()) return emptyList()

        val result = mutableListOf<SmartPlaylist>()
        val categoryMap = categories.associateBy { it.id }

        val audioItems = items.filter { it.resolvedMediaType() == MediaType.AUDIO }
        val videoItems = items.filter { it.resolvedMediaType() == MediaType.VIDEO }
        val favoriteItems = items.filter { it.favorite }

        if (audioItems.isNotEmpty()) {
            result.add(
                SmartPlaylist(
                    id = "smart_all_audio",
                    title = "Tüm Müzikler",
                    subtitle = "${audioItems.size} parça otomatik toplandı",
                    kind = SmartPlaylistKind.ALL_AUDIO,
                    accentHex = "#F0A35E",
                    items = audioItems
                )
            )
        }

        if (videoItems.isNotEmpty()) {
            result.add(
                SmartPlaylist(
                    id = "smart_all_video",
                    title = "Video Koleksiyonu",
                    subtitle = "${videoItems.size} video otomatik toplandı",
                    kind = SmartPlaylistKind.ALL_VIDEO,
                    accentHex = "#FF5E7E",
                    items = videoItems
                )
            )
        }

        if (favoriteItems.isNotEmpty()) {
            result.add(
                SmartPlaylist(
                    id = "smart_favorites",
                    title = "Favorilerim",
                    subtitle = "${favoriteItems.size} seçkin parça ve video",
                    kind = SmartPlaylistKind.FAVORITES,
                    accentHex = "#EC4899",
                    items = favoriteItems
                )
            )
        }

        val recentItems = items.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(25)
        if (recentItems.isNotEmpty()) {
            result.add(
                SmartPlaylist(
                    id = "smart_recent",
                    title = "Son Eklenenler",
                    subtitle = "En yeni ${recentItems.size} medya dosyası",
                    kind = SmartPlaylistKind.RECENT,
                    accentHex = "#2ED3C6",
                    items = recentItems
                )
            )
        }

        // Auto-generated playlists by source folder
        val folderGroups = items
            .filter { it.folderName.isNotBlank() }
            .groupBy { it.folderName }
            .entries
            .sortedByDescending { it.value.size }
            .take(6)

        val folderColors = listOf("#4B7BFF", "#A78BFA", "#34C759", "#F59E0B", "#2ED3C6", "#FF5E7E")
        folderGroups.forEachIndexed { index, (folder, groupItems) ->
            result.add(
                SmartPlaylist(
                    id = "smart_folder_${folder.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                    title = "Klasör: $folder",
                    subtitle = "${groupItems.size} yerel dosya",
                    kind = SmartPlaylistKind.FOLDER,
                    accentHex = folderColors[index % folderColors.size],
                    items = groupItems
                )
            )
        }

        // Auto-generated playlists by assigned category
        val categoryGroups = items
            .groupBy { it.categoryId }
            .entries
            .filter { it.value.isNotEmpty() }
            .sortedByDescending { it.value.size }
            .take(6)

        for ((catId, groupItems) in categoryGroups) {
            val cat = categoryMap[catId]
            val catName = cat?.name ?: "Genel"
            val catHex = cat?.colorHex ?: "#F0A35E"
            result.add(
                SmartPlaylist(
                    id = "smart_cat_$catId",
                    title = "$catName Seçkisi",
                    subtitle = "${groupItems.size} parça • kategoriye göre",
                    kind = SmartPlaylistKind.CATEGORY,
                    accentHex = catHex,
                    items = groupItems
                )
            )
        }

        // Auto-generated playlists by artist (when artist has 2+ tracks)
        val artistGroups = audioItems
            .filter { it.artist.isNotBlank() && it.artist != "Bilinmeyen Sanatçı" }
            .groupBy { it.artist }
            .entries
            .filter { it.value.size >= 2 }
            .sortedByDescending { it.value.size }
            .take(5)

        for ((artist, groupItems) in artistGroups) {
            result.add(
                SmartPlaylist(
                    id = "smart_artist_${artist.lowercase().replace(Regex("[^a-z0-9]"), "_")}",
                    title = artist,
                    subtitle = "${groupItems.size} şarkı • sanatçı akışı",
                    kind = SmartPlaylistKind.ARTIST,
                    accentHex = "#A78BFA",
                    items = groupItems
                )
            )
        }

        // Duration-based curation (Long mixes / Podcasts >= 6 minutes)
        val longMixes = items.filter { it.durationMs >= 360_000L }
        if (longMixes.isNotEmpty()) {
            result.add(
                SmartPlaylist(
                    id = "smart_long_mixes",
                    title = "Uzun Setler & Videolar",
                    subtitle = "${longMixes.size} uzun içerik (6 dk+)",
                    kind = SmartPlaylistKind.DURATION,
                    accentHex = "#F59E0B",
                    items = longMixes
                )
            )
        }

        return result
    }
}
