package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SavedVideoInfo
import com.example.shizuku.ShizukuStatus
import com.example.shizuku.VerificationReport
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWaiting
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldReady
import java.util.Locale

@Composable
fun SectionCard(
    title: String,
    badgeText: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (badgeText != null) {
                    StatusPill(
                        text = badgeText,
                        contentColor = badgeColor,
                        containerColor = badgeContainerColor
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    contentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(contentColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VideoPreviewCard(
    savedVideo: SavedVideoInfo?,
    videoRevision: Int,
    isCopying: Boolean,
    isPreviewPlaying: Boolean,
    videoError: String?,
    onPickVideo: () -> Unit,
    onTogglePlayback: () -> Unit
) {
    val badgeText = when {
        isCopying -> stringResource(R.string.status_waiting)
        savedVideo != null -> stringResource(R.string.status_ready)
        else -> stringResource(R.string.status_waiting)
    }
    val badgeColor = if (savedVideo != null && !isCopying) EmeraldReady else AmberWaiting
    val badgeBg = if (savedVideo != null && !isCopying) EmeraldContainer else AmberContainer

    SectionCard(
        title = stringResource(R.string.section_video),
        badgeText = badgeText,
        badgeColor = badgeColor,
        badgeContainerColor = badgeBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
        ) {
            if (savedVideo != null) {
                VideoPreviewPlayer(
                    filePath = savedVideo.filePath,
                    videoRevision = videoRevision,
                    isPlayingRequested = isPreviewPlaying && !isCopying,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = "Pratinjau video wallpaper" }
                )

                // Scrim tipis di bawah agar teks metadata jelas terbaca
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                )

                // Badge Mute di kiri atas
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "MUTE · LOOP",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                // Metadata + tombol Play/Pause di bawah
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(start = 12.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = savedVideo.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildVideoMetaSummary(savedVideo),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayback,
                        modifier = Modifier.testTag("toggle_preview_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPreviewPlaying) {
                                stringResource(R.string.action_pause_preview)
                            } else {
                                stringResource(R.string.action_play_preview)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            } else {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_dex_preview_empty_1798461573125)
                } else {
                    null
                }
                AsyncImage(
                    model = R.drawable.img_dex_preview_empty_1798461573125,
                    contentDescription = stringResource(R.string.video_empty_art_cd),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.video_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.video_empty_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isCopying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_copying_video),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (videoError != null) {
            InlineAlertBanner(
                message = videoError,
                isError = true
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPickVideo,
                enabled = !isCopying,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pick_video_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (savedVideo == null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (savedVideo == null) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoFile,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (savedVideo == null) {
                        stringResource(R.string.action_pick_video)
                    } else {
                        stringResource(R.string.action_change_video)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Text(
            text = stringResource(R.string.video_muted_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ShizukuCard(
    status: ShizukuStatus,
    serviceUid: Int?,
    onRequestPermission: () -> Unit,
    onBindService: () -> Unit,
    onRefresh: () -> Unit
) {
    val badgeColor: Color
    val badgeBg: Color
    val badgeText: String
    val headline: String
    val description: String

    when (status) {
        ShizukuStatus.NOT_INSTALLED -> {
            badgeColor = CoralError
            badgeBg = CoralContainer
            badgeText = stringResource(R.string.status_error)
            headline = stringResource(R.string.shizuku_not_installed)
            description = stringResource(R.string.shizuku_not_installed_desc)
        }
        ShizukuStatus.NOT_RUNNING -> {
            badgeColor = AmberWaiting
            badgeBg = AmberContainer
            badgeText = stringResource(R.string.status_waiting)
            headline = stringResource(R.string.shizuku_not_running)
            description = stringResource(R.string.shizuku_not_running_desc)
        }
        ShizukuStatus.PERMISSION_REQUIRED -> {
            badgeColor = AmberWaiting
            badgeBg = AmberContainer
            badgeText = stringResource(R.string.status_waiting)
            headline = stringResource(R.string.shizuku_permission_required)
            description = stringResource(R.string.shizuku_permission_required_desc)
        }
        ShizukuStatus.PERMISSION_DENIED -> {
            badgeColor = CoralError
            badgeBg = CoralContainer
            badgeText = stringResource(R.string.status_error)
            headline = stringResource(R.string.shizuku_permission_denied)
            description = stringResource(R.string.shizuku_permission_required_desc)
        }
        ShizukuStatus.READY_TO_BIND -> {
            badgeColor = MaterialTheme.colorScheme.primary
            badgeBg = CyanContainer
            badgeText = stringResource(R.string.status_ready)
            headline = stringResource(R.string.shizuku_ready_to_bind)
            description = stringResource(R.string.shizuku_ready_to_bind_desc)
        }
        ShizukuStatus.BINDING -> {
            badgeColor = MaterialTheme.colorScheme.primary
            badgeBg = CyanContainer
            badgeText = stringResource(R.string.status_waiting)
            headline = stringResource(R.string.shizuku_binding)
            description = stringResource(R.string.shizuku_ready_to_bind_desc)
        }
        ShizukuStatus.CONNECTED -> {
            badgeColor = EmeraldReady
            badgeBg = EmeraldContainer
            badgeText = stringResource(R.string.status_connected)
            headline = stringResource(R.string.shizuku_connected, serviceUid ?: 2000)
            description = stringResource(R.string.shizuku_connected_desc)
        }
    }

    SectionCard(
        title = stringResource(R.string.section_shizuku),
        badgeText = badgeText,
        badgeColor = badgeColor,
        badgeContainerColor = badgeBg
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = badgeBg,
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
            ) {
                Icon(
                    imageVector = when (status) {
                        ShizukuStatus.CONNECTED -> Icons.Rounded.VerifiedUser
                        ShizukuStatus.NOT_INSTALLED, ShizukuStatus.PERMISSION_DENIED -> Icons.Rounded.ErrorOutline
                        else -> Icons.Rounded.Security
                    },
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (status) {
                ShizukuStatus.PERMISSION_REQUIRED,
                ShizukuStatus.PERMISSION_DENIED -> {
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("shizuku_action_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            text = stringResource(R.string.action_request_shizuku),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                ShizukuStatus.READY_TO_BIND -> {
                    Button(
                        onClick = onBindService,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("shizuku_action_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            text = stringResource(R.string.action_bind_service),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                ShizukuStatus.BINDING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("shizuku_action_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Menghubungkan…")
                    }
                }
                else -> Spacer(modifier = Modifier.weight(1f))
            }

            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("shizuku_refresh_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_refresh_shizuku),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun ApplyAndVerifyCard(
    hasVideo: Boolean,
    isShizukuConnected: Boolean,
    isApplying: Boolean,
    isVerifying: Boolean,
    report: VerificationReport?,
    actionError: String?,
    onApply: () -> Unit,
    onVerify: () -> Unit
) {
    var showLog by rememberSaveable { mutableStateOf(false) }

    val badgeText = when {
        report == null -> stringResource(R.string.status_dex_only)
        report.success && report.verified && report.phoneUnchanged -> "Terverifikasi"
        report.success && !report.phoneUnchanged -> "Periksa HP"
        report.success && !report.verified -> "Belum Cocok"
        else -> stringResource(R.string.status_error)
    }
    val badgeColor = when {
        report == null -> MaterialTheme.colorScheme.primary
        report.success && report.verified && report.phoneUnchanged -> EmeraldReady
        report.success -> AmberWaiting
        else -> CoralError
    }
    val badgeBg = when {
        report == null -> CyanContainer
        report.success && report.verified && report.phoneUnchanged -> EmeraldContainer
        report.success -> AmberContainer
        else -> CoralContainer
    }

    SectionCard(
        title = stringResource(R.string.section_apply),
        badgeText = badgeText,
        badgeColor = badgeColor,
        badgeContainerColor = badgeBg
    ) {
        // Peringatan keamanan layar HP
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DesktopWindows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.apply_safety_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        val canApply = hasVideo && isShizukuConnected && !isApplying && !isVerifying
        Button(
            onClick = onApply,
            enabled = canApply,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("apply_dex_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (isApplying) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.action_applying),
                    style = MaterialTheme.typography.labelLarge
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_apply_dex),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        OutlinedButton(
            onClick = onVerify,
            enabled = isShizukuConnected && !isApplying && !isVerifying,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("verify_status_button"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            if (isVerifying) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = stringResource(R.string.action_verify_status),
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (actionError != null) {
            InlineAlertBanner(
                message = "${stringResource(R.string.apply_failed_prefix)} $actionError",
                isError = true
            )
        }

        // Panel hasil verifikasi semGetWallpaperComponent
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.verification_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (report == null) {
                    Text(
                        text = stringResource(R.string.verification_idle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (report.isFromApply && report.success) {
                        val summaryMsg = if (report.verified) {
                            stringResource(R.string.apply_success_msg)
                        } else {
                            stringResource(R.string.apply_mismatch_msg)
                        }
                        InlineAlertBanner(
                            message = summaryMsg,
                            isError = false,
                            isWarning = !report.verified
                        )
                    }

                    MonoInfoRow(
                        label = stringResource(R.string.label_dex_component),
                        value = report.dexComponent ?: stringResource(R.string.none_value)
                    )
                    MonoInfoRow(
                        label = stringResource(R.string.label_phone_component),
                        value = report.phoneComponent ?: stringResource(R.string.none_value)
                    )
                    MonoInfoRow(
                        label = stringResource(R.string.label_phone_guard),
                        value = when {
                            !report.phoneCheckKnown -> stringResource(R.string.phone_unknown)
                            report.phoneUnchanged -> stringResource(R.string.phone_unchanged_ok)
                            else -> stringResource(R.string.phone_changed_warn)
                        },
                        valueColor = when {
                            !report.phoneCheckKnown -> MaterialTheme.colorScheme.onSurfaceVariant
                            report.phoneUnchanged -> EmeraldReady
                            else -> CoralError
                        }
                    )
                    if (report.methodUsed != null) {
                        MonoInfoRow(
                            label = stringResource(R.string.label_signature),
                            value = report.methodUsed
                        )
                    }
                    if (report.flagExpression != null) {
                        MonoInfoRow(
                            label = stringResource(R.string.label_flag),
                            value = report.flagExpression
                        )
                    }
                    MonoInfoRow(
                        label = stringResource(R.string.label_calling_pkg),
                        value = "com.android.shell (UID ${report.uid})"
                    )

                    if (report.diagnosticLog.isNotBlank()) {
                        TextButton(
                            onClick = { showLog = !showLog },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_log_button"),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_diagnostic_log),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(
                            visible = showLog,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = report.diagnosticLog,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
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
fun AboutDeveloperCard(
    onDeveloperClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.section_about),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .clickable(onClick = onDeveloperClick)
                .testTag("about_developer_row")
                .semantics { contentDescription = "Developer: @rngx444" },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Menggunakan placeholder res/drawable/ic_instagram sesuai permintaan
                Image(
                    painter = painterResource(id = R.drawable.ic_instagram),
                    contentDescription = stringResource(R.string.about_instagram_cd),
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.about_developer_row),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.about_open_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MonoInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = valueColor
        )
    }
}

@Composable
private fun InlineAlertBanner(
    message: String,
    isError: Boolean,
    isWarning: Boolean = false
) {
    val tint = when {
        isError -> CoralError
        isWarning -> AmberWaiting
        else -> EmeraldReady
    }
    val bg = when {
        isError -> CoralContainer
        isWarning -> AmberContainer
        else -> EmeraldContainer
    }
    val icon = when {
        isError -> Icons.Rounded.ErrorOutline
        isWarning -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.CheckCircle
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tint
            )
        }
    }
}

private fun buildVideoMetaSummary(info: SavedVideoInfo): String {
    val parts = mutableListOf<String>()
    if (info.width > 0 && info.height > 0) {
        parts.add("${info.width}×${info.height}")
    }
    if (info.durationMs > 0L) {
        val totalSec = info.durationMs / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        parts.add(String.format(Locale.US, "%d:%02d", min, sec))
    }
    val sizeMb = info.sizeBytes / (1024.0 * 1024.0)
    parts.add(String.format(Locale.US, "%.1f MB", sizeMb))
    return parts.joinToString(" · ")
}
