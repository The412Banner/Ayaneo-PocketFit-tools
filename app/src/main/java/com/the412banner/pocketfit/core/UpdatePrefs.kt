package com.the412banner.pocketfit.core

import android.content.Context

/** Auto-update preference + cached last-check result. */
object UpdatePrefs {

    private const val FILE = "updater"

    private fun p(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun autoUpdate(ctx: Context): Boolean = p(ctx).getBoolean("auto", false)
    fun setAutoUpdate(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("auto", on).apply()

    /** Tag the user dismissed the banner for (so we don't nag for the same release). */
    fun dismissedTag(ctx: Context): String? = p(ctx).getString("dismissed", null)
    fun setDismissedTag(ctx: Context, tag: String) = p(ctx).edit().putString("dismissed", tag).apply()

    fun cachedTag(ctx: Context): String? = p(ctx).getString("cachedTag", null)
    fun setCachedTag(ctx: Context, tag: String) = p(ctx).edit().putString("cachedTag", tag).apply()
}
