package com.the412banner.pocketfit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.the412banner.pocketfit.core.DeviceStatus
import com.the412banner.pocketfit.core.DeviceStatusProvider
import com.the412banner.pocketfit.core.RootFlow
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
)

class ToolboxViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) { DeviceStatusProvider.load(getApplication()) }
            _state.update { it.copy(status = status) }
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
