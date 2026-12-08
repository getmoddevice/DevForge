package com.devforge.app.ui.diagnostics

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.diagnostics.DevForgeSelfTestRunner
import com.devforge.app.core.diagnostics.EngineDiagnosticResult
import com.example.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DiagnosticFilter(val label: String) {
    ALL("All"),
    PASSED("Passed"),
    FAILED("Failed")
}

data class SelfTestUiState(
    val isRunning: Boolean = false,
    val completedCount: Int = 0,
    val totalCount: Int = 29,
    val currentTestName: String = "Ready to verify all 26 tools + core systems",
    val totalDurationMs: Long = 0L,
    val results: List<EngineDiagnosticResult> = emptyList(),
    val selectedFilter: DiagnosticFilter = DiagnosticFilter.ALL,
    val hasRunOnce: Boolean = false
) {
    val passedCount: Int get() = results.count { it.passed }
    val failedCount: Int get() = results.count { !it.passed }
    val progress: Float
        get() = if (totalCount <= 0) 0f else (completedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

@HiltViewModel
class SelfTestViewModel @Inject constructor(
    private val selfTestRunner: DevForgeSelfTestRunner
) : ViewModel() {

    private val _uiState = MutableStateFlow(SelfTestUiState())
    val uiState: StateFlow<SelfTestUiState> = _uiState.asStateFlow()

    private var activeRunJob: Job? = null

    fun setFilter(filter: DiagnosticFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun runAllTests() {
        if (_uiState.value.isRunning) return
        activeRunJob?.cancel()
        val suiteStartMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                isRunning = true,
                completedCount = 0,
                results = emptyList(),
                totalDurationMs = 0L,
                currentTestName = "Initializing diagnostics suite..."
            )
        }

        activeRunJob = viewModelScope.launch {
            selfTestRunner.runAllChecks().collect { update ->
                val done = update.completedCount >= update.totalCount
                val elapsed = (System.currentTimeMillis() - suiteStartMs).coerceAtLeast(1L)
                _uiState.update {
                    it.copy(
                        isRunning = !done,
                        completedCount = update.completedCount,
                        totalCount = update.totalCount,
                        currentTestName = update.currentTestName,
                        totalDurationMs = if (done) update.results.sumOf { r -> r.durationMs }.coerceAtLeast(elapsed) else elapsed,
                        results = update.results,
                        hasRunOnce = it.hasRunOnce || done
                    )
                }
            }
        }
    }

    fun buildFullReportText(): String {
        val s = _uiState.value
        return buildString {
            appendLine("=== DevForge System Diagnostics Report (${s.totalCount} Checks) ===")
            appendLine("Developer: GETMODDEVICE — Md Jubair")
            appendLine("Repository: https://github.com/getmoddevice/DevForge")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Summary: ${s.passedCount} PASS / ${s.failedCount} FAIL / ${s.results.size} TOTAL (${s.totalDurationMs} ms)")
            appendLine("-----------------------------------------------------------------")
            s.results.forEach { res ->
                val badge = if (res.passed) "[PASS]" else "[FAIL]"
                appendLine("$badge ${res.name} (${res.durationMs} ms) — ${res.category.label}")
                appendLine("       ${res.detail}")
                if (!res.errorDetail.isNullOrBlank()) {
                    appendLine("       ERROR: ${res.errorDetail}")
                }
            }
        }
    }
}
