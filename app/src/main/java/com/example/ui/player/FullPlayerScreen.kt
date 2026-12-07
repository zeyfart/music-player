package com.example.ui.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.lyrics.LyricsUiState
import com.example.data.model.CategoryOption
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatDuration
import com.example.player.PlaybackUiState
import com.example.player.RepeatModeOption
import com.example.player.SleepTimerMode
import com.example.player.SleepTimerUiState
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FrostedPlayCircleButton
import com.example.ui.components.GlassMeshBackdrop
import com.example.ui.components.GlowingGradientSeekBar
import com.example.ui.components.MediaArtwork
import com.example.ui.components.RealtimeAudioWaveform
import com.example.ui.screens.RadioStationArtwork
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    exoPlayer: ExoPlayer,
    playbackState: PlaybackUiState,
    lyricsState: LyricsUiState,
    sleepTimerState: SleepTimerUiState,
    waveformLevels: List<Float> = emptyList(),
    category: CategoryOption?,
    thumbnailProvider: (String) -> File?,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onToggleFavorite: (SyncedMediaItem) -> Unit,
    onShare: (SyncedMediaItem) -> Unit,
    onBackup: (SyncedMediaItem) -> Unit,
    onCategorize: (SyncedMediaItem) -> Unit,
    onAddToPlaylist: (SyncedMediaItem) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAiDj: () -> Unit,
    onRetryLyrics: () -> Unit,
    onSearchLyrics: (String) -> Unit,
    onQueueItemClick: (Int) -> Unit
) {
    BackHandler(onBack = onClose)

    val current = playbackState.currentItem ?: run {
        onClose()
        return
    }
    val ritimColors = LocalRitimColors.current
    val isLiveRadio = playbackState.isLiveRadio
    val radioStation = playbackState.activeRadioStation
    val isLocalVideo = !isLiveRadio && current.resolvedMediaType() == MediaType.VIDEO

    val streamAccent = if (isLiveRadio && radioStation != null) {
        parseHexColorSafe(radioStation.accentHex, ritimColors.accentPill)
    } else {
        ritimColors.accentPill
    }
    val hasMultipleTracks = if (isLiveRadio) {
        playbackState.radioQueue.size > 1
    } else {
        playbackState.queue.size > 1
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsView by remember { mutableStateOf(false) }
    var showFullscreenVideoDialog by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isLiveRadio) {
        if (isLiveRadio) showLyricsView = false
    }

    val speedOptions = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val effectivePosMs = if (isScrubbing) {
        (scrubFraction * durationMs).toLong()
    } else {
        playbackState.positionMs.coerceIn(0L, durationMs)
    }
    val effectiveProgress = if (isScrubbing) {
        scrubFraction
    } else {
        (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    GlassMeshBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .testTag("full_player_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // --- TOP BAR ---
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EditorialCircleIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_close),
                        containerColor = ritimColors.glassSurfaceElevated,
                        contentColor = ritimColors.onGlass,
                        onClick = onClose,
                        size = 44.dp,
                        iconSize = 26.dp,
                        modifier = Modifier.testTag("full_player_close_button")
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.player_now_playing),
                            style = MaterialTheme.typography.titleMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isLiveRadio && radioStation != null ->
                                    "${stringResource(id = R.string.player_live_radio_mode)} • ${stringResource(id = radioStation.category.labelRes)}"
                                isLocalVideo ->
                                    "${stringResource(id = R.string.player_video_mode)} • ${current.folderName.ifBlank { stringResource(id = R.string.app_name) }}"
                                else ->
                                    "${category?.name ?: stringResource(id = R.string.player_audio_mode)} • ${current.folderName.ifBlank { stringResource(id = R.string.app_name) }}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!isLiveRadio) {
                        EditorialCircleIconButton(
                            icon = if (showLyricsView) Icons.Rounded.Album else Icons.Rounded.Lyrics,
                            contentDescription = stringResource(id = R.string.cd_lyrics),
                            containerColor = if (showLyricsView) ritimColors.accentPill else ritimColors.glassSurfaceElevated,
                            contentColor = if (showLyricsView) ritimColors.onAccentPill else ritimColors.onGlass,
                            borderColor = if (showLyricsView) ritimColors.accentPill else ritimColors.glassBorder,
                            onClick = { showLyricsView = !showLyricsView },
                            size = 44.dp,
                            iconSize = 20.dp,
                            modifier = Modifier.testTag("full_player_lyrics_toggle")
                        )
                    } else {
                        Spacer(modifier = Modifier.size(44.dp))
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // --- MAIN SNOW-WHITE VINYL STUDIO CARD ---
                FrostedGlassSurface(
                    shape = RoundedCornerShape(34.dp),
                    elevated = true,
                    borderWidth = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        // --- CENTERPIECE: LYRICS OR VIDEO OR CIRCULAR VINYL COVER STAGE ---
                        if (!isLiveRadio && showLyricsView) {
                            SynchronizedLyricsStage(
                                trackId = current.id,
                                trackTitle = current.title,
                                trackArtist = current.artist,
                                lyricsState = lyricsState,
                                positionMs = effectivePosMs,
                                onSeekTo = onSeekTo,
                                onRetry = onRetryLyrics,
                                onManualSearch = onSearchLyrics
                            )
                        } else if (isLocalVideo) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.2f))
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.Black)
                                    .border(1.dp, ritimColors.glassBorder, RoundedCornerShape(22.dp))
                            ) {
                                if (!showFullscreenVideoDialog) {
                                    AndroidView(
                                        factory = { ctx ->
                                            PlayerView(ctx).apply {
                                                player = exoPlayer
                                                useController = false
                                                this.resizeMode = resizeMode
                                            }
                                        },
                                        update = { view ->
                                            if (view.player !== exoPlayer) {
                                                view.player = exoPlayer
                                            }
                                            view.resizeMode = resizeMode
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                resizeMode = if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                                                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                                } else {
                                                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                                                }
                                            }
                                            .testTag("video_resize_toggle")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AspectRatio,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) "FIT" else "FILL",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showFullscreenVideoDialog = true }
                                            .testTag("video_fullscreen_toggle")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fullscreen,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FrostedGlassSurface(
                                    shape = CircleShape,
                                    subtle = true,
                                    onClick = { onSeekBy(-10_000L) },
                                    modifier = Modifier.testTag("video_rewind_10s")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Replay10,
                                            contentDescription = "-10s",
                                            tint = ritimColors.onGlass,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            "-10s",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ritimColors.onGlass,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                FrostedGlassSurface(
                                    shape = CircleShape,
                                    subtle = true,
                                    onClick = { onSeekBy(10_000L) },
                                    modifier = Modifier.testTag("video_forward_10s")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Forward10,
                                            contentDescription = "+10s",
                                            tint = ritimColors.onGlass,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            "+10s",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ritimColors.onGlass,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        } else {
                            SwipeableCoverArtStage(
                                trackKey = current.id,
                                hasMultipleTracks = hasMultipleTracks,
                                badgeBgColor = ritimColors.playButtonBg,
                                badgeContentColor = ritimColors.onPlayButton,
                                onSwipeNext = onSwipeNext,
                                onSwipePrevious = onSwipePrevious
                            ) {
                                if (isLiveRadio && radioStation != null) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(248.dp)
                                            .shadow(
                                                elevation = 20.dp,
                                                shape = CircleShape,
                                                ambientColor = streamAccent.copy(alpha = 0.35f),
                                                spotColor = streamAccent.copy(alpha = 0.30f)
                                            )
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        streamAccent.copy(alpha = 0.14f),
                                                        ritimColors.glassSurfaceSubtle
                                                    )
                                                )
                                            )
                                            .border(3.dp, Color.White, CircleShape)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(18.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = ritimColors.accentPill
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = stringResource(
                                                            id = if (playbackState.isBuffering) {
                                                                R.string.player_connecting_badge
                                                            } else {
                                                                R.string.player_live_badge
                                                            }
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ritimColors.onAccentPill,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))

                                            RadioStationArtwork(
                                                station = radioStation,
                                                sizeDp = 104,
                                                cornerRadiusDp = 52
                                            )

                                            Spacer(modifier = Modifier.height(10.dp))

                                            Text(
                                                text = radioStation.cityOrFrequency,
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = ritimColors.onGlass,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${radioStation.bitrateKbps} kbps",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ritimColors.onGlassMuted
                                            )
                                        }
                                    }
                                } else {
                                    // Circular Vinyl Disc Showcase matching the Mint Studio mockup
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (hasMultipleTracks) {
                                            // Orbiting left & right mini vinyl discs
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .offset(x = 8.dp, y = (-26).dp)
                                                    .size(58.dp)
                                                    .clip(CircleShape)
                                                    .background(ritimColors.meshGlow1.copy(alpha = 0.55f))
                                                    .border(2.dp, Color.White, CircleShape)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .offset(x = (-8).dp, y = 26.dp)
                                                    .size(54.dp)
                                                    .clip(CircleShape)
                                                    .background(ritimColors.meshGlow2.copy(alpha = 0.55f))
                                                    .border(2.dp, Color.White, CircleShape)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
                                            }
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth(0.78f)
                                                .widthIn(max = 252.dp)
                                                .aspectRatio(1f)
                                                .shadow(
                                                    elevation = 22.dp,
                                                    shape = CircleShape,
                                                    ambientColor = ritimColors.accentPill.copy(alpha = 0.34f),
                                                    spotColor = ritimColors.accentPill.copy(alpha = 0.24f)
                                                )
                                                .clip(CircleShape)
                                                .border(4.dp, Color.White, CircleShape)
                                        ) {
                                            MediaArtwork(
                                                thumbnailFile = thumbnailProvider(current.id),
                                                mediaType = MediaType.AUDIO,
                                                cornerRadius = 150.dp,
                                                showVideoBadge = false,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            // Center vinyl ring detail
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.25f))
                                                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isLiveRadio && lyricsState is LyricsUiState.Success) {
                                Spacer(modifier = Modifier.height(14.dp))
                                ActiveLyricPreviewPill(
                                    lyricsState = lyricsState,
                                    positionMs = effectivePosMs,
                                    onClick = { showLyricsView = true }
                                )
                            }

                            if (hasMultipleTracks) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "‹ ${stringResource(id = R.string.player_swipe_hint)} ›",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ritimColors.onGlassMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // --- TRACK METADATA ROW + FAVORITE PILL ---
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = when {
                                        isLiveRadio && radioStation != null ->
                                            "${radioStation.cityOrFrequency} • ${radioStation.slogan}"
                                        else ->
                                            current.artist.ifBlank {
                                                stringResource(id = current.resolvedMediaType().labelRes)
                                            }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ritimColors.onGlassMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(46.dp)
                                    .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                                    .clip(CircleShape)
                                    .background(ritimColors.glassSurfaceSubtle)
                                    .border(1.dp, ritimColors.glassBorder, CircleShape)
                                    .clickable { onToggleFavorite(current) }
                                    .testTag("full_player_favorite_button")
                            ) {
                                Icon(
                                    imageVector = if (current.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = stringResource(id = R.string.cd_favorite),
                                    tint = if (current.favorite) ritimColors.heartActive else ritimColors.onGlassMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (!isLiveRadio) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FrostedGlassSurface(
                                    shape = CircleShape,
                                    subtle = true,
                                    onClick = { onCategorize(current) },
                                    modifier = Modifier.testTag("full_player_category_chip")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = ritimColors.accentPill,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = category?.name ?: stringResource(id = R.string.library_categories_heading),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ritimColors.onGlass,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                FrostedGlassSurface(
                                    shape = CircleShape,
                                    subtle = true,
                                    onClick = {
                                        val nextIdx = (speedOptions.indexOf(playbackState.playbackSpeed) + 1) % speedOptions.size
                                        onSpeedSelected(speedOptions[nextIdx])
                                    },
                                    modifier = Modifier.testTag("full_player_speed_chip")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = stringResource(id = R.string.player_speed),
                                            tint = ritimColors.accentPill,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "${playbackState.playbackSpeed}x",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = ritimColors.onGlass,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                FrostedGlassSurface(
                                    shape = CircleShape,
                                    subtle = true,
                                    onClick = onOpenAiDj,
                                    modifier = Modifier.testTag("full_player_ai_dj_chip")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = ritimColors.accentPill,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(id = R.string.ai_dj_title),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ritimColors.onGlass,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // --- MAIN TRANSPORT ROW ---
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (!isLiveRadio) {
                                IconButton(
                                    onClick = onToggleShuffle,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("full_player_shuffle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = stringResource(id = R.string.cd_shuffle),
                                        tint = if (playbackState.shuffleEnabled) {
                                            ritimColors.accentPill
                                        } else {
                                            ritimColors.onGlassMuted
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Headphones,
                                        contentDescription = null,
                                        tint = ritimColors.onGlassMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onSkipPrevious,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("full_player_previous")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(id = R.string.cd_previous),
                                    tint = ritimColors.onGlass,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            FrostedPlayCircleButton(
                                isPlaying = playbackState.isPlaying,
                                isBuffering = isLiveRadio && playbackState.isBuffering,
                                containerColor = ritimColors.playButtonBg,
                                iconTint = ritimColors.onPlayButton,
                                playDescription = stringResource(id = R.string.cd_play),
                                pauseDescription = stringResource(id = R.string.cd_pause),
                                onClick = onTogglePlayPause,
                                size = 70.dp,
                                iconSize = 34.dp,
                                modifier = Modifier.testTag("full_player_play_pause")
                            )

                            IconButton(
                                onClick = onSkipNext,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("full_player_next")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(id = R.string.cd_next),
                                    tint = ritimColors.onGlass,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            if (!isLiveRadio) {
                                IconButton(
                                    onClick = onCycleRepeat,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("full_player_repeat")
                                ) {
                                    Icon(
                                        imageVector = if (playbackState.repeatMode == RepeatModeOption.ONE) {
                                            Icons.Rounded.RepeatOne
                                        } else {
                                            Icons.Rounded.Repeat
                                        },
                                        contentDescription = stringResource(id = R.string.cd_repeat),
                                        tint = if (playbackState.repeatMode != RepeatModeOption.OFF) {
                                            ritimColors.accentPill
                                        } else {
                                            ritimColors.onGlassMuted
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(48.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // --- GLOWING SINE-WAVE PROGRESS SEEK BAR + TIMESTAMPS ---
                        GlowingGradientSeekBar(
                            trackKey = current.id,
                            progress = effectiveProgress,
                            isLiveRadio = isLiveRadio,
                            isPlaying = playbackState.isPlaying,
                            thumbColor = ritimColors.sliderThumb,
                            activeTrackColor = ritimColors.sliderTrackActive,
                            inactiveTrackColor = ritimColors.sliderTrackInactive,
                            onScrubPreview = { fraction ->
                                isScrubbing = true
                                scrubFraction = fraction
                            },
                            onScrubFinished = { fraction ->
                                val targetMs = (fraction * durationMs).toLong()
                                isScrubbing = false
                                onSeekTo(targetMs)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("full_player_seek_slider")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isLiveRadio) {
                                    stringResource(
                                        id = if (playbackState.isBuffering) {
                                            R.string.player_connecting_badge
                                        } else {
                                            R.string.player_live_badge
                                        }
                                    )
                                } else {
                                    formatDuration(effectivePosMs)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ritimColors.onGlassMuted
                            )
                            Text(
                                text = if (isLiveRadio && radioStation != null) {
                                    "${radioStation.bitrateKbps} kbps"
                                } else {
                                    formatDuration(playbackState.durationMs)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ritimColors.onGlassMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- BOTTOM UTILITY DOCK PILL (No Equalizer on Now Playing) ---
                val sleepLabel = when (sleepTimerState.mode) {
                    SleepTimerMode.COUNTDOWN -> formatSleepCountdown(sleepTimerState.remainingMs)
                    SleepTimerMode.END_OF_TRACK -> stringResource(id = R.string.sleep_timer_end_of_track_short)
                    SleepTimerMode.OFF -> stringResource(id = R.string.sleep_timer_short)
                }

                FrostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    borderWidth = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp)
                    ) {
                        FrostedDockAction(
                            icon = Icons.Rounded.Bedtime,
                            label = sleepLabel,
                            active = sleepTimerState.isActive,
                            testTag = "full_player_sleep_timer",
                            onClick = onOpenSleepTimer,
                            modifier = Modifier.weight(1f)
                        )

                        if (!isLiveRadio) {
                            DockDivider()
                            FrostedDockAction(
                                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                label = stringResource(id = R.string.nav_playlists),
                                active = false,
                                testTag = "full_player_add_playlist",
                                onClick = { onAddToPlaylist(current) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        DockDivider()
                        FrostedDockAction(
                            icon = Icons.Rounded.Share,
                            label = stringResource(id = R.string.action_share),
                            active = false,
                            testTag = "full_player_share",
                            onClick = { onShare(current) },
                            modifier = Modifier.weight(1f)
                        )

                        if (!isLiveRadio) {
                            DockDivider()
                            FrostedDockAction(
                                icon = if (current.backedUp) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                                label = stringResource(
                                    id = if (current.backedUp) R.string.cloud_backed_up_badge else R.string.nav_cloud
                                ),
                                active = current.backedUp,
                                testTag = "full_player_backup",
                                onClick = { onBackup(current) },
                                modifier = Modifier.weight(1f)
                            )

                            DockDivider()
                            FrostedDockAction(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                label = "${stringResource(id = R.string.player_queue)} (${playbackState.queue.size})",
                                active = false,
                                testTag = "full_player_queue",
                                onClick = { showQueueSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                androidx.compose.animation.AnimatedVisibility(
                    visible = playbackState.isPlaying && !isLocalVideo,
                    enter = androidx.compose.animation.expandVertically() + fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + fadeOut()
                ) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        subtle = true,
                        borderWidth = 1.dp,
                        borderColor = streamAccent.copy(alpha = 0.28f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        RealtimeAudioWaveform(
                            levels = waveformLevels,
                            isPlaying = playbackState.isPlaying,
                            primaryColor = streamAccent,
                            secondaryColor = ritimColors.playGradEnd,
                            inactiveColor = ritimColors.sliderTrackInactive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .height(30.dp)
                        )
                    }
                }
            }
        }
    }

    // Expanded Fullscreen Dialog for Local Video
    if (showFullscreenVideoDialog && isLocalVideo) {
        Dialog(
            onDismissRequest = { showFullscreenVideoDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("fullscreen_video_dialog")
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            this.resizeMode = resizeMode
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        view.resizeMode = resizeMode
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }

                    IconButton(
                        onClick = { showFullscreenVideoDialog = false },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = Color.White
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                ) {
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(id = R.string.cd_previous),
                            tint = Color.White
                        )
                    }

                    FrostedPlayCircleButton(
                        isPlaying = playbackState.isPlaying,
                        isBuffering = false,
                        containerColor = ritimColors.playButtonBg,
                        iconTint = ritimColors.onPlayButton,
                        playDescription = stringResource(id = R.string.cd_play),
                        pauseDescription = stringResource(id = R.string.cd_pause),
                        onClick = onTogglePlayPause,
                        size = 58.dp,
                        iconSize = 30.dp
                    )

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = stringResource(id = R.string.cd_next),
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showQueueSheet && !isLiveRadio) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = ritimColors.sheetSurface,
            contentColor = ritimColors.onGlass
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "${stringResource(id = R.string.player_queue)} (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(340.dp)
                ) {
                    itemsIndexed(playbackState.queue) { idx, queueItem ->
                        val active = idx == playbackState.currentIndex
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            containerColorOverride = if (active) {
                                ritimColors.accentPill.copy(alpha = 0.12f)
                            } else {
                                ritimColors.glassSurfaceSubtle
                            },
                            borderWidth = if (active) 1.5.dp else 1.dp,
                            borderColor = if (active) ritimColors.accentPill else ritimColors.glassBorder,
                            onClick = {
                                onQueueItemClick(idx)
                                showQueueSheet = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            ) {
                                MediaArtwork(
                                    thumbnailFile = thumbnailProvider(queueItem.id),
                                    mediaType = queueItem.resolvedMediaType(),
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 22.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = queueItem.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ritimColors.onGlass,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = queueItem.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ritimColors.onGlassMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatDuration(queueItem.durationMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (active) ritimColors.accentPill else ritimColors.onGlassMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockDivider() {
    val ritimColors = LocalRitimColors.current
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight(0.42f)
            .background(ritimColors.glassBorder)
    )
}

@Composable
private fun FrostedDockAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val tint = if (active) ritimColors.accentPill else ritimColors.onGlass

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) ritimColors.accentPill else ritimColors.onGlassMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SwipeableCoverArtStage(
    trackKey: String,
    hasMultipleTracks: Boolean,
    badgeBgColor: Color,
    badgeContentColor: Color,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 80.dp.toPx() }
    val exitDistancePx = with(density) { 210.dp.toPx() }
    val enterDistancePx = with(density) { 120.dp.toPx() }
    val maxDragPx = with(density) { 185.dp.toPx() }

    val dragOffsetX = remember { Animatable(0f) }
    var pendingEntryDirection by remember { mutableIntStateOf(0) }

    val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
    val latestOnSwipePrevious by rememberUpdatedState(onSwipePrevious)

    LaunchedEffect(trackKey) {
        if (pendingEntryDirection != 0) {
            val startX = if (pendingEntryDirection > 0) enterDistancePx else -enterDistancePx
            pendingEntryDirection = 0
            dragOffsetX.snapTo(startX)
            dragOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        } else {
            dragOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val offset = dragOffsetX.value
    val progress = (offset / swipeThresholdPx).coerceIn(-1.5f, 1.5f)
    val absProgress = abs(progress).coerceIn(0f, 1f)
    val cdSwipe = stringResource(id = R.string.cd_album_art)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = cdSwipe
            }
            .testTag("full_player_swipeable_cover")
            .pointerInput(trackKey, hasMultipleTracks) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            val currentOffset = dragOffsetX.value
                            if (currentOffset <= -swipeThresholdPx && hasMultipleTracks) {
                                pendingEntryDirection = 1
                                dragOffsetX.animateTo(-exitDistancePx, tween(130))
                                latestOnSwipeNext()
                                delay(140L)
                                if (pendingEntryDirection != 0) {
                                    pendingEntryDirection = 0
                                    dragOffsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                }
                            } else if (currentOffset >= swipeThresholdPx) {
                                if (hasMultipleTracks) {
                                    pendingEntryDirection = -1
                                    dragOffsetX.animateTo(exitDistancePx, tween(130))
                                    latestOnSwipePrevious()
                                    delay(140L)
                                    if (pendingEntryDirection != 0) {
                                        pendingEntryDirection = 0
                                        dragOffsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                    }
                                } else {
                                    dragOffsetX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                                    latestOnSwipePrevious()
                                }
                            } else {
                                dragOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            val resistance = if (!hasMultipleTracks && dragOffsetX.value + dragAmount < 0f) 0.3f else 1f
                            val next = (dragOffsetX.value + dragAmount * resistance)
                                .coerceIn(-maxDragPx, maxDragPx)
                            dragOffsetX.snapTo(next)
                        }
                    }
                )
            }
    ) {
        if (absProgress > 0.08f) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = badgeBgColor,
                    modifier = Modifier.alpha(if (offset > 0f) absProgress else 0f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = null,
                            tint = badgeContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.cd_previous),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeContentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = badgeBgColor,
                    modifier = Modifier.alpha(if (offset < 0f) absProgress else 0f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.cd_next),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeContentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = badgeContentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer {
                    translationX = offset
                    rotationZ = (progress * 7.5f).coerceIn(-11f, 11f)
                    rotationY = (progress * 18f).coerceIn(-24f, 24f)
                    cameraDistance = 14f * this.density
                    val scale = 1f - (absProgress * 0.055f)
                    scaleX = scale
                    scaleY = scale
                    alpha = (1f - absProgress * 0.16f).coerceIn(0.72f, 1f)
                }
        ) {
            content()
        }
    }
}
