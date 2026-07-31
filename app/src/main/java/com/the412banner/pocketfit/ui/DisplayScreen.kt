package com.the412banner.pocketfit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.core.ColorSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayScreen(modifier: Modifier) {
    val vm: DisplayViewModel = viewModel()
    val s by vm.state.collectAsStateWithLifecycle()

    // Re-detect root each time the screen is entered so controls flip live once su is granted.
    LaunchedEffect(Unit) { vm.recheck() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text("Display", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Enrich screen color, rescale the UI, and set refresh rate. Root-only.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!s.canOperate) {
            ToneCard(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Text(
                    "⚠  No root/privilege backend detected. Root the device first (Root tab), " +
                        "then reopen this screen.",
                )
            }
        }

        // Safe-preview note
        ToneCard(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text("Safe preview", fontWeight = FontWeight.Bold)
            Text(
                "Color, DPI and resolution apply with a 10-second countdown — if you don't tap " +
                    "Keep, they auto-revert. Nothing sticks until you confirm.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // ---- Color ----
        SectionCard("Screen Color") {
            Muted(
                "Presets populate the sliders — tune freely, then Apply. Color resets on reboot " +
                    "unless you enable “Apply on boot” below.",
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ColorSettings.PRESETS.forEach { (name, preset) ->
                    FilterChip(
                        selected = s.color == preset,
                        onClick = { vm.editColor(preset) },
                        enabled = s.canOperate,
                        label = { Text(name) },
                    )
                }
            }
            Divider(Modifier.padding(vertical = 2.dp))
            ValueSlider("Saturation", s.color.saturation, 0.0f, 2.0f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(saturation = it))
            }
            ValueSlider("Contrast", s.color.contrast, 0.5f, 1.5f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(contrast = it))
            }
            ValueSlider("Red gain", s.color.rGain, 0.5f, 1.5f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(rGain = it))
            }
            ValueSlider("Green gain", s.color.gGain, 0.5f, 1.5f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(gGain = it))
            }
            ValueSlider("Blue gain", s.color.bGain, 0.5f, 1.5f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(bGain = it))
            }
            ValueSlider("Warmth", s.color.warmth, -1.0f, 1.0f, enabled = s.canOperate) {
                vm.editColor(s.color.copy(warmth = it))
            }
            ApplyResetRow(
                enabled = s.canOperate && !s.busy && s.pending == null,
                onApply = vm::applyColor, onReset = vm::resetColor,
            )
        }

        // ---- Scaling ----
        SectionCard("Scaling  (DPI & Resolution)") {
            Muted("Physical: ${s.facts.physicalW}×${s.facts.physicalH} @ ${s.facts.physicalDensity} dpi")
            ValueSlider("Density (dpi)", (s.densityDpi ?: s.facts.physicalDensity).toFloat(), 300f, 560f, steps = 51, enabled = s.canOperate) {
                vm.editDensity(it.toInt())
            }
            Text("Resolution scale", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100, 85, 75, 67, 50).forEach { pct ->
                    FilterChip(
                        selected = s.sizeScale == pct,
                        onClick = { vm.editSizeScale(pct) },
                        enabled = s.canOperate,
                        label = { Text(if (pct == 100) "Native" else "$pct%") },
                    )
                }
            }
            ApplyResetRow(
                enabled = s.canOperate && !s.busy && s.pending == null,
                onApply = vm::applyScaling, onReset = vm::resetScaling,
            )
        }

        // ---- Refresh ----
        SectionCard("Refresh Rate") {
            Muted("Force or cap the panel. Lower = smoother battery/thermals; Auto = adaptive.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val opts: List<Int?> = listOf(null) + s.facts.refreshRates
                opts.forEach { hz ->
                    FilterChip(
                        selected = s.refreshHz == hz,
                        onClick = { vm.setRefresh(hz) },
                        enabled = s.canOperate && !s.busy,
                        label = { Text(hz?.let { "$it Hz" } ?: "Auto") },
                    )
                }
            }
        }

        // ---- Advanced ----
        SectionCard("Advanced") {
            ValueSlider("Font scale", s.fontScale, 0.80f, 1.30f, steps = 9, enabled = s.canOperate,
                onChangeFinished = { vm.setFontScale() }) {
                vm.editFontScaleLive(it)
            }
            Text("Animations", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0f to "Off", 0.5f to "0.5×", 1f to "1×").forEach { (v, lbl) ->
                    FilterChip(
                        selected = s.animScale == v,
                        onClick = { vm.setAnimScale(v) },
                        enabled = s.canOperate && !s.busy,
                        label = { Text(lbl) },
                    )
                }
            }
        }

        // ---- Boot persistence ----
        SectionCard("Apply on boot") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Re-apply kept color each boot", fontWeight = FontWeight.SemiBold)
                    Muted(
                        "Writes a Magisk service.d script. Density/resolution/refresh already " +
                            "persist on their own; the color matrix does not, so this restores it.",
                    )
                }
                Switch(
                    checked = s.applyOnBoot,
                    onCheckedChange = { vm.setApplyOnBoot(it) },
                    enabled = s.canOperate && !s.busy,
                )
            }
        }

        s.message?.let {
            ToneCard(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Text(it) }
        }
    }

    // ---- 10s auto-revert confirm ----
    s.pending?.let { p ->
        AlertDialog(
            onDismissRequest = { vm.revertNow() },
            title = { Text("Keep “${p.label}”?") },
            text = {
                Text(
                    "Reverting in ${p.secondsLeft}s. Screenshots can't show color changes, so " +
                        "check the screen with your eyes. If it looks wrong, tap Revert (or just " +
                        "wait) — it will snap back to your last kept settings.",
                )
            },
            confirmButton = { Button(onClick = { vm.keep() }) { Text("Keep") } },
            dismissButton = {
                OutlinedButton(onClick = { vm.revertNow() }) { Text("Revert now (${p.secondsLeft}s)") }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Local building blocks — theme-token driven, no hardcoded colors.
// ---------------------------------------------------------------------------

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ToneCard(
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    body: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container, contentColor = content)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { body() }
    }
}

@Composable
private fun Muted(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ValueSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    steps: Int = 0,
    enabled: Boolean = true,
    onChangeFinished: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(String.format("%.2f", value), fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onChange,
            onValueChangeFinished = onChangeFinished,
            valueRange = min..max,
            steps = steps,
            enabled = enabled,
        )
    }
}

@Composable
private fun ApplyResetRow(enabled: Boolean, onApply: () -> Unit, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onReset, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Reset") }
        Button(onClick = onApply, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Apply") }
    }
}
