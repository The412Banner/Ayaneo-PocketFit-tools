package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.the412banner.pocketfit.core.RootFlow
import com.the412banner.pocketfit.ui.ToolboxViewModel
import com.the412banner.pocketfit.ui.UiState
import com.the412banner.pocketfit.ui.components.*
import com.the412banner.pocketfit.ui.theme.LocalExtra

@Composable
fun RootScreen(vm: ToolboxViewModel, state: UiState, wide: Boolean) {
    val x = LocalExtra.current
    val canOp = state.status?.canOperate == true
    var confirm by remember { mutableStateOf(false) }

    TwoPane(wide, left = {
        Banner(
            Tone.WARN, Icons.Rounded.Warning, "Flashes your active slot",
            "Writes a patched init_boot. Have boot backups and Magisk v29 installed first.",
        )
        SectionTitle("Payload source")
        AppCard {
            RootFlow.Source.entries.forEach { src ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .selectable(selected = state.rootSource == src, onClick = { vm.setSource(src) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.rootSource == src, onClick = { vm.setSource(src) })
                    Text(src.label, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
                }
            }
        }
        AppCard {
            FitRow(
                control = { BusyButton("Patch & Root", Icons.Rounded.Shield, { confirm = true }, busy = state.busy, enabled = canOp, danger = true) },
                controlWidth = 160.dp,
                lead = { LeadIcon(Icons.Rounded.Shield, Tone.WARN) },
            ) { TitleDesc("Patch & Root", "Patches init_boot with Magisk and flashes it (OKEY method).") }
        }
        if (!canOp) NoPrivilegeBanner()
        if (state.lastSucceeded == true && !state.busy) {
            Banner(Tone.OK, Icons.Rounded.CheckCircle, "Patched & flashed", "Reboot, then open Magisk and choose Update to finish.") {
                Button(onClick = vm::reboot) {
                    Icon(Icons.Rounded.RestartAlt, null, Modifier.padding(end = 8.dp))
                    Text("Reboot now")
                }
            }
        }
    }, right = { fill -> ToolConsole(state, fill, vm::clearLog) })

    if (confirm) AppDialog(
        onDismissRequest = { confirm = false },
        icon = { Icon(Icons.Rounded.Warning, null, tint = x.err) },
        title = { Text("Root now?") },
        text = { Text("This will modify your boot partition.") },
        confirmButton = {
            Button(
                onClick = { confirm = false; vm.runRoot() }, enabled = !state.busy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Yes, root now") }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}
