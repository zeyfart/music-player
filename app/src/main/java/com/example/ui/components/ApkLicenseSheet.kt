package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ApkLicenseInspector
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalRitimColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkLicenseSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ritimColors = LocalRitimColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val info = remember(context) { ApkLicenseInspector.inspect(context) }
    val copiedMsg = stringResource(id = R.string.apk_license_copied)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ritimColors.sheetSurface,
        contentColor = ritimColors.onGlass
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("apk_license_sheet")
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ritimColors.accentPill)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = ritimColors.onAccentPill,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.apk_license_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = ritimColors.onGlass,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            if (info.isSigned) {
                                Surface(
                                    shape = CircleShape,
                                    color = ritimColors.accentPill.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.apk_license_signed_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ritimColors.accentPill,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = ritimColors.glassSurfaceSubtle
                            ) {
                                Text(
                                    text = stringResource(
                                        id = if (info.isDebugBuild) {
                                            R.string.apk_license_debug_badge
                                        } else {
                                            R.string.apk_license_release_badge
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ritimColors.onGlassMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Certificate & Build Fingerprint Card
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    subtle = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        LicenseInfoRow(
                            label = stringResource(id = R.string.apk_license_pkg_label),
                            value = info.applicationId,
                            mono = true
                        )
                        LicenseInfoRow(
                            label = stringResource(id = R.string.apk_license_version_label),
                            value = "${info.versionName} (${info.versionCode}) • ${info.buildType}",
                            mono = true
                        )
                        LicenseInfoRow(
                            label = stringResource(id = R.string.apk_license_installer_label),
                            value = if (info.isGooglePlayInstall) {
                                stringResource(id = R.string.apk_license_play_value)
                            } else {
                                info.installerPackage ?: stringResource(id = R.string.apk_license_sideload_value)
                            },
                            mono = false
                        )
                        if (info.certificateSubject.isNotBlank()) {
                            LicenseInfoRow(
                                label = stringResource(id = R.string.apk_license_issuer_label),
                                value = info.certificateSubject,
                                mono = true
                            )
                        }
                        if (info.sha256Fingerprint.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(id = R.string.apk_license_sha256_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ritimColors.onGlassMuted,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = info.sha256Fingerprint,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = ritimColors.onGlass,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ritimColors.glassSurfaceElevated)
                                        .border(1.dp, ritimColors.glassBorder, RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("APK SHA-256", info.sha256Fingerprint)
                                    )
                                    Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ritimColors.accentPill,
                                    contentColor = ritimColors.onAccentPill
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("copy_sha256_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.apk_license_copy_sha),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Software License (MIT) Card
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    subtle = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gavel,
                                contentDescription = null,
                                tint = ritimColors.accentPill,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.apk_license_eula_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = stringResource(id = R.string.apk_license_eula_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ritimColors.onGlassMuted
                        )
                    }
                }
            }

            // Open-Source Attributions
            item {
                Text(
                    text = stringResource(id = R.string.apk_license_oss_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = ritimColors.onGlass,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            items(ApkLicenseInspector.openSourceLibraries, key = { it.name }) { lib ->
                FrostedGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    subtle = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lib.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = ritimColors.onGlass,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = lib.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = ritimColors.onGlassMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = ritimColors.accentPill.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = lib.license,
                                style = MaterialTheme.typography.labelSmall,
                                color = ritimColors.accentPill,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseInfoRow(
    label: String,
    value: String,
    mono: Boolean
) {
    val ritimColors = LocalRitimColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ritimColors.onGlassMuted,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = ritimColors.onGlass,
            fontWeight = FontWeight.Medium
        )
    }
}
