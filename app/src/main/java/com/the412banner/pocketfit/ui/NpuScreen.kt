package com.the412banner.pocketfit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.core.Npu
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend

private val Green = Color(0xFF33D17A)
private val Red = Color(0xFFFF6B6B)
private val Dim = Color(0xFF9FB0C0)

@Composable
fun NpuScreen(modifier: Modifier, magiskInstalled: Boolean) {
    val vm: NpuViewModel = viewModel()
    val st by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val s = st.status
    val canOp = st.backend != Backend.NONE
    val idle = st.busy == null
    var ask by remember { mutableStateOf<String?>(null) }

    ScreenColumn(modifier) {
        TitleCard("NPU", "Turn on the Pocket FIT's AI chip")
        if (st.loaded && !canOp) NoPrivilegeNotice()
        if (st.loaded && canOp && !s.supported) {
            WarningBanner(
                "Not supported here: needs a Pocket FIT on kernel ${Npu.KERNEL_OK}. " +
                    "Found ${s.model.ifEmpty { "?" }} / ${s.kernel.ifEmpty { "?" }}. Nothing will be loaded."
            )
        }

        InfoCard {
            KeyVal("NPU", when {
                !st.loaded -> "…"
                s.running -> "On"
                s.npu == "unknown" -> "Unknown"
                else -> "Off"
            }, if (s.running) Green else Color.Unspecified)
            KeyVal("Turns on at every start", s.module.label, if (s.module == Npu.ModuleState.ON) Green else Color.Unspecified)
            st.caps["ARCH_VER"]?.let { KeyVal("Hexagon version", "V" + (it and 0xff).toString(16)) }
            st.caps["HVX_SUPPORT_128B"]?.let { KeyVal("Vector units", it.toString()) }
            st.caps["VTCM_PAGE"]?.let { KeyVal("Fast memory", "${it / (1024 * 1024)} MB") }
            if (s.bootLog.isNotEmpty()) Text("Last start: ${s.bootLog}", color = Dim, fontSize = 12.sp)
        }

        if (canOp && s.supported) {
            if (!s.running) {
                Button(onClick = { ask = "on" }, enabled = idle, modifier = Modifier.fillMaxWidth()) {
                    Text("Turn on now (until restart)")
                }
            }
            when (s.module) {
                Npu.ModuleState.NONE, Npu.ModuleState.OFF, Npu.ModuleState.REMOVING -> {
                    if (magiskInstalled) {
                        Button(onClick = { ask = "module" }, enabled = idle, modifier = Modifier.fillMaxWidth()) {
                            Text("Turn on at every start")
                        }
                    } else {
                        Text("Turning on at every start needs Magisk root (Root tab).", color = Dim, fontSize = 13.sp)
                    }
                }
                Npu.ModuleState.ON, Npu.ModuleState.PENDING -> {
                    OutlinedButton(onClick = { vm.moduleOff() }, enabled = idle, modifier = Modifier.fillMaxWidth()) {
                        Text("Stop turning on at every start")
                    }
                }
            }
        }

        if (canOp) {
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Checks", fontWeight = FontWeight.Bold)
                        val done = st.tests.count { it.state == TestState.PASS || it.state == TestState.FAIL }
                        if (done > 0 && st.busy != "tests") {
                            val pass = st.tests.count { it.state == TestState.PASS }
                            Text("$pass of $done passed", color = if (pass == done) Green else Red, fontSize = 13.sp)
                        }
                    }
                    Button(onClick = { vm.runTests() }, enabled = idle) { Text("Run checks") }
                }
                st.tests.forEach { t ->
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(t.desc, color = Dim, fontSize = 12.sp)
                        }
                        t.ms?.let { Text("$it ms", color = Dim, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(end = 8.dp)) }
                        when (t.state) {
                            TestState.RUNNING -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            TestState.PASS -> Text("✓", color = Green, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            TestState.FAIL -> Text("✗", color = Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            TestState.IDLE -> Text("·", color = Dim, fontSize = 18.sp)
                        }
                    }
                }
                if (!s.running && st.loaded) Text("The NPU is off, so most checks will fail. Turn it on first.", color = Dim, fontSize = 12.sp)
            }
        }

        LogConsole(st.log, st.busy != null, st.lastSucceeded)
        if (st.log.isNotEmpty() && idle) {
            OutlinedButton(onClick = vm::clearLog, modifier = Modifier.fillMaxWidth()) { Text("Clear") }
        }

        InfoCard {
            Text("Good to know", fontWeight = FontWeight.Bold)
            Text(
                "Nothing is flashed. Without the every-start option the NPU is off again after a restart. " +
                    "For AI chat apps based on llama.cpp set GGML_HEXAGON_NHMX=0, or the text comes out as garbage.",
                color = Dim, fontSize = 13.sp,
            )
            TextButton(onClick = { AssetTools.openUrl(ctx, "https://github.com/yantalibal-null/Nexagon-sm8750") }) {
                Text("Method and kernel module: yantalibal-null")
            }
        }
    }

    ask?.let { what ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(if (what == "on") "Turn on the NPU?" else "Turn on at every start?") },
            text = {
                Text(
                    (if (what == "on") "This loads a small kernel module and starts the NPU. It stays on until the next restart."
                    else "This installs a Magisk module that starts the NPU about 10 seconds after every start. If a start ever crashes, the module switches itself off.") +
                        "\n\nTested on one Pocket FIT. If the device freezes, hold the power button about 15 seconds."
                )
            },
            confirmButton = {
                TextButton(onClick = { ask = null; if (what == "on") vm.turnOn() else vm.moduleOn() }) { Text("Turn on") }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } },
        )
    }
}
