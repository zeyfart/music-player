package com.example.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.player.EqualizerPreset
import com.example.player.EqualizerUiState
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerBottomSheet(
    eqState: EqualizerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    onBassBoostChange: (Float) -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeDraggingBand by remember { mutableStateOf<Int?>(null) }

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
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = ritimColors.onAccentPill
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.eq_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (eqState.enabled) {
                                ritimColors.accentPill.copy(alpha = 0.14f)
                            } else {
                                ritimColors.glassSurfaceSubtle
                            }
                        ) {
                            Text(
                                text = stringResource(
                                    id = if (eqState.enabled && eqState.hardwareAttached) {
                                        R.string.eq_dsp_active
                                    } else if (eqState.enabled) {
                                        R.string.eq_dsp_ready
                                    } else {
                                        R.string.eq_dsp_bypass
                                    }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (eqState.enabled) ritimColors.accentPill else ritimColors.onGlassMuted,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(id = R.string.eq_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )
                }
                Switch(
                    checked = eqState.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ritimColors.accentPill,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = ritimColors.sliderTrackInactive
                    ),
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive 5-Band Graphic Curve Canvas
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                subtle = true,
                borderWidth = 1.dp,
                borderColor = if (eqState.enabled) ritimColors.accentPill.copy(alpha = 0.55f) else ritimColors.glassBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    EqualizerCurveCanvas(
                        levels = eqState.bands.map { if (eqState.enabled) it.normalizedLevel else 0f },
                        enabled = eqState.enabled,
                        highlightedBandIndex = activeDraggingBand,
                        boostColor = ritimColors.accentPill,
                        cutColor = ritimColors.onGlassMuted,
                        gridColor = ritimColors.glassBorder,
                        onHighlightBand = { activeDraggingBand = it },
                        onBandLevelChange = onBandLevelChange,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 40.dp, end = 18.dp, top = 16.dp, bottom = 16.dp)
                    )

                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(start = 10.dp, top = 12.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = "+12",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ritimColors.onGlassMuted
                        )
                        Text(
                            text = "0dB",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ritimColors.accentPill,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "-12",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ritimColors.onGlassMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.eq_presets_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = ritimColors.onGlassMuted
                )
                TextButton(
                    onClick = { onSelectPreset(EqualizerPreset.FLAT) },
                    colors = ButtonDefaults.textButtonColors(contentColor = ritimColors.accentPill),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_reset_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(id = R.string.eq_preset_flat))
                }
            }

            // Quick Preset Chips (Flat, Pop, Jazz, Rock, Deep Bass, Vocal, Acoustic, Electronic)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }) { preset ->
                    val active = eqState.activePreset == preset
                    Surface(
                        shape = CircleShape,
                        color = if (active) ritimColors.accentPill else ritimColors.glassSurfaceSubtle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = if (active) ritimColors.accentPill else ritimColors.glassBorder,
                                shape = CircleShape
                            )
                            .clickable { onSelectPreset(preset) }
                            .testTag("eq_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = presetIcon(preset),
                                contentDescription = null,
                                tint = if (active) ritimColors.onAccentPill else ritimColors.accentPill,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(id = preset.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) ritimColors.onAccentPill else ritimColors.onGlass,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 5-Band Vertical Graphic Faders
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                subtle = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.eq_enabled_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = CircleShape,
                            color = ritimColors.accentPill
                        ) {
                            Text(
                                text = stringResource(id = eqState.activePreset.titleRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = ritimColors.onAccentPill,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val bandRoles = listOf(
                        stringResource(id = R.string.eq_band_sub),
                        stringResource(id = R.string.eq_band_bass),
                        stringResource(id = R.string.eq_band_mid),
                        stringResource(id = R.string.eq_band_vocal),
                        stringResource(id = R.string.eq_band_treble)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(234.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(top = 28.dp, bottom = 40.dp, end = 6.dp)
                                .width(34.dp)
                        ) {
                            listOf("+12", "+6", "0", "-6", "-12").forEach { mark ->
                                Text(
                                    text = mark,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (mark == "0") ritimColors.accentPill else ritimColors.onGlassMuted,
                                    fontWeight = if (mark == "0") FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        eqState.bands.forEachIndexed { idx, band ->
                            val roleLabel = bandRoles.getOrElse(idx) { "Band" }
                            CustomVerticalEqSlider(
                                bandIndex = band.index,
                                frequencyLabel = band.labelHz,
                                roleLabel = roleLabel,
                                value = band.normalizedLevel,
                                enabled = eqState.enabled,
                                isDragging = activeDraggingBand == band.index,
                                onDragStateChange = { dragging ->
                                    activeDraggingBand = if (dragging) {
                                        band.index
                                    } else if (activeDraggingBand == band.index) {
                                        null
                                    } else {
                                        activeDraggingBand
                                    }
                                },
                                onValueChange = { newVal ->
                                    onBandLevelChange(band.index, newVal)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Dedicated Bass Boost Fader
            val bassBoostTitle = stringResource(id = R.string.eq_bass_boost)
            FrostedGlassSurface(
                shape = RoundedCornerShape(20.dp),
                subtle = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = bassBoostTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = ritimColors.accentPill
                        ) {
                            Text(
                                text = "${(eqState.bassBoostStrength * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ritimColors.onAccentPill,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CustomHorizontalFader(
                        value = eqState.bassBoostStrength,
                        enabled = eqState.enabled,
                        labelPrefix = bassBoostTitle,
                        accentColor = ritimColors.accentPill,
                        trackColor = ritimColors.sliderTrackInactive,
                        thumbSurfaceColor = Color.White,
                        onValueChange = onBassBoostChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("eq_bass_boost_slider")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onOpenSystemEqualizer,
                shape = CircleShape,
                border = BorderStroke(1.dp, ritimColors.glassBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("open_system_eq_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(id = R.string.eq_system_eq))
            }
        }
    }
}

private fun presetIcon(preset: EqualizerPreset): ImageVector = when (preset) {
    EqualizerPreset.FLAT -> Icons.Rounded.Tune
    EqualizerPreset.POP -> Icons.Rounded.MusicNote
    EqualizerPreset.JAZZ -> Icons.Rounded.Piano
    EqualizerPreset.ROCK -> Icons.Rounded.Bolt
    EqualizerPreset.BASS_BOOST -> Icons.Rounded.Speaker
    EqualizerPreset.VOCAL -> Icons.Rounded.Mic
    EqualizerPreset.ACOUSTIC -> Icons.Rounded.Album
    EqualizerPreset.ELECTRONIC -> Icons.Rounded.GraphicEq
    EqualizerPreset.CUSTOM -> Icons.Rounded.LibraryMusic
}

@Composable
private fun CustomVerticalEqSlider(
    bandIndex: Int,
    frequencyLabel: String,
    roleLabel: String,
    value: Float,
    enabled: Boolean,
    isDragging: Boolean,
    onDragStateChange: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val clampedValue = value.coerceIn(-1f, 1f)
    val dbEstimate = (clampedValue * 12f).roundToInt()
    val dbText = if (dbEstimate > 0) "+$dbEstimate" else "$dbEstimate"

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnDragStateChange by rememberUpdatedState(onDragStateChange)

    val activeAccent by animateColorAsState(
        targetValue = when {
            !enabled -> ritimColors.onGlassMuted.copy(alpha = 0.4f)
            clampedValue >= -0.02f -> ritimColors.accentPill
            else -> ritimColors.onGlassMuted
        },
        label = "eq_band_accent"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isDragging && enabled) {
                activeAccent.copy(alpha = 0.16f)
            } else {
                Color.Transparent
            }
        ) {
            Text(
                text = "${dbText}dB",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = if (!enabled) {
                    ritimColors.onGlassMuted.copy(alpha = 0.5f)
                } else if (isDragging || abs(dbEstimate) >= 1) {
                    activeAccent
                } else {
                    ritimColors.onGlassMuted
                },
                fontWeight = if (isDragging) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        val trackBg = ritimColors.sliderTrackInactive
        val tickColor = ritimColors.glassBorder
        val thumbBody = if (enabled) Color.White else ritimColors.glassSurfaceSubtle
        val thumbGrip = if (enabled) activeAccent else ritimColors.onGlassMuted

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .semantics {
                    contentDescription = "$frequencyLabel $roleLabel $dbText dB"
                }
                .testTag("eq_band_slider_$bandIndex")
                .pointerInput(enabled, bandIndex) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        latestOnDragStateChange(true)

                        fun mapYToNormalized(y: Float): Float {
                            val padPx = 14.dp.toPx()
                            val usableHeight = (size.height - padPx * 2f).coerceAtLeast(1f)
                            val fractionFromTop = ((y - padPx) / usableHeight).coerceIn(0f, 1f)
                            val raw = 1f - (fractionFromTop * 2f)
                            return if (abs(raw) < 0.04f) 0f else raw.coerceIn(-1f, 1f)
                        }

                        latestOnValueChange(mapYToNormalized(down.position.y))

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()
                                latestOnValueChange(mapYToNormalized(change.position.y))
                            }
                        } finally {
                            latestOnDragStateChange(false)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val padY = 14.dp.toPx()
                val usableHeight = (size.height - padY * 2f).coerceAtLeast(1f)
                val centerY = padY + usableHeight / 2f
                val trackWidth = 8.dp.toPx()
                val thumbY = centerY - (clampedValue * (usableHeight / 2f))

                val tickFractions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
                tickFractions.forEach { f ->
                    val ty = padY + usableHeight * f
                    val isZero = f == 0.5f
                    val halfTick = if (isZero) 13.dp.toPx() else 9.dp.toPx()
                    drawLine(
                        color = if (isZero) activeAccent.copy(alpha = 0.7f) else tickColor,
                        start = Offset(centerX - halfTick, ty),
                        end = Offset(centerX + halfTick, ty),
                        strokeWidth = if (isZero) 2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }

                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(centerX - trackWidth / 2f, padY),
                    size = Size(trackWidth, usableHeight),
                    cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                )

                if (enabled && abs(clampedValue) > 0.01f) {
                    val fillTop = minOf(centerY, thumbY)
                    val fillBottom = maxOf(centerY, thumbY)
                    val fillHeight = (fillBottom - fillTop).coerceAtLeast(2f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                activeAccent,
                                activeAccent.copy(alpha = 0.65f)
                            ),
                            startY = fillTop,
                            endY = fillBottom
                        ),
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                    )
                }

                if (enabled && (isDragging || abs(clampedValue) > 0.05f)) {
                    drawCircle(
                        color = activeAccent.copy(alpha = if (isDragging) 0.28f else 0.14f),
                        radius = if (isDragging) 19.dp.toPx() else 14.dp.toPx(),
                        center = Offset(centerX, thumbY)
                    )
                }

                val capWidth = if (isDragging) 30.dp.toPx() else 26.dp.toPx()
                val capHeight = if (isDragging) 18.dp.toPx() else 16.dp.toPx()
                val capLeft = centerX - capWidth / 2f
                val capTop = thumbY - capHeight / 2f

                drawRoundRect(
                    color = thumbBody,
                    topLeft = Offset(capLeft, capTop),
                    size = Size(capWidth, capHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = activeAccent.copy(alpha = if (enabled) 0.9f else 0.35f),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(capWidth, capHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = if (isDragging) 2.2.dp.toPx() else 1.5.dp.toPx())
                )

                drawLine(
                    color = thumbGrip,
                    start = Offset(centerX - capWidth * 0.28f, thumbY),
                    end = Offset(centerX + capWidth * 0.28f, thumbY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = ritimColors.onGlass,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = roleLabel,
            style = MaterialTheme.typography.labelSmall,
            color = ritimColors.onGlassMuted,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun CustomHorizontalFader(
    value: Float,
    enabled: Boolean,
    labelPrefix: String,
    accentColor: Color,
    trackColor: Color,
    thumbSurfaceColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    Box(
        modifier = modifier
            .semantics {
                contentDescription = "$labelPrefix ${(clamped * 100).roundToInt()}%"
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true

                    fun mapXToValue(x: Float): Float {
                        val padX = 14.dp.toPx()
                        val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
                        return ((x - padX) / usableWidth).coerceIn(0f, 1f)
                    }

                    latestOnValueChange(mapXToValue(down.position.x))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            latestOnValueChange(mapXToValue(change.position.x))
                        }
                    } finally {
                        isDragging = false
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padX = 14.dp.toPx()
            val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val trackHeight = 8.dp.toPx()
            val thumbX = padX + usableWidth * clamped
            val effectiveAccent = if (enabled) accentColor else trackColor

            val tickCount = 10
            for (i in 0..tickCount) {
                val tx = padX + (usableWidth * i / tickCount)
                val lit = enabled && (i.toFloat() / tickCount) <= clamped + 0.01f
                drawLine(
                    color = if (lit) effectiveAccent.copy(alpha = 0.78f) else trackColor,
                    start = Offset(tx, centerY + 9.dp.toPx()),
                    end = Offset(tx, centerY + 13.dp.toPx()),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }

            drawRoundRect(
                color = trackColor.copy(alpha = if (enabled) 0.9f else 0.45f),
                topLeft = Offset(padX, centerY - trackHeight / 2f),
                size = Size(usableWidth, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )

            val fillWidth = (thumbX - padX).coerceAtLeast(0f)
            if (enabled && fillWidth > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            effectiveAccent.copy(alpha = 0.75f),
                            effectiveAccent
                        ),
                        startX = padX,
                        endX = thumbX
                    ),
                    topLeft = Offset(padX, centerY - trackHeight / 2f),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
                )
            }

            if (enabled && (isDragging || clamped > 0.02f)) {
                drawCircle(
                    color = effectiveAccent.copy(alpha = if (isDragging) 0.30f else 0.14f),
                    radius = if (isDragging) 18.dp.toPx() else 13.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            val capW = if (isDragging) 18.dp.toPx() else 16.dp.toPx()
            val capH = if (isDragging) 26.dp.toPx() else 22.dp.toPx()
            val capLeft = thumbX - capW / 2f
            val capTop = centerY - capH / 2f

            drawRoundRect(
                color = thumbSurfaceColor,
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = effectiveAccent,
                topLeft = Offset(capLeft, capTop),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = if (isDragging) 2.2.dp.toPx() else 1.6.dp.toPx())
            )
            drawLine(
                color = effectiveAccent,
                start = Offset(thumbX, centerY - capH * 0.25f),
                end = Offset(thumbX, centerY + capH * 0.25f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun EqualizerCurveCanvas(
    levels: List<Float>,
    enabled: Boolean,
    highlightedBandIndex: Int?,
    boostColor: Color,
    cutColor: Color,
    gridColor: Color,
    onHighlightBand: (Int?) -> Unit,
    onBandLevelChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestCount by rememberUpdatedState(levels.size)
    val latestOnHighlight by rememberUpdatedState(onHighlightBand)
    val latestOnBandChange by rememberUpdatedState(onBandLevelChange)

    Canvas(
        modifier = modifier.pointerInput(enabled) {
            if (!enabled || latestCount < 2) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()

                fun updateAt(pos: Offset, lockedBand: Int? = null): Int {
                    val count = latestCount.coerceAtLeast(2)
                    val bandIdx = lockedBand ?: ((pos.x / size.width.coerceAtLeast(1)) * (count - 1))
                        .roundToInt()
                        .coerceIn(0, count - 1)
                    val midY = size.height / 2f
                    val usableHalf = (size.height * 0.38f).coerceAtLeast(1f)
                    val raw = ((midY - pos.y) / usableHalf).coerceIn(-1f, 1f)
                    val snapped = if (abs(raw) < 0.04f) 0f else raw
                    latestOnHighlight(bandIdx)
                    latestOnBandChange(bandIdx, snapped)
                    return bandIdx
                }

                val targetBand = updateAt(down.position)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        updateAt(change.position, lockedBand = targetBand)
                    }
                } finally {
                    latestOnHighlight(null)
                }
            }
        }
    ) {
        val midY = size.height / 2f
        val dashedEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        drawLine(
            color = gridColor.copy(alpha = 0.6f),
            start = Offset(0f, size.height * 0.12f),
            end = Offset(size.width, size.height * 0.12f),
            strokeWidth = 1.2f,
            pathEffect = dashedEffect
        )
        drawLine(
            color = gridColor.copy(alpha = 0.6f),
            start = Offset(0f, size.height * 0.88f),
            end = Offset(size.width, size.height * 0.88f),
            strokeWidth = 1.2f,
            pathEffect = dashedEffect
        )

        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.8f
        )

        if (levels.size < 2) return@Canvas
        val stepX = size.width / (levels.size - 1).coerceAtLeast(1)
        val points = levels.mapIndexed { idx, lvl ->
            Offset(
                x = idx * stepX,
                y = midY - (lvl.coerceIn(-1f, 1f) * (size.height * 0.38f))
            )
        }

        points.forEachIndexed { idx, pt ->
            val isHighlighted = highlightedBandIndex == idx
            drawLine(
                color = if (isHighlighted) boostColor.copy(alpha = 0.55f) else gridColor.copy(alpha = 0.45f),
                start = Offset(pt.x, 0f),
                end = Offset(pt.x, size.height),
                strokeWidth = if (isHighlighted) 2.2f else 1f
            )
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, midY)
            lineTo(points.first().x, midY)
            close()
        }

        val effectiveStroke = if (enabled) boostColor else cutColor
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    effectiveStroke.copy(alpha = 0.28f),
                    effectiveStroke.copy(alpha = 0.06f),
                    cutColor.copy(alpha = 0.12f)
                )
            )
        )

        drawPath(
            path = curvePath,
            color = effectiveStroke.copy(alpha = 0.22f),
            style = Stroke(width = 11f, cap = StrokeCap.Round)
        )

        drawPath(
            path = curvePath,
            color = effectiveStroke,
            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
        )

        points.forEachIndexed { idx, pt ->
            val isHighlighted = highlightedBandIndex == idx
            val nodeColor = if (!enabled) cutColor else if (levels[idx] >= -0.02f) boostColor else cutColor
            if (isHighlighted) {
                drawCircle(
                    color = nodeColor.copy(alpha = 0.30f),
                    radius = 16f,
                    center = pt
                )
            }
            drawCircle(color = nodeColor, radius = if (isHighlighted) 9f else 6.5f, center = pt)
            drawCircle(color = Color.White, radius = 2.6f, center = pt)
        }
    }
}
