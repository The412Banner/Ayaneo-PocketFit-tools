package com.the412banner.pocketfit.core

import android.content.Context
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import com.the412banner.pocketfit.core.PrivilegeRunner.ExecResult

/** The color-matrix half of the tool. Neutral = no enrichment (identity). */
data class ColorSettings(
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val rGain: Float = 1f,
    val gGain: Float = 1f,
    val bGain: Float = 1f,
    val warmth: Float = 0f,
) {
    val isNeutral: Boolean
        get() = saturation == 1f && contrast == 1f &&
            rGain == 1f && gGain == 1f && bGain == 1f && warmth == 0f

    /** Argument string for [DisplayColorHelper]. */
    fun helperArgs(): String =
        "sat=$saturation contrast=$contrast rgain=$rGain ggain=$gGain bgain=$bGain warmth=$warmth"

    companion object {
        val PRESETS: Map<String, ColorSettings> = linkedMapOf(
            "sRGB / Off" to ColorSettings(),
            "Natural" to ColorSettings(saturation = 1.10f),
            "Vivid" to ColorSettings(saturation = 1.30f, contrast = 1.06f),
            "Punchy" to ColorSettings(saturation = 1.55f, contrast = 1.18f),
            "Cinematic" to ColorSettings(saturation = 1.15f, contrast = 1.08f, warmth = 0.15f),
            "AMOLED Pop" to ColorSettings(saturation = 1.40f, contrast = 1.12f),
            "Warm" to ColorSettings(saturation = 1.20f, warmth = 0.35f),
            "Cool" to ColorSettings(saturation = 1.20f, warmth = -0.35f),
            "Reading (Warm Dim)" to ColorSettings(
                saturation = 0.95f, warmth = 0.55f, rGain = 0.90f, gGain = 0.90f, bGain = 0.90f,
            ),
            "Cold / Clinical" to ColorSettings(saturation = 1.10f, warmth = -0.55f),
            "Soft / Muted" to ColorSettings(saturation = 0.85f),
            "Grayscale" to ColorSettings(saturation = 0.0f),
        )
    }
}

/** Physical display facts read back from the device. */
data class DisplayFacts(
    val physicalW: Int = 1080,
    val physicalH: Int = 1920,
    val physicalDensity: Int = 440,
    val refreshRates: List<Int> = listOf(60, 90, 120, 144),
)

/**
 * Drives every "Display" tool action through [PrivilegeRunner]. Color goes through
 * the [DisplayColorHelper] loaded by `app_process`; the scaling / refresh / advanced
 * knobs are the standard `wm` and `settings` shell commands, run as root.
 */
object DisplayController {

    private const val HELPER = "com.the412banner.pocketfit.core.DisplayColorHelper"
    const val BOOT_SCRIPT = "/data/adb/service.d/pocketfit-color.sh"

    // --- reading current device facts ---

    fun readFacts(backend: Backend): DisplayFacts {
        val size = PrivilegeRunner.runPrivileged(backend, listOf("wm", "size")).output
        val dens = PrivilegeRunner.runPrivileged(backend, listOf("wm", "density")).output
        val (w, h) = Regex("Physical size:\\s*(\\d+)x(\\d+)").find(size)
            ?.destructured?.let { (a, b) -> a.toInt() to b.toInt() } ?: (1080 to 1920)
        val d = Regex("Physical density:\\s*(\\d+)").find(dens)?.groupValues?.get(1)?.toInt() ?: 440
        return DisplayFacts(physicalW = w, physicalH = h, physicalDensity = d)
    }

    // --- color ---

    fun applyColor(ctx: Context, backend: Backend, c: ColorSettings): ExecResult {
        val apk = ctx.applicationInfo.sourceDir
        val cmd = "CLASSPATH=$apk app_process /system/bin $HELPER ${c.helperArgs()}"
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    fun resetColor(ctx: Context, backend: Backend): ExecResult {
        val apk = ctx.applicationInfo.sourceDir
        val cmd = "CLASSPATH=$apk app_process /system/bin $HELPER reset"
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    // --- scaling ---

    fun setDensity(backend: Backend, dpi: Int): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("wm", "density", dpi.toString()))

    fun resetDensity(backend: Backend): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("wm", "density", "reset"))

    fun setSize(backend: Backend, w: Int, h: Int): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("wm", "size", "${w}x${h}"))

    fun resetSize(backend: Backend): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("wm", "size", "reset"))

    // --- refresh (safe: only picks an already-supported mode) ---

    fun setRefresh(backend: Backend, hz: Int): ExecResult {
        val cmd = "settings put system peak_refresh_rate $hz; settings put system min_refresh_rate $hz"
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    fun resetRefresh(backend: Backend): ExecResult {
        val cmd = "settings delete system peak_refresh_rate; settings delete system min_refresh_rate"
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    // --- advanced ---

    fun setFontScale(backend: Backend, scale: Float): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("settings", "put", "system", "font_scale", scale.toString()))

    fun setAnimScale(backend: Backend, scale: Float): ExecResult {
        val cmd = "settings put global window_animation_scale $scale; " +
            "settings put global transition_animation_scale $scale; " +
            "settings put global animator_duration_scale $scale"
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    // --- boot persistence ---
    //
    // Only the COLOR MATRIX needs re-applying on boot: the SurfaceFlinger transform
    // is runtime-only and resets to identity each boot. DPI (display_density_forced),
    // resolution (display size override) and refresh (peak/min_refresh_rate) all
    // persist on their own, so we deliberately do NOT touch them here.
    //
    // Preferred path = a Magisk-style service.d script (module-grade: survives
    // force-stop, no background limits, applies early). The app writes/removes it
    // itself — the user installs no module. It reads the saved matrix params from a
    // conf file so the script body stays static. When service.d isn't available
    // (non-Magisk root), BootReceiver is the fallback.

    const val CONF_DIR = "/data/adb/pocketfit"
    const val CONF = "$CONF_DIR/color.conf"

    fun serviceDAvailable(backend: Backend): Boolean =
        PrivilegeRunner.runPrivileged(
            backend, listOf("sh", "-c", "test -d /data/adb/service.d && echo yes"),
        ).output.trim() == "yes"

    fun bootScriptInstalled(backend: Backend): Boolean =
        PrivilegeRunner.runPrivileged(
            backend, listOf("sh", "-c", "test -f $BOOT_SCRIPT && echo yes"),
        ).output.trim() == "yes"

    /** Persist the color params + install the service.d re-apply script. */
    fun writeBootScript(ctx: Context, backend: Backend, s: DisplayPrefs.State): ExecResult {
        if (s.color.isNeutral) return removeBootScript(backend)
        val staged = AssetTools.writeScript(ctx, "pocketfit-color.sh", bootScript(ctx.packageName))
        val args = s.color.helperArgs()
        val cmd = buildString {
            append("mkdir -p $CONF_DIR && ")
            append("printf '%s' '$args' > $CONF && ")
            append("mkdir -p /data/adb/service.d && ")
            append("cp ${staged.absolutePath} $BOOT_SCRIPT && chmod 0755 $BOOT_SCRIPT")
        }
        return PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", cmd))
    }

    fun removeBootScript(backend: Backend): ExecResult =
        PrivilegeRunner.runPrivileged(backend, listOf("sh", "-c", "rm -f $BOOT_SCRIPT $CONF"))

    private fun bootScript(pkg: String): String = """
        #!/system/bin/sh
        # Pocket FIT Toolbox — re-apply the screen color matrix on boot.
        # Managed by the app; manual edits are overwritten.
        CONF=$CONF
        while [ "${'$'}(getprop sys.boot_completed)" != "1" ]; do sleep 2; done
        sleep 4
        [ -f "${'$'}CONF" ] || exit 0
        ARGS=${'$'}(cat "${'$'}CONF")
        APK=${'$'}(pm path $pkg 2>/dev/null | sed -n 's/^package://p' | head -n1)
        [ -n "${'$'}APK" ] && CLASSPATH=${'$'}APK app_process /system/bin $HELPER ${'$'}ARGS
    """.trimIndent()
}
