package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CategoryOption
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-bleed crisp pastel-mist studio backdrop inspired by the Mint Studio UI:
 * soft tinted canvas gradient + luminous pastel aura + subtle decorative vinyl disc rings.
 */
@Composable
fun GlassMeshBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val ritimColors = LocalRitimColors.current
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    ritimColors.meshTop,
                    ritimColors.meshMid,
                    ritimColors.meshBottom
                )
            )
        )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Soft top-left pastel aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ritimColors.meshGlow1.copy(alpha = 0.58f),
                        ritimColors.meshGlow1.copy(alpha = 0f)
                    ),
                    center = Offset(w * 0.12f, h * 0.10f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.12f, h * 0.10f),
                radius = w * 0.85f
            )

            // Soft bottom-right pastel aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ritimColors.meshGlow2.copy(alpha = 0.42f),
                        ritimColors.meshGlow2.copy(alpha = 0f)
                    ),
                    center = Offset(w * 0.90f, h * 0.78f),
                    radius = w * 0.88f
                ),
                center = Offset(w * 0.90f, h * 0.78f),
                radius = w * 0.88f
            )

            // Decorative subtle white studio vinyl ring silhouettes (top-right & bottom-left)
            val topRightCenter = Offset(w * 0.92f, h * 0.18f)
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = w * 0.16f,
                center = topRightCenter,
                style = Stroke(width = 18.dp.toPx())
            )
            drawCircle(
                color = ritimColors.meshGlow1.copy(alpha = 0.25f),
                radius = w * 0.05f,
                center = topRightCenter
            )

            val bottomLeftCenter = Offset(w * 0.06f, h * 0.86f)
            drawCircle(
                color = Color.White.copy(alpha = 0.48f),
                radius = w * 0.19f,
                center = bottomLeftCenter,
                style = Stroke(width = 22.dp.toPx())
            )
        }
        content()
    }
}

/**
 * Crisp snow-white elevated studio card with clean hairline border and soft ambient depth.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    subtle: Boolean = false,
    borderWidth: Dp = 1.dp,
    borderColor: Color? = null,
    containerColorOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val baseFill = containerColorOverride ?: when {
        elevated -> ritimColors.glassSurfaceElevated
        subtle -> ritimColors.glassSurfaceSubtle
        else -> ritimColors.glassSurface
    }
    val resolvedBorder = borderColor ?: ritimColors.glassBorder
    val elevationDp = when {
        elevated -> 10.dp
        subtle -> 0.dp
        else -> 4.dp
    }

    Box(
        modifier = modifier
            .then(
                if (elevationDp > 0.dp) {
                    Modifier.shadow(
                        elevation = elevationDp,
                        shape = shape,
                        ambientColor = ritimColors.accentPill.copy(alpha = 0.12f),
                        spotColor = Color.Black.copy(alpha = 0.07f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(baseFill)
            .border(width = borderWidth, color = resolvedBorder, shape = shape)
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
        content = content
    )
}

/**
 * Clean light studio banner container.
 */
@Composable
fun FluidWaveHeroBackdrop(
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier,
    bottomWaveCutColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val ritimColors = LocalRitimColors.current
    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = ritimColors.accentPill.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.06f)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        ritimColors.glassSurfaceElevated,
                        startColor.copy(alpha = 0.14f),
                        endColor.copy(alpha = 0.10f)
                    )
                )
            )
            .border(1.dp, ritimColors.glassBorder, RoundedCornerShape(28.dp)),
        content = content
    )
}

/**
 * Circular studio icon button with crisp subtle elevation & hairline border.
 */
@Composable
fun EditorialCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
    borderColor: Color? = LocalRitimColors.current.glassBorder,
    isLoading: Boolean = false
) {
    val baseModifier = modifier
        .minimumInteractiveComponentSize()
        .size(size)
        .shadow(
            elevation = 4.dp,
            shape = CircleShape,
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.06f)
        )
        .clip(CircleShape)
        .background(containerColor)
        .let { m ->
            if (borderColor != null) m.border(1.dp, borderColor, CircleShape) else m
        }
        .clickable(enabled = enabled && !isLoading, onClick = onClick)

    Box(
        contentAlignment = Alignment.Center,
        modifier = baseModifier
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = contentColor,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Crisp underline navigation tab matching the reference mockup ("Moods | Tracks | Albums | All").
 */
@Composable
fun StudioUnderlineTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val textColor by animateColorAsState(
        targetValue = if (selected) ritimColors.onGlass else ritimColors.onGlassMuted,
        animationSpec = tween(200),
        label = "underline_tab_text"
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) ritimColors.accentPill else Color.Transparent,
        animationSpec = tween(200),
        label = "underline_tab_bar"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = textColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 14.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(indicatorColor)
        )
    }
}

/**
 * Vinyl Folder Pill matching the mockup's colorful rounded pills ("50 Remix / 250 Favorites")
 * with a dark mini vinyl disc peeking from the top-right corner.
 */
@Composable
fun VinylFolderPill(
    count: Int,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false
) {
    val ritimColors = LocalRitimColors.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .width(96.dp)
            .height(66.dp)
            .shadow(
                elevation = if (selected) 8.dp else 4.dp,
                shape = shape,
                ambientColor = accentColor.copy(alpha = 0.25f),
                spotColor = accentColor.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.85f)
                    )
                )
            )
            .then(
                if (selected) Modifier.border(2.dp, ritimColors.onGlass, shape) else Modifier
            )
            .clickable(onClick = onClick)
    ) {
        // Peeking vinyl disc on top-right edge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 8.dp, y = (-8).dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(0xFF171D23))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f))
            )
        }

        Column(
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Segmented pill bar (active tab = vivid accent pill with crisp white label).
 */
@Composable
fun FrostedSegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) ritimColors.accentPill else Color.Transparent,
        animationSpec = tween(220),
        label = "seg_tab_bg"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ritimColors.onAccentPill else ritimColors.onGlassMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pill tab helper.
 */
@Composable
fun EditorialPillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    FrostedGlassSurface(
        shape = CircleShape,
        containerColorOverride = if (selected) ritimColors.accentPill else ritimColors.glassSurfaceElevated,
        borderColor = if (selected) ritimColors.accentPill else ritimColors.glassBorder,
        onClick = onClick,
        modifier = modifier.height(40.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 18.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ritimColors.onAccentPill else ritimColors.onGlass,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Signature Glowing Sine-Wave Progress Seek Bar inspired by the Mint Studio mockup.
 * Renders a smooth undulating wave with a glowing active accent path, pastel inactive tail,
 * and luminous thumb dot.
 */
@Composable
fun GlowingGradientSeekBar(
    trackKey: String,
    progress: Float,
    isLiveRadio: Boolean,
    isPlaying: Boolean,
    thumbColor: Color,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    onScrubPreview: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnScrubPreview by rememberUpdatedState(onScrubPreview)
    val latestOnScrubFinished by rememberUpdatedState(onScrubFinished)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }

    val effectiveProgress = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val thumbRadiusTarget = if (isDragging) 8.dp else 6.dp
    val thumbRadius by animateDpAsState(targetValue = thumbRadiusTarget, label = "thumb_radius")

    val liveTransition = rememberInfiniteTransition(label = "live_glow_bar")
    val liveShift by liveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_glow_shift"
    )

    val cdText = stringResource(
        id = if (isLiveRadio) R.string.player_live_radio_mode else R.string.player_now_playing
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .onSizeChanged { size ->
                widthPx = size.width.toFloat().coerceAtLeast(1f)
            }
            .semantics {
                contentDescription = cdText
            }
            .then(
                if (!isLiveRadio) {
                    Modifier
                        .pointerInput(trackKey) {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / widthPx).coerceIn(0f, 1f)
                                latestOnScrubPreview(fraction)
                                latestOnScrubFinished(fraction)
                            }
                        }
                        .pointerInput(trackKey) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    isDragging = true
                                    dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                                    latestOnScrubPreview(dragFraction)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                                    latestOnScrubPreview(dragFraction)
                                },
                                onDragEnd = {
                                    isDragging = false
                                    latestOnScrubFinished(dragFraction)
                                },
                                onDragCancel = {
                                    isDragging = false
                                    latestOnScrubFinished(dragFraction)
                                }
                            )
                        }
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val totalWidth = size.width
            val centerY = size.height / 2f
            val amplitude = (size.height * 0.24f).coerceAtMost(9.dp.toPx())
            val cycles = 4.5f
            val wavePhase = if (isLiveRadio && isPlaying) liveShift * (2f * PI.toFloat()) else 0f
            val steps = 84

            fun waveY(x: Float): Float {
                val ratio = (x / totalWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
                return centerY + sin(ratio * cycles * 2f * PI.toFloat() + wavePhase) * amplitude
            }

            // Full subtle inactive sine wave
            val inactivePath = Path().apply {
                for (i in 0..steps) {
                    val x = totalWidth * (i.toFloat() / steps)
                    val y = waveY(x)
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawPath(
                path = inactivePath,
                color = inactiveTrackColor,
                style = Stroke(
                    width = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            if (isLiveRadio) {
                val pulseStart = (totalWidth * 0.55f) * if (isPlaying) liveShift else 0.25f
                val pulseEnd = (pulseStart + totalWidth * 0.35f).coerceAtMost(totalWidth)
                val livePath = Path().apply {
                    val pulseSteps = 32
                    for (i in 0..pulseSteps) {
                        val x = pulseStart + (pulseEnd - pulseStart) * (i.toFloat() / pulseSteps)
                        val y = waveY(x)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = livePath,
                    color = activeTrackColor.copy(alpha = 0.25f),
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = livePath,
                    brush = Brush.horizontalGradient(listOf(activeTrackColor, thumbColor)),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            } else {
                val activeW = (totalWidth * effectiveProgress).coerceIn(0f, totalWidth)
                if (activeW > 1f) {
                    val activeSteps = ((steps * effectiveProgress).toInt()).coerceAtLeast(2)
                    val activePath = Path().apply {
                        for (i in 0..activeSteps) {
                            val x = activeW * (i.toFloat() / activeSteps)
                            val y = waveY(x)
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    // Soft mint/accent glow under the active wave
                    drawPath(
                        path = activePath,
                        color = activeTrackColor.copy(alpha = 0.22f),
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = activePath,
                        brush = Brush.horizontalGradient(listOf(activeTrackColor, thumbColor)),
                        style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Luminous dot thumb riding on the wave curve
                val thumbX = activeW.coerceIn(thumbRadius.toPx(), totalWidth - thumbRadius.toPx())
                val thumbY = waveY(thumbX)
                drawCircle(
                    color = thumbColor.copy(alpha = 0.26f),
                    radius = (thumbRadius + 4.5.dp).toPx(),
                    center = Offset(thumbX, thumbY)
                )
                drawCircle(
                    color = thumbColor,
                    radius = thumbRadius.toPx(),
                    center = Offset(thumbX, thumbY)
                )
                drawCircle(
                    color = Color.White,
                    radius = (thumbRadius * 0.36f).toPx(),
                    center = Offset(thumbX, thumbY)
                )
            }
        }
    }
}

/**
 * Legacy seek bar wrapper delegating to the glowing studio wave seek bar.
 */
@Composable
fun AcousticWaveformSeekBar(
    trackKey: String,
    progress: Float,
    isLiveRadio: Boolean,
    isPlaying: Boolean,
    activeColor: Color,
    playedHighlightColor: Color,
    inactiveColor: Color,
    onScrubPreview: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    barCount: Int = 36
) {
    GlowingGradientSeekBar(
        trackKey = trackKey,
        progress = progress,
        isLiveRadio = isLiveRadio,
        isPlaying = isPlaying,
        thumbColor = playedHighlightColor,
        activeTrackColor = activeColor,
        inactiveTrackColor = inactiveColor,
        onScrubPreview = onScrubPreview,
        onScrubFinished = onScrubFinished,
        modifier = modifier
    )
}

/**
 * Vivid circular Play/Pause studio button with soft colored glow halo.
 */
@Composable
fun FrostedPlayCircleButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    containerColor: Color,
    iconTint: Color,
    playDescription: String,
    pauseDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    iconSize: Dp = 32.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(14.dp, CircleShape, ambientColor = containerColor, spotColor = containerColor)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            .clickable(onClick = onClick)
    ) {
        if (isBuffering) {
            CircularProgressIndicator(
                strokeWidth = 2.5.dp,
                color = iconTint,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) pauseDescription else playDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun GradientPlayCircleButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    gradStart: Color,
    gradEnd: Color,
    iconTint: Color,
    trackColor: Color,
    playDescription: String,
    pauseDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    FrostedPlayCircleButton(
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        containerColor = gradStart,
        iconTint = Color.White,
        playDescription = playDescription,
        pauseDescription = pauseDescription,
        onClick = onClick,
        modifier = modifier,
        size = size
    )
}

data class CategoryBubbleData(
    val category: CategoryOption,
    val trackCount: Int
)

/**
 * Clean circular category orb with crisp dark-ink readability on light studio surfaces.
 */
@Composable
fun FrostedCategoryBubbleItem(
    data: CategoryBubbleData,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val tint = parseHexColorSafe(data.category.colorHex, ritimColors.accentPill)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(74.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("sound_bubble_${data.category.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = if (selected) 8.dp else 3.dp,
                    shape = CircleShape,
                    ambientColor = tint.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.06f)
                )
                .clip(CircleShape)
                .background(
                    if (selected) {
                        Brush.linearGradient(listOf(ritimColors.accentPill, tint))
                    } else {
                        Brush.linearGradient(
                            listOf(
                                ritimColors.glassSurfaceElevated,
                                tint.copy(alpha = 0.14f)
                            )
                        )
                    }
                )
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) ritimColors.accentPill else ritimColors.glassBorder,
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = categoryIcon(data.category.iconKey),
                contentDescription = data.category.name,
                tint = if (selected) ritimColors.onAccentPill else tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = data.category.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ritimColors.onGlass else ritimColors.onGlassMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${data.trackCount}",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ritimColors.accentPill else ritimColors.onGlassMuted.copy(alpha = 0.78f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun CategorySoundBubbleShowcase(
    topCategories: List<CategoryBubbleData>,
    selectedCategoryId: String?,
    onCategoryClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (topCategories.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_sound_bubble_showcase")
    ) {
        topCategories.forEach { bubble ->
            FrostedCategoryBubbleItem(
                data = bubble,
                selected = selectedCategoryId == bubble.category.id,
                onClick = { onCategoryClick(bubble.category.id) }
            )
        }
    }
}

/**
 * Real-time symmetrical PCM waveform visualizer rendered at the bottom of the screen
 * whenever audio or live radio is playing.
 */
@Composable
fun RealtimeAudioWaveform(
    levels: List<Float>,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    val barCount = levels.size.coerceAtLeast(16)
    val contentDesc = stringResource(id = R.string.player_waveform_cd)

    Canvas(
        modifier = modifier
            .semantics { contentDescription = contentDesc }
            .testTag("realtime_audio_waveform")
    ) {
        val totalWidth = size.width
        val totalHeight = size.height
        val centerY = totalHeight / 2f

        drawLine(
            color = inactiveColor.copy(alpha = 0.45f),
            start = Offset(0f, centerY),
            end = Offset(totalWidth, centerY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.56f).coerceIn(2.dp.toPx(), 6.dp.toPx())
        val maxHalfHeight = (totalHeight * 0.46f).coerceAtLeast(2f)

        val topEnvelope = Path()
        for (i in 0 until barCount) {
            val raw = levels.getOrElse(i) { 0.06f }.coerceIn(0.05f, 1f)
            val amplitude = if (isPlaying) raw else 0.07f
            val barHeight = (amplitude * maxHalfHeight * 2f).coerceAtLeast(3.dp.toPx())
            val centerX = slotWidth * i + slotWidth / 2f
            val left = centerX - barWidth / 2f
            val top = centerY - barHeight / 2f

            val t = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val barColor = if (isPlaying) {
                androidx.compose.ui.graphics.lerp(primaryColor, secondaryColor, t)
                    .copy(alpha = (0.48f + amplitude * 0.52f).coerceIn(0.45f, 1f))
            } else {
                inactiveColor.copy(alpha = 0.55f)
            }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )

            val crestY = centerY - (barHeight / 2f)
            if (i == 0) {
                topEnvelope.moveTo(centerX, crestY)
            } else {
                val prevX = slotWidth * (i - 1) + slotWidth / 2f
                val prevRaw = if (isPlaying) levels.getOrElse(i - 1) { 0.06f }.coerceIn(0.05f, 1f) else 0.07f
                val prevBarH = (prevRaw * maxHalfHeight * 2f).coerceAtLeast(3.dp.toPx())
                val prevY = centerY - (prevBarH / 2f)
                val midX = (prevX + centerX) / 2f
                topEnvelope.cubicTo(midX, prevY, midX, crestY, centerX, crestY)
            }
        }

        if (isPlaying) {
            drawPath(
                path = topEnvelope,
                brush = Brush.horizontalGradient(listOf(primaryColor.copy(alpha = 0.55f), secondaryColor.copy(alpha = 0.55f))),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

