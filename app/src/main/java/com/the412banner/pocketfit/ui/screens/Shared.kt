package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.the412banner.pocketfit.ui.UiState
import com.the412banner.pocketfit.ui.components.Banner
import com.the412banner.pocketfit.ui.components.Console
import com.the412banner.pocketfit.ui.components.Tone

@Composable
internal fun NoPrivilegeBanner() {
    Banner(
        Tone.WARN, Icons.Rounded.Lock, "No privilege backend",
        "A stock Pocket FIT uses the vendor /product/bin/xsu helper. If already rooted, allow this app in Magisk, then tap Refresh.",
    )
}

/** The shared tool console (Backup, Root and Apps write to the same log). */
@Composable
internal fun ColumnScope.ToolConsole(state: UiState, fill: Boolean, onClear: () -> Unit) {
    Console(
        state.log, "Output", modifier = if (fill) Modifier.weight(1f) else Modifier, height = if (fill) null else 280.dp,
        live = state.busy, success = state.lastSucceeded, onClear = onClear,
    )
}
