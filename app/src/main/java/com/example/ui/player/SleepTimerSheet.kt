package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.player.SleepTimerMode
import com.example.player.SleepTimerUiState
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import kotlin.math.ceil
import kotlin.math.roundToInt

fun formatSleepCountdown(ms: Long): String {
    val totalSeconds = ceil(ms.coerceAtLeast(0L) / 1000.0).toLong()
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerBottomSheet(
    sleepTimerState: SleepTimerUiState,
    isLiveRadio: Boolean,
    onStartCountdown: (Int) -> Unit,
    onExtendMinutes: (Int) -> Unit,
    onStartEndOfTrack: () -> Unit,
    onToggleFadeOut: (Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customMinutes by remember { mutableIntStateOf(20) }

    val quickPresetsRow1 = remember { listOf(5, 10, 15) }
    val quickPresetsRow2 = remember { listOf(30, 45, 60) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ritimColors.sheetSurface,
        contentColor = ritimColors.onGlass
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("sleep_timer_sheet")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ritimColors.accentPill)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = ritimColors.onAccentPill
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.sleep_timer_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(id = R.string.sleep_timer_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (sleepTimerState.isActive) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    borderWidth = 1.5.dp,
                    borderColor = ritimColors.accentPill,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        if (sleepTimerState.mode == SleepTimerMode.COUNTDOWN) {
                            val progress = if (sleepTimerState.totalDurationMs > 0L) {
                                (sleepTimerState.remainingMs.toFloat() / sleepTimerState.totalDurationMs.toFloat())
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(134.dp)
                            ) {
                                val trackColor = ritimColors.sliderTrackInactive
                                val arcColor = ritimColors.accentPill
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 9.dp.toPx()
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = arcColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = formatSleepCountdown(sleepTimerState.remainingMs),
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ritimColors.onGlass,
                                        modifier = Modifier.testTag("sleep_timer_countdown_text")
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicOff,
                                    contentDescription = null,
                                    tint = ritimColors.accentPill,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(id = R.string.sleep_timer_end_of_track),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (sleepTimerState.mode == SleepTimerMode.COUNTDOWN) {
                                Button(
                                    onClick = { onExtendMinutes(5) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ritimColors.glassSurfaceSubtle,
                                        contentColor = ritimColors.onGlass
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sleep_timer_extend_5")
                                ) {
                                    Text(stringResource(id = R.string.sleep_timer_extend_5))
                                }
                                Button(
                                    onClick = { onExtendMinutes(15) },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ritimColors.glassSurfaceSubtle,
                                        contentColor = ritimColors.onGlass
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sleep_timer_extend_10")
                                ) {
                                    Text(stringResource(id = R.string.sleep_timer_extend_15))
                                }
                            }

                            OutlinedButton(
                                onClick = onCancelTimer,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, ritimColors.glassBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sleep_timer_cancel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(id = R.string.action_cancel))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(quickPresetsRow1, quickPresetsRow2).forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPresets.forEach { minutes ->
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                subtle = true,
                                onClick = {
                                    onStartCountdown(minutes)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sleep_timer_preset_$minutes")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "$minutes",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ritimColors.accentPill
                                    )
                                    Text(
                                        text = stringResource(id = R.string.sleep_timer_minutes_format, minutes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ritimColors.onGlassMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FrostedGlassSurface(
                shape = RoundedCornerShape(20.dp),
                subtle = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(id = R.string.sleep_timer_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { customMinutes = (customMinutes - 5).coerceAtLeast(1) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(ritimColors.glassSurfaceElevated)
                                    .testTag("sleep_timer_custom_minus")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "-5",
                                    tint = ritimColors.onGlass,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(id = R.string.sleep_timer_minutes_format, customMinutes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ritimColors.accentPill,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(76.dp)
                            )
                            IconButton(
                                onClick = { customMinutes = (customMinutes + 5).coerceAtMost(120) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(ritimColors.glassSurfaceElevated)
                                    .testTag("sleep_timer_custom_plus")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "+5",
                                    tint = ritimColors.onGlass,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Slider(
                        value = customMinutes.toFloat(),
                        onValueChange = { customMinutes = it.roundToInt().coerceIn(1, 120) },
                        valueRange = 1f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = ritimColors.accentPill,
                            activeTrackColor = ritimColors.accentPill,
                            inactiveTrackColor = ritimColors.sliderTrackInactive
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sleep_timer_custom_slider")
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            onStartCountdown(customMinutes)
                            onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill,
                            contentColor = ritimColors.onAccentPill
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sleep_timer_start_custom")
                    ) {
                        Text(
                            text = stringResource(id = R.string.sleep_timer_minutes_format, customMinutes),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isLiveRadio) {
                Spacer(modifier = Modifier.height(12.dp))
                val isEndOfTrackActive = sleepTimerState.mode == SleepTimerMode.END_OF_TRACK
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    containerColorOverride = if (isEndOfTrackActive) {
                        ritimColors.accentPill
                    } else {
                        ritimColors.glassSurfaceSubtle
                    },
                    borderWidth = 1.dp,
                    borderColor = if (isEndOfTrackActive) ritimColors.accentPill else ritimColors.glassBorder,
                    onClick = {
                        onStartEndOfTrack()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sleep_timer_end_of_track")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicOff,
                            contentDescription = null,
                            tint = if (isEndOfTrackActive) ritimColors.onAccentPill else ritimColors.accentPill
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(id = R.string.sleep_timer_end_of_track),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isEndOfTrackActive) ritimColors.onAccentPill else ritimColors.onGlass,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                subtle = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeDown,
                        contentDescription = null,
                        tint = ritimColors.accentPill
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(id = R.string.sleep_timer_fade_out),
                        style = MaterialTheme.typography.titleSmall,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = sleepTimerState.fadeOutEnabled,
                        onCheckedChange = onToggleFadeOut,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ritimColors.accentPill,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = ritimColors.sliderTrackInactive
                        ),
                        modifier = Modifier.testTag("sleep_timer_fade_switch")
                    )
                }
            }
        }
    }
}
