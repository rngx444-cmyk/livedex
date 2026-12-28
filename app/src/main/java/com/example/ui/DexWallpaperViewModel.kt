package com.example.ui

import android.app.Application
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SavedVideoInfo
import com.example.data.VideoStorage
import com.example.shizuku.ShizukuController
import com.example.shizuku.ShizukuStatus
import com.example.shizuku.VerificationReport
import com.example.wallpaper.DexVideoWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val savedVideo: SavedVideoInfo? = null,
    val isCopyingVideo: Boolean = false,
    val videoError: String? = null,
    val videoRevision: Int = 0,
    val isPreviewPlaying: Boolean = true,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val shizukuUid: Int? = null,
    val externalDisplayCount: Int = 0,
    val isApplying: Boolean = false,
    val isVerifying: Boolean = false,
    val verificationReport: VerificationReport? = null,
    val actionError: String? = null
)

class DexWallpaperViewModel(application: Application) : AndroidViewModel(application) {

    private val videoStorage = VideoStorage(application)
    private val shizukuController = ShizukuController(application)
    private val displayManager = application.getSystemService(DisplayManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _uiState = MutableStateFlow(
        MainUiState(
            savedVideo = videoStorage.loadSavedVideoInfo(),
            externalDisplayCount = countExternalDisplays()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = updateExternalDisplays()
        override fun onDisplayRemoved(displayId: Int) = updateExternalDisplays()
        override fun onDisplayChanged(displayId: Int) = updateExternalDisplays()
    }

    init {
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        shizukuController.startListening()

        viewModelScope.launch {
            shizukuController.status.collect { status ->
                _uiState.update { it.copy(shizukuStatus = status) }
            }
        }
        viewModelScope.launch {
            shizukuController.serviceUid.collect { uid ->
                _uiState.update { it.copy(shizukuUid = uid) }
            }
        }
    }

    fun onVideoSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCopyingVideo = true, videoError = null, actionError = null) }
            val result = videoStorage.copyFromUri(uri)
            result.fold(
                onSuccess = { info ->
                    _uiState.update {
                        it.copy(
                            savedVideo = info,
                            isCopyingVideo = false,
                            videoError = null,
                            videoRevision = it.videoRevision + 1,
                            isPreviewPlaying = true
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCopyingVideo = false,
                            videoError = err.message ?: "Gagal menyalin video ke penyimpanan internal."
                        )
                    }
                }
            )
        }
    }

    fun togglePreviewPlayback() {
        _uiState.update { it.copy(isPreviewPlaying = !it.isPreviewPlaying) }
    }

    fun setPreviewPlaying(playing: Boolean) {
        _uiState.update { it.copy(isPreviewPlaying = playing) }
    }

    fun refreshShizuku() {
        shizukuController.refreshState()
        updateExternalDisplays()
    }

    fun requestShizukuPermission() {
        shizukuController.requestPermission()
    }

    fun bindShizukuService() {
        shizukuController.bindUserService()
    }

    fun applyToDex() {
        val current = _uiState.value
        if (current.savedVideo == null) {
            _uiState.update { it.copy(actionError = "Pilih video terlebih dahulu sebelum menerapkan.") }
            return
        }
        if (current.shizukuStatus != ShizukuStatus.CONNECTED) {
            _uiState.update { it.copy(actionError = "UserService Shizuku belum terhubung.") }
            return
        }

        val appPkg = getApplication<Application>().packageName
        val serviceClass = DexVideoWallpaperService::class.java.name

        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, actionError = null) }
            val report = withContext(Dispatchers.IO) {
                shizukuController.applyDexWallpaper(appPkg, serviceClass)
            }
            _uiState.update {
                it.copy(
                    isApplying = false,
                    verificationReport = report,
                    actionError = if (!report.success) report.errorMessage else null
                )
            }
        }
    }

    fun verifyCurrentStatus() {
        if (_uiState.value.shizukuStatus != ShizukuStatus.CONNECTED) {
            _uiState.update { it.copy(actionError = "UserService Shizuku belum terhubung.") }
            return
        }

        val appPkg = getApplication<Application>().packageName
        val serviceClass = DexVideoWallpaperService::class.java.name

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true, actionError = null) }
            val report = withContext(Dispatchers.IO) {
                shizukuController.verifyDexWallpaper(appPkg, serviceClass)
            }
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    verificationReport = report,
                    actionError = if (!report.success) report.errorMessage else null
                )
            }
        }
    }

    private fun updateExternalDisplays() {
        _uiState.update { it.copy(externalDisplayCount = countExternalDisplays()) }
    }

    private fun countExternalDisplays(): Int {
        return displayManager?.displays?.count { it.displayId != Display.DEFAULT_DISPLAY } ?: 0
    }

    override fun onCleared() {
        displayManager?.unregisterDisplayListener(displayListener)
        shizukuController.stopListening()
        shizukuController.unbindUserService()
        super.onCleared()
    }
}
