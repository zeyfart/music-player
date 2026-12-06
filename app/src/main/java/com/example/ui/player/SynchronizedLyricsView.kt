package com.example.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.lyrics.LrcParser
import com.example.data.lyrics.LyricLine
import com.example.data.lyrics.LyricsUiState
import com.example.data.model.formatDuration
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import kotlinx.coroutines.delay

@Composable
fun ActiveLyricPreviewPill(
    lyricsState: LyricsUiState,
    positionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val success = lyricsState as? LyricsUiState.Success ?: return
    val lyrics = success.lyrics
    val ritimColors = LocalRitimColors.current

    val previewText = if (lyrics.isSynced) {
        val activeIdx = remember(lyrics.syncedLines, positionMs) {
            LrcParser.findActiveLineIndex(lyrics.syncedLines, positionMs)
        }
        lyrics.syncedLines.getOrNull(activeIdx)?.text
            ?: lyrics.syncedLines.firstOrNull()?.text
            ?: return
    } else {
        lyrics.plainLines.firstOrNull() ?: return
    }

    FrostedGlassSurface(
        shape = CircleShape,
        subtle = true,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("lyrics_live_preview_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = null,
                tint = ritimColors.accentPill,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            AnimatedContent(
                targetState = previewText,
                transitionSpec = {
                    (slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(180)))
                },
                label = "active_lyric_preview",
                modifier = Modifier.weight(1f)
            ) { lineText ->
                Text(
                    text = lineText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SynchronizedLyricsStage(
    trackId: String,
    trackTitle: String,
    trackArtist: String,
    lyricsState: LyricsUiState,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    onManualSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val colorScheme = MaterialTheme.colorScheme
    var showManualSearch by remember(trackId) { mutableStateOf(false) }
    var manualQuery by remember(trackId) {
        mutableStateOf(
            listOf(
                trackArtist.takeUnless { it.contains("unknown", ignoreCase = true) || it.contains("bilinmeyen", ignoreCase = true) },
                trackTitle
            )
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(" ")
        )
    }

    val listState = rememberLazyListState()
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var userScrollOverride by remember(trackId) { mutableStateOf(false) }

    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            userScrollOverride = true
        }
    }

    LaunchedEffect(userScrollOverride, isUserDragging) {
        if (userScrollOverride && !isUserDragging) {
            delay(6000L)
            userScrollOverride = false
        }
    }

    val syncedLines = (lyricsState as? LyricsUiState.Success)?.lyrics?.syncedLines.orEmpty()
    val activeIndex = remember(syncedLines, positionMs) {
        LrcParser.findActiveLineIndex(syncedLines, positionMs)
    }

    val density = LocalDensity.current
    val centerScrollOffsetPx = remember(density) { with(density) { 108.dp.roundToPx() } }

    LaunchedEffect(activeIndex, userScrollOverride, trackId) {
        if (syncedLines.isNotEmpty() && activeIndex in syncedLines.indices && !userScrollOverride) {
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = -centerScrollOffsetPx
            )
        }
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        subtle = true,
        borderWidth = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(332.dp)
            .testTag("lyrics_container")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Lyrics Top Control Strip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 6.dp)
            ) {
                val badgeText = when (lyricsState) {
                    is LyricsUiState.Success -> if (lyricsState.lyrics.isSynced) {
                        "${stringResource(id = R.string.lyrics_synced_badge)} • ${lyricsState.lyrics.sourceLabel}"
                    } else {
                        "${stringResource(id = R.string.lyrics_plain_badge)} • ${lyricsState.lyrics.sourceLabel}"
                    }
                    else -> stringResource(id = R.string.lyrics_title)
                }

                val isSyncedSuccess = (lyricsState as? LyricsUiState.Success)?.lyrics?.isSynced == true

                Surface(
                    shape = CircleShape,
                    color = if (isSyncedSuccess) ritimColors.accentPill else ritimColors.glassSurfaceElevated
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        if (isSyncedSuccess) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSyncedSuccess) ritimColors.onAccentPill else ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (isSyncedSuccess && userScrollOverride) {
                    Surface(
                        shape = CircleShape,
                        color = ritimColors.accentPill,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { userScrollOverride = false }
                            .testTag("lyrics_sync_resume_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = stringResource(id = R.string.lyrics_synced_badge),
                                tint = ritimColors.onAccentPill,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.lyrics_synced_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = ritimColors.onAccentPill,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showManualSearch = !showManualSearch },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lyrics_manual_search_toggle")
                ) {
                    Icon(
                        imageVector = if (showManualSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = stringResource(id = R.string.lyrics_search_btn),
                        tint = if (showManualSearch) ritimColors.accentPill else ritimColors.onGlass,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lyrics_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(id = R.string.lyrics_retry),
                        tint = ritimColors.onGlass,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showManualSearch) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    OutlinedTextField(
                        value = manualQuery,
                        onValueChange = { manualQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(id = R.string.lyrics_search_placeholder),
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = CircleShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (manualQuery.isNotBlank()) {
                                    onManualSearch(manualQuery)
                                    showManualSearch = false
                                }
                            }
                        ),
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
                            .weight(1f)
                            .testTag("lyrics_manual_search_input")
                    )

                    Button(
                        onClick = {
                            if (manualQuery.isNotBlank()) {
                                onManualSearch(manualQuery)
                                showManualSearch = false
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill,
                            contentColor = ritimColors.onAccentPill
                        ),
                        modifier = Modifier.testTag("lyrics_manual_search_submit")
                    ) {
                        Text(stringResource(id = R.string.lyrics_search_btn))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (lyricsState) {
                    is LyricsUiState.Idle,
                    is LyricsUiState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = ritimColors.accentPill,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(id = R.string.lyrics_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ritimColors.onGlassMuted
                            )
                        }
                    }

                    is LyricsUiState.Success -> {
                        val lyrics = lyricsState.lyrics
                        if (lyrics.isSynced) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 24.dp,
                                    bottom = 48.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(
                                    items = lyrics.syncedLines,
                                    key = { idx, line -> "${line.timeMs}_$idx" }
                                ) { idx, line ->
                                    SynchronizedLyricRow(
                                        line = line,
                                        isActive = idx == activeIndex,
                                        isPast = activeIndex >= 0 && idx < activeIndex,
                                        onClick = {
                                            userScrollOverride = false
                                            onSeekTo(line.timeMs)
                                        },
                                        modifier = Modifier.testTag("lyric_line_$idx")
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(lyrics.plainLines) { _, plainLine ->
                                    Text(
                                        text = plainLine,
                                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                                        color = ritimColors.onGlass
                                    )
                                }
                            }
                        }
                    }

                    is LyricsUiState.Instrumental -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Instrumental",
                                style = MaterialTheme.typography.titleMedium,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    is LyricsUiState.NotFound -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = null,
                                tint = ritimColors.onGlassMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(id = R.string.lyrics_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { showManualSearch = true },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ritimColors.accentPill,
                                    contentColor = ritimColors.onAccentPill
                                ),
                                modifier = Modifier.testTag("lyrics_open_manual_search")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(id = R.string.lyrics_search_btn))
                            }
                        }
                    }

                    is LyricsUiState.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = lyricsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ritimColors.onGlassMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onRetry,
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.accentPill)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(id = R.string.lyrics_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SynchronizedLyricRow(
    line: LyricLine,
    isActive: Boolean,
    isPast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val textColor by animateColorAsState(
        targetValue = when {
            isActive -> ritimColors.onGlass
            isPast -> ritimColors.onGlassMuted
            else -> ritimColors.onGlass.copy(alpha = 0.85f)
        },
        animationSpec = tween(220),
        label = "lyric_line_color"
    )
    val rowAlpha by animateFloatAsState(
        targetValue = when {
            isActive -> 1f
            isPast -> 0.52f
            else -> 0.82f
        },
        animationSpec = tween(220),
        label = "lyric_line_alpha"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) ritimColors.glassSurfaceElevated else Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .alpha(rowAlpha)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (isActive) 10.dp else 6.dp)
        ) {
            if (isActive) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(ritimColors.accentPill)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            Text(
                text = line.text,
                style = if (isActive) {
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 25.sp
                    )
                } else {
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Normal,
                        lineHeight = 23.sp
                    )
                },
                color = textColor,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = formatDuration(line.timeMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = if (isActive) ritimColors.accentPill else ritimColors.onGlassMuted.copy(alpha = 0.72f)
            )
        }
    }
}
