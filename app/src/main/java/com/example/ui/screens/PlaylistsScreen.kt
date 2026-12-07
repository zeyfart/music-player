package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiForYouPlaylist
import com.example.data.ai.AiForYouUiState
import com.example.data.ai.ListeningProfileSummary
import com.example.data.model.CategoryOption
import com.example.data.model.SmartPlaylist
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UiState
import com.example.data.model.UserPlaylist
import com.example.data.model.formatDuration
import com.example.player.PlaybackUiState
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.MediaArtwork
import com.example.ui.components.MediaItemRowCard
import com.example.ui.components.StudioUnderlineTab
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe
import java.io.File

private sealed interface SelectedPlaylistDetail {
    data class Smart(val playlist: SmartPlaylist) : SelectedPlaylistDetail
    data class Custom(val playlistId: String) : SelectedPlaylistDetail
}

private enum class PlaylistTabFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    SMART(R.string.playlists_smart_section),
    CUSTOM(R.string.playlists_custom_section)
}

@Composable
fun PlaylistsScreen(
    smartPlaylists: List<SmartPlaylist>,
    customPlaylistsState: UiState<List<UserPlaylist>>,
    allMediaItems: List<SyncedMediaItem>,
    categories: List<CategoryOption>,
    playbackState: PlaybackUiState,
    thumbnailProvider: (String) -> File?,
    aiForYouState: AiForYouUiState = AiForYouUiState.Idle,
    listeningProfile: ListeningProfileSummary = ListeningProfileSummary(),
    onCreatePlaylistClick: () -> Unit,
    onOpenAiDj: () -> Unit,
    onSaveAiPlaylist: (AiForYouPlaylist) -> Unit = {},
    onDeletePlaylist: (UserPlaylist) -> Unit,
    onRemoveTrackFromPlaylist: (UserPlaylist, String) -> Unit,
    onPlayQueue: (List<SyncedMediaItem>, Boolean) -> Unit,
    onPlayItemInQueue: (SyncedMediaItem, List<SyncedMediaItem>) -> Unit,
    onSharePlaylist: (String, List<SyncedMediaItem>) -> Unit,
    onToggleFavorite: (SyncedMediaItem) -> Unit,
    onShareItem: (SyncedMediaItem) -> Unit,
    onCategorizeItem: (SyncedMediaItem) -> Unit,
    onAddToPlaylist: (SyncedMediaItem) -> Unit,
    onBackupItem: (SyncedMediaItem) -> Unit,
    onDeleteItem: (SyncedMediaItem) -> Unit,
    bottomPadding: Dp = 16.dp
) {
    var activeDetail by remember { mutableStateOf<SelectedPlaylistDetail?>(null) }
    var selectedTab by rememberSaveable { mutableStateOf(PlaylistTabFilter.ALL) }

    val customPlaylists = (customPlaylistsState as? UiState.Success)?.data.orEmpty()
    val mediaById = remember(allMediaItems) { allMediaItems.associateBy { it.id } }
    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    if (activeDetail != null) {
        BackHandler { activeDetail = null }
        when (val detail = activeDetail!!) {
            is SelectedPlaylistDetail.Smart -> {
                val refreshed = smartPlaylists.firstOrNull { it.id == detail.playlist.id } ?: detail.playlist
                PlaylistDetailContent(
                    title = refreshed.title,
                    subtitle = refreshed.subtitle,
                    badge = stringResource(id = refreshed.kind.badgeRes),
                    accentHex = refreshed.accentHex,
                    items = refreshed.items,
                    isCustom = false,
                    categoryMap = categoryMap,
                    playbackState = playbackState,
                    thumbnailProvider = thumbnailProvider,
                    onBack = { activeDetail = null },
                    onPlayAll = { onPlayQueue(refreshed.items, false) },
                    onShuffleAll = { onPlayQueue(refreshed.items, true) },
                    onShareList = { onSharePlaylist(refreshed.title, refreshed.items) },
                    onDeleteList = null,
                    onPlayItem = { item -> onPlayItemInQueue(item, refreshed.items) },
                    onToggleFavorite = onToggleFavorite,
                    onShareItem = onShareItem,
                    onCategorizeItem = onCategorizeItem,
                    onAddToPlaylist = onAddToPlaylist,
                    onBackupItem = onBackupItem,
                    onRemoveOrDeleteItem = onDeleteItem,
                    bottomPadding = bottomPadding
                )
            }

            is SelectedPlaylistDetail.Custom -> {
                val playlist = customPlaylists.firstOrNull { it.id == detail.playlistId }
                if (playlist == null) {
                    activeDetail = null
                } else {
                    val resolvedTracks = playlist.trackIds.mapNotNull { mediaById[it] }
                    PlaylistDetailContent(
                        title = playlist.name,
                        subtitle = playlist.description.ifBlank {
                            stringResource(id = R.string.playlists_tracks_count, resolvedTracks.size)
                        },
                        badge = stringResource(id = R.string.playlists_custom_section),
                        accentHex = playlist.accentHex,
                        items = resolvedTracks,
                        isCustom = true,
                        categoryMap = categoryMap,
                        playbackState = playbackState,
                        thumbnailProvider = thumbnailProvider,
                        onBack = { activeDetail = null },
                        onPlayAll = { onPlayQueue(resolvedTracks, false) },
                        onShuffleAll = { onPlayQueue(resolvedTracks, true) },
                        onShareList = { onSharePlaylist(playlist.name, resolvedTracks) },
                        onDeleteList = {
                            onDeletePlaylist(playlist)
                            activeDetail = null
                        },
                        onPlayItem = { item -> onPlayItemInQueue(item, resolvedTracks) },
                        onToggleFavorite = onToggleFavorite,
                        onShareItem = onShareItem,
                        onCategorizeItem = onCategorizeItem,
                        onAddToPlaylist = onAddToPlaylist,
                        onBackupItem = onBackupItem,
                        onRemoveOrDeleteItem = { item -> onRemoveTrackFromPlaylist(playlist, item.id) },
                        bottomPadding = bottomPadding
                    )
                }
            }
        }
        return
    }

    val ritimColors = LocalRitimColors.current
    val showSmart = selectedTab == PlaylistTabFilter.ALL || selectedTab == PlaylistTabFilter.SMART
    val showCustom = selectedTab == PlaylistTabFilter.ALL || selectedTab == PlaylistTabFilter.CUSTOM

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlists_screen")
    ) {
        // --- HEADER ---
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.playlists_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(id = R.string.playlists_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )
                }

                EditorialCircleIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(id = R.string.playlists_new),
                    containerColor = ritimColors.accentPill,
                    contentColor = ritimColors.onAccentPill,
                    borderColor = ritimColors.accentPill,
                    onClick = onCreatePlaylistClick,
                    size = 44.dp,
                    iconSize = 22.dp,
                    modifier = Modifier.testTag("create_playlist_button")
                )
            }
        }

        // --- STUDIO UNDERLINE TABS ---
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PlaylistTabFilter.entries.forEach { tab ->
                    StudioUnderlineTab(
                        label = stringResource(id = tab.labelRes),
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // --- CREATE NEW PLAYLIST STUDIO CARD ---
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                onClick = onCreatePlaylistClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ritimColors.accentPill.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.playlists_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.playlists_new),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }
                }
            }
        }

        // --- GEMINI AI SMART MIX CURATOR CARD ---
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                onClick = onOpenAiDj,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlists_ai_dj_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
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
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.ai_dj_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(
                                id = if (listeningProfile.totalPlayCount > 0) {
                                    R.string.ai_dj_history_plays_subtitle
                                } else {
                                    R.string.ai_dj_banner_subtitle
                                },
                                listeningProfile.totalPlayCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (aiForYouState is AiForYouUiState.Success) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(aiForYouState.result.playlists, key = { it.id }) { aiPlaylist ->
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            elevated = true,
                            onClick = { onPlayQueue(aiPlaylist.tracks, false) },
                            modifier = Modifier.width(236.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = aiPlaylist.vibeTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ritimColors.accentPill,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = aiPlaylist.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = aiPlaylist.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.playlists_tracks_count, aiPlaylist.tracks.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ritimColors.onGlassMuted
                                    )
                                    IconButton(
                                        onClick = { onSaveAiPlaylist(aiPlaylist) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(id = R.string.ai_dj_mix_save),
                                            tint = ritimColors.accentPill
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- SMART PLAYLISTS LIST ---
        if (showSmart) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ritimColors.accentPill,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.playlists_smart_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (smartPlaylists.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(id = R.string.empty_library_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ritimColors.onGlassMuted,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(smartPlaylists, key = { it.id }) { smart ->
                    val firstThumb = smart.items.firstOrNull()?.let { thumbnailProvider(it.id) }
                    FrostedSmartPlaylistRowCard(
                        smart = smart,
                        thumbnailFile = firstThumb,
                        onClick = { activeDetail = SelectedPlaylistDetail.Smart(smart) },
                        onPlayClick = { onPlayQueue(smart.items, false) },
                        onShareClick = { onSharePlaylist(smart.title, smart.items) }
                    )
                }
            }
        }

        // --- CUSTOM PLAYLISTS ---
        if (showCustom) {
            item {
                Text(
                    text = stringResource(id = R.string.playlists_custom_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
            }

            if (customPlaylists.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(id = R.string.playlists_empty_custom),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ritimColors.onGlassMuted,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(customPlaylists, key = { it.id }) { playlist ->
                    val accent = parseHexColorSafe(playlist.accentHex, ritimColors.accentPill)
                    val resolved = playlist.trackIds.mapNotNull { mediaById[it] }
                    val firstThumb = resolved.firstOrNull()?.let { thumbnailProvider(it.id) }

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        elevated = true,
                        onClick = { activeDetail = SelectedPlaylistDetail.Custom(playlist.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_playlist_card_${playlist.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
                        ) {
                            if (firstThumb != null && firstThumb.exists()) {
                                MediaArtwork(
                                    thumbnailFile = firstThumb,
                                    mediaType = resolved.first().resolvedMediaType(),
                                    cornerRadius = 27.dp,
                                    showVideoBadge = false,
                                    modifier = Modifier.size(54.dp)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(accent, ritimColors.playGradEnd)
                                            )
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${stringResource(id = R.string.playlists_tracks_count, resolved.size)} • ${formatDuration(resolved.sumOf { it.durationMs })}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted
                                )
                            }
                            IconButton(
                                onClick = { onSharePlaylist(playlist.name, resolved) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(id = R.string.cd_share),
                                    tint = ritimColors.onGlassMuted
                                )
                            }
                            EditorialCircleIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(id = R.string.cd_play),
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill,
                                borderColor = ritimColors.accentPill,
                                onClick = { onPlayQueue(resolved, false) },
                                size = 38.dp,
                                iconSize = 20.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FrostedSmartPlaylistRowCard(
    smart: SmartPlaylist,
    thumbnailFile: File?,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val accent = parseHexColorSafe(smart.accentHex, ritimColors.accentPill)

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_playlist_card_${smart.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp)
        ) {
            if (thumbnailFile != null && thumbnailFile.exists()) {
                MediaArtwork(
                    thumbnailFile = thumbnailFile,
                    mediaType = smart.items.first().resolvedMediaType(),
                    cornerRadius = 27.dp,
                    showVideoBadge = false,
                    modifier = Modifier.size(54.dp)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(accent, ritimColors.playGradEnd)
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = smart.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${stringResource(id = R.string.playlists_tracks_count, smart.items.size)} • ${formatDuration(smart.items.sumOf { it.durationMs })}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onShareClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(id = R.string.cd_share),
                    tint = ritimColors.onGlassMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            EditorialCircleIconButton(
                icon = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(id = R.string.cd_play),
                containerColor = ritimColors.accentPill,
                contentColor = ritimColors.onAccentPill,
                borderColor = ritimColors.accentPill,
                onClick = onPlayClick,
                size = 38.dp,
                iconSize = 20.dp
            )
        }
    }
}

@Composable
private fun PlaylistDetailContent(
    title: String,
    subtitle: String,
    badge: String,
    accentHex: String,
    items: List<SyncedMediaItem>,
    isCustom: Boolean,
    categoryMap: Map<String, CategoryOption>,
    playbackState: PlaybackUiState,
    thumbnailProvider: (String) -> File?,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onShareList: () -> Unit,
    onDeleteList: (() -> Unit)?,
    onPlayItem: (SyncedMediaItem) -> Unit,
    onToggleFavorite: (SyncedMediaItem) -> Unit,
    onShareItem: (SyncedMediaItem) -> Unit,
    onCategorizeItem: (SyncedMediaItem) -> Unit,
    onAddToPlaylist: (SyncedMediaItem) -> Unit,
    onBackupItem: (SyncedMediaItem) -> Unit,
    onRemoveOrDeleteItem: (SyncedMediaItem) -> Unit,
    bottomPadding: Dp
) {
    val ritimColors = LocalRitimColors.current
    val colorScheme = MaterialTheme.colorScheme
    val accent = parseHexColorSafe(accentHex, ritimColors.accentPill)

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_detail_screen")
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                EditorialCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back),
                    containerColor = ritimColors.glassSurfaceElevated,
                    contentColor = ritimColors.onGlass,
                    onClick = onBack,
                    modifier = Modifier.testTag("playlist_detail_back")
                )
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                EditorialCircleIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = stringResource(id = R.string.cd_share),
                    containerColor = ritimColors.glassSurfaceElevated,
                    contentColor = ritimColors.onGlass,
                    onClick = onShareList,
                    modifier = Modifier.testTag("playlist_detail_share")
                )
                if (isCustom && onDeleteList != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    EditorialCircleIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.action_delete),
                        containerColor = colorScheme.error.copy(alpha = 0.12f),
                        contentColor = colorScheme.error,
                        borderColor = colorScheme.error.copy(alpha = 0.35f),
                        onClick = onDeleteList
                    )
                }
            }
        }

        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(ritimColors.glassSurfaceElevated, accent.copy(alpha = 0.08f))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$subtitle • ${formatDuration(items.sumOf { it.durationMs })}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ritimColors.onGlassMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onPlayAll,
                            enabled = items.isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            modifier = Modifier.testTag("playlist_detail_play_all")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.collections_play_all), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { if (items.isNotEmpty()) onShuffleAll() },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = ritimColors.glassSurfaceSubtle,
                                contentColor = ritimColors.onGlass
                            ),
                            modifier = Modifier.testTag("playlist_detail_shuffle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.collections_shuffle), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(id = R.string.playlists_empty_custom),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ritimColors.onGlassMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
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
                    onDeleteClick = { onRemoveOrDeleteItem(item) }
                )
            }
        }
    }
}
