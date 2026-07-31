package com.the412banner.pocketfit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.the412banner.pocketfit.BuildConfig
import com.the412banner.pocketfit.core.DeviceStatus
import com.the412banner.pocketfit.core.DeviceStatusProvider
import com.the412banner.pocketfit.core.PrivilegeRunner
import com.the412banner.pocketfit.core.RootFlow
import com.the412banner.pocketfit.core.UpdatePrefs
import com.the412banner.pocketfit.core.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val status: DeviceStatus? = null,
    val busy: Boolean = false,
    val log: List<String> = emptyList(),
    val lastSucceeded: Boolean? = null,
    val rootSource: RootFlow.Source = RootFlow.Source.OFFLINE,
    val update: UpdateUiState = UpdateUiState(),
)

data class UpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val checking: Boolean = false,
    val available: Boolean = false,
    val latestTag: String? = null,
    val apkUrl: String? = null,
    val releaseUrl: String = Updater.RELEASES_PAGE,
    val notes: String = "",
    val autoUpdate: Boolean = false,
    val dismissed: Boolean = false,
    val installing: Boolean = false,
    val installMessage: String? = null,
)

class ToolboxViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refresh()
        _state.update { it.copy(update = it.update.copy(autoUpdate = UpdatePrefs.autoUpdate(getApplication()))) }
        checkForUpdates()
    }

    fun refresh() {
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) { DeviceStatusProvider.load(getApplication()) }
            _state.update { it.copy(status = status) }
        }
    }

    // --- self-update ---

    fun checkForUpdates() {
        if (_state.value.update.checking) return
        _state.update { it.copy(update = it.update.copy(checking = true)) }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val release = withContext(Dispatchers.IO) { Updater.fetchLatest() }
            if (release == null) {
                _state.update { it.copy(update = it.update.copy(checking = false)) }
                return@launch
            }
            UpdatePrefs.setCachedTag(ctx, release.tag)
            val newer = Updater.isNewer(release.tag, BuildConfig.VERSION_NAME)
            val dismissed = UpdatePrefs.dismissedTag(ctx) == release.tag
            _state.update {
                it.copy(
                    update = it.update.copy(
                        checking = false,
                        available = newer,
                        latestTag = release.tag,
                        apkUrl = release.apkUrl,
                        releaseUrl = release.pageUrl,
                        notes = release.notes,
                        dismissed = dismissed,
                    )
                )
            }
            // Opted-in silent update on launch (root only).
            if (newer && !dismissed && UpdatePrefs.autoUpdate(ctx) && release.apkUrl != null) {
                installUpdate()
            }
        }
    }

    fun setAutoUpdate(on: Boolean) {
        UpdatePrefs.setAutoUpdate(getApplication(), on)
        _state.update { it.copy(update = it.update.copy(autoUpdate = on)) }
    }

    fun dismissUpdate() {
        _state.value.update.latestTag?.let { UpdatePrefs.setDismissedTag(getApplication(), it) }
        _state.update { it.copy(update = it.update.copy(dismissed = true)) }
    }

    fun installUpdate() {
        val u = _state.value.update
        val url = u.apkUrl ?: return
        if (u.installing) return
        _state.update { it.copy(update = it.update.copy(installing = true, installMessage = "Downloading…")) }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                val apk = Updater.download(ctx, url) ?: return@withContext "Download failed"
                when (val backend = PrivilegeRunner.detect()) {
                    PrivilegeRunner.Backend.ROOT, PrivilegeRunner.Backend.XSU -> {
                        val r = Updater.installRoot(backend, apk)
                        if (r.ok) "Installing…" else "Install failed: ${r.output.trim()}"
                    }
                    PrivilegeRunner.Backend.NONE -> {
                        Updater.installIntent(ctx, apk); "Opened installer"
                    }
                }
            }
            _state.update { it.copy(update = it.update.copy(installing = false, installMessage = result)) }
        }
    }

    fun setSource(s: RootFlow.Source) = _state.update { it.copy(rootSource = s) }

    private fun appendLine(line: String) =
        _state.update { it.copy(log = it.log + line) }

    fun clearLog() = _state.update { it.copy(log = emptyList(), lastSucceeded = null) }

    fun runBackup() = runJob { backend ->
        RootFlow.runBackup(getApplication(), backend, ::appendLine)
    }

    fun runRoot() = runJob { backend ->
        RootFlow.runRoot(getApplication(), backend, _state.value.rootSource, ::appendLine)
    }

    fun installModule(assetName: String) = runJob { backend ->
        RootFlow.runModuleInstall(getApplication(), backend, assetName, ::appendLine)
    }

    fun exportModule(assetName: String) = runJob { backend ->
        RootFlow.exportToDownloads(getApplication(), backend, assetName, ::appendLine)
    }

    fun reboot() {
        val backend = _state.value.status?.backend ?: return
        viewModelScope.launch(Dispatchers.IO) { RootFlow.reboot(backend) }
    }

    private fun runJob(block: suspend (backend: com.the412banner.pocketfit.core.PrivilegeRunner.Backend) -> Int) {
        val backend = _state.value.status?.backend
        if (backend == null || _state.value.busy) return
        _state.update { it.copy(busy = true, log = emptyList(), lastSucceeded = null) }
        viewModelScope.launch {
            val code = withContext(Dispatchers.IO) { block(backend) }
            _state.update { it.copy(busy = false, lastSucceeded = code == 0) }
            refresh()
        }
    }
}
