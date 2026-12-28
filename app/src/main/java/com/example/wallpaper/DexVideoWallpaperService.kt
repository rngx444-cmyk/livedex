package com.example.wallpaper

import android.content.Context
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Display
import android.view.SurfaceHolder
import android.view.WindowManager
import com.example.data.DexWallpaperEvents
import com.example.data.VideoStorage
import java.io.FileInputStream

/**
 * Live Wallpaper Service yang memutar video berulang tanpa suara dengan MediaPlayer.
 * Hanya aktif pada display eksternal (displayId != 0, seperti Samsung DeX) dan mode preview.
 * Otomatis pause saat tidak terlihat.
 */
class DexVideoWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DexVideoEngine()

    inner class DexVideoEngine : Engine() {

        private val mainHandler = Handler(Looper.getMainLooper())
        private val videoStorage by lazy { VideoStorage(applicationContext) }

        private var mediaPlayer: MediaPlayer? = null
        private var isPrepared = false
        private var isEngineVisible = false
        private var isSurfaceAvailable = false
        private var isDestroyed = false

        private val videoUpdatedListener: () -> Unit = {
            mainHandler.post {
                if (!isDestroyed && isSurfaceAvailable && shouldRenderVideo()) {
                    Log.d(TAG, "Video diperbarui, memuat ulang MediaPlayer di displayId=${currentDisplayId()}")
                    prepareOrReloadPlayer()
                }
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            DexWallpaperEvents.register(videoUpdatedListener)
            Log.d(TAG, "Engine dibuat: displayId=${currentDisplayId()}, isPreview=$isPreview")
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            isSurfaceAvailable = true
            if (shouldRenderVideo()) {
                prepareOrReloadPlayer()
            } else {
                drawIdleBackground(holder)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (!shouldRenderVideo()) {
                releasePlayer()
                drawIdleBackground(holder)
            } else if (mediaPlayer == null && isSurfaceAvailable) {
                prepareOrReloadPlayer()
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isEngineVisible = visible
            if (!shouldRenderVideo()) {
                releasePlayer()
                return
            }

            if (visible) {
                val player = mediaPlayer
                if (player != null && isPrepared) {
                    safeStart(player)
                } else if (isSurfaceAvailable) {
                    prepareOrReloadPlayer()
                }
            } else {
                mediaPlayer?.let { safePause(it) }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            isSurfaceAvailable = false
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isDestroyed = true
            DexWallpaperEvents.unregister(videoUpdatedListener)
            releasePlayer()
            super.onDestroy()
        }

        private fun shouldRenderVideo(): Boolean {
            return isPreview || currentDisplayId() != Display.DEFAULT_DISPLAY
        }

        private fun currentDisplayId(): Int {
            val ctx = displayContext ?: applicationContext
            return resolveDisplayId(ctx)
        }

        private fun prepareOrReloadPlayer() {
            releasePlayer()
            if (isDestroyed || !isSurfaceAvailable) return

            val holder = surfaceHolder
            val surface = holder.surface
            if (surface == null || !surface.isValid) return

            val videoFile = videoStorage.getVideoFile()
            if (!videoFile.exists() || videoFile.length() <= 0L) {
                drawIdleBackground(holder)
                return
            }

            try {
                val player = MediaPlayer()
                mediaPlayer = player
                isPrepared = false

                player.setSurface(surface)
                FileInputStream(videoFile).use { fis ->
                    player.setDataSource(fis.fd)
                }
                player.isLooping = true
                player.setVolume(0f, 0f)
                player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)

                player.setOnPreparedListener { mp ->
                    if (isDestroyed || mp !== mediaPlayer) return@setOnPreparedListener
                    isPrepared = true
                    if (isEngineVisible && shouldRenderVideo()) {
                        safeStart(mp)
                    } else {
                        safePause(mp)
                    }
                }

                player.setOnErrorListener { mp, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what extra=$extra")
                    if (mp === mediaPlayer) {
                        releasePlayer()
                        if (isSurfaceAvailable) {
                            drawIdleBackground(surfaceHolder)
                        }
                    }
                    true
                }

                player.prepareAsync()
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menyiapkan MediaPlayer: ${e.message}", e)
                releasePlayer()
                if (isSurfaceAvailable) {
                    drawIdleBackground(holder)
                }
            }
        }

        private fun safeStart(player: MediaPlayer) {
            try {
                if (!player.isPlaying) {
                    player.start()
                }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "safeStart diabaikan: ${e.message}")
            }
        }

        private fun safePause(player: MediaPlayer) {
            try {
                if (player.isPlaying) {
                    player.pause()
                }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "safePause diabaikan: ${e.message}")
            }
        }

        private fun releasePlayer() {
            val player = mediaPlayer
            mediaPlayer = null
            isPrepared = false
            if (player != null) {
                try {
                    if (player.isPlaying) {
                        player.stop()
                    }
                } catch (_: IllegalStateException) {
                    // Player mungkin belum siap
                }
                try {
                    player.setSurface(null)
                    player.reset()
                    player.release()
                } catch (_: Exception) {
                    // Abaikan error saat pelepasan
                }
            }
        }

        private fun drawIdleBackground(holder: SurfaceHolder) {
            val canvas = try {
                holder.lockCanvas()
            } catch (_: Exception) {
                null
            } ?: return
            try {
                canvas.drawColor(IDLE_COLOR)
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                    // Abaikan jika surface sudah ditutup
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveDisplayId(context: Context): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.displayId ?: Display.DEFAULT_DISPLAY
            } else {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
            }
        } catch (_: Exception) {
            Display.DEFAULT_DISPLAY
        }
    }

    companion object {
        private const val TAG = "DexVideoWallpaperSvc"
        private val IDLE_COLOR = Color.parseColor("#090C14")
    }
}
