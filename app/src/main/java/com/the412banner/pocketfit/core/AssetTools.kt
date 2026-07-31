package com.the412banner.pocketfit.core

import android.content.Context
import androidx.core.content.FileProvider
import android.content.Intent
import android.net.Uri
import java.io.File

/** Bundled asset names (see app/src/main/assets). */
object Bundled {
    const val MAGISK_PAYLOAD = "magisk29.tgz"
    const val MAGISK_APK = "Magisk-v29.0.apk"
    const val SCENE_APK = "scene_9.4.7.apk"
    const val BATTERYLOG_APK = "batterylog_1.6.0.apk"
    const val BOOTLOOP_ZIP = "YetAnotherBootloopProtector-21-4.4.zip"
    const val LMKD_CUSHION_ZIP = "lmkd_cushion-v1.0.zip"
}

object AssetTools {

    /** Copy a bundled asset into [Context.filesDir], returning the extracted file. */
    fun extract(ctx: Context, assetName: String): File {
        val out = File(ctx.filesDir, assetName)
        if (!out.exists() || out.length() == 0L) {
            ctx.assets.open(assetName).use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
        }
        return out
    }

    /** Write [content] to a script file in filesDir and mark it executable. */
    fun writeScript(ctx: Context, name: String, content: String): File {
        val f = File(ctx.filesDir, name)
        f.writeText(content)
        f.setExecutable(true, false)
        f.setReadable(true, false)
        return f
    }

    /** Launch the system package installer for a bundled APK asset. */
    fun installApk(ctx: Context, assetName: String) {
        val apk = extract(ctx, assetName)
        val uri: Uri = FileProvider.getUriForFile(
            ctx, "${ctx.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    /** Share/export a bundled file (e.g. the bootloop module zip) so the user can flash it. */
    fun shareFile(ctx: Context, assetName: String) {
        val f = extract(ctx, assetName)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(intent, "Send module to Magisk").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun openUrl(ctx: Context, url: String) {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
