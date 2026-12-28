package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.shizuku.ShizukuStatus
import com.example.ui.components.AboutDeveloperCard
import com.example.ui.components.ApplyAndVerifyCard
import com.example.ui.components.ShizukuCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VideoPreviewCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWaiting
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldReady

@Composable
fun DexWallpaperScreen(
    viewModel: DexWallpaperViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val instagramUrl = stringResource(R.string.instagram_url)
    val noAppToast = stringResource(R.string.toast_no_app_for_link)

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val secondaryGlow = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.04f),
                        radius = size.width * 0.9f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.04f),
                    radius = size.width * 0.9f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.1f, size.height * 0.45f),
                        radius = size.width * 0.8f
                    ),
                    center = Offset(size.width * 0.1f, size.height * 0.45f),
                    radius = size.width * 0.8f
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            HeaderSection(externalDisplayCount = uiState.externalDisplayCount)

            // 1. Video Wallpaper Card
            VideoPreviewCard(
                savedVideo = uiState.savedVideo,
                videoRevision = uiState.videoRevision,
                isCopying = uiState.isCopyingVideo,
                isPreviewPlaying = uiState.isPreviewPlaying,
                videoError = uiState.videoError,
                onPickVideo = {
                    documentPickerLauncher.launch(arrayOf("video/*"))
                },
                onTogglePlayback = { viewModel.togglePreviewPlayback() }
            )

            // 2. Shizuku & UserService Card
            ShizukuCard(
                status = uiState.shizukuStatus,
                serviceUid = uiState.shizukuUid,
                onRequestPermission = { viewModel.requestShizukuPermission() },
                onBindService = { viewModel.bindShizukuService() },
                onRefresh = { viewModel.refreshShizuku() }
            )

            // 3. Apply & Verify Card
            ApplyAndVerifyCard(
                hasVideo = uiState.savedVideo != null,
                isShizukuConnected = uiState.shizukuStatus == ShizukuStatus.CONNECTED,
                isApplying = uiState.isApplying,
                isVerifying = uiState.isVerifying,
                report = uiState.verificationReport,
                actionError = uiState.actionError,
                onApply = { viewModel.applyToDex() },
                onVerify = { viewModel.verifyCurrentStatus() }
            )

            // 4. Tentang (Developer Instagram Row)
            AboutDeveloperCard(
                onDeveloperClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(instagramUrl))
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, noAppToast, Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(context, noAppToast, Toast.LENGTH_SHORT).show()
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeaderSection(externalDisplayCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = Icons.Rounded.DesktopWindows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(11.dp)
                        .size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val hasExternal = externalDisplayCount > 0
        StatusPill(
            text = if (hasExternal) {
                stringResource(R.string.display_external_detected, externalDisplayCount)
            } else {
                stringResource(R.string.display_external_none)
            },
            contentColor = if (hasExternal) EmeraldReady else AmberWaiting,
            containerColor = if (hasExternal) EmeraldContainer else AmberContainer
        )
    }
}
