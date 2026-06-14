package com.the412banner.pocketfit.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend

data class DeviceStatus(
    val model: String,
    val androidRelease: String,
    val sdk: Int,
    val slot: String,
    val backend: Backend,
    val magiskInstalled: Boolean,
    val magiskVersion: String?,
) {
    val privilegeLabel: String get() = when (backend) {
        Backend.ROOT -> "Rooted (su available)"
        Backend.XSU -> "Pre-root (vendor xsu available)"
        Backend.NONE -> "No privilege backend found"
    }
    val canOperate: Boolean get() = backend != Backend.NONE
}

object DeviceStatusProvider {

    fun load(ctx: Context): DeviceStatus {
        val backend = PrivilegeRunner.detect()
        val slot = PrivilegeRunner.runPrivileged(backend, listOf("getprop", "ro.boot.slot_suffix"))
            .output.trim().ifEmpty {
                // getprop is readable without privilege too
                runCatching {
                    ProcessBuilder("getprop", "ro.boot.slot_suffix").start()
                        .inputStream.bufferedReader().readText().trim()
                }.getOrDefault("")
            }
        val (installed, ver) = magiskInfo(ctx)
        return DeviceStatus(
            model = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidRelease = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            slot = slot.ifEmpty { "(unknown)" },
            backend = backend,
            magiskInstalled = installed,
            magiskVersion = ver,
        )
    }

    private fun magiskInfo(ctx: Context): Pair<Boolean, String?> {
        return try {
            val pi = ctx.packageManager.getPackageInfo("com.topjohnwu.magisk", 0)
            true to pi.versionName
        } catch (e: PackageManager.NameNotFoundException) {
            false to null
        }
    }
}
