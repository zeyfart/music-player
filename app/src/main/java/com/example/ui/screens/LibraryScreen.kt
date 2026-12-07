package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DeviceMediaAccessState
import com.example.data.model.CategoryOption
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UiState
import com.example.data.model.formatDuration
import com.example.player.PlaybackUiState
import com.example.ui.components.CategoryBubbleData
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedCategoryBubbleItem
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FrostedPlayCircleButton
import com.example.ui.components.MediaArtwork
import com.example.ui.components.MediaItemRowCard
import com.example.ui.components.StudioUnderlineTab
import com.example.ui.components.VinylFolderPill
import com.example.ui.theme.LocalRitimColors
import com.example.viewmodel.LibraryMediaFilter
import java.io.File

@Composable
fun LibraryScreen(
    mediaState: UiState<List<SyncedMediaItem>>,
    filteredItems: List<SyncedMediaItem>,
    categories: List<CategoryOption>,
    searchQuery: String,
    activeFilter: LibraryMediaFilter,
    selectedCategoryId: String?,
    linkedFolders: List<Pair<String, String>>,
    mediaAccessState: DeviceMediaAccessState,
    permissionDeniedOnce: Boolean,
    isScanning: Boolean,
    playbackState: PlaybackUiState,
    thumbnailProvider: (String) -> File?,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (LibraryMediaFilter) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onCreateCategoryClick: () -> Unit,
    onAutoScanDeviceClick: () -> Unit,
    onManagePartialVideosClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    onPickFilesClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onRescanFoldersClick: () -> Unit,
    onRemoveLinkedFolder: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCollections: () -> Unit,
    onOpenAiDj: () -> Unit,
    onPlayItem: (SyncedMediaItem) -> Unit,
    onToggleFavorite: (SyncedMediaItem) -> Unit,
    onShareItem: (SyncedMediaItem) -> Unit,
    onCategorizeItem: (SyncedMediaItem) -> Unit,
    onAddToPlaylist: (SyncedMediaItem) -> Unit,
    onBackupItem: (SyncedMediaItem) -> Unit,
    onDeleteItem: (SyncedMediaItem) -> Unit,
    bottomPadding: Dp = 16.dp
) {
    val ritimColors = LocalRitimColors.current
    val allItems = (mediaState as? UiState.Success)?.data.orEmpty()
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val audioCount = remember(allItems) { allItems.count { it.resolvedMediaType() == MediaType.AUDIO } }
    val videoCount = remember(allItems) { allItems.count { it.resolvedMediaType() == MediaType.VIDEO } }
    val favoriteCount = remember(allItems) { allItems.count { it.favorite } }
    val totalDurationMs = remember(allItems) { allItems.sumOf { it.durationMs } }

    val categoryBubbles = remember(categories, allItems) {
        val countsByCat = allItems.groupingBy { it.categoryId }.eachCount()
        categories
            .map { cat -> CategoryBubbleData(category = cat, trackCount = countsByCat[cat.id] ?: 0) }
            .sortedByDescending { it.trackCount }
    }

    val featuredItem = remember(allItems, playbackState.currentItem) {
        playbackState.currentItem?.takeIf { !it.id.startsWith("radio_") }
            ?: allItems.firstOrNull { it.favorite }
            ?: allItems.firstOrNull()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen")
    ) {
        // --- STUDIO HEADER (Matching Mint Studio "Browse" Screen) ---
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.library_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${stringResource(id = R.string.library_stats_tracks, audioCount)} • ${stringResource(id = R.string.library_stats_videos, videoCount)} • ${formatDuration(totalDurationMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mediaAccessState.hasAnyAccess || linkedFolders.isNotEmpty()) {
                        EditorialCircleIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(id = R.string.action_rescan),
                            containerColor = ritimColors.glassSurfaceElevated,
                            contentColor = ritimColors.onGlass,
                            onClick = onRescanFoldersClick,
                            enabled = !isScanning,
                            isLoading = isScanning,
                            size = 44.dp,
                            iconSize = 20.dp,
                            modifier = Modifier.testTag("library_rescan_button")
                        )
                    }

                    EditorialCircleIconButton(
                        icon = Icons.Rounded.Album,
                        contentDescription = stringResource(id = R.string.nav_collections),
                        containerColor = ritimColors.accentPill.copy(alpha = 0.14f),
                        contentColor = ritimColors.accentPill,
                        borderColor = ritimColors.accentPill.copy(alpha = 0.25f),
                        onClick = onOpenCollections,
                        size = 44.dp,
                        iconSize = 20.dp,
                        modifier = Modifier.testTag("open_grouped_media_button")
                    )

                    EditorialCircleIconButton(
                        icon = Icons.Rounded.Equalizer,
                        contentDescription = stringResource(id = R.string.eq_title),
                        containerColor = ritimColors.glassSurfaceElevated,
                        contentColor = ritimColors.onGlass,
                        onClick = onOpenEqualizer,
                        size = 44.dp,
                        iconSize = 20.dp,
                        modifier = Modifier.testTag("library_eq_button")
                    )
                }
            }
        }

        // --- STUDIO UNDERLINE FILTER TABS (All | Tracks | Videos | Favorites) ---
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(LibraryMediaFilter.entries) { filter ->
                    StudioUnderlineTab(
                        label = stringResource(id = filter.labelRes),
                        selected = activeFilter == filter,
                        onClick = { onFilterChange(filter) },
                        modifier = Modifier.testTag("media_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (isScanning) {
            item {
                LinearProgressIndicator(
                    color = ritimColors.sliderThumb,
                    trackColor = ritimColors.sliderTrackInactive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }
        }

        // --- CLEAN WHITE SEARCH BAR ---
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.search_placeholder),
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ritimColors.onGlassMuted)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = ritimColors.onGlass
                            )
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ritimColors.glassSurfaceElevated,
                    unfocusedContainerColor = ritimColors.glassSurfaceElevated,
                    focusedBorderColor = ritimColors.accentPill,
                    unfocusedBorderColor = ritimColors.glassBorder,
                    focusedTextColor = ritimColors.onGlass,
                    unfocusedTextColor = ritimColors.onGlass,
                    cursorColor = ritimColors.accentPill
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        // --- COLORFUL VINYL FOLDER PILLS STRIP (Matching Mockup's 4 Peeking-Vinyl Pills) ---
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    VinylFolderPill(
                        count = audioCount,
                        label = stringResource(id = R.string.library_pill_remix),
                        accentColor = ritimColors.accentPill,
                        selected = activeFilter == LibraryMediaFilter.AUDIO,
                        onClick = { onFilterChange(LibraryMediaFilter.AUDIO) }
                    )
                }
                item {
                    VinylFolderPill(
                        count = favoriteCount,
                        label = stringResource(id = R.string.library_pill_favorites),
                        accentColor = ritimColors.playGradEnd,
                        selected = activeFilter == LibraryMediaFilter.FAVORITES,
                        onClick = { onFilterChange(LibraryMediaFilter.FAVORITES) }
                    )
                }
                item {
                    VinylFolderPill(
                        count = videoCount,
                        label = stringResource(id = R.string.library_pill_videos),
                        accentColor = Color(0xFF38BDF8),
                        selected = activeFilter == LibraryMediaFilter.VIDEO,
                        onClick = { onFilterChange(LibraryMediaFilter.VIDEO) }
                    )
                }
                item {
                    VinylFolderPill(
                        count = allItems.size,
                        label = stringResource(id = R.string.library_pill_recent),
                        accentColor = Color(0xFF7C5CFF),
                        selected = activeFilter == LibraryMediaFilter.ALL,
                        onClick = { onFilterChange(LibraryMediaFilter.ALL) }
                    )
                }
            }
        }

        // --- FEATURED VINYL PICK HERO CARD ---
        if (featuredItem != null) {
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    elevated = true,
                    onClick = { onPlayItem(featuredItem) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("featured_pick_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        ritimColors.glassSurfaceElevated,
                                        ritimColors.accentPill.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.player_now_playing),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ritimColors.accentPill,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = featuredItem.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${featuredItem.artist.ifBlank { stringResource(id = R.string.app_name) }} • ${stringResource(id = R.string.playlists_tracks_count, allItems.size)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                FrostedPlayCircleButton(
                                    isPlaying = playbackState.currentItem?.id == featuredItem.id && playbackState.isPlaying,
                                    isBuffering = false,
                                    containerColor = ritimColors.playButtonBg,
                                    iconTint = ritimColors.onPlayButton,
                                    playDescription = stringResource(id = R.string.cd_play),
                                    pauseDescription = stringResource(id = R.string.cd_pause),
                                    onClick = { onPlayItem(featuredItem) },
                                    size = 44.dp,
                                    iconSize = 24.dp
                                )
                            }

                            // Circular vinyl-framed artwork
                            MediaArtwork(
                                thumbnailFile = thumbnailProvider(featuredItem.id),
                                mediaType = featuredItem.resolvedMediaType(),
                                cornerRadius = 52.dp,
                                showVideoBadge = featuredItem.resolvedMediaType() == MediaType.VIDEO,
                                modifier = Modifier
                                    .size(100.dp)
                                    .border(2.dp, ritimColors.accentPill.copy(alpha = 0.35f), CircleShape)
                            )
                        }
                    }
                }
            }
        }

        // --- GROUPED MEDIA SHORTCUT BANNER (Artist / Album / Genre) ---
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                onClick = onOpenCollections,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_collections_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ritimColors.accentPill)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = ritimColors.onAccentPill,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.collections_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.collections_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(id = R.string.nav_collections),
                        tint = ritimColors.accentPill,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // --- GEMINI AI DJ SMART MIX & CHAT BANNER ---
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                onClick = onOpenAiDj,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_ai_dj_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(ritimColors.accentPill, ritimColors.playGradEnd)
                                )
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.ai_dj_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.ai_dj_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(id = R.string.ai_dj_title),
                        tint = ritimColors.accentPill,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // --- HORIZONTAL CIRCULAR CATEGORIES ---
        if (categories.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(id = R.string.library_categories_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        FrostedGlassSurface(
                            shape = CircleShape,
                            elevated = false,
                            onClick = onCreateCategoryClick,
                            modifier = Modifier.testTag("library_add_category_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = ritimColors.accentPill,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(id = R.string.action_add_category),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(categoryBubbles, key = { it.category.id }) { bubble ->
                            FrostedCategoryBubbleItem(
                                data = bubble,
                                selected = selectedCategoryId == bubble.category.id,
                                onClick = { onCategorySelected(bubble.category.id) },
                                modifier = Modifier.testTag("category_chip_${bubble.category.id}")
                            )
                        }
                    }
                }
            }
        }

        // --- QUICK LOCAL SCANNER ACTION PILLS ---
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    Button(
                        onClick = onAutoScanDeviceClick,
                        enabled = !isScanning,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill,
                            contentColor = ritimColors.onAccentPill
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("auto_scan_device_button")
                    ) {
                        Icon(
                            imageVector = if (mediaAccessState.hasFullAccess) Icons.Rounded.AutoMode else Icons.Rounded.PermMedia,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mediaAccessState.hasFullAccess) {
                                stringResource(id = R.string.action_rescan_device)
                            } else {
                                stringResource(id = R.string.action_auto_scan_device)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                item {
                    FrostedGlassSurface(
                        shape = CircleShape,
                        elevated = false,
                        onClick = onScanFolderClick,
                        modifier = Modifier.testTag("scan_folder_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.action_scan_folder),
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass
                            )
                        }
                    }
                }
                item {
                    FrostedGlassSurface(
                        shape = CircleShape,
                        elevated = false,
                        onClick = onPickFilesClick,
                        modifier = Modifier.testTag("pick_media_files_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AudioFile,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.action_pick_files),
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass
                            )
                        }
                    }
                }
                item {
                    FrostedGlassSurface(
                        shape = CircleShape,
                        elevated = false,
                        onClick = onPickVideosClick,
                        modifier = Modifier.testTag("pick_videos_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.VideoLibrary,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.action_pick_video),
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass
                            )
                        }
                    }
                }
            }
        }

        // Partial Visual Access or Missing Device Media Permission Banner
        if (mediaAccessState.hasPartialVideoAccess && !mediaAccessState.hasFullVideoAccess) {
            item {
                FrostedGlassSurface(
                    shape = MaterialTheme.shapes.large,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.library_partial_access_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(id = R.string.library_partial_access_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onManagePartialVideosClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("manage_partial_media_button")
                        ) {
                            Text(stringResource(id = R.string.action_open_settings), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        } else if (!mediaAccessState.hasAnyAccess && allItems.isNotEmpty()) {
            item {
                FrostedGlassSurface(
                    shape = MaterialTheme.shapes.large,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.library_permission_needed_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(id = R.string.library_permission_needed_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = if (permissionDeniedOnce) onOpenAppSettingsClick else onAutoScanDeviceClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("grant_media_permission_button")
                        ) {
                            Text(
                                text = stringResource(
                                    id = if (permissionDeniedOnce) R.string.action_open_settings else R.string.action_grant_permission
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Linked Auto-Scanned Folders Bar
        if (linkedFolders.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(linkedFolders, key = { it.first }) { (uriStr, folderName) ->
                        FrostedGlassSurface(
                            shape = CircleShape,
                            elevated = false
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = ritimColors.accentPill,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ritimColors.onGlass,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(id = R.string.action_delete),
                                    tint = ritimColors.onGlassMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemoveLinkedFolder(uriStr) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Media List Section Header
        if (filteredItems.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.library_my_list_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFBBF24)
                        ) {
                            Text(
                                text = filteredItems.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(id = R.string.playlists_tracks_count, filteredItems.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = ritimColors.onGlassMuted
                    )
                }
            }
        }

        // Main Content State (Loading / Error / Empty Onboarding / Media List)
        when (mediaState) {
            is UiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        CircularProgressIndicator(color = ritimColors.accentPill)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    FrostedGlassSurface(
                        shape = MaterialTheme.shapes.large,
                        containerColorOverride = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mediaState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (allItems.isEmpty()) {
                    item {
                        EmptyScannerHeroCard(
                            hasMediaAccess = mediaAccessState.hasAnyAccess,
                            permissionDeniedOnce = permissionDeniedOnce,
                            onAutoScanDeviceClick = onAutoScanDeviceClick,
                            onOpenAppSettingsClick = onOpenAppSettingsClick,
                            onScanFolderClick = onScanFolderClick
                        )
                    }
                } else if (filteredItems.isEmpty()) {
                    item {
                        FrostedGlassSurface(
                            shape = MaterialTheme.shapes.extraLarge,
                            elevated = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.library_no_results_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(id = R.string.library_no_results_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted
                                )
                            }
                        }
                    }
                } else {
                    items(filteredItems, key = { it.id }) { item ->
                        MediaItemRowCard(
                            item = item,
                            category = categoryMap[item.categoryId],
                            thumbnailFile = thumbnailProvider(item.id),
                            isCurrentlyPlaying = playbackState.currentItem?.id == item.id,
                            isPlayingActive = playbackState.isPlaying,
                            onPlayClick = { onPlayItem(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            onShareClick = { onShareItem(item) },
                            onCategorizeClick = { onCategorizeItem(item) },
                            onAddToPlaylistClick = { onAddToPlaylist(item) },
                            onBackupClick = { onBackupItem(item) },
                            onDeleteClick = { onDeleteItem(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyScannerHeroCard(
    hasMediaAccess: Boolean,
    permissionDeniedOnce: Boolean,
    onAutoScanDeviceClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onScanFolderClick: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        elevated = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(ritimColors.accentPill.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = ritimColors.accentPill,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = stringResource(id = R.string.empty_library_title),
                style = MaterialTheme.typography.headlineSmall,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = stringResource(id = R.string.empty_library_body),
                style = MaterialTheme.typography.bodyMedium,
                color = ritimColors.onGlassMuted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAutoScanDeviceClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ritimColors.accentPill,
                        contentColor = ritimColors.onAccentPill
                    ),
                    modifier = Modifier.testTag("empty_auto_scan_button")
                ) {
                    Icon(Icons.Rounded.AutoMode, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            id = if (hasMediaAccess) R.string.action_rescan_device else R.string.action_auto_scan_device
                        ),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onScanFolderClick,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, ritimColors.glassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                    modifier = Modifier.testTag("empty_scan_folder_button")
                ) {
                    Text(
                        text = stringResource(id = R.string.action_scan_folder),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (permissionDeniedOnce && !hasMediaAccess) {
                OutlinedButton(
                    onClick = onOpenAppSettingsClick,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, ritimColors.glassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                    modifier = Modifier.testTag("open_app_settings_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = ritimColors.accentPill, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(id = R.string.action_open_settings))
                }
            }
        }
    }
}
