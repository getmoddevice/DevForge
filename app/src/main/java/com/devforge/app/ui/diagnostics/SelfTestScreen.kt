package com.devforge.app.ui.diagnostics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.diagnostics.EngineDiagnosticResult
import com.devforge.app.ui.components.StatusPill
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfTestScreen(
    onBack: () -> Unit,
    viewModel: SelfTestViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(state.isRunning, state.completedCount) {
        if (!state.isRunning && state.completedCount == state.totalCount && state.totalCount > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val visibleResults = remember(state.results, state.selectedFilter) {
        when (state.selectedFilter) {
            DiagnosticFilter.ALL -> state.results
            DiagnosticFilter.PASSED -> state.results.filter { it.passed }
            DiagnosticFilter.FAILED -> state.results.filter { !it.passed }
        }
    }

    Scaffold(
        containerColor = AmoledBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "System Diagnostics",
                        fontFamily = FontFamily.Monospace,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("diagnostics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AmoledBlack)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(AmoledBlack),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                                        contentDescription = "System Diagnostics & Self-Test",
                                        tint = CyanElectric,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "DevForge Self-Test Suite (${state.totalCount} Checks)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Non-destructive verification across 27 tools, MCP Bridge, Script Sandbox & Keystore",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    copiedNotice = false
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.runAllTests()
                                },
                                enabled = !state.isRunning,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldTerminal,
                                    contentColor = AmoledBlack,
                                    disabledContainerColor = EmeraldDim,
                                    disabledContentColor = EmeraldTerminal
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("run_all_diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (state.isRunning) {
                                        "RUNNING (${state.completedCount}/${state.totalCount})..."
                                    } else {
                                        "RUN ALL ENGINE TESTS (${state.totalCount})"
                                    },
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { state.progress },
                                    color = if (state.failedCount > 0) CoralError else EmeraldTerminal,
                                    trackColor = SurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.currentTestName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${state.totalDurationMs} ms",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontFamily = FontFamily.Monospace,
                                        color = CyanElectric
                                    )
                                }
                            }

                            if (state.results.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(
                                        text = "${state.passedCount} PASS",
                                        color = EmeraldTerminal,
                                        containerColor = EmeraldDim.copy(alpha = 0.7f)
                                    )
                                    StatusPill(
                                        text = "${state.failedCount} FAIL",
                                        color = if (state.failedCount > 0) CoralError else TextMuted,
                                        containerColor = if (state.failedCount > 0) CoralDim else SurfaceElevated
                                    )
                                    StatusPill(
                                        text = "${state.results.size}/${state.totalCount} CHECKS",
                                        color = CyanElectric,
                                        containerColor = CyanDim.copy(alpha = 0.5f)
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(viewModel.buildFullReportText()))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        copiedNotice = true
                                    },
                                    border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_diagnostics_report_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = CyanElectric,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (copiedNotice) "Full Test Report Copied" else "Copy Full Test Report",
                                        fontFamily = FontFamily.Monospace,
                                        color = CyanElectric
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.results.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiagnosticFilter.entries.forEach { filter ->
                                val selected = state.selectedFilter == filter
                                val label = when (filter) {
                                    DiagnosticFilter.ALL -> "All (${state.results.size})"
                                    DiagnosticFilter.PASSED -> "Pass (${state.passedCount})"
                                    DiagnosticFilter.FAILED -> "Fail (${state.failedCount})"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CyanDim.copy(alpha = 0.65f) else SurfaceObsidian,
                                    border = BorderStroke(1.dp, if (selected) CyanElectric else BorderHairline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clickable { viewModel.setFilter(filter) }
                                        .testTag("diagnostics_filter_${filter.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (selected) CyanElectric else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(visibleResults, key = { it.id }) { item ->
                    DiagnosticResultCard(item)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticResultCard(result: EngineDiagnosticResult) {
    val badgeColor = if (result.passed) EmeraldTerminal else CoralError
    val badgeBg = if (result.passed) EmeraldDim.copy(alpha = 0.65f) else CoralDim
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(
            width = 1.dp,
            color = if (result.passed) BorderHairline else CoralError.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostic_item_${result.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (result.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                        contentDescription = if (result.passed) "Passed" else "Failed",
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = result.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = TextPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${result.durationMs}ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontFamily = FontFamily.Monospace,
                        color = TextMuted
                    )
                    StatusPill(
                        text = if (result.passed) "[PASS]" else "[FAIL]",
                        color = badgeColor,
                        containerColor = badgeBg
                    )
                }
            }

            Text(
                text = result.category.label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = CyanElectric
            )
            Text(
                text = result.detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            if (!result.errorDetail.isNullOrBlank()) {
                Surface(
                    color = CoralDim.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Error: ${result.errorDetail}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = CoralError,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}
