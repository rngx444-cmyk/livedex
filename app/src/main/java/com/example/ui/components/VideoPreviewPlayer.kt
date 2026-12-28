package com.example.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.io.FileInputStream

/**
 * Pratinjau video berulang tanpa suara berbasis TextureView + MediaPlayer.
 * Otomatis menyesuaikan skala center-crop dan menjeda saat layar/aplikasi tidak terlihat.
 */
@Composable
fun VideoPreviewPlayer(
    filePath: String,
    videoRevision: Int,
    isPlayingRequested: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableStateOf(0) }
    var videoHeight by remember { mutableStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }

    val shouldPlay = isPlayingRequested && isLifecycleResumed

    fun applyCenterCrop(tv: TextureView, vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0 || tv.width <= 0 || tv.height <= 0) return
        val viewRatio = tv.width.toFloat() / tv.height.toFloat()
        val videoRatio = vw.toFloat() / vh.toFloat()
        var scaleX = 1f
        var scaleY = 1f
        if (videoRatio > viewRatio) {
            scaleX = videoRatio / viewRatio
        } else {
            scaleY = viewRatio / videoRatio
        }
        val matrix = Matrix()
        matrix.setScale(scaleX, scaleY, tv.width / 2f, tv.height / 2f)
        tv.setTransform(matrix)
    }

    fun releasePlayer() {
        val mp = mediaPlayer
        mediaPlayer = null
        isPrepared = false
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                mp.setSurface(null)
                mp.reset()
                mp.release()
            } catch (_: Exception) {
            }
        }
    }

    fun preparePlayer(surface: Surface) {
        releasePlayer()
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) return

        try {
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setSurface(surface)
            FileInputStream(file).use { fis ->
                mp.setDataSource(fis.fd)
            }
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                textureViewRef?.let { tv -> applyCenterCrop(tv, w, h) }
            }
            mp.setOnPreparedListener { prepared ->
                if (prepared !== mediaPlayer) return@setOnPreparedListener
                isPrepared = true
                videoWidth = prepared.videoWidth
                videoHeight = prepared.videoHeight
                textureViewRef?.let { tv -> applyCenterCrop(tv, prepared.videoWidth, prepared.videoHeight) }
                if (isPlayingRequested && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    try {
                        prepared.start()
                    } catch (_: IllegalStateException) {
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                releasePlayer()
                true
            }
            mp.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releasePlayer()
            activeSurface?.release()
            activeSurface = null
        }
    }

    // Muat ulang video saat file diganti
    LaunchedEffect(filePath, videoRevision, activeSurface) {
        val surface = activeSurface
        if (surface != null && surface.isValid) {
            preparePlayer(surface)
        }
    }

    // Sinkronisasi play/pause berdasarkan tombol pengguna dan siklus hidup layar
    LaunchedEffect(shouldPlay, isPrepared, mediaPlayer) {
        val mp = mediaPlayer ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        try {
            if (shouldPlay && !mp.isPlaying) {
                mp.start()
            } else if (!shouldPlay && mp.isPlaying) {
                mp.pause()
            }
        } catch (_: IllegalStateException) {
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                isOpaque = true
                textureViewRef = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        activeSurface?.release()
                        activeSurface = Surface(surfaceTexture)
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        applyCenterCrop(this@apply, videoWidth, videoHeight)
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        releasePlayer()
                        activeSurface?.release()
                        activeSurface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        },
        update = { tv ->
            textureViewRef = tv
            applyCenterCrop(tv, videoWidth, videoHeight)
        }
    )
}
