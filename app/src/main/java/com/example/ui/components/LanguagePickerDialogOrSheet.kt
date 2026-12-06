package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppLanguageOption
import com.example.ui.theme.LocalRitimColors

/**
 * Compact pill selector button displaying the active country flag, native language name,
 * and dropdown chevron. Used on AuthScreen and AppearanceScreen.
 */
@Composable
fun LanguageSelectorChip(
    activeLanguage: AppLanguageOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    Surface(
        shape = CircleShape,
        color = ritimColors.glassSurfaceElevated,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = 4.dp,
                shape = CircleShape,
                ambientColor = ritimColors.accentPill.copy(alpha = 0.14f)
            )
            .clip(CircleShape)
            .border(1.dp, ritimColors.glassBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag("language_selector_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = activeLanguage.flagEmoji,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = activeLanguage.nativeName,
                style = MaterialTheme.typography.labelLarge,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(id = R.string.cd_language),
                tint = ritimColors.accentPill,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * World Language Picker Bottom Sheet supporting search across 18 global languages
 * with English-first default and instant in-app switching.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    activeLanguage: AppLanguageOption,
    onSelectLanguage: (AppLanguageOption) -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val filteredLanguages = remember(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            AppLanguageOption.entries
        } else {
            AppLanguageOption.entries.filter { lang ->
                lang.nativeName.contains(trimmed, ignoreCase = true) ||
                    lang.englishName.contains(trimmed, ignoreCase = true) ||
                    lang.code.contains(trimmed, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ritimColors.sheetSurface,
        contentColor = ritimColors.onGlass
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("language_picker_sheet")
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
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = ritimColors.onAccentPill,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.language_picker_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(id = R.string.language_picker_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                shape = CircleShape,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ritimColors.onGlassMuted
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = ritimColors.onGlassMuted
                            )
                        }
                    }
                },
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.language_search_placeholder),
                        color = ritimColors.onGlassMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ritimColors.glassSurfaceSubtle,
                    unfocusedContainerColor = ritimColors.glassSurfaceSubtle,
                    focusedBorderColor = ritimColors.accentPill,
                    unfocusedBorderColor = ritimColors.glassBorder,
                    focusedTextColor = ritimColors.onGlass,
                    unfocusedTextColor = ritimColors.onGlass,
                    cursorColor = ritimColors.accentPill
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("language_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                items(
                    items = filteredLanguages,
                    key = { it.code }
                ) { lang ->
                    val isSelected = lang == activeLanguage
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        elevated = isSelected,
                        subtle = !isSelected,
                        borderWidth = if (isSelected) 1.5.dp else 1.dp,
                        borderColor = if (isSelected) ritimColors.accentPill else ritimColors.glassBorder,
                        containerColorOverride = if (isSelected) {
                            ritimColors.accentPill.copy(alpha = 0.08f)
                        } else {
                            ritimColors.glassSurfaceSubtle
                        },
                        onClick = {
                            onSelectLanguage(lang)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_option_${lang.code}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = lang.flagEmoji,
                                fontSize = 24.sp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = lang.nativeName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ritimColors.onGlass,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (lang.isRtl) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ritimColors.accentPill.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = stringResource(id = R.string.language_rtl_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ritimColors.accentPill,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${lang.englishName} • ${lang.code.uppercase()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ritimColors.onGlassMuted,
                                    maxLines = 1
                                )
                            }

                            if (isSelected) {
                                Surface(
                                    shape = CircleShape,
                                    color = ritimColors.accentPill
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = stringResource(id = R.string.language_current_badge),
                                            tint = ritimColors.onAccentPill,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(id = R.string.language_current_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ritimColors.onAccentPill,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
