package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.the412banner.pocketfit.ui.ToolboxViewModel
import com.the412banner.pocketfit.ui.UiState
import com.the412banner.pocketfit.ui.components.*

@Composable
fun BackupScreen(vm: ToolboxViewModel, state: UiState, wide: Boolean) {
    val canOp = state.status?.canOperate == true
    TwoPane(wide, left = {
        Banner(Tone.WARN, Icons.Rounded.Warning, "Do this before rooting", "You need these images to restore stock or to take firmware updates.")
        AppCard {
            FitRow(
                control = { BusyButton("Back up", Icons.Rounded.Save, vm::runBackup, busy = state.busy, enabled = canOp) },
                controlWidth = 130.dp,
                lead = { LeadIcon(Icons.Rounded.Save, Tone.PRIMARY) },
            ) { TitleDesc("Back up boot images", "Dumps boot_a/b and init_boot_a/b with timestamped names.") }
            MonoText("/sdcard/bootbackup", Modifier.padding(top = 10.dp))
            MonoText("Copy the files somewhere safe off the device.")
        }
        if (!canOp) NoPrivilegeBanner()
    }, right = { fill -> ToolConsole(state, fill, vm::clearLog) })
}
