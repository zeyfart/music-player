package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaGroup
import com.example.data.MediaGroupingMode
import com.example.data.MediaScanSummary
import com.example.data.model.CategoryOption
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatDuration
import com.example.player.PlaybackUiState
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FrostedPlayCircleButton
import com.example.ui.components.MediaArtwork
import com.example.ui.components.MediaItemRowCard
import com.example.ui.components.StudioUnderlineTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe
import java.io.File

@Composable
fun GroupedMediaScreen(
    groups: List<MediaGroup>,
    allItemsCount: Int,
    groupingMode: MediaGroupingMode,
    searchQuery: String,
    categories: List<CategoryOption>,
    isScanning: Boolean,
    lastScanSummary: MediaScanSummary?,
    playbackState: PlaybackUiState,
    thumbnailProvider: (String) -> File?,
    onGroupingModeChange: (MediaGroupingMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onRescanClick: () -> Unit,
    onScanFolderClick: () -> Unit,
    onPlayGroupQueue: (List<SyncedMediaItem>, Boolean) -> Unit,
    onPlayItemInQueue: (SyncedMediaItem, List<SyncedMediaItem>) -> Unit,
    onToggleFavorite: (SyncedMediaItem) -> Unit,
    onShareItem: (SyncedMediaItem) -> Unit,
    onCategorizeItem: (SyncedMediaItem) -> Unit,
    onAddToPlaylist: (SyncedMediaItem) -> Unit,
    onBackupItem: (SyncedMediaItem) -> Unit,
    onDeleteItem: (SyncedMediaItem) -> Unit,
    bottomPadding: Dp = 20.dp
) {
    val ritimColors = LocalRitimColors.current
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    var selectedGroupKey by rememberSaveable(groupingMode) { mutableStateOf<String?>(null) }

    val selectedGroup = remember(groups, selectedGroupKey) {
        selectedGroupKey?.let { key -> groups.firstOrNull { it.key == key } }
    }

    BackHandler(enabled = selectedGroup != null) {
        selectedGroupKey = null
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("grouped_media_screen")
    ) {
        // --- HEADER BAR ---
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    EditorialCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        containerColor = ritimColors.glassSurfaceElevated,
                        contentColor = ritimColors.onGlass,
                        onClick = {
                            if (selectedGroup != null) {
                                selectedGroupKey = null
                            } else {
                                onNavigateBack()
                            }
                        },
                        size = 44.dp,
                        iconSize = 20.dp,
                        modifier = Modifier.testTag("grouped_media_back_button")
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedGroup?.title ?: stringResource(id = R.string.collections_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedGroup != null) {
                                "${stringResource(id = selectedGroup.mode.labelRes)} • ${stringResource(id = R.string.playlists_tracks_count, selectedGroup.items.size)}"
                            } else {
                                "${stringResource(id = groupingMode.labelRes)} (${groups.size}) • ${stringResource(id = R.string.playlists_tracks_count, allItemsCount)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                EditorialCircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = stringResource(id = R.string.action_rescan),
                    containerColor = ritimColors.glassSurfaceElevated,
                    contentColor = ritimColors.onGlass,
                    onClick = onRescanClick,
                    enabled = !isScanning,
                    isLoading = isScanning,
                    size = 44.dp,
                    iconSize = 20.dp,
                    modifier = Modifier.testTag("grouped_media_rescan_button")
                )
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

        if (selectedGroup == null) {
            // --- GROUPING MODE UNDERLINE TABS (Artist | Album | Genre) ---
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MediaGroupingMode.entries.forEach { mode ->
                        StudioUnderlineTab(
                            label = stringResource(id = mode.labelRes),
                            selected = groupingMode == mode,
                            onClick = { onGroupingModeChange(mode) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("group_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // --- CLEAN WHITE SEARCH INPUT ---
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.collections_search_placeholder),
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
                                    Icons.Rounded.Close,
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
                        .testTag("grouped_media_search_input")
                )
            }

            // --- REPOSITORY SCAN SUMMARY CHIP (when available) ---
            if (lastScanSummary != null) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        elevated = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = when (groupingMode) {
                                    MediaGroupingMode.ARTIST -> Icons.Rounded.Person
                                    MediaGroupingMode.ALBUM -> Icons.Rounded.Album
                                    MediaGroupingMode.GENRE -> Icons.Rounded.Category
                                },
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${lastScanSummary.sourceName} • ${stringResource(id = R.string.library_stats_tracks, lastScanSummary.detectedAudioCount)}, ${stringResource(id = R.string.library_stats_videos, lastScanSummary.detectedVideoCount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ritimColors.onGlassMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (groups.isEmpty()) {
                item {
                    GroupedEmptyCard(
                        hasAnyMedia = allItemsCount > 0,
                        onRescanClick = onRescanClick,
                        onScanFolderClick = onScanFolderClick
                    )
                }
            } else {
                items(groups, key = { it.key }) { group ->
                    MediaGroupCard(
                        group = group,
                        isPlayingFromGroup = playbackState.currentItem?.id in group.items.map { it.id },
                        isPlayingActive = playbackState.isPlaying,
                        thumbnailFile = group.coverItemId?.let(thumbnailProvider),
                        onOpenGroup = { selectedGroupKey = group.key },
                        onPlayGroup = { onPlayGroupQueue(group.items, false) }
                    )
                }
            }
        } else {
            // --- DRILL-DOWN GROUP DETAIL VIEW ---
            item {
                val accent = parseHexColorSafe(selectedGroup.accentHex, ritimColors.accentPill)
                FrostedGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_detail_hero_${selectedGroup.key}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        ritimColors.glassSurfaceElevated,
                                        accent.copy(alpha = 0.08f)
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
                            MediaArtwork(
                                thumbnailFile = selectedGroup.coverItemId?.let(thumbnailProvider),
                                mediaType = selectedGroup.items.firstOrNull()?.resolvedMediaType() ?: MediaType.AUDIO,
                                cornerRadius = 45.dp,
                                modifier = Modifier
                                    .size(90.dp)
                                    .border(2.dp, accent.copy(alpha = 0.4f), CircleShape)
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = stringResource(id = selectedGroup.mode.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = selectedGroup.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildGroupMetaLine(selectedGroup),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = ritimColors.onGlassMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onPlayGroupQueue(selectedGroup.items, false) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ritimColors.accentPill,
                                    contentColor = ritimColors.onAccentPill
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("group_play_all_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.collections_play_all),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { onPlayGroupQueue(selectedGroup.items, true) },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, ritimColors.glassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = ritimColors.glassSurfaceSubtle,
                                    contentColor = ritimColors.onGlass
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("group_shuffle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = null,
                                    tint = ritimColors.accentPill,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.collections_shuffle),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            items(selectedGroup.items, key = { it.id }) { item ->
                MediaItemRowCard(
                    item = item,
                    category = categoryMap[item.categoryId],
                    thumbnailFile = thumbnailProvider(item.id),
                    isCurrentlyPlaying = playbackState.currentItem?.id == item.id,
                    isPlayingActive = playbackState.isPlaying,
                    onPlayClick = { onPlayItemInQueue(item, selectedGroup.items) },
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

@Composable
private fun MediaGroupCard(
    group: MediaGroup,
    isPlayingFromGroup: Boolean,
    isPlayingActive: Boolean,
    thumbnailFile: File?,
    onOpenGroup: () -> Unit,
    onPlayGroup: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val accent = parseHexColorSafe(group.accentHex, ritimColors.accentPill)
    val dominantType = if (group.audioCount == 0 && group.videoCount > 0) {
        MediaType.VIDEO
    } else {
        MediaType.AUDIO
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        borderWidth = if (isPlayingFromGroup) 1.5.dp else 1.dp,
        borderColor = if (isPlayingFromGroup) ritimColors.accentPill else ritimColors.glassBorder,
        onClick = onOpenGroup,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("media_group_card_${group.key}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, accent.copy(alpha = 0.5f), CircleShape)
            ) {
                MediaArtwork(
                    thumbnailFile = thumbnailFile,
                    mediaType = dominantType,
                    cornerRadius = 31.dp,
                    showVideoBadge = dominantType == MediaType.VIDEO,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = buildGroupMetaLine(group),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            FrostedPlayCircleButton(
                isPlaying = isPlayingFromGroup && isPlayingActive,
                isBuffering = false,
                containerColor = if (isPlayingFromGroup) ritimColors.accentPill else ritimColors.glassSurfaceSubtle,
                iconTint = if (isPlayingFromGroup) ritimColors.onAccentPill else ritimColors.accentPill,
                playDescription = stringResource(id = R.string.cd_play),
                pauseDescription = stringResource(id = R.string.cd_pause),
                onClick = onPlayGroup,
                size = 46.dp,
                iconSize = 22.dp,
                modifier = Modifier.testTag("play_group_btn_${group.key}")
            )
        }
    }
}

@Composable
private fun GroupedEmptyCard(
    hasAnyMedia: Boolean,
    onRescanClick: () -> Unit,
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
            Text(
                text = stringResource(
                    id = if (hasAnyMedia) R.string.library_no_results_title else R.string.collections_empty_title
                ),
                style = MaterialTheme.typography.titleLarge,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(
                    id = if (hasAnyMedia) R.string.library_no_results_body else R.string.collections_empty_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = ritimColors.onGlassMuted
            )
            if (!hasAnyMedia) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRescanClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill,
                            contentColor = ritimColors.onAccentPill
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("grouped_empty_scan_button")
                    ) {
                        Icon(Icons.Rounded.AutoMode, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(id = R.string.action_rescan_device), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onScanFolderClick,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ritimColors.glassBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("grouped_empty_folder_button")
                    ) {
                        Icon(
                            Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.action_scan_folder),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun buildGroupMetaLine(group: MediaGroup): String {
    val parts = buildList {
        if (group.audioCount > 0) add(stringResource(id = R.string.library_stats_tracks, group.audioCount))
        if (group.videoCount > 0) add(stringResource(id = R.string.library_stats_videos, group.videoCount))
        if (group.totalDurationMs > 0L) add(formatDuration(group.totalDurationMs))
    }
    return parts.joinToString(" • ")
}
