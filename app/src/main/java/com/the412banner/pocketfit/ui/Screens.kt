package com.the412banner.pocketfit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.core.Bundled
import com.the412banner.pocketfit.core.RootFlow

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
internal fun ScreenColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
internal fun TitleCard(title: String, subtitle: String? = null) {
    Column {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF9FB0C0))
        }
    }
}

@Composable
internal fun InfoCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
internal fun KeyVal(k: String, v: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = Color(0xFF9FB0C0))
        Text(v, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
internal fun WarningBanner(text: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF3A2A00)),
    ) {
        Text(
            "⚠  $text",
            Modifier.padding(14.dp),
            color = Color(0xFFFFD27A),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun LogConsole(lines: List<String>, busy: Boolean, success: Boolean?) {
    if (lines.isEmpty() && !busy) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Console", fontWeight = FontWeight.Bold)
                if (busy) CircularProgressIndicator(Modifier.height(16.dp), strokeWidth = 2.dp)
            }
            Divider(Modifier.padding(vertical = 6.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
                    .background(Color(0xFF05080B), RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                lines.forEach {
                    Text(
                        it,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (it.startsWith("FAILED") || it.startsWith("ERROR"))
                            Color(0xFFFF6B6B) else Color(0xFFB8E6C8),
                    )
                }
            }
            if (success != null) {
                Spacer(Modifier.fillMaxWidth().height(8.dp))
                Text(
                    if (success) "✓ Completed successfully" else "✗ Finished with errors — review the log above",
                    color = if (success) Color(0xFF33D17A) else Color(0xFFFF6B6B),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun NoPrivilegeNotice() {
    WarningBanner(
        "No privilege backend detected. On a stock Pocket FIT this app needs the vendor " +
            "/product/bin/xsu helper (present out of the box). If you've already rooted, grant " +
            "this app Magisk superuser access, then pull-to-refresh on Status."
    )
}

// ---------------------------------------------------------------------------
// Status
// ---------------------------------------------------------------------------

@Composable
fun StatusScreen(
    modifier: Modifier,
    state: UiState,
    onRefresh: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
    onOpenReleases: () -> Unit,
) {
    val s = state.status
    ScreenColumn(modifier) {
        TitleCard("Pocket FIT Toolbox", "Root & recovery kit for the AYANEO Konkr Pocket FIT")
        UpdateBanner(state.update, onInstallUpdate, onDismissUpdate, onOpenReleases)
        WarningBanner("Rooting may void your warranty and can brick a device. Back up your boot images FIRST.")
        if (s == null) {
            InfoCard { Text("Reading device status…") }
        } else {
            InfoCard {
                KeyVal("Device", s.model)
                KeyVal("Android", "${s.androidRelease} (API ${s.sdk})")
                KeyVal("Active boot slot", s.slot)
                Divider(Modifier.padding(vertical = 4.dp))
                KeyVal(
                    "Privilege", s.privilegeLabel,
                    valueColor = if (s.canOperate) Color(0xFF33D17A) else Color(0xFFFF6B6B),
                )
                KeyVal(
                    "Magisk",
                    if (s.magiskInstalled) "Installed ${s.magiskVersion ?: ""}" else "Not installed",
                )
            }
            if (!s.canOperate) NoPrivilegeNotice()
        }
        OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh status") }
        InfoCard {
            Text("Recommended order", fontWeight = FontWeight.Bold)
            Text("1.  Backup tab → save boot images", color = Color(0xFF9FB0C0))
            Text("2.  Apps tab → install Magisk v29", color = Color(0xFF9FB0C0))
            Text("3.  Root tab → patch & flash, then reboot", color = Color(0xFF9FB0C0))
            Text("4.  Open Magisk → Update for full setup", color = Color(0xFF9FB0C0))
        }

        UpdateSettingsCard(state.update, onCheckUpdate, onAutoUpdate)
    }
}

@Composable
private fun UpdateBanner(
    u: UpdateUiState,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenReleases: () -> Unit,
) {
    if (!u.available || u.dismissed) return
    Card(
        Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Color(0xFF10231A)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Update available — ${u.latestTag}", fontWeight = FontWeight.Bold, color = Color(0xFF6FE0A6))
            Text("You're on v${u.currentVersion}.", color = Color(0xFF9FB0C0))
            u.installMessage?.let { Text(it, color = Color(0xFF9FB0C0)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenReleases, modifier = Modifier.weight(1f)) { Text("What's changed") }
                Button(
                    onClick = onInstall,
                    enabled = !u.installing,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF33D17A)),
                ) { Text(if (u.installing) "Working…" else "Update now") }
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Dismiss") }
        }
    }
}

@Composable
private fun UpdateSettingsCard(
    u: UpdateUiState,
    onCheck: () -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
) {
    InfoCard {
        Text("App updates", fontWeight = FontWeight.Bold)
        KeyVal("Installed", "v${u.currentVersion}")
        KeyVal("Latest", u.latestTag ?: "—")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Auto-update", fontWeight = FontWeight.SemiBold)
                Text(
                    "When on (root only), the newest release is downloaded and installed " +
                        "silently. When off, you just get the banner above.",
                    color = Color(0xFF9FB0C0),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(checked = u.autoUpdate, onCheckedChange = onAutoUpdate)
        }
        OutlinedButton(onClick = onCheck, enabled = !u.checking, modifier = Modifier.fillMaxWidth()) {
            Text(if (u.checking) "Checking…" else "Check for updates")
        }
    }
}

// ---------------------------------------------------------------------------
// Backup
// ---------------------------------------------------------------------------

@Composable
fun BackupScreen(modifier: Modifier, state: UiState, onBackup: () -> Unit, onClear: () -> Unit) {
    ScreenColumn(modifier) {
        TitleCard("Boot Backup", "Dumps boot_a/b and init_boot_a/b to /sdcard/bootbackup")
        WarningBanner("Do this BEFORE rooting. You need these images to restore stock or to take future firmware updates.")
        InfoCard {
            Text("Saves to: /sdcard/bootbackup", color = Color(0xFF9FB0C0))
            Text("Filenames are timestamped; copy them somewhere safe off-device.", color = Color(0xFF9FB0C0))
        }
        Button(
            onClick = onBackup,
            enabled = state.status?.canOperate == true && !state.busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (state.busy) "Working…" else "Back up boot images") }
        if (state.status?.canOperate != true) NoPrivilegeNotice()
        LogConsole(state.log, state.busy, state.lastSucceeded)
        if (state.log.isNotEmpty() && !state.busy) {
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text("Clear log") }
        }
    }
}

// ---------------------------------------------------------------------------
// Root
// ---------------------------------------------------------------------------

@Composable
fun RootScreen(
    modifier: Modifier,
    state: UiState,
    onSource: (RootFlow.Source) -> Unit,
    onRoot: () -> Unit,
    onReboot: () -> Unit,
    onClear: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    ScreenColumn(modifier) {
        TitleCard("Root", "Patch init_boot with Magisk and flash it (OKEY method)")
        WarningBanner("This flashes a patched init_boot to your ACTIVE slot. Make sure you have boot backups and Magisk v29 installed first.")

        InfoCard {
            Text("Payload source", fontWeight = FontWeight.Bold)
            RootFlow.Source.entries.forEach { src ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = state.rootSource == src, onClick = { onSource(src) })
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.rootSource == src, onClick = { onSource(src) })
                    Text(src.label, Modifier.padding(start = 4.dp))
                }
            }
        }

        if (!confirm) {
            Button(
                onClick = { confirm = true },
                enabled = state.status?.canOperate == true && !state.busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8A3D)),
            ) { Text("Patch & Root") }
        } else {
            WarningBanner("Are you sure? This will modify your boot partition.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirm = false }, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = { confirm = false; onRoot() },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B6B)),
                ) { Text("Yes, root now") }
            }
        }

        if (state.status?.canOperate != true) NoPrivilegeNotice()
        LogConsole(state.log, state.busy, state.lastSucceeded)

        if (state.lastSucceeded == true && !state.busy) {
            InfoCard {
                Text("Patched & flashed.", fontWeight = FontWeight.Bold, color = Color(0xFF33D17A))
                Text("Reboot, then open Magisk and choose Update to finish.", color = Color(0xFF9FB0C0))
            }
            Button(
                onClick = onReboot,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF33D17A)),
            ) { Text("Reboot now") }
        }
        if (state.log.isNotEmpty() && !state.busy) {
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text("Clear log") }
        }
    }
}

// ---------------------------------------------------------------------------
// Apps & Modules
// ---------------------------------------------------------------------------

@Composable
fun AppsScreen(
    modifier: Modifier,
    state: UiState,
    onInstallModule: (String) -> Unit,
    onExportModule: (String) -> Unit,
    onClear: () -> Unit,
) {
    val ctx = LocalContext.current
    val canOp = state.status?.canOperate == true
    val enabled = canOp && !state.busy
    ScreenColumn(modifier) {
        TitleCard("Apps & Modules", "Install the bundled helpers")
        if (!canOp) NoPrivilegeNotice()

        AppRow(
            name = "Magisk v29.0",
            desc = "The root manager. Install this BEFORE running the Root tab.",
            installed = state.status?.magiskInstalled == true,
            enabled = enabled,
        ) { AssetTools.installApk(ctx, Bundled.MAGISK_APK) }

        AppRow(
            name = "Scene 9.4.7 Alpha",
            desc = "System tuning & performance utility (com.omarea.vtools). Needs root.",
            installed = false,
            enabled = enabled,
        ) { AssetTools.installApk(ctx, Bundled.SCENE_APK) }

        val batteryLogInstalled = remember {
            runCatching { ctx.packageManager.getPackageInfo("com.the412banner.batterylog.debug", 0) }.isSuccess
        }
        AppRow(
            name = "BatteryLog 1.6.0",
            desc = "Battery discharge monitor & logger with time-range graphs. By The412Banner.",
            installed = batteryLogInstalled,
            enabled = enabled,
        ) { AssetTools.installApk(ctx, Bundled.BATTERYLOG_APK) }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("lmkd Cushion (AYANEO Pocket FIT)  v1.0", fontWeight = FontWeight.Bold)
                    if (state.status?.lmkdCushionInstalled == true) {
                        Text("Installed", color = Color(0xFF33D17A), fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(
                    "Stops low-memory kill-storms from killing your keyboard/launcher. Raises the " +
                        "lmkd cushion so cached apps are evicted earlier. Reversible. By The412Banner.",
                    color = Color(0xFF9FB0C0),
                )
                Button(
                    onClick = { onInstallModule(Bundled.LMKD_CUSHION_ZIP) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.status?.lmkdCushionInstalled == true) "Reinstall module" else "Install module") }
                OutlinedButton(
                    onClick = { onExportModule(Bundled.LMKD_CUSHION_ZIP) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Export module zip") }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("YetAnotherBootloopProtector", fontWeight = FontWeight.Bold)
                Text(
                    "Magisk module that recovers from module-induced bootloops. Send it to the " +
                        "Magisk app and flash from Modules → Install from storage.",
                    color = Color(0xFF9FB0C0),
                )
                OutlinedButton(
                    onClick = { AssetTools.shareFile(ctx, Bundled.BOOTLOOP_ZIP) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Export module zip") }
            }
        }

        LogConsole(state.log, state.busy, state.lastSucceeded)
        if (state.lastSucceeded == true && !state.busy) {
            InfoCard {
                Text("Module flashed.", fontWeight = FontWeight.Bold, color = Color(0xFF33D17A))
                Text("Reboot to apply. Use the Root tab's reboot, or reboot manually.", color = Color(0xFF9FB0C0))
            }
        }
        if (state.log.isNotEmpty() && !state.busy) {
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text("Clear log") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Franco Kernel Manager", fontWeight = FontWeight.Bold)
                Text(
                    "A paid app — not bundled here. Get the genuine version from Google Play.",
                    color = Color(0xFF9FB0C0),
                )
                OutlinedButton(
                    onClick = {
                        AssetTools.openUrl(
                            ctx, "https://play.google.com/store/apps/details?id=com.franco.kernel"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open on Google Play") }
            }
        }
    }
}

@Composable
private fun AppRow(name: String, desc: String, installed: Boolean, enabled: Boolean, onInstall: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name, fontWeight = FontWeight.Bold)
                if (installed) Text("Installed", color = Color(0xFF33D17A), fontWeight = FontWeight.SemiBold)
            }
            Text(desc, color = Color(0xFF9FB0C0))
            Button(onClick = onInstall, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(if (installed) "Reinstall / Update" else "Install")
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Firmware / OTA
// ---------------------------------------------------------------------------

@Composable
fun FirmwareScreen(modifier: Modifier) {
    val ctx = LocalContext.current
    ScreenColumn(modifier) {
        TitleCard("Firmware / OTA", "Official sources for stock firmware")
        WarningBanner("To take an OTA after rooting, first restore your stock boot images (or uninstall Magisk correctly).")
        LinkCard(
            "AYANEO official downloads",
            "Firmware, drivers and full-flash packages.",
            "https://www.ayaneo.com/support/download", ctx,
        )
        LinkCard(
            "KPF Manual OTA (repo)",
            "Per-date manual OTA packages mirrored by The412Banner.",
            "https://github.com/The412Banner/Ayaneo-PocketFit-tools/releases", ctx,
        )
        LinkCard(
            "Root method writeup",
            "Original OKEY root guide by sunflower2333 / kancy.life.",
            "https://kancy.life/2025/11/04/APS_OKEY_ROOT/", ctx,
        )
        LinkCard(
            "Community Discord",
            "Help & discussion.",
            "https://discord.gg/n8S4G2WZQ4", ctx,
        )
    }
}

@Composable
private fun LinkCard(title: String, desc: String, url: String, ctx: android.content.Context) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(desc, color = Color(0xFF9FB0C0))
            OutlinedButton(
                onClick = { AssetTools.openUrl(ctx, url) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Open") }
        }
    }
}
