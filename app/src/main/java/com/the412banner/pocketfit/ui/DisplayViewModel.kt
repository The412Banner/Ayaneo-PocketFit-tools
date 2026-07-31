package com.the412banner.pocketfit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.the412banner.pocketfit.core.ColorSettings
import com.the412banner.pocketfit.core.DisplayController
import com.the412banner.pocketfit.core.DisplayFacts
import com.the412banner.pocketfit.core.DisplayPrefs
import com.the412banner.pocketfit.core.PrivilegeRunner
import com.the412banner.pocketfit.core.PrivilegeRunner.Backend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A destructive change waiting for the user to Keep it before it auto-reverts. */
data class Pending(val label: String, val secondsLeft: Int)

data class DisplayUiState(
    val backend: Backend? = null,
    val canOperate: Boolean = false,
    val facts: DisplayFacts = DisplayFacts(),
    // live editor values
    val color: ColorSettings = ColorSettings(),
    val densityDpi: Int? = null,
    val sizeScale: Int = 100,          // percent of physical, 100 = native
    val refreshHz: Int? = null,        // null = auto
    val fontScale: Float = 1f,
    val animScale: Float = 1f,
    val applyOnBoot: Boolean = false,
    // last KEPT (persisted) baseline — what a Revert falls back to
    val applied: DisplayPrefs.State = DisplayPrefs.State(),
    val busy: Boolean = false,
    val message: String? = null,
    val pending: Pending? = null,
)

class DisplayViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(DisplayUiState())
    val state: StateFlow<DisplayUiState> = _state.asStateFlow()

    private var revertJob: Job? = null

    companion object { const val REVERT_SECONDS = 10 }

    init { load() }

    private fun load() {
        viewModelScope.launch {
            val backend = withContext(Dispatchers.IO) { PrivilegeRunner.detect() }
            val facts = withContext(Dispatchers.IO) { DisplayController.readFacts(backend) }
            val applied = DisplayPrefs.load(getApplication())
            _state.update {
                it.copy(
                    backend = backend,
                    canOperate = backend != Backend.NONE,
                    facts = facts,
                    color = applied.color,
                    densityDpi = applied.densityDpi ?: facts.physicalDensity,
                    sizeScale = scaleFromSize(applied.sizeWxH, facts),
                    refreshHz = applied.refreshHz,
                    applyOnBoot = applied.applyOnBoot,
                    applied = applied,
                )
            }
            // A kept color doesn't survive a reboot on its own — re-assert it (it was
            // already confirmed safe, so no countdown).
            if (!applied.color.isNeutral && backend != Backend.NONE) {
                withContext(Dispatchers.IO) {
                    DisplayController.applyColor(getApplication(), backend, applied.color)
                }
            }
        }
    }

    /** Re-detect the privilege backend so the UI flips live once the user grants su. */
    fun recheck() {
        viewModelScope.launch {
            val backend = withContext(Dispatchers.IO) { PrivilegeRunner.detect() }
            val facts = withContext(Dispatchers.IO) { DisplayController.readFacts(backend) }
            _state.update { it.copy(backend = backend, canOperate = backend != Backend.NONE, facts = facts) }
        }
    }

    // --- live editor mutations (no device effect until Apply) ---

    fun editColor(c: ColorSettings) = _state.update { it.copy(color = c) }
    fun editDensity(dpi: Int) = _state.update { it.copy(densityDpi = dpi) }
    fun editSizeScale(pct: Int) = _state.update { it.copy(sizeScale = pct) }

    // --- immediate, non-destructive knobs (persist on their own) ---

    fun setRefresh(hz: Int?) = immediate("refresh") { backend ->
        if (hz == null) DisplayController.resetRefresh(backend)
        else DisplayController.setRefresh(backend, hz)
        _state.update { it.copy(refreshHz = hz, applied = it.applied.copy(refreshHz = hz)) }
        DisplayPrefs.save(getApplication(), _state.value.applied)
    }

    /** Live drag — no device effect until the drag finishes. */
    fun editFontScaleLive(scale: Float) = _state.update { it.copy(fontScale = scale) }

    fun setFontScale() = immediate("font scale") { backend ->
        DisplayController.setFontScale(backend, _state.value.fontScale)
    }

    fun setAnimScale(scale: Float) = immediate("animations") { backend ->
        DisplayController.setAnimScale(backend, scale)
        _state.update { it.copy(animScale = scale) }
    }

    // --- destructive knobs, funnelled through the 10s auto-revert ---

    fun applyColor() {
        val target = _state.value.color
        confirm(
            label = "Screen color",
            apply = { b -> DisplayController.applyColor(getApplication(), b, target) },
            revert = { b -> restoreColor(b, _state.value.applied.color) },
            keep = {
                mutateApplied { it.copy(color = target) }
                _state.update { it.copy(message = "Color kept") }
            },
        )
    }

    fun applyScaling() {
        val s = _state.value
        val dpi = s.densityDpi
        val size = sizeForScale(s.sizeScale, s.facts)
        confirm(
            label = "Screen scaling",
            apply = { b ->
                if (dpi != null) DisplayController.setDensity(b, dpi)
                if (size != null) DisplayController.setSize(b, size.first, size.second)
                else DisplayController.resetSize(b)
            },
            revert = { b -> restoreScaling(b, s.applied) },
            keep = {
                mutateApplied {
                    it.copy(densityDpi = dpi, sizeWxH = size?.let { p -> "${p.first}x${p.second}" })
                }
                _state.update { it.copy(message = "Scaling kept") }
            },
        )
    }

    fun resetColor() = immediate("reset color") { b ->
        DisplayController.resetColor(getApplication(), b)
        _state.update { it.copy(color = ColorSettings()) }
        mutateApplied { it.copy(color = ColorSettings()) }
    }

    fun resetScaling() = immediate("reset scaling") { b ->
        DisplayController.resetDensity(b)
        DisplayController.resetSize(b)
        _state.update { it.copy(densityDpi = it.facts.physicalDensity, sizeScale = 100) }
        mutateApplied { it.copy(densityDpi = null, sizeWxH = null) }
    }

    // --- apply-on-boot ---

    fun setApplyOnBoot(on: Boolean) = immediate("apply on boot") { b ->
        _state.update { it.copy(applyOnBoot = on) }
        mutateApplied { it.copy(applyOnBoot = on) }
        val res = if (on) DisplayController.writeBootScript(getApplication(), b, _state.value.applied)
        else DisplayController.removeBootScript(b)
        if (!res.ok) _state.update { it.copy(message = "Boot script error: ${res.output.trim()}") }
    }

    // --- confirm / revert plumbing ---

    private fun confirm(
        label: String,
        apply: suspend (Backend) -> Unit,
        revert: suspend (Backend) -> Unit,
        keep: () -> Unit,
    ) {
        val backend = _state.value.backend ?: return
        if (!_state.value.canOperate || _state.value.busy || _state.value.pending != null) return
        pendingKeep = keep
        pendingRevert = revert
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            withContext(Dispatchers.IO) { apply(backend) }
            _state.update { it.copy(busy = false, pending = Pending(label, REVERT_SECONDS)) }
            revertJob = launch {
                var n = REVERT_SECONDS
                while (n > 0) {
                    delay(1000)
                    n--
                    _state.update { it.copy(pending = it.pending?.copy(secondsLeft = n)) }
                }
                doRevert("Auto-reverted — settings not kept")
            }
        }
    }

    private var pendingKeep: (() -> Unit)? = null
    private var pendingRevert: (suspend (Backend) -> Unit)? = null

    fun keep() {
        revertJob?.cancel()
        pendingKeep?.invoke()
        pendingKeep = null; pendingRevert = null
        _state.update { it.copy(pending = null) }
        // refresh the boot script if it's live
        if (_state.value.applyOnBoot) {
            val b = _state.value.backend ?: return
            viewModelScope.launch(Dispatchers.IO) {
                DisplayController.writeBootScript(getApplication(), b, _state.value.applied)
            }
        }
    }

    fun revertNow() {
        revertJob?.cancel()
        viewModelScope.launch { doRevert("Reverted") }
    }

    private suspend fun doRevert(msg: String) {
        val backend = _state.value.backend
        val revert = pendingRevert
        pendingKeep = null; pendingRevert = null
        if (backend != null && revert != null) {
            _state.update { it.copy(busy = true) }
            withContext(Dispatchers.IO) { revert(backend) }
        }
        // resync live editor to the (unchanged) applied baseline
        _state.update {
            val a = it.applied
            it.copy(
                busy = false, pending = null, message = msg,
                color = a.color,
                densityDpi = a.densityDpi ?: it.facts.physicalDensity,
                sizeScale = scaleFromSize(a.sizeWxH, it.facts),
            )
        }
    }

    private suspend fun restoreColor(b: Backend, c: ColorSettings) {
        if (c.isNeutral) DisplayController.resetColor(getApplication(), b)
        else DisplayController.applyColor(getApplication(), b, c)
    }

    private suspend fun restoreScaling(b: Backend, a: DisplayPrefs.State) {
        if (a.densityDpi != null) DisplayController.setDensity(b, a.densityDpi) else DisplayController.resetDensity(b)
        if (a.sizeWxH != null) {
            val (w, h) = a.sizeWxH.split("x").map { it.toInt() }
            DisplayController.setSize(b, w, h)
        } else DisplayController.resetSize(b)
    }

    // --- helpers ---

    private fun immediate(label: String, block: suspend (Backend) -> Unit) {
        val backend = _state.value.backend ?: return
        if (!_state.value.canOperate || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = null) }
            withContext(Dispatchers.IO) { block(backend) }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun mutateApplied(f: (DisplayPrefs.State) -> DisplayPrefs.State) {
        _state.update { it.copy(applied = f(it.applied)) }
        DisplayPrefs.save(getApplication(), _state.value.applied)
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun sizeForScale(pct: Int, facts: DisplayFacts): Pair<Int, Int>? {
        if (pct >= 100) return null
        val w = (facts.physicalW * pct / 100.0).toInt().let { if (it % 2 == 0) it else it - 1 }
        val h = (facts.physicalH * pct / 100.0).toInt().let { if (it % 2 == 0) it else it - 1 }
        return w to h
    }

    private fun scaleFromSize(size: String?, facts: DisplayFacts): Int {
        if (size == null) return 100
        val w = size.substringBefore("x").toIntOrNull() ?: return 100
        return (w * 100.0 / facts.physicalW).toInt().coerceIn(50, 100)
    }
}
