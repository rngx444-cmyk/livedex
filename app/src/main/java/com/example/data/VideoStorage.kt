package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArraySet

data class SavedVideoInfo(
    val filePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

/**
 * Mengirim sinyal ringan dalam proses ke DexVideoWallpaperService saat video diganti.
 */
object DexWallpaperEvents {
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    fun register(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun unregister(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun notifyVideoUpdated() {
        listeners.forEach { it.invoke() }
    }
}

/**
 * Menyalin video yang dipilih lewat system document picker ke penyimpanan internal aplikasi
 * dan menyimpan metadatanya agar dapat langsung diputar oleh DexVideoWallpaperService.
 */
class VideoStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getVideoFile(): File = File(appContext.filesDir, VIDEO_FILE_NAME)

    fun loadSavedVideoInfo(): SavedVideoInfo? {
        val file = getVideoFile()
        if (!file.exists() || file.length() <= 0L) return null
        val name = prefs.getString(KEY_DISPLAY_NAME, VIDEO_FILE_NAME) ?: VIDEO_FILE_NAME
        val duration = prefs.getLong(KEY_DURATION_MS, 0L)
        val width = prefs.getInt(KEY_WIDTH, 0)
        val height = prefs.getInt(KEY_HEIGHT, 0)
        return SavedVideoInfo(
            filePath = file.absolutePath,
            displayName = name,
            sizeBytes = file.length(),
            durationMs = duration,
            width = width,
            height = height
        )
    }

    suspend fun copyFromUri(uri: Uri): Result<SavedVideoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = getVideoFile()
            val tempFile = File(appContext.filesDir, "$VIDEO_FILE_NAME.tmp")
            val displayName = queryDisplayName(uri) ?: "video_dex.mp4"

            val inputStream = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka aliran file dari pemilih dokumen.")

            inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                    }
                    output.fd.sync()
                    if (total <= 0L) {
                        throw IllegalStateException("File video kosong (0 byte).")
                    }
                }
            }

            // Validasi metadata video sebelum menimpa file utama
            val metadata = readVideoMetadata(tempFile)
            if (metadata.durationMs <= 0L && metadata.width <= 0) {
                tempFile.delete()
                throw IllegalArgumentException("Format file bukan video yang valid atau tidak didukung.")
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            prefs.edit()
                .putString(KEY_DISPLAY_NAME, displayName)
                .putLong(KEY_DURATION_MS, metadata.durationMs)
                .putInt(KEY_WIDTH, metadata.width)
                .putInt(KEY_HEIGHT, metadata.height)
                .apply()

            DexWallpaperEvents.notifyVideoUpdated()

            SavedVideoInfo(
                filePath = targetFile.absolutePath,
                displayName = displayName,
                sizeBytes = targetFile.length(),
                durationMs = metadata.durationMs,
                width = metadata.width,
                height = metadata.height
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class VideoMeta(
        val durationMs: Long,
        val width: Int,
        val height: Int
    )

    private fun readVideoMetadata(file: File): VideoMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            VideoMeta(durationMs = duration, width = width, height = height)
        } catch (_: Exception) {
            VideoMeta(durationMs = 0L, width = 0, height = 0)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Abaikan error release
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "dex_video_prefs"
        private const val VIDEO_FILE_NAME = "dex_wallpaper_video.mp4"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_DURATION_MS = "duration_ms"
        private const val KEY_WIDTH = "width"
        private const val KEY_HEIGHT = "height"
    }
}
