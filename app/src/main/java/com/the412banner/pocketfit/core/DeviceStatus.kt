package com.the412banner.pocketfit.core

import android.content.Context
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
    val lmkdCushionInstalled: Boolean = false,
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
        val (installed, ver) = magiskInfo(ctx, backend)
        val lmkd = backend != Backend.NONE && PrivilegeRunner.runPrivileged(
            backend, listOf("sh", "-c", "test -d /data/adb/modules/lmkd_cushion && echo yes"),
        ).output.trim() == "yes"
        return DeviceStatus(
            model = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidRelease = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            slot = slot.ifEmpty { "(unknown)" },
            backend = backend,
            magiskInstalled = installed,
            magiskVersion = ver,
            lmkdCushionInstalled = lmkd,
        )
    }

    /**
     * Detect Magisk.
     *
     * The package query only works for a visible, non-hidden install (and needs the
     * <queries> entry in the manifest on API 30+). If the user hid the Magisk app it's
     * repackaged under a random name, so the package query fails — in that case ask the
     * `magisk` binary directly through the privilege backend, which is authoritative.
     */
    private fun magiskInfo(ctx: Context, backend: Backend): Pair<Boolean, String?> {
        // Fast path: visible app package.
        runCatching {
            val pi = ctx.packageManager.getPackageInfo("com.topjohnwu.magisk", 0)
            return true to pi.versionName
        }

        // Authoritative path: query the magisk binary (covers hidden/renamed app).
        if (backend != Backend.NONE) {
            for (bin in listOf("magisk", "/data/adb/magisk/magisk")) {
                val r = PrivilegeRunner.runPrivileged(backend, listOf(bin, "-c"))
                val v = r.output.trim()
                if (r.ok && v.isNotEmpty() && !v.contains("not found", ignoreCase = true)) {
                    return true to v
                }
            }
            // Last resort: the magisk data dir exists.
            val dir = PrivilegeRunner.runPrivileged(
                backend, listOf("sh", "-c", "test -d /data/adb/magisk && echo yes")
            )
            if (dir.output.trim() == "yes") return true to null
        }
        return false to null
    }
}
