package com.the412banner.pocketfit.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import com.the412banner.pocketfit.core.PrivilegeRunner.ExecResult
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Keeps the app current with its own GitHub releases.
 *
 * IMPORTANT: a real in-place update (`pm install -r`, or the package installer)
 * requires the downloaded APK to share BOTH the installed app's package id AND its
 * signing certificate. That means CI must publish a RELEASE APK signed with a stable
 * keystore (see build-app.yml / RELEASE_SIGNING note). Debug-signed CI artifacts will
 * install side-by-side / fail signature checks, so self-update won't cross that line
 * until release signing is wired.
 */
object Updater {

    const val RELEASES_API =
        "https://api.github.com/repos/The412Banner/Ayaneo-PocketFit-tools/releases/latest"
    const val RELEASES_PAGE =
        "https://github.com/The412Banner/Ayaneo-PocketFit-tools/releases/latest"

    data class Release(
        val tag: String,
        val versionName: String,   // tag without a leading "v"
        val apkUrl: String?,
        val pageUrl: String,
        val notes: String,
    )

    /** Fetch the latest release. Returns null on any network/parse failure. */
    fun fetchLatest(): Release? {
        return try {
            val json = httpGet(RELEASES_API) ?: return null
            val o = JSONObject(json)
            val tag = o.getString("tag_name")
            val page = o.optString("html_url", RELEASES_PAGE)
            val notes = o.optString("body", "")
            var apk: String? = null
            val assets = o.optJSONArray("assets")
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk", true)) {
                    apk = a.optString("browser_download_url"); break
                }
            }
            Release(tag = tag, versionName = tag.trimStart('v', 'V'), apkUrl = apk, pageUrl = page, notes = notes)
        } catch (e: Exception) {
            null
        }
    }

    /** True when [remoteTag] semver-compares strictly newer than [localVersion]. */
    fun isNewer(remoteTag: String, localVersion: String): Boolean =
        semverCompare(remoteTag.trimStart('v', 'V'), localVersion.trimStart('v', 'V')) > 0

    private fun semverCompare(a: String, b: String): Int {
        val pa = a.substringBefore('-').split('.')
        val pb = b.substringBefore('-').split('.')
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i)?.toIntOrNull() ?: 0
            val y = pb.getOrNull(i)?.toIntOrNull() ?: 0
            if (x != y) return x - y
        }
        return 0
    }

    /** Download [url] into cacheDir/update.apk. Returns the file or null. */
    fun download(ctx: Context, url: String): File? = try {
        val out = File(ctx.cacheDir, "update.apk")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 20000
            readTimeout = 60000
            setRequestProperty("User-Agent", "PocketFit-Toolbox")
        }
        conn.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
        conn.disconnect()
        if (out.length() > 0) out else null
    } catch (e: Exception) {
        null
    }

    /** Silent install via root. The apk must be readable by the shell user. */
    fun installRoot(backend: Backend, apk: File): ExecResult {
        apk.setReadable(true, false)
        return PrivilegeRunner.runPrivileged(backend, listOf("pm", "install", "-r", apk.absolutePath))
    }

    /** Non-root fallback: hand the apk to the system package installer. */
    fun installIntent(ctx: Context, apk: File) {
        val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PocketFit-Toolbox")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        return try {
            if (conn.responseCode != 200) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
