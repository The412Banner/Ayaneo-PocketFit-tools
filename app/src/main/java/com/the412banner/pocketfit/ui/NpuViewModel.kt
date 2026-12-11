package com.the412banner.pocketfit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.the412banner.pocketfit.core.Npu
import com.the412banner.pocketfit.core.PrivilegeRunner
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class TestState { IDLE, RUNNING, PASS, FAIL }

data class NpuTest(
    val id: String,
    val title: String,
    val desc: String,
    val state: TestState = TestState.IDLE,
    val ms: Long? = null,
)

data class NpuUiState(
    val loaded: Boolean = false,
    val backend: Backend = Backend.NONE,
    val status: Npu.Status = Npu.Status(),
    val busy: String? = null,
    val log: List<String> = emptyList(),
    val lastSucceeded: Boolean? = null,
    val tests: List<NpuTest> = defaultTests(),
    val caps: Map<String, Long> = emptyMap(),
)

private fun defaultTests() = listOf(
    NpuTest("dev", "Device and kernel", "Tested device, or NPU built in"),
    NpuTest("state", "NPU state", "The NPU processor is running"),
    NpuTest("node", "NPU device node", "Apps have a way to reach the NPU"),
    NpuTest("svc", "NPU service", "vendor.cdsprpcd is running"),
    NpuTest("ping", "NPU ping", "Loads and runs a stock code module"),
    NpuTest("caps", "Chip abilities", "Hexagon version and vector units"),
    NpuTest("unsigned", "App process", "The process type apps use"),
    NpuTest("kmsg", "Kernel log scan", "No NPU crash since start"),
)

class NpuViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(NpuUiState())
    val state: StateFlow<NpuUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val (b, s) = withContext(Dispatchers.IO) {
                val b = PrivilegeRunner.detect()
                b to Npu.status(getApplication(), b)
            }
            _state.update { it.copy(loaded = true, backend = b, status = s) }
        }
    }

    private fun line(l: String) = _state.update { it.copy(log = it.log + l) }

    fun clearLog() = _state.update { it.copy(log = emptyList(), lastSucceeded = null) }

    private fun job(name: String, block: suspend (Backend) -> Boolean) {
        val st = _state.value
        if (st.busy != null || st.backend == Backend.NONE) return
        _state.update { it.copy(busy = name, log = emptyList(), lastSucceeded = null) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { block(st.backend) }
            val s = withContext(Dispatchers.IO) { Npu.status(getApplication(), st.backend) }
            _state.update { it.copy(busy = null, lastSucceeded = ok, status = s) }
        }
    }

    fun turnOn() = job("on") { b -> Npu.turnOn(getApplication(), b, ::line) == 0 }

    fun moduleOn() = job("module") { b -> Npu.moduleOn(getApplication(), b, ::line) == 0 }

    fun moduleOff() = job("module") { b -> Npu.moduleOff(getApplication(), b, ::line) == 0 }

    fun runTests() = job("tests") { b ->
        _state.update { it.copy(tests = it.tests.map { t -> t.copy(state = TestState.IDLE, ms = null) }) }
        var allOk = true
        for (t in _state.value.tests) {
            setTest(t.id, TestState.RUNNING, null)
            line("== ${t.title}")
            val t0 = System.currentTimeMillis()
            val ok = runCatching { runOne(t.id, b) }.getOrElse { line("ERROR: ${it.message}"); false }
            val ms = System.currentTimeMillis() - t0
            line(if (ok) "   pass ($ms ms)" else "FAILED: ${t.title}")
            setTest(t.id, if (ok) TestState.PASS else TestState.FAIL, ms)
            if (!ok) allOk = false
        }
        allOk
    }

    private fun setTest(id: String, st: TestState, ms: Long?) =
        _state.update { it.copy(tests = it.tests.map { t -> if (t.id == id) t.copy(state = st, ms = ms) else t }) }

    private fun runOne(id: String, b: Backend): Boolean {
        val ctx = getApplication<Application>()
        return when (id) {
            "dev" -> {
                val s = Npu.status(ctx, b)
                line("   ${s.model} / ${s.kernel}" + if (s.builtIn) " (NPU is built in)" else "")
                s.supported || s.builtIn
            }
            "state" -> {
                val s = Npu.status(ctx, b)
                line("   NPU processor: ${s.npu}")
                s.running
            }
            "node" -> Npu.probe(ctx, b, "node").also { r -> r.lines.forEach { line("   $it") } }.ok
            "svc" -> {
                val s = Npu.status(ctx, b)
                line("   vendor.cdsprpcd: ${s.rpcd.ifEmpty { "not running" }}")
                s.rpcd == "running"
            }
            "ping" -> {
                val r = Npu.tool(ctx, b, "npu_ping")
                r.lines.takeLast(3).forEach { line("   $it") }
                r.lines.any { it.contains("remote_handle64_open") && it.contains(") = 0 ") }
            }
            "caps" -> {
                val r = Npu.tool(ctx, b, "npu_check")
                val caps = Npu.parseCaps(r.text)
                if (caps.isNotEmpty()) _state.update { it.copy(caps = caps) }
                r.lines.filter { it.contains("rc=") || it.startsWith("==") }.forEach { line("   ${it.trim()}") }
                caps.containsKey("ARCH_VER")
            }
            "unsigned" -> {
                val r = Npu.tool(ctx, b, "npu_check_unsigned")
                r.lines.takeLast(2).forEach { line("   $it") }
                r.lines.any { it.contains("enable=0") && it.contains("open=0") }
            }
            "kmsg" -> Npu.probe(ctx, b, "kmsg").also { r -> r.lines.forEach { line("   $it") } }.ok
            else -> false
        }
    }
}
