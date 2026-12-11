package com.the412banner.pocketfit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.the412banner.pocketfit.ui.AppsScreen
import com.the412banner.pocketfit.ui.BackupScreen
import com.the412banner.pocketfit.ui.DisplayScreen
import com.the412banner.pocketfit.ui.FirmwareScreen
import com.the412banner.pocketfit.ui.NpuScreen
import com.the412banner.pocketfit.ui.RootScreen
import com.the412banner.pocketfit.ui.StatusScreen
import com.the412banner.pocketfit.ui.ToolboxViewModel
import com.the412banner.pocketfit.work.UpdateWorker

private enum class Tab(val label: String, val icon: ImageVector) {
    STATUS("Status", Icons.Filled.Info),
    BACKUP("Backup", Icons.Filled.Backup),
    ROOT("Root", Icons.Filled.Security),
    DISPLAY("Display", Icons.Filled.Tune),
    NPU("NPU", Icons.Filled.Memory),
    APPS("Apps", Icons.Filled.Apps),
    FIRMWARE("Firmware", Icons.Filled.SystemUpdate),
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFF33D17A),
    onPrimary = Color(0xFF06210F),
    secondary = Color(0xFF6FE0A6),
    background = Color(0xFF0B0F14),
    surface = Color(0xFF11161D),
    error = Color(0xFFFF6B6B),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UpdateWorker.schedule(applicationContext)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = DarkColors) {
                ToolboxApp()
            }
        }
    }
}

@Composable
private fun ToolboxApp() {
    val vm: ToolboxViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tab by remember { mutableStateOf(Tab.STATUS) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        }
    ) { padding ->
        val mod = Modifier.padding(padding)
        when (tab) {
            Tab.STATUS -> StatusScreen(
                mod, state, vm::refresh,
                onCheckUpdate = vm::checkForUpdates,
                onInstallUpdate = vm::installUpdate,
                onDismissUpdate = vm::dismissUpdate,
                onAutoUpdate = vm::setAutoUpdate,
                onOpenReleases = {
                    com.the412banner.pocketfit.core.AssetTools.openUrl(ctx, state.update.releaseUrl)
                },
            )
            Tab.BACKUP -> BackupScreen(mod, state, vm::runBackup, vm::clearLog)
            Tab.ROOT -> RootScreen(mod, state, vm::setSource, vm::runRoot, vm::reboot, vm::clearLog)
            Tab.DISPLAY -> DisplayScreen(mod)
            Tab.NPU -> NpuScreen(mod, state.status?.magiskInstalled == true)
            Tab.APPS -> AppsScreen(mod, state, vm::installModule, vm::exportModule, vm::clearLog)
            Tab.FIRMWARE -> FirmwareScreen(mod)
        }
    }
}
