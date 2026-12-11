package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import com.the412banner.pocketfit.ui.ToolboxViewModel
import com.the412banner.pocketfit.ui.UiState
import com.the412banner.pocketfit.ui.UpdateUiState
import com.the412banner.pocketfit.ui.components.*
import com.the412banner.pocketfit.ui.theme.LocalExtra

private data class TileData(val icon: ImageVector, val label: String, val value: String, val detail: String?, val tone: Tone?)

@Composable
fun StatusScreen(vm: ToolboxViewModel, state: UiState, wide: Boolean) {
    val ctx = LocalContext.current
    val x = LocalExtra.current
    val s = state.status
    val u = state.update
    ScreenColumn {
        // device hero
        Surface(
            Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, x.outlineV), color = x.surf2,
        ) {
            Box(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, x.surf2)))) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LeadIcon(Icons.Rounded.VideogameAsset, Tone.PRIMARY, 48)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s?.model ?: "Reading device status…", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            if (s != null) Text("Android ${s.androidRelease} · API ${s.sdk}", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (s != null) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToneChip("Slot ${s.slot}", Tone.NEUTRAL)
                        ToneChip(s.privilegeLabel, if (s.canOperate) Tone.OK else Tone.ERR, if (s.canOperate) Icons.Rounded.Check else Icons.Rounded.Warning, wrap = true)
                    }
                }
            }
        }

        if (u.available && !u.dismissed) {
            Banner(
                Tone.PRIMARY, Icons.Rounded.SystemUpdate, "Update available · ${u.latestTag ?: ""}",
                "Installed v${u.currentVersion}." + (u.installMessage?.let { " $it" } ?: ""),
            ) {
                Button(onClick = vm::installUpdate, enabled = !u.installing) { Text(if (u.installing) "Working…" else "Update now") }
                FilledTonalButton(onClick = { AssetTools.openUrl(ctx, u.releaseUrl) }) { Text("What's changed") }
                TextButton(onClick = vm::dismissUpdate) { Text("Dismiss") }
            }
        }
        Banner(Tone.WARN, Icons.Rounded.Warning, null, "Rooting may void your warranty and can brick a device. Back up your boot images first.")
        if (s != null && !s.canOperate) NoPrivilegeBanner()

        SectionTitle("Status")
        val tiles = listOf(
            TileData(
                Icons.Rounded.Shield, "Privilege",
                when (s?.backend) { Backend.ROOT -> "Rooted"; Backend.XSU -> "Pre-root"; Backend.NONE -> "None"; null -> "…" },
                when (s?.backend) { Backend.ROOT -> "su available"; Backend.XSU -> "vendor xsu available"; Backend.NONE -> "no backend found"; null -> null },
                when (s?.backend) { Backend.ROOT, Backend.XSU -> Tone.OK; Backend.NONE -> Tone.ERR; null -> null },
            ),
            TileData(
                Icons.Rounded.Security, "Magisk",
                if (s == null) "…" else if (s.magiskInstalled) "Installed" else "Not installed",
                s?.magiskVersion, if (s?.magiskInstalled == true) Tone.OK else null,
            ),
            TileData(Icons.Rounded.ViewStream, "Active boot slot", s?.slot ?: "…", null, null),
            TileData(Icons.Rounded.Android, "Android", s?.androidRelease ?: "…", s?.let { "API ${it.sdk}" }, null),
            TileData(
                Icons.Rounded.Memory, "lmkd Cushion",
                if (s == null) "…" else if (s.lmkdCushionInstalled) "Installed" else "Not installed",
                "Magisk module", if (s?.lmkdCushionInstalled == true) Tone.OK else null,
            ),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = gridColumns(maxWidth, 165.dp, 5)
            Column {
                tiles.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t -> StatusTile(t.icon, t.label, t.value, t.detail, t.tone, Modifier.weight(1f)) }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { OrderSection() }
                Column(Modifier.weight(1f)) { UpdateSection(vm, u) }
            }
        } else {
            OrderSection()
            UpdateSection(vm, u)
        }
    }
}

@Composable
private fun OrderSection() {
    SectionTitle("Recommended order")
    AppCard {
        listOf(
            "Backup: save boot images",
            "Apps: install Magisk v29",
            "Root: patch and flash, then reboot",
            "Magisk: tap Update to finish setup",
        ).forEachIndexed { i, t ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                Spacer(Modifier.width(10.dp))
                Text(t, fontSize = 13.5.sp)
            }
        }
    }
}

@Composable
private fun UpdateSection(vm: ToolboxViewModel, u: UpdateUiState) {
    SectionTitle("App updates")
    AppCard {
        KeyVal("Installed", "v${u.currentVersion}")
        KeyVal("Latest", u.latestTag ?: "—")
        Spacer(Modifier.height(8.dp))
        FitRow(
            control = { Switch(checked = u.autoUpdate, onCheckedChange = vm::setAutoUpdate) },
            controlWidth = 60.dp,
        ) { TitleDesc("Auto-update", "Root only. New releases install silently; off shows a banner instead.") }
        Spacer(Modifier.height(10.dp))
        BusyButton("Check for updates", Icons.Rounded.Refresh, vm::checkForUpdates, busy = u.checking, style = "tonal")
    }
}
