package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.ui.components.*

private data class Link(val icon: ImageVector, val title: String, val desc: String, val url: String)

private val LINKS = listOf(
    Link(Icons.Rounded.SystemUpdate, "AYANEO official downloads", "Firmware, drivers and full-flash packages.", "https://www.ayaneo.com/support/download"),
    Link(Icons.Rounded.Download, "KPF Manual OTA (repo)", "Per-date manual OTA packages mirrored by The412Banner.", "https://github.com/The412Banner/Ayaneo-PocketFit-tools/releases"),
    Link(Icons.Rounded.Description, "Root method writeup", "Original OKEY root guide by sunflower2333 / kancy.life.", "https://kancy.life/2025/11/04/APS_OKEY_ROOT/"),
    Link(Icons.Rounded.Forum, "Community Discord", "Help and discussion.", "https://discord.gg/n8S4G2WZQ4"),
)

@Composable
fun FirmwareScreen(wide: Boolean) {
    val ctx = LocalContext.current
    ScreenColumn {
        Banner(
            Tone.WARN, Icons.Rounded.Warning, "After rooting",
            "To take an OTA, first restore your stock boot images (or uninstall Magisk correctly).",
        )
        SectionTitle("Sources")
        val cols = if (wide) 2 else 1
        LINKS.chunked(cols).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { l ->
                    AppCard(Modifier.weight(1f)) {
                        FitRow(
                            control = { BusyButton("Open", Icons.Rounded.OpenInNew, { AssetTools.openUrl(ctx, l.url) }, style = "tonal") },
                            lead = { LeadIcon(l.icon) },
                        ) { TitleDesc(l.title, l.desc) }
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
