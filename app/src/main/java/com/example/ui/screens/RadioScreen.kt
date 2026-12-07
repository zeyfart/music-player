package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.RadioCategory
import com.example.data.model.RadioStation
import com.example.player.EqualizerUiState
import com.example.player.PlaybackUiState
import com.example.ui.components.AnimatedAudioVisualizer
import com.example.ui.components.EditorialCircleIconButton
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FrostedPlayCircleButton
import com.example.ui.components.StudioUnderlineTab
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe

@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    totalStationsCount: Int,
    favoriteRadioIds: Set<String>,
    searchQuery: String,
    selectedCategory: RadioCategory,
    selectedLanguageFilter: AppLanguageOption?,
    activeAppLanguage: AppLanguageOption,
    isRefreshing: Boolean,
    playbackState: PlaybackUiState,
    equalizerState: EqualizerUiState,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (RadioCategory) -> Unit,
    onLanguageFilterSelected: (AppLanguageOption?) -> Unit,
    onRefreshStations: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNextRadio: () -> Unit,
    onSkipPreviousRadio: () -> Unit,
    onToggleFavoriteRadio: (RadioStation) -> Unit,
    onShareRadio: (RadioStation) -> Unit,
    onOpenFullPlayer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    bottomPadding: Dp = 124.dp
) {
    val ritimColors = LocalRitimColors.current
    val activeStation = if (playbackState.isLiveRadio) playbackState.activeRadioStation else null
    val orderedLanguages = remember(activeAppLanguage) {
        listOf(activeAppLanguage) + AppLanguageOption.entries.filter { it != activeAppLanguage }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("radio_screen")
    ) {
        // Light Studio Header Banner
        item(key = "radio_glass_header") {
            FrostedGlassSurface(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.radio_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        val countScopeLabel = selectedLanguageFilter?.let {
                            "${it.flagEmoji} ${it.nativeName} • ${stations.size}"
                        } ?: stringResource(id = R.string.radio_stations_count, totalStationsCount)
                        Text(
                            text = countScopeLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorialCircleIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(id = R.string.action_refresh),
                            containerColor = ritimColors.glassSurfaceSubtle,
                            contentColor = ritimColors.onGlass,
                            onClick = onRefreshStations,
                            enabled = !isRefreshing,
                            isLoading = isRefreshing,
                            size = 44.dp,
                            iconSize = 20.dp,
                            modifier = Modifier.testTag("radio_refresh_button")
                        )

                        EditorialCircleIconButton(
                            icon = Icons.Rounded.Equalizer,
                            contentDescription = stringResource(id = R.string.eq_title),
                            containerColor = if (equalizerState.enabled) ritimColors.accentPill else ritimColors.glassSurfaceSubtle,
                            contentColor = if (equalizerState.enabled) ritimColors.onAccentPill else ritimColors.onGlass,
                            borderColor = if (equalizerState.enabled) ritimColors.accentPill else ritimColors.glassBorder,
                            onClick = onOpenEqualizer,
                            size = 44.dp,
                            iconSize = 20.dp,
                            modifier = Modifier.testTag("radio_eq_button")
                        )
                    }
                }
            }
        }

        // Active Live Radio Hero Card OR Background Info
        item(key = "radio_hero") {
            if (activeStation != null) {
                LiveRadioHeroCard(
                    station = activeStation,
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipPrevious = onSkipPreviousRadio,
                    onSkipNext = onSkipNextRadio,
                    onExpand = onOpenFullPlayer,
                    onOpenEqualizer = onOpenEqualizer
                )
            } else {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ritimColors.accentPill.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.player_live_radio_mode),
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(id = R.string.radio_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted
                            )
                        }
                    }
                }
            }
        }

        // Clean White Pill Search Field
        item(key = "radio_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.radio_search_placeholder),
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ritimColors.onGlassMuted
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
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
                    .testTag("radio_search_input")
            )
        }

        // World Countries / Languages Selector Pills (All 18 Languages)
        item(key = "radio_languages") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radio_languages_row")
            ) {
                item(key = "lang_all") {
                    val isAll = selectedLanguageFilter == null
                    Surface(
                        shape = CircleShape,
                        color = if (isAll) ritimColors.accentPill else ritimColors.glassSurfaceElevated,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = if (isAll) ritimColors.accentPill else ritimColors.glassBorder,
                                shape = CircleShape
                            )
                            .clickable { onLanguageFilterSelected(null) }
                            .testTag("radio_lang_all")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = if (isAll) ritimColors.onAccentPill else ritimColors.accentPill,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.radio_all_countries),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isAll) ritimColors.onAccentPill else ritimColors.onGlass,
                                fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                items(orderedLanguages, key = { it.code }) { langOption ->
                    val selected = selectedLanguageFilter == langOption
                    Surface(
                        shape = CircleShape,
                        color = if (selected) ritimColors.accentPill else ritimColors.glassSurfaceElevated,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = if (selected) ritimColors.accentPill else ritimColors.glassBorder,
                                shape = CircleShape
                            )
                            .clickable { onLanguageFilterSelected(langOption) }
                            .testTag("radio_lang_${langOption.code}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = langOption.flagEmoji,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = langOption.nativeName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) ritimColors.onAccentPill else ritimColors.onGlass,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Studio Underline Category Tabs
        item(key = "radio_categories") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(RadioCategory.entries, key = { it.name }) { category ->
                    val selected = category == selectedCategory
                    val baseLabel = stringResource(id = category.labelRes)
                    val label = if (category == RadioCategory.FAVORITES && favoriteRadioIds.isNotEmpty()) {
                        "$baseLabel (${favoriteRadioIds.size})"
                    } else {
                        baseLabel
                    }
                    StudioUnderlineTab(
                        label = label,
                        selected = selected,
                        onClick = { onCategorySelected(category) },
                        modifier = Modifier.testTag("radio_cat_${category.name.lowercase()}")
                    )
                }
            }
        }

        // Empty State or Station List
        if (stations.isEmpty()) {
            item(key = "radio_empty") {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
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
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                onSearchQueryChange("")
                                onCategorySelected(RadioCategory.ALL)
                                onLanguageFilterSelected(null)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            modifier = Modifier.testTag("radio_reset_filters")
                        ) {
                            Text(stringResource(id = R.string.radio_cat_all), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(stations, key = { it.id }) { station ->
                val isActive = activeStation?.id == station.id
                val isFavorite = station.id in favoriteRadioIds
                RadioStationCard(
                    station = station,
                    isActive = isActive,
                    isPlaying = isActive && playbackState.isPlaying,
                    isBuffering = isActive && playbackState.isBuffering,
                    isFavorite = isFavorite,
                    onClick = {
                        if (isActive) {
                            onTogglePlayPause()
                        } else {
                            onPlayStation(station)
                        }
                    },
                    onToggleFavorite = { onToggleFavoriteRadio(station) },
                    onShare = { onShareRadio(station) }
                )
            }
        }
    }
}

@Composable
private fun LiveRadioHeroCard(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onExpand: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val accent = parseHexColorSafe(station.accentHex, ritimColors.accentPill)

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        elevated = true,
        borderWidth = 1.5.dp,
        borderColor = ritimColors.accentPill,
        onClick = onExpand,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radio_now_playing_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ritimColors.glassSurfaceElevated,
                            accent.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(ritimColors.accentPill)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                id = if (isBuffering) R.string.player_connecting_badge else R.string.player_live_badge
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.accentPill,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "${station.countryFlag} ${station.cityOrFrequency} • ${station.bitrateKbps} kbps",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = ritimColors.onGlassMuted
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                RadioStationArtwork(
                    station = station,
                    sizeDp = 58
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = station.slogan,
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedAudioVisualizer(
                        isPlaying = isPlaying,
                        barColor = ritimColors.accentPill,
                        barCount = 12,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("radio_hero_prev")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(id = R.string.cd_previous),
                            tint = ritimColors.onGlass
                        )
                    }

                    FrostedPlayCircleButton(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        containerColor = ritimColors.playButtonBg,
                        iconTint = ritimColors.onPlayButton,
                        playDescription = stringResource(id = R.string.cd_play),
                        pauseDescription = stringResource(id = R.string.cd_pause),
                        onClick = onTogglePlayPause,
                        size = 46.dp,
                        iconSize = 24.dp,
                        modifier = Modifier.testTag("radio_hero_play_pause")
                    )

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("radio_hero_next")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(id = R.string.cd_next),
                            tint = ritimColors.onGlass
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenEqualizer,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = stringResource(id = R.string.eq_title),
                            tint = ritimColors.onGlassMuted
                        )
                    }
                    IconButton(
                        onClick = onExpand,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("radio_hero_expand")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = stringResource(id = R.string.player_now_playing),
                            tint = ritimColors.onGlassMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit
) {
    val ritimColors = LocalRitimColors.current

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevated = true,
        borderWidth = if (isActive) 1.5.dp else 1.dp,
        borderColor = if (isActive) ritimColors.accentPill else ritimColors.glassBorder,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("radio_station_${station.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            RadioStationArtwork(station = station, sizeDp = 52)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) {
                        Surface(
                            shape = CircleShape,
                            color = ritimColors.accentPill
                        ) {
                            Text(
                                text = if (isBuffering) "..." else stringResource(id = R.string.player_live_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = ritimColors.onAccentPill,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = station.slogan,
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ritimColors.glassSurfaceSubtle
                    ) {
                        Text(
                            text = "${station.countryFlag} ${station.languageCode.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ritimColors.accentPill.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = stringResource(id = station.category.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.accentPill,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = station.cityOrFrequency,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("radio_fav_${station.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(id = R.string.cd_favorite),
                    tint = if (isFavorite) ritimColors.heartActive else ritimColors.onGlassMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("radio_share_${station.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(id = R.string.cd_share),
                    tint = ritimColors.onGlassMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isActive) ritimColors.accentPill else ritimColors.glassSurfaceSubtle)
                    .border(
                        width = 0.8.dp,
                        color = if (isActive) ritimColors.accentPill else ritimColors.glassBorder,
                        shape = CircleShape
                    )
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = if (isActive) ritimColors.onAccentPill else ritimColors.accentPill,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            id = if (isPlaying) R.string.cd_pause else R.string.cd_play
                        ),
                        tint = if (isActive) ritimColors.onAccentPill else ritimColors.accentPill,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RadioStationArtwork(
    station: RadioStation,
    sizeDp: Int,
    cornerRadiusDp: Int = 14
) {
    val ritimColors = LocalRitimColors.current
    val accent = parseHexColorSafe(station.accentHex, ritimColors.accentPill)
    val initials = station.name
        .split(" ", "-")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "FM" }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(cornerRadiusDp.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent,
                        ritimColors.playGradEnd
                    )
                )
            )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size((sizeDp * 0.36f).dp)
            )
            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        if (!station.faviconUrl.isNullOrBlank()) {
            AsyncImage(
                model = station.faviconUrl,
                contentDescription = station.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadiusDp.dp))
            )
        }
    }
}
