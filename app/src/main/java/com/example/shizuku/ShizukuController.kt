package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import com.example.BuildConfig
import com.example.IDexWallpaperUserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    PERMISSION_DENIED,
    READY_TO_BIND,
    BINDING,
    CONNECTED
}

data class VerificationReport(
    val success: Boolean,
    val verified: Boolean,
    val phoneCheckKnown: Boolean,
    val phoneUnchanged: Boolean,
    val dexComponent: String?,
    val phoneComponent: String?,
    val phoneBefore: String?,
    val methodUsed: String?,
    val flagExpression: String?,
    val errorMessage: String?,
    val diagnosticLog: String,
    val uid: Int,
    val userId: Int,
    val isFromApply: Boolean
)

/**
 * Mengelola siklus hidup Shizuku: deteksi status, permintaan izin, dan binding UserService
 * yang berjalan sebagai UID shell (2000).
 */
class ShizukuController(context: Context) {

    private val appContext = context.applicationContext

    private val _status = MutableStateFlow(ShizukuStatus.NOT_RUNNING)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _serviceUid = MutableStateFlow<Int?>(null)
    val serviceUid: StateFlow<Int?> = _serviceUid.asStateFlow()

    @Volatile
    private var userService: IDexWallpaperUserService? = null
    private var isBound = false
    private var permissionWasDenied = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, DexWallpaperUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("dex_wallpaper_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null || !service.pingBinder()) {
                userService = null
                _serviceUid.value = null
                _status.value = ShizukuStatus.READY_TO_BIND
                return
            }
            val stub = IDexWallpaperUserService.Stub.asInterface(service)
            userService = stub
            isBound = true
            val uid = try {
                stub.uid
            } catch (_: Exception) {
                null
            }
            _serviceUid.value = uid
            _status.value = ShizukuStatus.CONNECTED
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBound = false
            _serviceUid.value = null
            refreshState()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBound = false
        _serviceUid.value = null
        refreshState()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                permissionWasDenied = false
                refreshState()
                bindUserService()
            } else {
                permissionWasDenied = true
                _status.value = ShizukuStatus.PERMISSION_DENIED
            }
        }
    }

    fun startListening() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refreshState()
    }

    fun stopListening() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
    }

    fun refreshState() {
        if (!isShizukuInstalled()) {
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }
        val alive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        if (!alive) {
            userService = null
            _serviceUid.value = null
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }
        val hasPermission = checkPermissionSafe()
        if (!hasPermission) {
            _status.value = if (permissionWasDenied) {
                ShizukuStatus.PERMISSION_DENIED
            } else {
                ShizukuStatus.PERMISSION_REQUIRED
            }
            return
        }
        if (userService != null && isBound) {
            _status.value = ShizukuStatus.CONNECTED
        } else {
            _status.value = ShizukuStatus.READY_TO_BIND
        }
    }

    fun requestPermission() {
        if (!isShizukuInstalled()) {
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }
        if (!tryPingBinder()) {
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }
        if (checkPermissionSafe()) {
            permissionWasDenied = false
            bindUserService()
            return
        }
        try {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
        } catch (_: Throwable) {
            _status.value = ShizukuStatus.NOT_RUNNING
        }
    }

    fun bindUserService() {
        if (!tryPingBinder() || !checkPermissionSafe()) {
            refreshState()
            return
        }
        if (userService != null && isBound) {
            _status.value = ShizukuStatus.CONNECTED
            return
        }
        _status.value = ShizukuStatus.BINDING
        try {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (_: Throwable) {
            _status.value = ShizukuStatus.READY_TO_BIND
        }
    }

    fun unbindUserService() {
        if (!isBound) return
        try {
            Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
        } catch (_: Throwable) {
            // Abaikan error saat pelepasan
        } finally {
            userService = null
            isBound = false
            _serviceUid.value = null
        }
    }

    fun applyDexWallpaper(componentPackage: String, componentClass: String): VerificationReport {
        val service = userService ?: return VerificationReport(
            success = false,
            verified = false,
            phoneCheckKnown = false,
            phoneUnchanged = true,
            dexComponent = null,
            phoneComponent = null,
            phoneBefore = null,
            methodUsed = null,
            flagExpression = null,
            errorMessage = "UserService Shizuku belum terhubung.",
            diagnosticLog = "userService == null",
            uid = -1,
            userId = 0,
            isFromApply = true
        )
        return try {
            val bundle = service.applyDexWallpaper(componentPackage, componentClass)
            bundle.toReport(isFromApply = true)
        } catch (t: Throwable) {
            VerificationReport(
                success = false,
                verified = false,
                phoneCheckKnown = false,
                phoneUnchanged = true,
                dexComponent = null,
                phoneComponent = null,
                phoneBefore = null,
                methodUsed = null,
                flagExpression = null,
                errorMessage = "${t.javaClass.simpleName}: ${t.message ?: "IPC gagal"}",
                diagnosticLog = t.stackTraceToString().take(800),
                uid = -1,
                userId = 0,
                isFromApply = true
            )
        }
    }

    fun verifyDexWallpaper(componentPackage: String, componentClass: String): VerificationReport {
        val service = userService ?: return VerificationReport(
            success = false,
            verified = false,
            phoneCheckKnown = false,
            phoneUnchanged = true,
            dexComponent = null,
            phoneComponent = null,
            phoneBefore = null,
            methodUsed = null,
            flagExpression = null,
            errorMessage = "UserService Shizuku belum terhubung.",
            diagnosticLog = "userService == null",
            uid = -1,
            userId = 0,
            isFromApply = false
        )
        return try {
            val bundle = service.verifyDexWallpaper(componentPackage, componentClass)
            bundle.toReport(isFromApply = false)
        } catch (t: Throwable) {
            VerificationReport(
                success = false,
                verified = false,
                phoneCheckKnown = false,
                phoneUnchanged = true,
                dexComponent = null,
                phoneComponent = null,
                phoneBefore = null,
                methodUsed = null,
                flagExpression = null,
                errorMessage = "${t.javaClass.simpleName}: ${t.message ?: "IPC gagal"}",
                diagnosticLog = t.stackTraceToString().take(800),
                uid = -1,
                userId = 0,
                isFromApply = false
            )
        }
    }

    private fun Bundle.toReport(isFromApply: Boolean): VerificationReport {
        return VerificationReport(
            success = getBoolean(DexWallpaperKeys.KEY_SUCCESS, false),
            verified = getBoolean(DexWallpaperKeys.KEY_VERIFIED, false),
            phoneCheckKnown = getBoolean(DexWallpaperKeys.KEY_PHONE_CHECK_KNOWN, false),
            phoneUnchanged = getBoolean(DexWallpaperKeys.KEY_PHONE_UNCHANGED, true),
            dexComponent = getString(DexWallpaperKeys.KEY_DEX_COMPONENT),
            phoneComponent = getString(DexWallpaperKeys.KEY_PHONE_COMPONENT),
            phoneBefore = getString(DexWallpaperKeys.KEY_PHONE_BEFORE),
            methodUsed = getString(DexWallpaperKeys.KEY_METHOD_USED),
            flagExpression = getString(DexWallpaperKeys.KEY_FLAG_EXPRESSION),
            errorMessage = getString(DexWallpaperKeys.KEY_ERROR_MESSAGE),
            diagnosticLog = getString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG).orEmpty(),
            uid = getInt(DexWallpaperKeys.KEY_UID, -1),
            userId = getInt(DexWallpaperKeys.KEY_USER_ID, 0),
            isFromApply = isFromApply
        )
    }

    private fun tryPingBinder(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    private fun checkPermissionSafe(): Boolean {
        return try {
            !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    private fun isShizukuInstalled(): Boolean {
        return try {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 10444
    }
}
