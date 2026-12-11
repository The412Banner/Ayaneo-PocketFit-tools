package com.the412banner.pocketfit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.R
import com.the412banner.pocketfit.core.DeviceStatus
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import com.the412banner.pocketfit.ui.components.Tone
import com.the412banner.pocketfit.ui.components.ToneChip
import com.the412banner.pocketfit.ui.components.textRoom
import com.the412banner.pocketfit.ui.components.toneColors
import com.the412banner.pocketfit.ui.screens.AppsScreen
import com.the412banner.pocketfit.ui.screens.BackupScreen
import com.the412banner.pocketfit.ui.screens.DisplayScreen
import com.the412banner.pocketfit.ui.screens.FirmwareScreen
import com.the412banner.pocketfit.ui.screens.NpuScreen
import com.the412banner.pocketfit.ui.screens.RootScreen
import com.the412banner.pocketfit.ui.screens.StatusScreen
import com.the412banner.pocketfit.ui.theme.LocalExtra

enum class Screen(val label: String, val icon: ImageVector, val title: String, val sub: String) {
    STATUS("Status", Icons.Rounded.Home, "Pocket FIT Toolbox", "Status and updates"),
    BACKUP("Backup", Icons.Rounded.Save, "Boot backup", "Boot images to /sdcard/bootbackup"),
    ROOT("Root", Icons.Rounded.Shield, "Root", "Patch init_boot with Magisk"),
    DISPLAY("Display", Icons.Rounded.Tune, "Display", "Colour, scaling, refresh rate"),
    NPU("NPU", Icons.Rounded.Memory, "NPU", "The Pocket FIT's AI chip"),
    APPS("Apps", Icons.Rounded.Apps, "Apps & modules", "Bundled helpers"),
    FIRMWARE("Firmware", Icons.Rounded.SystemUpdate, "Firmware / OTA", "Stock firmware sources"),
}

@Composable
fun AppRoot() {
    val vm: ToolboxViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(Screen.STATUS) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val go: (Screen) -> Unit = { screen = it }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Side rail when the screen is wide or held sideways; two panes only when there is real room for text.
        val rail = maxWidth >= 600.dp || maxWidth > maxHeight
        val content = maxWidth - if (rail) 80.dp else 0.dp
        val wide = textRoom(content) >= 560.dp
        val tightBar = textRoom(content) < 400.dp
        val shortRail = maxHeight < 500.dp
        Row(Modifier.fillMaxSize()) {
            if (rail) AppRail(screen, go, shortRail)
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(screen.title, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!tightBar) Text(screen.sub, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        actions = {
                            PrivilegeChip(state.status, iconOnly = tightBar)
                            IconButton({ vm.refresh(); refreshTick++ }) { Icon(Icons.Rounded.Refresh, "Refresh") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    )
                },
                bottomBar = { if (!rail) AppNavBar(screen, go) },
            ) { pad ->
                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier.padding(pad).fillMaxSize(),
                    transitionSpec = {
                        val enter = if (wide) slideInHorizontally(tween(360)) { it / 16 } else slideInVertically(tween(360)) { it / 20 }
                        (fadeIn(tween(300, delayMillis = 60)) + enter) togetherWith fadeOut(tween(120))
                    },
                    label = "screen",
                ) { s ->
                    when (s) {
                        Screen.STATUS -> StatusScreen(vm, state, wide)
                        Screen.BACKUP -> BackupScreen(vm, state, wide)
                        Screen.ROOT -> RootScreen(vm, state, wide)
                        Screen.DISPLAY -> DisplayScreen(wide)
                        Screen.NPU -> NpuScreen(wide, state.status?.magiskInstalled == true, refreshTick)
                        Screen.APPS -> AppsScreen(vm, state, wide)
                        Screen.FIRMWARE -> FirmwareScreen(wide)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivilegeChip(s: DeviceStatus?, iconOnly: Boolean) {
    if (s == null) return
    val text = when (s.backend) {
        Backend.ROOT -> if (s.magiskInstalled) "Magisk ${s.magiskVersion ?: ""}".trim() else "Rooted"
        Backend.XSU -> "Pre-root (xsu)"
        Backend.NONE -> "No privilege"
    }
    val tone = when (s.backend) { Backend.ROOT -> Tone.OK; Backend.XSU -> Tone.INFO; Backend.NONE -> Tone.WARN }
    val icon = if (s.backend == Backend.NONE) Icons.Rounded.Lock else Icons.Rounded.Shield
    if (iconOnly) {
        val c = toneColors(tone)
        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(c.bg).padding(6.dp)) { Icon(icon, text, Modifier.size(16.dp), tint = c.fg) }
    } else ToneChip(text, tone, icon)
}

@Composable
private fun AppNavBar(current: Screen, go: (Screen) -> Unit) {
    val x = LocalExtra.current
    NavigationBar(containerColor = x.surf1, tonalElevation = 0.dp) {
        Screen.entries.forEach { sc ->
            NavigationBarItem(
                selected = current == sc, onClick = { go(sc) },
                icon = { Icon(sc.icon, sc.label) },
                label = { Text(sc.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
            )
        }
    }
}

@Composable
private fun AppRail(current: Screen, go: (Screen) -> Unit, short: Boolean) {
    val x = LocalExtra.current
    val logo: @Composable ColumnScope.() -> Unit = {
        Box(
            Modifier.padding(top = 8.dp, bottom = 10.dp).size(48.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0B0F14)).border(1.dp, x.outlineV, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), "Pocket FIT Toolbox", Modifier.requiredSize(72.dp))
        }
    }
    NavigationRail(modifier = Modifier.fillMaxHeight(), containerColor = x.surf1, header = if (short) null else logo) {
        val colors = NavigationRailItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer)
        val items: @Composable () -> Unit = {
            Screen.entries.forEach { sc ->
                NavigationRailItem(
                    selected = current == sc, onClick = { go(sc) }, icon = { Icon(sc.icon, sc.label) },
                    label = { Text(sc.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }, colors = colors,
                )
            }
        }
        if (short) {
            // Low screen: the items scroll instead of being cut off.
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { items() }
        } else items()
    }
}
