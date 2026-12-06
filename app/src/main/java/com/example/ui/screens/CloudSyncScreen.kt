package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DriveFolderUpload
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BatchBackupProgress
import com.example.data.model.CloudProvider
import com.example.data.model.SyncedMediaItem
import com.example.data.model.formatFileSize
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors
import com.example.ui.theme.parseHexColorSafe

@Composable
fun CloudSyncScreen(
    isGuest: Boolean,
    isSigningInWithGoogle: Boolean,
    userEmail: String,
    userDisplayName: String,
    preferredProvider: CloudProvider,
    cloudBackupFolderLabel: String?,
    allMediaItems: List<SyncedMediaItem>,
    customPlaylistsCount: Int,
    customCategoriesCount: Int,
    backupProgress: BatchBackupProgress?,
    onConnectGoogleAccountClick: () -> Unit,
    onSelectProvider: (CloudProvider) -> Unit,
    onSelectCloudFolderClick: () -> Unit,
    onBackupAllClick: () -> Unit,
    onExportCatalogClick: () -> Unit,
    onRestoreCatalogClick: () -> Unit,
    onImportFromCloudClick: () -> Unit,
    onBackupSingleItemClick: (SyncedMediaItem) -> Unit,
    onSendItemToCloudAppClick: (SyncedMediaItem) -> Unit,
    bottomPadding: Dp = 16.dp
) {
    val ritimColors = LocalRitimColors.current
    val backedUpCount = allMediaItems.count { it.backedUp }
    val pendingLocalCount = allMediaItems.count { it.hasPlayableLocalUri() && !it.backedUp }
    val totalSizeBytes = allMediaItems.sumOf { it.fileSizeBytes }

    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("cloud_sync_screen")
    ) {
        item {
            Column {
                Text(
                    text = stringResource(id = R.string.cloud_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.cloud_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ritimColors.onGlassMuted
                )
            }
        }

        // Cross-Device Cloud Sync Status Banner
        item {
            FrostedGlassSurface(
                shape = RoundedCornerShape(28.dp),
                elevated = true,
                borderWidth = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ritimColors.accentPill)
                        ) {
                            Icon(
                                imageVector = if (isGuest) Icons.Rounded.PersonOutline else Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = ritimColors.onAccentPill,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    id = if (isGuest) R.string.auth_guest_badge else R.string.cloud_sync_active
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isGuest) {
                                    stringResource(id = R.string.cloud_guest_banner_title)
                                } else {
                                    userEmail.ifBlank { userDisplayName }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CloudMetricPill(
                            label = stringResource(id = R.string.nav_library),
                            value = "${allMediaItems.size}",
                            modifier = Modifier.weight(1f)
                        )
                        CloudMetricPill(
                            label = stringResource(id = R.string.cloud_backed_up_badge),
                            value = "$backedUpCount",
                            modifier = Modifier.weight(1f)
                        )
                        CloudMetricPill(
                            label = stringResource(id = R.string.nav_playlists),
                            value = "${customPlaylistsCount + customCategoriesCount}",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "${if (isGuest) stringResource(id = R.string.cloud_guest_banner_body) else stringResource(id = R.string.cloud_subtitle)} (${formatFileSize(totalSizeBytes)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )

                    if (isGuest) {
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
                                .testTag("cloud_connect_google_button")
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
                    }
                }
            }
        }

        // Live Batch Backup Progress Banner
        if (backupProgress != null) {
            item {
                val fraction = if (backupProgress.total > 0) {
                    backupProgress.completed.toFloat() / backupProgress.total.toFloat()
                } else {
                    0f
                }
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "${stringResource(id = R.string.action_backup)} (${backupProgress.completed} / ${backupProgress.total})",
                            style = MaterialTheme.typography.titleSmall,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        if (backupProgress.currentFileName.isNotBlank()) {
                            Text(
                                text = backupProgress.currentFileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = ritimColors.sliderThumb,
                            trackColor = ritimColors.sliderTrackInactive,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Preferred Cloud Storage Provider Selector
        item {
            Text(
                text = stringResource(id = R.string.cloud_providers_title),
                style = MaterialTheme.typography.titleMedium,
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CloudProvider.selectableProviders().chunked(2).forEach { rowProviders ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowProviders.forEach { provider ->
                            val selected = preferredProvider == provider
                            val tint = parseHexColorSafe(provider.accentHex, ritimColors.accentPill)
                            val providerName = provider.displayNameRes?.let { stringResource(id = it) } ?: provider.displayName
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(20.dp),
                                elevated = true,
                                containerColorOverride = if (selected) tint.copy(alpha = 0.08f) else ritimColors.glassSurfaceElevated,
                                borderWidth = if (selected) 1.5.dp else 1.dp,
                                borderColor = if (selected) ritimColors.accentPill else ritimColors.glassBorder,
                                onClick = { onSelectProvider(provider) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cloud_provider_${provider.name.lowercase()}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.CloudQueue,
                                            contentDescription = null,
                                            tint = if (selected) ritimColors.accentPill else tint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (selected) {
                                            Surface(
                                                shape = CircleShape,
                                                color = ritimColors.accentPill.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = stringResource(id = R.string.language_current_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ritimColors.accentPill,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = providerName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ritimColors.onGlass,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(id = provider.descriptionRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ritimColors.onGlassMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cloud File Backup & Cross-Device Restore Controls
        item {
            val activeProviderLabel = preferredProvider.displayNameRes?.let { stringResource(id = it) } ?: preferredProvider.displayName
            FrostedGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.cloud_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ritimColors.onGlass,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (cloudBackupFolderLabel != null) {
                            "$cloudBackupFolderLabel ($activeProviderLabel)"
                        } else {
                            stringResource(id = R.string.cloud_provider_other_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ritimColors.onGlassMuted
                    )

                    Button(
                        onClick = onSelectCloudFolderClick,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill,
                            contentColor = ritimColors.onAccentPill
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_cloud_folder_button")
                    ) {
                        Icon(Icons.Rounded.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.cloud_backup_folder),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onBackupAllClick,
                        enabled = backupProgress == null && pendingLocalCount > 0,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ritimColors.accentPill.copy(alpha = 0.14f),
                            contentColor = ritimColors.accentPill,
                            disabledContainerColor = ritimColors.glassSurfaceSubtle,
                            disabledContentColor = ritimColors.onGlassMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_all_button")
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (pendingLocalCount > 0) {
                                "${stringResource(id = R.string.cloud_backup_all)} ($pendingLocalCount)"
                            } else {
                                stringResource(id = R.string.cloud_backed_up_badge)
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onImportFromCloudClick,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_from_cloud_button")
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = ritimColors.accentPill, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.cloud_import_files), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onExportCatalogClick,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ritimColors.glassBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_catalog_button")
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = ritimColors.accentPill, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(id = R.string.cloud_export_catalog), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = onRestoreCatalogClick,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ritimColors.glassBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ritimColors.onGlass),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_catalog_button")
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = ritimColors.accentPill, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(id = R.string.cloud_import_catalog))
                    }
                }
            }
        }

        // Per-file Cloud Backup Status List
        if (allMediaItems.isNotEmpty()) {
            item {
                Text(
                    text = "${stringResource(id = R.string.action_backup)} (${allMediaItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold
                )
            }

            items(allMediaItems, key = { it.id }) { item ->
                val provider = item.resolvedCloudProvider()
                val providerLabel = provider.displayNameRes?.let { stringResource(id = it) } ?: provider.displayName
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (item.backedUp) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = if (item.backedUp) ritimColors.accentPill else ritimColors.onGlassMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.backedUp) {
                                    "$providerLabel • ${formatFileSize(item.fileSizeBytes)}"
                                } else {
                                    "${stringResource(id = R.string.cloud_local_only_badge)} • ${formatFileSize(item.fileSizeBytes)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.backedUp) ritimColors.accentPill else ritimColors.onGlassMuted
                            )
                        }

                        if (item.hasPlayableLocalUri()) {
                            IconButton(
                                onClick = { onSendItemToCloudAppClick(item) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = stringResource(id = R.string.action_share),
                                    tint = ritimColors.onGlassMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Button(
                                onClick = { onBackupSingleItemClick(item) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ritimColors.accentPill.copy(alpha = 0.14f),
                                    contentColor = ritimColors.accentPill
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("single_backup_btn_${item.id}")
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (item.backedUp) R.string.action_refresh else R.string.action_backup
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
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
private fun CloudMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ritimColors = LocalRitimColors.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(16.dp),
        subtle = true,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = ritimColors.onGlass,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ritimColors.onGlassMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
