package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.core.Bundled
import com.the412banner.pocketfit.ui.ToolboxViewModel
import com.the412banner.pocketfit.ui.UiState
import com.the412banner.pocketfit.ui.components.*

@Composable
fun AppsScreen(vm: ToolboxViewModel, state: UiState, wide: Boolean) {
    val ctx = LocalContext.current
    val canOp = state.status?.canOperate == true
    val enabled = canOp && !state.busy
    val magisk = state.status?.magiskInstalled == true
    val lmkd = state.status?.lmkdCushionInstalled == true
    val batteryLogInstalled = remember {
        runCatching { ctx.packageManager.getPackageInfo("com.the412banner.batterylog.debug", 0) }.isSuccess
    }

    TwoPane(wide, left = {
        if (!canOp) NoPrivilegeBanner()

        SectionTitle("Apps")
        ItemCard(Icons.Rounded.Security, "Magisk v29.0", "Root manager. Install it before using the Root tab.", magisk) {
            BusyButton(if (magisk) "Reinstall / Update" else "Install", Icons.Rounded.Download, { AssetTools.installApk(ctx, Bundled.MAGISK_APK) }, enabled = enabled)
        }
        ItemCard(Icons.Rounded.Speed, "Scene 9.4.7 Alpha", "System tuning (com.omarea.vtools). Needs root.", false) {
            BusyButton("Install", Icons.Rounded.Download, { AssetTools.installApk(ctx, Bundled.SCENE_APK) }, enabled = enabled)
        }
        ItemCard(Icons.Rounded.BatteryChargingFull, "BatteryLog 1.6.0", "Battery discharge monitor and logger.", batteryLogInstalled) {
            BusyButton(if (batteryLogInstalled) "Reinstall / Update" else "Install", Icons.Rounded.Download, { AssetTools.installApk(ctx, Bundled.BATTERYLOG_APK) }, enabled = enabled)
        }

        SectionTitle("Magisk modules")
        ItemCard(Icons.Rounded.Memory, "lmkd Cushion v1.0", "Stops low-memory kill-storms from closing your keyboard or launcher. Reversible.", lmkd) {
            BusyButton(if (lmkd) "Reinstall module" else "Install module", Icons.Rounded.Download, { vm.installModule(Bundled.LMKD_CUSHION_ZIP) }, enabled = enabled)
            BusyButton("Export module zip", Icons.Rounded.Share, { vm.exportModule(Bundled.LMKD_CUSHION_ZIP) }, enabled = enabled, style = "outline")
        }
        ItemCard(Icons.Rounded.RestartAlt, "YetAnotherBootloopProtector", "Recovers from module bootloops. Flash it in Magisk: Modules › Install from storage.", false) {
            BusyButton("Export module zip", Icons.Rounded.Share, { AssetTools.shareFile(ctx, Bundled.BOOTLOOP_ZIP) }, enabled = enabled, style = "outline")
        }
        if (state.lastSucceeded == true && !state.busy) {
            Banner(Tone.OK, Icons.Rounded.CheckCircle, "Module flashed", "Reboot to apply (Root tab, or manually).")
        }

        SectionTitle("Not bundled")
        ItemCard(Icons.Rounded.Tune, "Franco Kernel Manager", "Paid app. Get it from Google Play.", false) {
            BusyButton("Open on Google Play", Icons.Rounded.OpenInNew, {
                AssetTools.openUrl(ctx, "https://play.google.com/store/apps/details?id=com.franco.kernel")
            }, style = "outline")
        }
    }, right = { fill -> ToolConsole(state, fill, vm::clearLog) })
}

@Composable
private fun ItemCard(icon: ImageVector, name: String, desc: String, installed: Boolean, buttons: @Composable RowScope.() -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeadIcon(icon, if (installed) Tone.OK else Tone.NEUTRAL)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.Medium)
                Text(desc, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (installed) {
                Spacer(Modifier.width(8.dp))
                ToneChip("Installed", Tone.OK, Icons.Rounded.Check)
            }
        }
        FlowRow(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { buttons() }
    }
}
