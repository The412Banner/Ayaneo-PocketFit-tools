package com.the412banner.pocketfit.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.the412banner.pocketfit.core.DisplayController
import com.the412banner.pocketfit.core.DisplayPrefs
import com.the412banner.pocketfit.core.PrivilegeRunner

/**
 * Fallback re-apply of the screen color matrix on boot, for root setups WITHOUT a
 * /data/adb/service.d (non-Magisk). When the service.d script is present it owns the
 * job and this receiver stands down, so the matrix is never applied twice.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val ctx = context.applicationContext
        val state = DisplayPrefs.load(ctx)
        if (!state.applyOnBoot || state.color.isNeutral) return

        val pending = goAsync()
        Thread {
            try {
                val backend = PrivilegeRunner.detect()
                if (backend != PrivilegeRunner.Backend.NONE &&
                    !DisplayController.bootScriptInstalled(backend)
                ) {
                    DisplayController.applyColor(ctx, backend, state.color)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
