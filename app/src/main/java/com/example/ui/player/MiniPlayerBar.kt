package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerMode
import com.example.player.SleepTimerUiState
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.MediaArtwork
import com.example.ui.components.RealtimeAudioWaveform
import com.example.ui.screens.RadioStationArtwork
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import java.io.File

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    sleepTimerState: SleepTimerUiState = SleepTimerUiState(),
    waveformLevels: List<Float> = emptyList(),
    thumbnailFile: File?,
    onExpandClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val current = playbackState.currentItem ?: return
    val ritimColors = LocalRitimColors.current
    val isLiveRadio = playbackState.isLiveRadio
    val activeRadio = playbackState.activeRadioStation

    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        containerColorOverride = ritimColors.sheetSurface,
        borderWidth = 1.dp,
        borderColor = ritimColors.glassBorder,
        onClick = onExpandClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(26.dp),
                ambientColor = ritimColors.accentPill.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.10f)
            )
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (isLiveRadio && activeRadio != null) {
                    RadioStationArtwork(
                        station = activeRadio,
                        sizeDp = 46,
                        cornerRadiusDp = 23
                    )
                } else {
                    // Circular vinyl cover disc matching the Mint Studio mini-player
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ritimColors.glassBorder, CircleShape)
                    ) {
                        MediaArtwork(
                            thumbnailFile = thumbnailFile,
                            mediaType = current.resolvedMediaType(),
                            modifier = Modifier.size(46.dp),
                            cornerRadius = 23.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isLiveRadio) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = ritimColors.accentPill
                            ) {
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
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = current.artist.ifBlank {
                                stringResource(id = current.resolvedMediaType().labelRes)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (sleepTimerState.isActive) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(id = R.string.sleep_timer_title),
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = when (sleepTimerState.mode) {
                                    SleepTimerMode.COUNTDOWN -> formatSleepCountdown(sleepTimerState.remainingMs)
                                    SleepTimerMode.END_OF_TRACK -> stringResource(id = R.string.sleep_timer_end_of_track_short)
                                    SleepTimerMode.OFF -> ""
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ritimColors.accentPill,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(6.dp, CircleShape, ambientColor = ritimColors.playButtonBg, spotColor = ritimColors.playButtonBg)
                        .clip(CircleShape)
                        .background(ritimColors.playButtonBg)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_pause")
                ) {
                    if (isLiveRadio && playbackState.isBuffering) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = ritimColors.onPlayButton,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                id = if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play
                            ),
                            tint = ritimColors.onPlayButton,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(id = R.string.cd_next),
                        tint = ritimColors.onGlass
                    )
                }
            }

            AnimatedVisibility(
                visible = playbackState.isPlaying,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                RealtimeAudioWaveform(
                    levels = waveformLevels,
                    isPlaying = playbackState.isPlaying,
                    primaryColor = ritimColors.playGradStart,
                    secondaryColor = ritimColors.playGradEnd,
                    inactiveColor = ritimColors.sliderTrackInactive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 8.dp)
                        .height(26.dp)
                )
            }

            if (isLiveRadio && playbackState.isBuffering) {
                LinearProgressIndicator(
                    color = ritimColors.sliderThumb,
                    trackColor = ritimColors.sliderTrackInactive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            } else {
                LinearProgressIndicator(
                    progress = { if (isLiveRadio) 1f else progress },
                    color = ritimColors.sliderThumb,
                    trackColor = ritimColors.sliderTrackInactive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }
        }
    }
}
