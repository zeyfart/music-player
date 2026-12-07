package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.player.EqualizerUiState
import com.example.ui.components.ApkLicenseSheet
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.FrostedPlayCircleButton
import com.example.ui.components.GlowingGradientSeekBar
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.LanguageSelectorChip
import com.example.ui.theme.AppFontOption
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.DynamicCoverPalette
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.RitimThemeOption
import com.example.ui.theme.toExtendedColors

@Composable
fun AppearanceScreen(
    isGuest: Boolean,
    isSigningInWithGoogle: Boolean,
    activeTheme: RitimThemeOption,
    activeFont: AppFontOption,
    activeLanguage: AppLanguageOption,
    autoScanEnabled: Boolean,
    dynamicCoverTheme: Boolean,
    dynamicPalette: DynamicCoverPalette?,
    equalizerState: EqualizerUiState,
    userDisplayName: String,
    userEmail: String,
    onSelectTheme: (RitimThemeOption) -> Unit,
    onSelectFont: (AppFontOption) -> Unit,
    onSelectLanguage: (AppLanguageOption) -> Unit,
    onToggleAutoScan: (Boolean) -> Unit,
    onToggleDynamicCoverTheme: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onConnectGoogleAccountClick: () -> Unit,
    onExitGuestModeClick: () -> Unit,
    onSignOutClick: () -> Unit,
    bottomPadding: Dp = 16.dp
) {
    val ritimColors = LocalRitimColors.current
    val themePairs = RitimThemeOption.entries.chunked(2)
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showApkLicenseSheet by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("appearance_screen")
    ) {
        item {
            Column {
                Text(
                    text = stringResource(id = R.string.appearance_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.appearance_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted
                )
            }
        }

        // World Language Selector Card (18 Languages, English Default)
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                onClick = { showLanguageSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appearance_language_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(ritimColors.accentPill.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.language_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.language_section_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LanguageSelectorChip(
                        activeLanguage = activeLanguage,
                        onClick = { showLanguageSheet = true }
                    )
                }
            }
        }

        // Material You Dynamic Album Cover Theme Toggle & Live Swatch Card
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                elevated = true,
                borderWidth = if (dynamicCoverTheme && dynamicPalette != null) 1.6.dp else 1.dp,
                borderColor = if (dynamicCoverTheme && dynamicPalette != null) ritimColors.accentPill else ritimColors.glassBorder,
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
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(ritimColors.playGradStart, ritimColors.playGradEnd)
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.dynamic_cover_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(id = R.string.dynamic_cover_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted
                            )
                        }
                        Switch(
                            checked = dynamicCoverTheme,
                            onCheckedChange = onToggleDynamicCoverTheme,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = ritimColors.accentPill,
                                uncheckedThumbColor = ritimColors.onGlassMuted,
                                uncheckedTrackColor = ritimColors.glassSurfaceSubtle
                            ),
                            modifier = Modifier.testTag("dynamic_cover_theme_switch")
                        )
                    }

                    if (dynamicCoverTheme && dynamicPalette != null && dynamicPalette.swatches.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            dynamicPalette.swatches.take(5).forEach { swatchColor ->
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, ritimColors.glassBorder, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Studio Card Preview (Crisp White Card + Circular Vinyl Disc + Glowing Wave Seek Bar)
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                borderWidth = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ritimColors.accentPill
                        ) {
                            Text(
                                text = "${stringResource(id = R.string.preview_section)} • ${stringResource(id = activeTheme.titleRes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ritimColors.onAccentPill,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        Text(
                            text = activeFont.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.onGlassMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        subtle = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(ritimColors.playGradStart, ritimColors.playGradEnd)
                                            )
                                        )
                                        .border(2.dp, Color.White, CircleShape)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = ritimColors.accentPill,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(id = R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ritimColors.onGlass,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(id = activeTheme.badgeRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ritimColors.onGlassMuted
                                    )
                                }
                                FrostedPlayCircleButton(
                                    isPlaying = true,
                                    isBuffering = false,
                                    containerColor = ritimColors.playButtonBg,
                                    iconTint = ritimColors.onPlayButton,
                                    playDescription = stringResource(id = R.string.cd_play),
                                    pauseDescription = stringResource(id = R.string.cd_pause),
                                    onClick = {},
                                    size = 42.dp,
                                    iconSize = 22.dp
                                )
                            }

                            GlowingGradientSeekBar(
                                trackKey = "appearance_preview_${activeTheme.id}",
                                progress = 0.58f,
                                isLiveRadio = false,
                                isPlaying = false,
                                thumbColor = ritimColors.sliderThumb,
                                activeTrackColor = ritimColors.sliderTrackActive,
                                inactiveTrackColor = ritimColors.sliderTrackInactive,
                                onScrubPreview = {},
                                onScrubFinished = {},
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // --- 10 LIGHT STUDIO COLOR THEMES (5x2 MINI STUDIO PHONE PREVIEWS) ---
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.themes_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = CircleShape,
                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stringResource(id = activeTheme.titleRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = ritimColors.accentPill,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                themePairs.forEach { rowOptions ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowOptions.forEach { option ->
                            ThemePreviewGridCard(
                                option = option,
                                selected = activeTheme == option,
                                onClick = { onSelectTheme(option) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowOptions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Modern Legible Typography Selector
        item {
            Text(
                text = stringResource(id = R.string.fonts_section),
                style = MaterialTheme.typography.titleMedium,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppFontOption.entries.forEach { fontOption ->
                    val selected = activeFont == fontOption
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        elevated = selected,
                        subtle = !selected,
                        containerColorOverride = if (selected) {
                            ritimColors.accentPill.copy(alpha = 0.08f)
                        } else {
                            ritimColors.glassSurfaceElevated
                        },
                        borderWidth = if (selected) 1.5.dp else 1.dp,
                        borderColor = if (selected) ritimColors.accentPill else ritimColors.glassBorder,
                        onClick = { onSelectFont(fontOption) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("font_option_${fontOption.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fontOption.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = fontOption.fontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = ritimColors.onGlass
                                )
                                Text(
                                    text = "${stringResource(id = fontOption.subtitleRes)} • Aa Bb 123",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = fontOption.fontFamily
                                    ),
                                    color = ritimColors.onGlassMuted
                                )
                            }
                            if (selected) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(ritimColors.accentPill)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(id = R.string.language_current_badge),
                                        tint = ritimColors.onAccentPill,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Equalizer & Audio Studio Card
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(ritimColors.accentPill)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Equalizer,
                                contentDescription = null,
                                tint = ritimColors.onAccentPill,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.eq_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (equalizerState.enabled) {
                                    stringResource(id = equalizerState.activePreset.titleRes)
                                } else {
                                    stringResource(id = R.string.eq_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenEqualizer,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_open_eq_button")
                        ) {
                            Text(
                                text = stringResource(id = R.string.eq_presets_label),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenSystemEqualizer,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_open_system_eq_button")
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(id = R.string.eq_system_eq),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Auto-Scan Toggle
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = ritimColors.accentPill
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.auto_scan_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.auto_scan_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }
                    Switch(
                        checked = autoScanEnabled,
                        onCheckedChange = onToggleAutoScan,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ritimColors.accentPill,
                            uncheckedThumbColor = ritimColors.onGlassMuted,
                            uncheckedTrackColor = ritimColors.glassSurfaceSubtle
                        ),
                        modifier = Modifier.testTag("auto_scan_switch")
                    )
                }
            }
        }

        // Account & Sign-Out / Guest Session Card
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isGuest) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ritimColors.accentPill.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonOutline,
                                    contentDescription = null,
                                    tint = ritimColors.accentPill,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = R.string.auth_guest_badge),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ritimColors.onGlass,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(id = R.string.cloud_guest_banner_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted
                                )
                            }
                        }

                        Button(
                            onClick = onConnectGoogleAccountClick,
                            enabled = !isSigningInWithGoogle,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ritimColors.accentPill,
                                contentColor = ritimColors.onAccentPill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("appearance_google_sign_in_button")
                        ) {
                            if (isSigningInWithGoogle) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = ritimColors.onAccentPill,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(id = R.string.auth_signing_in))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(id = R.string.auth_google_button), fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = onExitGuestModeClick,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("exit_guest_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.auth_guest_exit))
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { stringResource(id = R.string.auth_default_user) },
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.auth_sign_out))
                        }
                    }
                }
            }
        }

        // APK License, Signing Certificate & Open-Source Notice Card
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                onClick = { showApkLicenseSheet = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("appearance_apk_license_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(ritimColors.accentPill.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.apk_license_card_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(id = R.string.apk_license_card_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ritimColors.accentPill.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "MIT",
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.accentPill,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            activeLanguage = activeLanguage,
            onSelectLanguage = onSelectLanguage,
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showApkLicenseSheet) {
        ApkLicenseSheet(
            onDismiss = { showApkLicenseSheet = false }
        )
    }
}

/**
 * Miniature Light Vinyl Studio phone preview tile for each of the 10 themes.
 */
@Composable
private fun ThemePreviewGridCard(
    option: RitimThemeOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    val previewExt = option.toExtendedColors()

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevated = true,
        borderWidth = if (selected) 2.dp else 1.dp,
        borderColor = if (selected) previewExt.accentPill else ritimColors.glassBorder,
        onClick = onClick,
        modifier = modifier.testTag("theme_option_${option.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            // Miniature Light Studio Phone Card Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(previewExt.meshTop, previewExt.meshMid, previewExt.meshBottom)
                        )
                    )
                    .border(1.dp, previewExt.glassBorder, RoundedCornerShape(18.dp))
                    .padding(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Mini Underline Tab Indicator at top
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(previewExt.onGlass)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(previewExt.accentPill)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(previewExt.onGlassMuted.copy(alpha = 0.35f))
                        )
                    }

                    // Mini Circular Vinyl Album Art with Center Spindle Ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(6.dp, CircleShape, ambientColor = previewExt.accentPill)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(previewExt.playGradStart, previewExt.playGradEnd)
                                )
                            )
                            .border(2.dp, Color.White, CircleShape)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = previewExt.accentPill,
                                modifier = Modifier.size(9.dp)
                            )
                        }
                    }

                    // Mini Wave Seek Line with Accent Thumb
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.55f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(previewExt.accentPill)
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(previewExt.accentPill)
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.45f)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(previewExt.sliderTrackInactive)
                        )
                    }

                    // Mini White Control Pill + Accent Play Circle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(0.8.dp, previewExt.glassBorder, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = previewExt.heartActive,
                            modifier = Modifier.size(10.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(previewExt.playButtonBg)
                        )
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(previewExt.accentPill.copy(alpha = 0.25f))
                        )
                    }
                }

                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(id = R.string.language_current_badge),
                            tint = previewExt.accentPill,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                Text(
                    text = stringResource(id = option.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(id = option.badgeRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
