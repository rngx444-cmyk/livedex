package com.example.shizuku

import android.content.ComponentName
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import androidx.annotation.Keep
import com.example.IDexWallpaperUserService
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import kotlin.system.exitProcess

/**
 * Shizuku UserService yang berjalan sebagai UID shell (2000).
 * Menggunakan reflection ke android.app.IWallpaperManager untuk menerapkan
 * wallpaper khusus Samsung DeX tanpa mengubah wallpaper layar HP.
 */
@Keep
class DexWallpaperUserService() : IDexWallpaperUserService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun applyDexWallpaper(componentPackage: String, componentClass: String): Bundle {
        val log = StringBuilder()
        val result = Bundle()
        val uid = Process.myUid()
        result.putInt(DexWallpaperKeys.KEY_UID, uid)

        val targetComponent = ComponentName(componentPackage, componentClass)
        val userId = resolveCurrentUserId(log)
        result.putInt(DexWallpaperKeys.KEY_USER_ID, userId)
        log.appendLine("UID=$uid, userId=$userId, target=${targetComponent.flattenToShortString()}")

        return try {
            val wallpaperService = getIWallpaperManager(log)
            val flagSystem = resolveStaticIntField(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_SYSTEM"),
                defaultValue = 1
            )
            val flagDisplayDex = resolveStaticIntFieldOrNull(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_DISPLAY_DEX", "SEM_FLAG_DISPLAY_DEX", "FLAG_DISPLAY_DESKTOP")
            )

            if (flagDisplayDex == null) {
                val msg = "Konstanta WallpaperManager.FLAG_DISPLAY_DEX tidak ditemukan di firmware ini. " +
                    "Eksekusi dibatalkan agar wallpaper layar HP tidak berubah."
                log.appendLine("ERROR: $msg")
                return result.apply {
                    putBoolean(DexWallpaperKeys.KEY_SUCCESS, false)
                    putBoolean(DexWallpaperKeys.KEY_VERIFIED, false)
                    putString(DexWallpaperKeys.KEY_ERROR_MESSAGE, msg)
                    putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
                }
            }

            val flagDisplayPhone = resolveStaticIntFieldOrNull(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_DISPLAY_PHONE", "SEM_FLAG_DISPLAY_PHONE")
            )
            val dexWhich = flagDisplayDex or flagSystem
            val phoneWhich = if (flagDisplayPhone != null) (flagDisplayPhone or flagSystem) else flagSystem
            val flagExpression = "FLAG_DISPLAY_DEX(0x${flagDisplayDex.toString(16)}) | FLAG_SYSTEM(0x${flagSystem.toString(16)}) = $dexWhich"
            result.putString(DexWallpaperKeys.KEY_FLAG_EXPRESSION, flagExpression)
            log.appendLine("Flags: $flagExpression (phoneWhich=$phoneWhich)")

            // Snapshot wallpaper layar HP sebelum perubahan untuk verifikasi keamanan
            val phoneBeforeRead = readWallpaperComponent(wallpaperService, phoneWhich, userId, log, "phoneBefore")
            result.putString(DexWallpaperKeys.KEY_PHONE_BEFORE, phoneBeforeRead.component?.flattenToShortString())

            // Panggil setWallpaperComponentChecked dengan penanganan perbedaan signature Android
            val methodUsed = invokeSetWallpaperComponentChecked(
                service = wallpaperService,
                target = targetComponent,
                callingPackage = DexWallpaperKeys.CALLING_PACKAGE,
                which = dexWhich,
                userId = userId,
                log = log
            )
            result.putString(DexWallpaperKeys.KEY_METHOD_USED, methodUsed)

            // Beri waktu singkat agar WallpaperManagerService menyimpan komponen baru
            Thread.sleep(300L)

            val dexAfterRead = readWallpaperComponent(wallpaperService, dexWhich, userId, log, "dexAfter")
            val phoneAfterRead = readWallpaperComponent(wallpaperService, phoneWhich, userId, log, "phoneAfter")

            val dexComponent = dexAfterRead.component
            val phoneComponent = phoneAfterRead.component
            val verified = dexComponent == targetComponent
            val phoneCheckKnown = phoneBeforeRead.invoked && phoneAfterRead.invoked
            val phoneUnchanged = if (phoneCheckKnown) {
                phoneBeforeRead.component == phoneAfterRead.component
            } else {
                true
            }

            log.appendLine("Verifikasi DeX: current=${dexComponent?.flattenToShortString()}, match=$verified")
            log.appendLine("Verifikasi HP: before=${phoneBeforeRead.component?.flattenToShortString()}, after=${phoneComponent?.flattenToShortString()}, unchanged=$phoneUnchanged")

            result.apply {
                putBoolean(DexWallpaperKeys.KEY_SUCCESS, true)
                putBoolean(DexWallpaperKeys.KEY_VERIFIED, verified)
                putBoolean(DexWallpaperKeys.KEY_PHONE_CHECK_KNOWN, phoneCheckKnown)
                putBoolean(DexWallpaperKeys.KEY_PHONE_UNCHANGED, phoneUnchanged)
                putString(DexWallpaperKeys.KEY_DEX_COMPONENT, dexComponent?.flattenToShortString())
                putString(DexWallpaperKeys.KEY_PHONE_COMPONENT, phoneComponent?.flattenToShortString())
                putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
            }
        } catch (t: Throwable) {
            val root = unwrapException(t)
            val errMsg = "${root.javaClass.simpleName}: ${root.message ?: "kesalahan tidak diketahui"}"
            log.appendLine("EXCEPTION: $errMsg")
            result.apply {
                putBoolean(DexWallpaperKeys.KEY_SUCCESS, false)
                putBoolean(DexWallpaperKeys.KEY_VERIFIED, false)
                putString(DexWallpaperKeys.KEY_ERROR_MESSAGE, errMsg)
                putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
            }
        }
    }

    override fun verifyDexWallpaper(componentPackage: String, componentClass: String): Bundle {
        val log = StringBuilder()
        val result = Bundle()
        val uid = Process.myUid()
        result.putInt(DexWallpaperKeys.KEY_UID, uid)

        val targetComponent = ComponentName(componentPackage, componentClass)
        val userId = resolveCurrentUserId(log)
        result.putInt(DexWallpaperKeys.KEY_USER_ID, userId)
        log.appendLine("Verifikasi saja · UID=$uid, userId=$userId")

        return try {
            val wallpaperService = getIWallpaperManager(log)
            val flagSystem = resolveStaticIntField(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_SYSTEM"),
                defaultValue = 1
            )
            val flagDisplayDex = resolveStaticIntFieldOrNull(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_DISPLAY_DEX", "SEM_FLAG_DISPLAY_DEX", "FLAG_DISPLAY_DESKTOP")
            )

            if (flagDisplayDex == null) {
                val msg = "Konstanta WallpaperManager.FLAG_DISPLAY_DEX tidak ditemukan pada perangkat ini."
                log.appendLine("ERROR: $msg")
                return result.apply {
                    putBoolean(DexWallpaperKeys.KEY_SUCCESS, false)
                    putBoolean(DexWallpaperKeys.KEY_VERIFIED, false)
                    putString(DexWallpaperKeys.KEY_ERROR_MESSAGE, msg)
                    putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
                }
            }

            val flagDisplayPhone = resolveStaticIntFieldOrNull(
                className = "android.app.WallpaperManager",
                fieldNames = listOf("FLAG_DISPLAY_PHONE", "SEM_FLAG_DISPLAY_PHONE")
            )
            val dexWhich = flagDisplayDex or flagSystem
            val phoneWhich = if (flagDisplayPhone != null) (flagDisplayPhone or flagSystem) else flagSystem
            result.putString(
                DexWallpaperKeys.KEY_FLAG_EXPRESSION,
                "FLAG_DISPLAY_DEX(0x${flagDisplayDex.toString(16)}) | FLAG_SYSTEM(0x${flagSystem.toString(16)}) = $dexWhich"
            )

            val dexRead = readWallpaperComponent(wallpaperService, dexWhich, userId, log, "dexCheck")
            val phoneRead = readWallpaperComponent(wallpaperService, phoneWhich, userId, log, "phoneCheck")
            val verified = dexRead.component == targetComponent

            result.apply {
                putBoolean(DexWallpaperKeys.KEY_SUCCESS, dexRead.invoked)
                putBoolean(DexWallpaperKeys.KEY_VERIFIED, verified)
                putBoolean(DexWallpaperKeys.KEY_PHONE_CHECK_KNOWN, phoneRead.invoked)
                putBoolean(DexWallpaperKeys.KEY_PHONE_UNCHANGED, true)
                putString(DexWallpaperKeys.KEY_DEX_COMPONENT, dexRead.component?.flattenToShortString())
                putString(DexWallpaperKeys.KEY_PHONE_COMPONENT, phoneRead.component?.flattenToShortString())
                if (!dexRead.invoked) {
                    putString(
                        DexWallpaperKeys.KEY_ERROR_MESSAGE,
                        dexRead.error ?: "semGetWallpaperComponent tidak tersedia di IWallpaperManager perangkat ini."
                    )
                }
                putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
            }
        } catch (t: Throwable) {
            val root = unwrapException(t)
            val errMsg = "${root.javaClass.simpleName}: ${root.message ?: "kesalahan tidak diketahui"}"
            log.appendLine("EXCEPTION: $errMsg")
            result.apply {
                putBoolean(DexWallpaperKeys.KEY_SUCCESS, false)
                putBoolean(DexWallpaperKeys.KEY_VERIFIED, false)
                putString(DexWallpaperKeys.KEY_ERROR_MESSAGE, errMsg)
                putString(DexWallpaperKeys.KEY_DIAGNOSTIC_LOG, log.toString().trim())
            }
        }
    }

    private fun getIWallpaperManager(log: StringBuilder): Any {
        val serviceManagerClass = Class.forName("android.os.ServiceManager")
        val getServiceMethod = serviceManagerClass.getMethod("getService", String::class.java)
        val binder = getServiceMethod.invoke(null, "wallpaper") as? IBinder
            ?: throw IllegalStateException("Service 'wallpaper' tidak ditemukan di ServiceManager.")

        val stubClass = Class.forName("android.app.IWallpaperManager\$Stub")
        val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
        val service = asInterface.invoke(null, binder)
            ?: throw IllegalStateException("IWallpaperManager.Stub.asInterface mengembalikan null.")
        log.appendLine("IWallpaperManager binder berhasil didapat (${service.javaClass.name})")
        return service
    }

    private fun invokeSetWallpaperComponentChecked(
        service: Any,
        target: ComponentName,
        callingPackage: String,
        which: Int,
        userId: Int,
        log: StringBuilder
    ): String {
        val candidateMethods = (service.javaClass.methods + loadIWallpaperManagerMethods())
            .distinctBy { it.name + "(" + it.parameterTypes.joinToString(",") { p -> p.name } + ")" }
            .filter { it.name == "setWallpaperComponentChecked" }

        if (candidateMethods.isEmpty()) {
            throw NoSuchMethodException("Method setWallpaperComponentChecked tidak ditemukan di IWallpaperManager.")
        }

        log.appendLine("Signature setWallpaperComponentChecked ditemukan (${candidateMethods.size}):")
        candidateMethods.forEach { method ->
            log.appendLine("  • ${formatSignature(method)}")
        }

        // Prioritas 1: Android versi baru (WallpaperDescription, String, int, int)
        candidateMethods.firstOrNull { method ->
            val p = method.parameterTypes
            p.size == 4 &&
                p[0].name == WALLPAPER_DESCRIPTION_CLASS &&
                p[1] == String::class.java &&
                p[2] == Int::class.javaPrimitiveType &&
                p[3] == Int::class.javaPrimitiveType
        }?.let { method ->
            val description = buildWallpaperDescription(target, log)
            method.invoke(service, description, callingPackage, which, userId)
            val sig = formatSignature(method)
            log.appendLine("Berhasil memanggil: $sig")
            return sig
        }

        // Prioritas 2: Android versi baru 3-param (WallpaperDescription, String, int)
        candidateMethods.firstOrNull { method ->
            val p = method.parameterTypes
            p.size == 3 &&
                p[0].name == WALLPAPER_DESCRIPTION_CLASS &&
                p[1] == String::class.java &&
                p[2] == Int::class.javaPrimitiveType
        }?.let { method ->
            val description = buildWallpaperDescription(target, log)
            method.invoke(service, description, callingPackage, which)
            val sig = formatSignature(method)
            log.appendLine("Berhasil memanggil: $sig")
            return sig
        }

        // Prioritas 3: Android versi lama 4-param (ComponentName, String, int, int)
        candidateMethods.firstOrNull { method ->
            val p = method.parameterTypes
            p.size == 4 &&
                p[0] == ComponentName::class.java &&
                p[1] == String::class.java &&
                p[2] == Int::class.javaPrimitiveType &&
                p[3] == Int::class.javaPrimitiveType
        }?.let { method ->
            method.invoke(service, target, callingPackage, which, userId)
            val sig = formatSignature(method)
            log.appendLine("Berhasil memanggil: $sig")
            return sig
        }

        // Prioritas 4: Android versi lama 3-param (ComponentName, String, int)
        candidateMethods.firstOrNull { method ->
            val p = method.parameterTypes
            p.size == 3 &&
                p[0] == ComponentName::class.java &&
                p[1] == String::class.java &&
                p[2] == Int::class.javaPrimitiveType
        }?.let { method ->
            method.invoke(service, target, callingPackage, which)
            val sig = formatSignature(method)
            log.appendLine("Berhasil memanggil: $sig")
            return sig
        }

        // Demi keamanan, jangan pernah memanggil overload tanpa parameter `which`
        // karena akan menimpa wallpaper layar utama HP.
        throw NoSuchMethodException(
            "Tidak ada overload setWallpaperComponentChecked yang mendukung parameter display flag (which). " +
                "Operasi dibatalkan untuk melindungi wallpaper layar HP."
        )
    }

    private fun buildWallpaperDescription(component: ComponentName, log: StringBuilder): Any {
        val builderClass = Class.forName("$WALLPAPER_DESCRIPTION_CLASS\$Builder")
        val builder = builderClass.getDeclaredConstructor().newInstance()
        val setComponentMethod = builderClass.getMethod("setComponent", ComponentName::class.java)
        setComponentMethod.invoke(builder, component)
        val buildMethod = builderClass.getMethod("build")
        val description = buildMethod.invoke(builder)
            ?: throw IllegalStateException("WallpaperDescription.Builder.build() mengembalikan null.")
        log.appendLine("WallpaperDescription berhasil dibuat untuk ${component.flattenToShortString()}")
        return description
    }

    private data class ReadResult(
        val invoked: Boolean,
        val component: ComponentName? = null,
        val error: String? = null
    )

    private fun readWallpaperComponent(
        service: Any,
        which: Int,
        userId: Int,
        log: StringBuilder,
        label: String
    ): ReadResult {
        val methods = (service.javaClass.methods + loadIWallpaperManagerMethods())
            .distinctBy { it.name + "(" + it.parameterTypes.joinToString(",") { p -> p.name } + ")" }
            .filter { it.name == "semGetWallpaperComponent" }

        if (methods.isEmpty()) {
            val msg = "Method semGetWallpaperComponent tidak ditemukan di IWallpaperManager."
            log.appendLine("[$label] $msg")
            return ReadResult(invoked = false, error = msg)
        }

        // Prioritas overload: (int which, int userId), (int which), (String pkg, int which, int userId), (String pkg, int which)
        for (method in methods) {
            val p = method.parameterTypes
            try {
                val raw = when {
                    p.size == 2 && p[0] == Int::class.javaPrimitiveType && p[1] == Int::class.javaPrimitiveType ->
                        method.invoke(service, which, userId)
                    p.size == 1 && p[0] == Int::class.javaPrimitiveType ->
                        method.invoke(service, which)
                    p.size == 3 && p[0] == String::class.java && p[1] == Int::class.javaPrimitiveType && p[2] == Int::class.javaPrimitiveType ->
                        method.invoke(service, DexWallpaperKeys.CALLING_PACKAGE, which, userId)
                    p.size == 2 && p[0] == String::class.java && p[1] == Int::class.javaPrimitiveType ->
                        method.invoke(service, DexWallpaperKeys.CALLING_PACKAGE, which)
                    else -> continue
                }
                val comp = raw as? ComponentName
                log.appendLine("[$label] ${formatSignature(method)} -> ${comp?.flattenToShortString() ?: "null"}")
                return ReadResult(invoked = true, component = comp)
            } catch (t: Throwable) {
                val root = unwrapException(t)
                log.appendLine("[$label] ${formatSignature(method)} gagal: ${root.javaClass.simpleName}: ${root.message}")
            }
        }

        val sigs = methods.joinToString { formatSignature(it) }
        return ReadResult(invoked = false, error = "Tidak ada overload semGetWallpaperComponent yang cocok ($sigs).")
    }

    private fun loadIWallpaperManagerMethods(): Array<Method> {
        return try {
            Class.forName("android.app.IWallpaperManager").methods
        } catch (_: Throwable) {
            emptyArray()
        }
    }

    private fun resolveStaticIntField(className: String, fieldNames: List<String>, defaultValue: Int): Int {
        return resolveStaticIntFieldOrNull(className, fieldNames) ?: defaultValue
    }

    private fun resolveStaticIntFieldOrNull(className: String, fieldNames: List<String>): Int? {
        return try {
            val clazz = Class.forName(className)
            for (name in fieldNames) {
                try {
                    val field = clazz.getField(name)
                    return field.getInt(null)
                } catch (_: NoSuchFieldException) {
                    // Coba kandidat berikutnya
                }
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveCurrentUserId(log: StringBuilder): Int {
        return try {
            val amClass = Class.forName("android.app.ActivityManager")
            val method = amClass.getMethod("getCurrentUser")
            (method.invoke(null) as? Int) ?: 0
        } catch (t: Throwable) {
            try {
                val uhClass = Class.forName("android.os.UserHandle")
                val method = uhClass.getMethod("myUserId")
                (method.invoke(null) as? Int) ?: 0
            } catch (_: Throwable) {
                log.appendLine("Gagal mendeteksi userId via reflection, fallback ke 0 (${t.javaClass.simpleName})")
                0
            }
        }
    }

    private fun formatSignature(method: Method): String {
        val params = method.parameterTypes.joinToString(", ") { it.simpleName }
        return "${method.name}($params)"
    }

    private fun unwrapException(t: Throwable): Throwable {
        var current = t
        while (current is InvocationTargetException && current.targetException != null) {
            current = current.targetException
        }
        return current
    }

    companion object {
        private const val WALLPAPER_DESCRIPTION_CLASS = "android.app.wallpaper.WallpaperDescription"
    }
}
