package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiChatMessage
import com.example.data.ai.AiChatUiState
import com.example.data.ai.AiCuratedMix
import com.example.data.ai.AiForYouPlaylist
import com.example.data.ai.AiForYouUiState
import com.example.data.ai.AiMixUiState
import com.example.data.ai.ListeningProfileSummary
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatDuration
import com.example.player.EqualizerPreset
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.MediaArtwork
import com.example.ui.components.StudioUnderlineTab
import com.example.ui.theme.LocalRitimColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiDjBottomSheet(
    forYouState: AiForYouUiState,
    listeningProfile: ListeningProfileSummary,
    mixState: AiMixUiState,
    chatState: AiChatUiState,
    libraryTrackCount: Int,
    currentTrackTitle: String?,
    thumbnailProvider: (String) -> File?,
    initialTab: Int = 0,
    onGenerateForYou: () -> Unit,
    onPlayForYouPlaylist: (AiForYouPlaylist) -> Unit,
    onSaveForYouPlaylist: (AiForYouPlaylist) -> Unit,
    onClearListeningHistory: () -> Unit,
    onGenerateMix: (String) -> Unit,
    onPlayMix: (AiCuratedMix) -> Unit,
    onSaveMixAsPlaylist: (AiCuratedMix) -> Unit,
    onApplyEqPreset: (EqualizerPreset) -> Unit,
    onSendChat: (String) -> Unit,
    onRetryChat: () -> Unit,
    onClearChat: () -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var mixPrompt by rememberSaveable { mutableStateOf("") }
    var chatPrompt by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ritimColors.sheetSurface,
        contentColor = ritimColors.onGlass,
        modifier = Modifier.testTag("ai_dj_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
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
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.ai_dj_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(id = R.string.ai_dj_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                EditorialCircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_close),
                    containerColor = ritimColors.glassSurfaceSubtle,
                    contentColor = ritimColors.onGlass,
                    onClick = onDismiss,
                    size = 40.dp,
                    iconSize = 20.dp
                )
            }

            // 3-Tab Switcher: For You (History) | Custom Mix | Music Chat
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StudioUnderlineTab(
                    label = stringResource(id = R.string.ai_dj_tab_for_you),
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_dj_tab_for_you")
                )
                StudioUnderlineTab(
                    label = stringResource(id = R.string.ai_dj_tab_mix),
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_dj_tab_mix")
                )
                StudioUnderlineTab(
                    label = stringResource(id = R.string.ai_dj_tab_chat),
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_dj_tab_chat")
                )
            }

            when (selectedTab) {
                0 -> AiForYouHistoryTab(
                    forYouState = forYouState,
                    listeningProfile = listeningProfile,
                    libraryTrackCount = libraryTrackCount,
                    thumbnailProvider = thumbnailProvider,
                    onGenerateForYou = onGenerateForYou,
                    onPlayPlaylist = onPlayForYouPlaylist,
                    onSavePlaylist = onSaveForYouPlaylist,
                    onApplyEqPreset = onApplyEqPreset,
                    onClearHistory = onClearListeningHistory
                )
                1 -> AiSmartMixTab(
                    mixState = mixState,
                    mixPrompt = mixPrompt,
                    libraryTrackCount = libraryTrackCount,
                    thumbnailProvider = thumbnailProvider,
                    onPromptChange = { mixPrompt = it },
                    onGenerate = { prompt ->
                        val effective = prompt.trim()
                        if (effective.isNotEmpty()) {
                            mixPrompt = effective
                            onGenerateMix(effective)
                        }
                    },
                    onPlayMix = onPlayMix,
                    onSaveMixAsPlaylist = onSaveMixAsPlaylist,
                    onApplyEqPreset = onApplyEqPreset
                )
                else -> AiMusicChatTab(
                    chatState = chatState,
                    chatPrompt = chatPrompt,
                    currentTrackTitle = currentTrackTitle,
                    onPromptChange = { chatPrompt = it },
                    onSend = { prompt ->
                        val effective = prompt.trim()
                        if (effective.isNotEmpty()) {
                            chatPrompt = ""
                            onSendChat(effective)
                        }
                    },
                    onRetry = onRetryChat,
                    onClear = onClearChat
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiForYouHistoryTab(
    forYouState: AiForYouUiState,
    listeningProfile: ListeningProfileSummary,
    libraryTrackCount: Int,
    thumbnailProvider: (String) -> File?,
    onGenerateForYou: () -> Unit,
    onPlayPlaylist: (AiForYouPlaylist) -> Unit,
    onSavePlaylist: (AiForYouPlaylist) -> Unit,
    onApplyEqPreset: (EqualizerPreset) -> Unit,
    onClearHistory: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val isLoading = forYouState is AiForYouUiState.Loading || forYouState is AiForYouUiState.Streaming

    // Listening Taste Profile Card
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = ritimColors.accentPill,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.ai_dj_history_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stringResource(id = R.string.ai_dj_history_plays_badge, listeningProfile.totalPlayCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = ritimColors.accentPill,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (listeningProfile.recentHistory.isEmpty() && listeningProfile.totalPlayCount == 0) {
                Text(
                    text = stringResource(id = R.string.ai_dj_history_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted
                )
            } else {
                if (listeningProfile.topArtists.isNotEmpty() || listeningProfile.topGenres.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listeningProfile.topArtists.take(3).forEach { artist ->
                            Surface(
                                shape = CircleShape,
                                color = ritimColors.glassSurfaceSubtle,
                                border = BorderStroke(1.dp, ritimColors.glassBorder)
                            ) {
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ritimColors.onGlass,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        listeningProfile.topGenres.take(3).forEach { genre ->
                            Surface(
                                shape = CircleShape,
                                color = ritimColors.accentPill.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ritimColors.accentPill,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (listeningProfile.recentHistory.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(id = R.string.ai_dj_recent_listens_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.onGlassMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                        listeningProfile.recentHistory.take(3).forEach { entry ->
                            Text(
                                text = "• ${entry.title}${entry.artist.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlass,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (listeningProfile.recentHistory.isNotEmpty() && !isLoading) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = ritimColors.onGlassMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.ai_dj_clear_history),
                            color = ritimColors.onGlassMuted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }

    if (libraryTrackCount == 0) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(18.dp),
            subtle = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(id = R.string.ai_dj_mix_no_tracks),
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlassMuted,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    Button(
        onClick = onGenerateForYou,
        enabled = !isLoading && libraryTrackCount > 0,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ritimColors.accentPill,
            contentColor = ritimColors.onAccentPill
        ),
        contentPadding = PaddingValues(vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_dj_generate_foryou_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = ritimColors.onAccentPill,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.ai_dj_foryou_streaming),
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    id = if (forYouState is AiForYouUiState.Success) {
                        R.string.ai_dj_foryou_refresh
                    } else {
                        R.string.ai_dj_foryou_generate
                    }
                ),
                fontWeight = FontWeight.Bold
            )
        }
    }

    when (forYouState) {
        is AiForYouUiState.Idle -> Unit
        is AiForYouUiState.Loading, is AiForYouUiState.Streaming -> Unit
        is AiForYouUiState.Error -> {
            AiErrorBanner(
                message = forYouState.message,
                onRetry = onGenerateForYou
            )
        }
        is AiForYouUiState.Success -> {
            val result = forYouState.result
            if (result.personaSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ritimColors.accentPill.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = result.personaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlass,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                result.playlists.forEach { playlist ->
                    AiForYouPlaylistCard(
                        playlist = playlist,
                        thumbnailProvider = thumbnailProvider,
                        onPlay = { onPlayPlaylist(playlist) },
                        onSave = { onSavePlaylist(playlist) },
                        onApplyEq = { onApplyEqPreset(playlist.recommendedPreset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AiForYouPlaylistCard(
    playlist: AiForYouPlaylist,
    thumbnailProvider: (String) -> File?,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onApplyEq: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_dj_foryou_card_${playlist.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = playlist.vibeTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = ritimColors.accentPill,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (playlist.reason.isNotBlank()) {
                Text(
                    text = playlist.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPlay,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ritimColors.accentPill,
                        contentColor = ritimColors.onAccentPill
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.ai_dj_mix_play),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onSave,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, ritimColors.glassBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = ritimColors.accentPill,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.ai_dj_mix_save),
                        color = ritimColors.onGlass,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OutlinedButton(
                onClick = onApplyEq,
                shape = CircleShape,
                border = BorderStroke(1.dp, ritimColors.accentPill.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Equalizer,
                    contentDescription = null,
                    tint = ritimColors.accentPill,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        id = R.string.ai_dj_mix_apply_eq,
                        stringResource(id = playlist.recommendedPreset.titleRes)
                    ),
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                playlist.tracks.take(4).forEach { item ->
                    AiMixTrackRow(
                        item = item,
                        thumbnailFile = thumbnailProvider(item.id)
                    )
                }
                if (playlist.tracks.size > 4) {
                    Text(
                        text = stringResource(id = R.string.playlists_tracks_count, playlist.tracks.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = ritimColors.onGlassMuted,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSmartMixTab(
    mixState: AiMixUiState,
    mixPrompt: String,
    libraryTrackCount: Int,
    thumbnailProvider: (String) -> File?,
    onPromptChange: (String) -> Unit,
    onGenerate: (String) -> Unit,
    onPlayMix: (AiCuratedMix) -> Unit,
    onSaveMixAsPlaylist: (AiCuratedMix) -> Unit,
    onApplyEqPreset: (EqualizerPreset) -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val workoutSuggestion = stringResource(id = R.string.ai_dj_chip_workout)
    val chillSuggestion = stringResource(id = R.string.ai_dj_chip_chill)
    val roadtripSuggestion = stringResource(id = R.string.ai_dj_chip_roadtrip)
    val suggestions = remember(workoutSuggestion, chillSuggestion, roadtripSuggestion) {
        listOf(workoutSuggestion, chillSuggestion, roadtripSuggestion)
    }

    val isLoading = mixState is AiMixUiState.Loading || mixState is AiMixUiState.Streaming

    if (libraryTrackCount == 0) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(18.dp),
            subtle = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(id = R.string.ai_dj_mix_no_tracks),
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlassMuted,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(suggestions) { chipText ->
            Surface(
                shape = CircleShape,
                color = ritimColors.glassSurfaceSubtle,
                border = BorderStroke(1.dp, ritimColors.glassBorder),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !isLoading && libraryTrackCount > 0) {
                        onGenerate(chipText)
                    }
            ) {
                Text(
                    text = chipText,
                    style = MaterialTheme.typography.labelMedium,
                    color = ritimColors.onGlass,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    OutlinedTextField(
        value = mixPrompt,
        onValueChange = onPromptChange,
        placeholder = {
            Text(
                text = stringResource(id = R.string.ai_dj_mix_prompt_label),
                color = ritimColors.onGlassMuted
            )
        },
        maxLines = 3,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = ritimColors.glassSurfaceSubtle,
            unfocusedContainerColor = ritimColors.glassSurfaceSubtle,
            focusedBorderColor = ritimColors.accentPill,
            unfocusedBorderColor = ritimColors.glassBorder,
            focusedTextColor = ritimColors.onGlass,
            unfocusedTextColor = ritimColors.onGlass
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_dj_mix_prompt_input")
    )

    Button(
        onClick = { onGenerate(mixPrompt) },
        enabled = !isLoading && mixPrompt.isNotBlank() && libraryTrackCount > 0,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ritimColors.accentPill,
            contentColor = ritimColors.onAccentPill
        ),
        contentPadding = PaddingValues(vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_dj_generate_mix_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = ritimColors.onAccentPill,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.ai_dj_mix_streaming),
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.ai_dj_mix_generate),
                fontWeight = FontWeight.Bold
            )
        }
    }

    when (mixState) {
        is AiMixUiState.Idle -> Unit
        is AiMixUiState.Loading, is AiMixUiState.Streaming -> Unit
        is AiMixUiState.Error -> {
            AiErrorBanner(
                message = mixState.message,
                onRetry = {
                    val retryText = mixPrompt.ifBlank { workoutSuggestion }
                    onGenerate(retryText)
                }
            )
        }
        is AiMixUiState.Success -> {
            val mix = mixState.mix
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = mix.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    if (mix.moodSummary.isNotBlank()) {
                        Text(
                            text = mix.moodSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }
                    if (mix.djNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ritimColors.accentPill.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = mix.djNote,
                                style = MaterialTheme.typography.labelMedium,
                                color = ritimColors.onGlass,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onPlayMix(mix) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_dj_play_mix_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.ai_dj_mix_play),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { onSaveMixAsPlaylist(mix) },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_dj_save_mix_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.ai_dj_mix_save),
                                color = ritimColors.onGlass,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onApplyEqPreset(mix.recommendedPreset) },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ritimColors.accentPill.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_dj_apply_eq_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                id = R.string.ai_dj_mix_apply_eq,
                                stringResource(id = mix.recommendedPreset.titleRes)
                            ),
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        mix.tracks.forEach { item ->
                            AiMixTrackRow(
                                item = item,
                                thumbnailFile = thumbnailProvider(item.id)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMixTrackRow(
    item: SyncedMediaItem,
    thumbnailFile: File?
) {
    val ritimColors = LocalRitimColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ritimColors.glassSurfaceSubtle)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        MediaArtwork(
            thumbnailFile = thumbnailFile,
            mediaType = item.resolvedMediaType(),
            cornerRadius = 10.dp,
            showVideoBadge = false,
            modifier = Modifier.size(38.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.artist.ifBlank { stringResource(id = R.string.app_name) }} • ${formatDuration(item.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = ritimColors.onGlassMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AiMusicChatTab(
    chatState: AiChatUiState,
    chatPrompt: String,
    currentTrackTitle: String?,
    onPromptChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val insightChip = stringResource(id = R.string.ai_dj_chip_now_playing_insight)
    val eqChip = stringResource(id = R.string.ai_dj_chip_eq_tips)
    val discoverChip = stringResource(id = R.string.ai_dj_chip_discover)
    val quickPrompts = remember(insightChip, eqChip, discoverChip, currentTrackTitle) {
        if (!currentTrackTitle.isNullOrBlank()) {
            listOf("$insightChip ($currentTrackTitle)", eqChip, discoverChip)
        } else {
            listOf(eqChip, discoverChip)
        }
    }

    val messages = when (chatState) {
        is AiChatUiState.Ready -> chatState.messages
        is AiChatUiState.Loading -> chatState.messages
        is AiChatUiState.Streaming -> chatState.messages
        is AiChatUiState.Error -> chatState.messages
    }
    val isBusy = chatState is AiChatUiState.Loading || chatState is AiChatUiState.Streaming

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(quickPrompts) { promptChip ->
            Surface(
                shape = CircleShape,
                color = ritimColors.glassSurfaceSubtle,
                border = BorderStroke(1.dp, ritimColors.glassBorder),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !isBusy) { onSend(promptChip) }
            ) {
                Text(
                    text = promptChip,
                    style = MaterialTheme.typography.labelMedium,
                    color = ritimColors.onGlass,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (messages.isEmpty() && chatState !is AiChatUiState.Streaming && chatState !is AiChatUiState.Loading) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(18.dp),
            subtle = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(id = R.string.ai_dj_chat_empty),
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlassMuted,
                modifier = Modifier.padding(16.dp)
            )
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 280.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }
            if (chatState is AiChatUiState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = ritimColors.accentPill,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.ai_dj_mix_streaming),
                            style = MaterialTheme.typography.labelMedium,
                            color = ritimColors.onGlassMuted
                        )
                    }
                }
            } else if (chatState is AiChatUiState.Streaming) {
                item {
                    ChatBubble(
                        message = AiChatMessage(
                            id = "streaming",
                            isUser = false,
                            text = chatState.partialReply
                        )
                    )
                }
            }
        }
    }

    if (chatState is AiChatUiState.Error) {
        AiErrorBanner(
            message = chatState.message,
            onRetry = onRetry
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = chatPrompt,
            onValueChange = onPromptChange,
            placeholder = {
                Text(
                    text = stringResource(id = R.string.ai_dj_chat_prompt_label),
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            maxLines = 3,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ritimColors.glassSurfaceSubtle,
                unfocusedContainerColor = ritimColors.glassSurfaceSubtle,
                focusedBorderColor = ritimColors.accentPill,
                unfocusedBorderColor = ritimColors.glassBorder,
                focusedTextColor = ritimColors.onGlass,
                unfocusedTextColor = ritimColors.onGlass
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("ai_dj_chat_input")
        )

        EditorialCircleIconButton(
            icon = Icons.AutoMirrored.Rounded.Send,
            contentDescription = stringResource(id = R.string.ai_dj_chat_send),
            containerColor = ritimColors.accentPill,
            contentColor = ritimColors.onAccentPill,
            borderColor = ritimColors.accentPill,
            enabled = !isBusy && chatPrompt.isNotBlank(),
            isLoading = isBusy,
            onClick = { onSend(chatPrompt) },
            size = 48.dp,
            iconSize = 20.dp,
            modifier = Modifier.testTag("ai_dj_send_chat_button")
        )
    }

    if (messages.isNotEmpty() && !isBusy) {
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(onClick = onClear) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = ritimColors.onGlassMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(id = R.string.ai_dj_clear_chat),
                    color = ritimColors.onGlassMuted
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage) {
    val ritimColors = LocalRitimColors.current
    Row(
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (message.isUser) ritimColors.accentPill else ritimColors.glassSurfaceSubtle,
            border = if (message.isUser) null else BorderStroke(1.dp, ritimColors.glassBorder),
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) ritimColors.onAccentPill else ritimColors.onGlass,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun AiErrorBanner(
    message: String,
    onRetry: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    FrostedGlassSurface(
        shape = RoundedCornerShape(16.dp),
        containerColorOverride = colorScheme.error.copy(alpha = 0.12f),
        borderColor = colorScheme.error.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRetry,
                modifier = Modifier.testTag("ai_dj_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(id = R.string.ai_dj_retry),
                    tint = colorScheme.error
                )
            }
        }
    }
}
