package com.the412banner.pocketfit.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.core.ColorSettings
import com.the412banner.pocketfit.ui.DisplayUiState
import com.the412banner.pocketfit.ui.DisplayViewModel
import com.the412banner.pocketfit.ui.components.*
import com.the412banner.pocketfit.ui.theme.Mono

@Composable
fun DisplayScreen(wide: Boolean) {
    val vm: DisplayViewModel = viewModel()
    val s by vm.state.collectAsStateWithLifecycle()

    // Re-detect root each time the screen is entered so controls flip live once su is granted.
    LaunchedEffect(Unit) { vm.recheck() }

    ScreenColumn {
        if (!s.canOperate) Banner(Tone.ERR, Icons.Rounded.Lock, "No root found", "Root the device first (Root tab), then reopen this screen.")
        Banner(Tone.INFO, Icons.Rounded.Info, "Safe preview", "Colour, DPI and resolution revert after 10 seconds unless you tap Keep.")
        s.message?.let { Banner(Tone.PRIMARY, Icons.Rounded.CheckCircle, null, it) }

        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { ColorSection(vm, s) }
                Column(Modifier.weight(1f)) {
                    ScalingSection(vm, s)
                    RefreshSection(vm, s)
                    AdvancedSection(vm, s)
                    BootSection(vm, s)
                }
            }
        } else {
            ColorSection(vm, s)
            ScalingSection(vm, s)
            RefreshSection(vm, s)
            AdvancedSection(vm, s)
            BootSection(vm, s)
        }
    }

    // 10 s auto-revert confirm
    s.pending?.let { p ->
        AppDialog(
            onDismissRequest = { vm.revertNow() },
            icon = { Icon(Icons.Rounded.Timer, null) },
            title = { Text("Keep “${p.label}”?") },
            text = {
                Text(
                    "Reverting in ${p.secondsLeft}s. Screenshots can't show colour changes, so check the screen with your eyes. " +
                        "If it looks wrong, tap Revert or just wait.",
                )
            },
            confirmButton = { Button(onClick = { vm.keep() }) { Text("Keep") } },
            dismissButton = { OutlinedButton(onClick = { vm.revertNow() }) { Text("Revert now (${p.secondsLeft}s)") } },
        )
    }
}

@Composable
private fun ColorSection(vm: DisplayViewModel, s: DisplayUiState) {
    SectionTitle("Screen colour")
    AppCard {
        Muted("Presets fill the sliders. Colour resets at restart unless Apply on boot is on.")
        FlowRow(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ColorSettings.PRESETS.forEach { (name, preset) ->
                FilterChip(
                    selected = s.color == preset,
                    onClick = { vm.editColor(preset) },
                    enabled = s.canOperate,
                    label = { Text(name, fontSize = 12.5.sp) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        ValueSlider("Saturation", s.color.saturation, 0.0f, 2.0f, enabled = s.canOperate) { vm.editColor(s.color.copy(saturation = it)) }
        ValueSlider("Contrast", s.color.contrast, 0.5f, 1.5f, enabled = s.canOperate) { vm.editColor(s.color.copy(contrast = it)) }
        ValueSlider("Red gain", s.color.rGain, 0.5f, 1.5f, enabled = s.canOperate) { vm.editColor(s.color.copy(rGain = it)) }
        ValueSlider("Green gain", s.color.gGain, 0.5f, 1.5f, enabled = s.canOperate) { vm.editColor(s.color.copy(gGain = it)) }
        ValueSlider("Blue gain", s.color.bGain, 0.5f, 1.5f, enabled = s.canOperate) { vm.editColor(s.color.copy(bGain = it)) }
        ValueSlider("Warmth", s.color.warmth, -1.0f, 1.0f, enabled = s.canOperate) { vm.editColor(s.color.copy(warmth = it)) }
        ApplyResetRow(s.canOperate && !s.busy && s.pending == null, vm::applyColor, vm::resetColor)
    }
}

@Composable
private fun ScalingSection(vm: DisplayViewModel, s: DisplayUiState) {
    SectionTitle("Scaling")
    AppCard {
        MonoText("Physical ${s.facts.physicalW}×${s.facts.physicalH} @ ${s.facts.physicalDensity} dpi")
        Spacer(Modifier.height(6.dp))
        ValueSlider("Density (dpi)", (s.densityDpi ?: s.facts.physicalDensity).toFloat(), 300f, 560f, steps = 51, enabled = s.canOperate) {
            vm.editDensity(it.toInt())
        }
        Text("Resolution scale", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ScrollRow {
            Segmented(
                listOf(100, 85, 75, 67, 50).map { it.toString() to if (it == 100) "Native" else "$it%" },
                s.sizeScale.toString(), { vm.editSizeScale(it.toInt()) }, enabled = s.canOperate,
            )
        }
        ApplyResetRow(s.canOperate && !s.busy && s.pending == null, vm::applyScaling, vm::resetScaling)
    }
}

@Composable
private fun RefreshSection(vm: DisplayViewModel, s: DisplayUiState) {
    SectionTitle("Refresh rate")
    AppCard {
        Muted("Force or cap the panel. Auto is adaptive.")
        ScrollRow {
            Segmented(
                listOf("auto" to "Auto") + s.facts.refreshRates.map { it.toString() to "$it Hz" },
                s.refreshHz?.toString() ?: "auto", { vm.setRefresh(it.toIntOrNull()) }, enabled = s.canOperate && !s.busy,
            )
        }
    }
}

@Composable
private fun AdvancedSection(vm: DisplayViewModel, s: DisplayUiState) {
    SectionTitle("Advanced")
    AppCard {
        ValueSlider("Font scale", s.fontScale, 0.80f, 1.30f, steps = 9, enabled = s.canOperate, onChangeFinished = { vm.setFontScale() }) {
            vm.editFontScaleLive(it)
        }
        Text("Animations", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val anims = listOf(0f to "Off", 0.5f to "0.5×", 1f to "1×")
        ScrollRow {
            Segmented(
                anims.mapIndexed { i, a -> i.toString() to a.second },
                anims.indexOfFirst { it.first == s.animScale }.toString(),
                { vm.setAnimScale(anims[it.toInt()].first) }, enabled = s.canOperate && !s.busy,
            )
        }
    }
}

@Composable
private fun BootSection(vm: DisplayViewModel, s: DisplayUiState) {
    SectionTitle("Apply on boot")
    AppCard {
        FitRow(
            control = { Switch(checked = s.applyOnBoot, onCheckedChange = { vm.setApplyOnBoot(it) }, enabled = s.canOperate && !s.busy) },
            controlWidth = 60.dp,
            lead = { LeadIcon(Icons.Rounded.RestartAlt) },
        ) {
            TitleDesc(
                "Re-apply kept colour each boot",
                "Writes a Magisk service.d script. Density, resolution and refresh persist on their own; colour does not.",
            )
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ScrollRow(content: @Composable () -> Unit) {
    Row(Modifier.padding(top = 6.dp, bottom = 4.dp).horizontalScroll(rememberScrollState())) { content() }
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(String.format("%.2f", value), fontFamily = Mono, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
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
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BusyButton("Reset", Icons.Rounded.RestartAlt, onReset, Modifier.weight(1f), enabled = enabled, style = "outline")
        BusyButton("Apply", Icons.Rounded.Check, onApply, Modifier.weight(1f), enabled = enabled)
    }
}
