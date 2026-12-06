package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CategoryOption
import com.example.data.model.MediaType
import com.example.data.model.SyncedMediaItem
import com.example.data.model.UserPlaylist
import com.example.data.model.formatDuration
import com.example.ui.theme.CategorySwatchHexes
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "music_note" -> Icons.Rounded.MusicNote
    "graphic_eq" -> Icons.Rounded.GraphicEq
    "headphones" -> Icons.Rounded.Headphones
    "bolt" -> Icons.Rounded.Bolt
    "album" -> Icons.Rounded.Album
    "fitness" -> Icons.Rounded.FitnessCenter
    "mic" -> Icons.Rounded.Mic
    "movie" -> Icons.Rounded.Movie
    "theaters" -> Icons.Rounded.Theaters
    else -> Icons.Rounded.Folder
}

val SelectableCategoryIcons: List<Pair<String, String>> = listOf(
    "music_note" to "Music",
    "headphones" to "Audio",
    "graphic_eq" to "Beat",
    "bolt" to "Energy",
    "album" to "Vinyl",
    "fitness" to "Workout",
    "mic" to "Podcast",
    "movie" to "Video"
)

@Composable
fun MediaArtwork(
    thumbnailFile: File?,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    showVideoBadge: Boolean = true
) {
    val ritimColors = LocalRitimColors.current
    val fallbackRes = if (mediaType == MediaType.VIDEO) {
        R.drawable.img_default_video_1795076503153
    } else {
        R.drawable.img_default_album_1795076504382
    }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(ritimColors.glassSurfaceSubtle)
    ) {
        if (thumbnailFile != null && thumbnailFile.exists()) {
            AsyncImage(
                model = thumbnailFile,
                contentDescription = stringResource(
                    id = if (mediaType == MediaType.VIDEO) R.string.cd_video_thumb else R.string.cd_album_art
                ),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = fallbackRes),
                contentDescription = stringResource(
                    id = if (mediaType == MediaType.VIDEO) R.string.cd_video_thumb else R.string.cd_album_art
                ),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showVideoBadge && mediaType == MediaType.VIDEO) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun AnimatedAudioVisualizer(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 5
) {
    val transition = rememberInfiniteTransition(label = "visualizer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val spacing = size.width / (barCount * 2f)
        val barWidth = (size.width - spacing * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val factor = if (isPlaying) {
                val wave = abs(sin(phase + i * 0.85f))
                (0.22f + wave * 0.78f).coerceIn(0.18f, 1f)
            } else {
                0.22f + (i % 3) * 0.1f
            }
            val barHeight = size.height * factor
            val left = i * (barWidth + spacing)
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth.coerceAtLeast(2f), barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MediaItemRowCard(
    item: SyncedMediaItem,
    category: CategoryOption?,
    thumbnailFile: File?,
    isCurrentlyPlaying: Boolean,
    isPlayingActive: Boolean,
    onPlayClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShareClick: () -> Unit,
    onCategorizeClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onBackupClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val ritimColors = LocalRitimColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    val mediaType = item.resolvedMediaType()
    val cardShape = RoundedCornerShape(22.dp)
    val fallbackCategoryName = stringResource(id = R.string.filter_all)

    FrostedGlassSurface(
        shape = cardShape,
        elevated = isCurrentlyPlaying,
        borderWidth = if (isCurrentlyPlaying) 1.5.dp else 1.dp,
        borderColor = if (isCurrentlyPlaying) ritimColors.accentPill else ritimColors.glassBorder,
        onClick = onPlayClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("media_item_card_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(modifier = Modifier.size(54.dp)) {
                MediaArtwork(
                    thumbnailFile = thumbnailFile,
                    mediaType = mediaType,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = if (mediaType == MediaType.AUDIO) 27.dp else 14.dp
                )
                if (isCurrentlyPlaying) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(if (mediaType == MediaType.AUDIO) CircleShape else RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        AnimatedAudioVisualizer(
                            isPlaying = isPlayingActive,
                            barColor = Color.White,
                            modifier = Modifier.size(width = 22.dp, height = 16.dp),
                            barCount = 4
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = buildString {
                        append(item.artist.ifBlank { stringResource(id = mediaType.labelRes) })
                        if (item.folderName.isNotBlank()) {
                            append(" • ")
                            append(item.folderName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ritimColors.glassSurfaceSubtle,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.8.dp, ritimColors.glassBorder, CircleShape)
                            .clickable(onClick = onCategorizeClick)
                    ) {
                        Text(
                            text = category?.name ?: fallbackCategoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }

                    Text(
                        text = "${if (mediaType == MediaType.VIDEO) "VIDEO" else "MP3"} • ${formatDuration(item.durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ritimColors.onGlassMuted
                    )

                    if (item.backedUp) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = stringResource(id = R.string.cloud_backed_up_badge),
                            tint = ritimColors.accentPill,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("favorite_btn_${item.id}")
            ) {
                Icon(
                    imageVector = if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(id = R.string.cd_favorite),
                    tint = if (item.favorite) ritimColors.heartActive else ritimColors.onGlassMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            EditorialCircleIconButton(
                icon = if (isCurrentlyPlaying && isPlayingActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    id = if (isCurrentlyPlaying && isPlayingActive) R.string.cd_pause else R.string.cd_play
                ),
                containerColor = if (isCurrentlyPlaying) ritimColors.playButtonBg else ritimColors.glassSurfaceSubtle,
                contentColor = if (isCurrentlyPlaying) ritimColors.onPlayButton else ritimColors.accentPill,
                borderColor = if (isCurrentlyPlaying) ritimColors.playButtonBg else ritimColors.glassBorder,
                onClick = onPlayClick,
                size = 38.dp,
                iconSize = 20.dp
            )

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("more_btn_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(id = R.string.cd_more),
                        tint = ritimColors.onGlassMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = ritimColors.sheetSurface
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.action_change_category),
                                color = ritimColors.onGlass
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Category,
                                contentDescription = null,
                                tint = ritimColors.accentPill
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onCategorizeClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.action_add_to_playlist),
                                color = ritimColors.onGlass
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = ritimColors.accentPill
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylistClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.action_backup),
                                color = ritimColors.onGlass
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = ritimColors.onGlassMuted
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onBackupClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(id = R.string.action_share),
                                color = ritimColors.onGlass
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = null,
                                tint = ritimColors.onGlassMuted
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onShareClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.action_delete), color = colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryPickerSheet(
    item: SyncedMediaItem,
    categories: List<CategoryOption>,
    onSelectCategory: (String) -> Unit,
    onCreateNewCategoryClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = stringResource(id = R.string.category_picker_title),
                style = MaterialTheme.typography.titleLarge,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlassMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                categories.forEach { cat ->
                    val selected = cat.id == item.categoryId
                    val tint = parseHexColorSafe(cat.colorHex, ritimColors.accentPill)
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        containerColorOverride = if (selected) tint else ritimColors.glassSurfaceSubtle,
                        borderWidth = if (selected) 1.5.dp else 1.dp,
                        borderColor = if (selected) tint else ritimColors.glassBorder,
                        onClick = {
                            onSelectCategory(cat.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("pick_category_${cat.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = categoryIcon(cat.iconKey),
                                contentDescription = null,
                                tint = if (selected) Color.White else tint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else ritimColors.onGlass,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (selected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            TextButton(
                onClick = {
                    onDismiss()
                    onCreateNewCategoryClick()
                },
                modifier = Modifier.testTag("sheet_create_category_button")
            ) {
                Text(
                    "+ ${stringResource(id = R.string.action_add_category)}",
                    color = ritimColors.accentPill,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    item: SyncedMediaItem,
    playlists: List<UserPlaylist>,
    onAddToPlaylist: (UserPlaylist) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val ritimColors = LocalRitimColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = stringResource(id = R.string.playlists_add_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall,
                color = ritimColors.onGlassMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = stringResource(id = R.string.playlists_add_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ritimColors.onGlassMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { playlist ->
                        val accent = parseHexColorSafe(playlist.accentHex, ritimColors.accentPill)
                        val alreadyInside = playlist.trackIds.contains(item.id)
                        FrostedGlassSurface(
                            shape = MaterialTheme.shapes.medium,
                            subtle = true,
                            onClick = {
                                onAddToPlaylist(playlist)
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_to_playlist_${playlist.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ritimColors.onGlass,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(
                                            id = R.string.playlists_tracks_count,
                                            playlist.trackIds.size
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ritimColors.onGlassMuted
                                    )
                                }
                                if (alreadyInside) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ritimColors.accentPill
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(
                onClick = {
                    onDismiss()
                    onCreatePlaylistClick()
                },
                modifier = Modifier.testTag("sheet_new_playlist_button")
            ) {
                Text(
                    "+ ${stringResource(id = R.string.playlists_new)}",
                    color = ritimColors.accentPill,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CreateCategoryDialog(
    onCreate: (name: String, iconKey: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(SelectableCategoryIcons.first().first) }
    var selectedHex by remember { mutableStateOf(CategorySwatchHexes.first()) }
    val ritimColors = LocalRitimColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ritimColors.sheetSurface,
        titleContentColor = ritimColors.onGlass,
        textContentColor = ritimColors.onGlass,
        title = { Text(stringResource(id = R.string.category_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text(stringResource(id = R.string.category_dialog_name)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ritimColors.accentPill,
                        unfocusedBorderColor = ritimColors.glassBorder,
                        focusedTextColor = ritimColors.onGlass,
                        unfocusedTextColor = ritimColors.onGlass
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_category_name_input")
                )

                Text(
                    text = stringResource(id = R.string.category_color_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = ritimColors.onGlassMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategorySwatchHexes.take(6).forEach { hex ->
                        val swatchColor = parseHexColorSafe(hex)
                        val isSelected = selectedHex == hex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.dp,
                                    color = ritimColors.onGlass,
                                    shape = CircleShape
                                )
                                .clickable { selectedHex = hex }
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectableCategoryIcons.take(5).forEach { (key, _) ->
                        val active = selectedIcon == key
                        val swatchColor = parseHexColorSafe(selectedHex)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) swatchColor else ritimColors.glassSurfaceSubtle
                                )
                                .border(1.dp, ritimColors.glassBorder, RoundedCornerShape(10.dp))
                                .clickable { selectedIcon = key }
                        ) {
                            Icon(
                                imageVector = categoryIcon(key),
                                contentDescription = null,
                                tint = if (active) Color.White else ritimColors.onGlassMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.trim().isNotBlank()) {
                        onCreate(name.trim(), selectedIcon, selectedHex)
                        onDismiss()
                    }
                },
                enabled = name.trim().isNotBlank(),
                modifier = Modifier.testTag("confirm_create_category_button")
            ) {
                Text(
                    stringResource(id = R.string.action_save),
                    color = ritimColors.accentPill,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_cancel), color = ritimColors.onGlassMuted)
            }
        }
    )
}

@Composable
fun CreatePlaylistDialog(
    onCreate: (name: String, description: String, accentHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedHex by remember { mutableStateOf(CategorySwatchHexes.first()) }
    val ritimColors = LocalRitimColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ritimColors.sheetSurface,
        titleContentColor = ritimColors.onGlass,
        textContentColor = ritimColors.onGlass,
        title = { Text(stringResource(id = R.string.playlists_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(stringResource(id = R.string.playlists_dialog_name)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ritimColors.accentPill,
                        unfocusedBorderColor = ritimColors.glassBorder,
                        focusedTextColor = ritimColors.onGlass,
                        unfocusedTextColor = ritimColors.onGlass
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 200) description = it },
                    label = { Text(stringResource(id = R.string.playlists_dialog_desc)) },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ritimColors.accentPill,
                        unfocusedBorderColor = ritimColors.glassBorder,
                        focusedTextColor = ritimColors.onGlass,
                        unfocusedTextColor = ritimColors.onGlass
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategorySwatchHexes.take(6).forEach { hex ->
                        val swatchColor = parseHexColorSafe(hex)
                        val isSelected = selectedHex == hex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.dp,
                                    color = ritimColors.onGlass,
                                    shape = CircleShape
                                )
                                .clickable { selectedHex = hex }
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.trim().isNotBlank()) {
                        onCreate(name.trim(), description.trim(), selectedHex)
                        onDismiss()
                    }
                },
                enabled = name.trim().isNotBlank(),
                modifier = Modifier.testTag("confirm_create_playlist_button")
            ) {
                Text(
                    stringResource(id = R.string.action_create),
                    color = ritimColors.accentPill,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.action_cancel), color = ritimColors.onGlassMuted)
            }
        }
    )
}
