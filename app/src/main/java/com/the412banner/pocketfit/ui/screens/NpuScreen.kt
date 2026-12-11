package com.the412banner.pocketfit.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.core.AssetTools
import com.the412banner.pocketfit.core.Npu
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import com.the412banner.pocketfit.ui.NpuTest
import com.the412banner.pocketfit.ui.NpuViewModel
import com.the412banner.pocketfit.ui.TestState
import com.the412banner.pocketfit.ui.components.*
import com.the412banner.pocketfit.ui.theme.LocalExtra
import com.the412banner.pocketfit.ui.theme.Mono

@Composable
fun NpuScreen(wide: Boolean, magiskInstalled: Boolean, refreshTick: Int) {
    val vm: NpuViewModel = viewModel()
    val st by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val x = LocalExtra.current
    val scroll = rememberScrollState()
    val s = st.status
    val canOp = st.backend != Backend.NONE
    val idle = st.busy == null
    val locked = st.loaded && canOp && !s.supported && !s.builtIn
    val starting = st.busy == "on"
    val testing = st.busy == "tests"
    val moduleOn = s.module == Npu.ModuleState.ON || s.module == Npu.ModuleState.PENDING
    var ask by remember { mutableStateOf<String?>(null) }

    // The top bar's Refresh also re-reads the NPU state (not on first show: the view model loads it itself).
    val firstTick = remember { refreshTick }
    LaunchedEffect(refreshTick) { if (refreshTick != firstTick) vm.refresh() }
    LaunchedEffect(st.busy) { if (!wide && st.busy != null) scroll.animateScrollTo(scroll.maxValue) }

    TwoPane(wide, scroll, left = {
        // status hero
        Surface(Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(22.dp), color = x.surf1, border = BorderStroke(1.dp, x.outlineV)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                NpuOrb(running = s.running, busy = starting, locked = locked && !s.running)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    AnimatedContent(
                        when { !st.loaded -> "…"; starting -> "Starting…"; s.running -> "On"; s.npu == "unknown" -> "Unknown"; else -> "Off" },
                        transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) }, label = "state",
                    ) { Text(it, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                    Text(
                        when {
                            !st.loaded -> "Reading the NPU state."
                            s.builtIn -> "Built in on this device. Nothing to turn on."
                            s.running && moduleOn -> "Turns on by itself at every start."
                            s.running -> "Stays on until the next restart."
                            locked -> "Not supported here. Nothing will be loaded."
                            else -> "Nothing is flashed when you turn it on."
                        },
                        fontSize = 12.5.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (st.loaded && !canOp) NoPrivilegeBanner()
        if (locked) Banner(
            Tone.ERR, Icons.Rounded.Warning, "Not supported here",
            "Needs a Pocket FIT on kernel ${Npu.KERNEL_OK}. Found ${s.model.ifEmpty { "?" }} / ${s.kernel.ifEmpty { "?" }}. Nothing will be loaded.",
        )

        AppCard {
            FitRow(
                control = {
                    BusyButton(
                        if (s.running) "On" else "Turn on", Icons.Rounded.PlayArrow, { ask = "on" },
                        busy = starting, enabled = idle && canOp && s.supported && !s.running,
                    )
                },
                lead = { LeadIcon(Icons.Rounded.Bolt, if (s.running) Tone.OK else Tone.PRIMARY) },
            ) { TitleDesc("Turn on now", "Until the next restart.") }
            Spacer(Modifier.height(12.dp))
            FitRow(
                control = {
                    Switch(
                        checked = moduleOn,
                        onCheckedChange = { if (it) ask = "module" else vm.moduleOff() },
                        enabled = idle && canOp && s.supported && (moduleOn || magiskInstalled),
                    )
                },
                controlWidth = 60.dp,
                lead = { LeadIcon(Icons.Rounded.RestartAlt, if (s.module == Npu.ModuleState.ON) Tone.OK else Tone.NEUTRAL) },
            ) {
                TitleDesc(
                    "Turn on at every start",
                    when (s.module) {
                        Npu.ModuleState.ON -> "Magisk module is on."
                        Npu.ModuleState.PENDING -> "On from the next restart."
                        Npu.ModuleState.OFF -> "Module is switched off."
                        Npu.ModuleState.REMOVING -> "Removed at the next restart."
                        Npu.ModuleState.NONE -> if (s.builtIn) "Not needed here." else if (magiskInstalled) "Installs a Magisk module." else "Needs Magisk root (Root tab)."
                    },
                )
            }
            if (s.bootLog.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeadIcon(Icons.Rounded.Description)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Last start", fontWeight = FontWeight.Medium)
                        MonoText(s.bootLog)
                    }
                }
            }
        }

        SectionTitle("NPU details")
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailTile("Hexagon version", st.caps["ARCH_VER"]?.let { "V" + (it and 0xff).toString(16) }, Modifier.weight(1f))
            DetailTile("Vector units", st.caps["HVX_SUPPORT_128B"]?.toString(), Modifier.weight(1f))
            DetailTile("Fast memory", st.caps["VTCM_PAGE"]?.let { "${it / (1024 * 1024)} MB" }, Modifier.weight(1f))
        }

        if (canOp) {
            val done = st.tests.count { it.state == TestState.PASS || it.state == TestState.FAIL }
            val passed = st.tests.count { it.state == TestState.PASS }
            SectionTitle("Checks")
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${st.tests.size} checks", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            when { testing -> "Running $done of ${st.tests.size}"; done > 0 -> "$passed of $done passed"; else -> "Not run yet" },
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BusyButton("Run checks", Icons.Rounded.PlayArrow, { vm.runTests() }, busy = testing, enabled = idle)
                }
                val p by animateFloatAsState(if (st.tests.isEmpty()) 0f else done.toFloat() / st.tests.size, tween(350), label = "p")
                AnimatedVisibility(testing, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(4.dp)))
                }
            }
            AnimatedVisibility(!testing && done > 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ResultRing(passed, done)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("$passed of $done passed", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("${"%.2f".format(st.tests.sumOf { it.ms ?: 0L } / 1000f)} s", fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            AppCard {
                st.tests.forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider(color = x.outlineV)
                    TestLine(t)
                }
            }
            if (st.loaded && !s.running) Banner(Tone.WARN, Icons.Rounded.Warning, null, "The NPU is off, so most checks will fail. Turn it on first.")
        }

        SectionTitle("Good to know")
        AppCard {
            Text(
                "Nothing is flashed. Without the every-start option the NPU is off again after a restart. " +
                    "For AI chat apps based on llama.cpp set GGML_HEXAGON_NHMX=0, or the text comes out as garbage.",
                fontSize = 12.5.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BusyButton(
                "Method and kernel module: yantalibal-null", Icons.Rounded.OpenInNew,
                { AssetTools.openUrl(ctx, "https://github.com/yantalibal-null/Nexagon-sm8750") }, style = "text",
            )
        }
    }, right = { fill ->
        Console(
            st.log, "NPU output", modifier = if (fill) Modifier.weight(1f) else Modifier, height = if (fill) null else 280.dp,
            live = st.busy != null, success = st.lastSucceeded, onClear = vm::clearLog,
        )
    })

    ask?.let { what ->
        AppDialog(
            onDismissRequest = { ask = null },
            icon = { Icon(Icons.Rounded.Memory, null) },
            title = { Text(if (what == "on") "Turn on the NPU?" else "Turn on at every start?") },
            text = {
                Text(
                    (if (what == "on") "This loads a small kernel module and starts the NPU. It stays on until the next restart."
                    else "This installs a Magisk module that starts the NPU about 10 seconds after every start. If a start ever crashes, the module switches itself off.") +
                        "\n\nTested on one Pocket FIT. If the device freezes, hold the power button about 15 seconds."
                )
            },
            confirmButton = {
                Button(onClick = { ask = null; if (what == "on") vm.turnOn() else vm.moduleOn() }) { Text("Turn on") }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NpuOrb(running: Boolean, busy: Boolean, locked: Boolean) {
    val x = LocalExtra.current
    val cs = MaterialTheme.colorScheme
    val t = rememberInfiniteTransition(label = "orb")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "pulse")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "spin")
    val core by animateColorAsState(
        when { locked -> x.errC; running -> cs.primary; else -> x.surf3 }, tween(500), label = "core",
    )
    Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
        if (running) {
            listOf(0f, 0.5f).forEach { off ->
                val p = (pulse + off) % 1f
                Box(Modifier.size(64.dp).scale(1f + p * 0.6f).alpha(0.7f * (1f - p)).clip(CircleShape).background(cs.primary.copy(alpha = 0.35f)))
            }
        }
        if (busy) Canvas(Modifier.size(74.dp)) {
            drawArc(cs.primary, startAngle = spin, sweepAngle = 100f, useCenter = false, style = Stroke(width = 5f))
        }
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(
                if (running) Brush.radialGradient(listOf(Color(0xFFA6F2C3), core, Color(0xFF0D6B3A))) else Brush.linearGradient(listOf(core, core))
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (locked) Icons.Rounded.Lock else Icons.Rounded.Memory, null, Modifier.size(30.dp),
                tint = when { locked -> x.err; running -> Color(0xFF00210F); else -> cs.onSurfaceVariant },
            )
        }
    }
}

@Composable
private fun DetailTile(label: String, value: String?, modifier: Modifier) {
    val x = LocalExtra.current
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = x.surf2) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value ?: "—", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun TestLine(t: NpuTest) {
    val x = LocalExtra.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(t.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(t.ms?.let { "$it ms" } ?: "", fontFamily = Mono, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            Crossfade(t.state, label = "st") { st ->
                val pop by animateFloatAsState(if (st == TestState.PASS || st == TestState.FAIL) 1f else 0.6f, spring(dampingRatio = 0.4f), label = "pop")
                when (st) {
                    TestState.RUNNING -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.5.dp)
                    TestState.PASS -> Icon(Icons.Rounded.CheckCircle, "pass", Modifier.size(22.dp).scale(pop), tint = x.ok)
                    TestState.FAIL -> Icon(Icons.Rounded.Cancel, "fail", Modifier.size(22.dp).scale(pop), tint = x.err)
                    TestState.IDLE -> Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun ResultRing(passed: Int, total: Int) {
    val x = LocalExtra.current
    val frac by animateFloatAsState(if (total == 0) 0f else passed.toFloat() / total, tween(900), label = "ring")
    val color = if (passed == total) x.ok else x.warn
    val bg = x.surf3
    Canvas(Modifier.size(56.dp)) {
        val w = 6.dp.toPx()
        val sz = Size(size.width - w, size.height - w)
        val tl = Offset(w / 2, w / 2)
        drawArc(bg, 0f, 360f, false, tl, sz, style = Stroke(w))
        drawArc(color, -90f, 360f * frac, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
    }
}
