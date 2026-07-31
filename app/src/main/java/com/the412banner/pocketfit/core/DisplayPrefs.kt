package com.the412banner.pocketfit.core

import android.content.Context

/**
 * Persists the last KEPT display settings (only settings the user confirmed via
 * the 10s auto-revert are written here). Plain SharedPreferences — no schema, no
 * migrations, survives updates.
 */
object DisplayPrefs {

    data class State(
        val color: ColorSettings = ColorSettings(),
        val densityDpi: Int? = null,   // null = system default
        val sizeWxH: String? = null,   // null = system default, else "1080x1920"
        val refreshHz: Int? = null,    // null = auto
        val applyOnBoot: Boolean = false,
    )

    private const val FILE = "display_tool"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(ctx: Context): State {
        val p = prefs(ctx)
        return State(
            color = ColorSettings(
                saturation = p.getFloat("sat", 1f),
                contrast = p.getFloat("contrast", 1f),
                rGain = p.getFloat("rgain", 1f),
                gGain = p.getFloat("ggain", 1f),
                bGain = p.getFloat("bgain", 1f),
                warmth = p.getFloat("warmth", 0f),
            ),
            densityDpi = p.getInt("density", -1).takeIf { it > 0 },
            sizeWxH = p.getString("size", null),
            refreshHz = p.getInt("refresh", -1).takeIf { it > 0 },
            applyOnBoot = p.getBoolean("applyOnBoot", false),
        )
    }

    fun save(ctx: Context, s: State) {
        prefs(ctx).edit().apply {
            putFloat("sat", s.color.saturation)
            putFloat("contrast", s.color.contrast)
            putFloat("rgain", s.color.rGain)
            putFloat("ggain", s.color.gGain)
            putFloat("bgain", s.color.bGain)
            putFloat("warmth", s.color.warmth)
            if (s.densityDpi != null) putInt("density", s.densityDpi) else remove("density")
            if (s.sizeWxH != null) putString("size", s.sizeWxH) else remove("size")
            if (s.refreshHz != null) putInt("refresh", s.refreshHz) else remove("refresh")
            putBoolean("applyOnBoot", s.applyOnBoot)
        }.apply()
    }
}
