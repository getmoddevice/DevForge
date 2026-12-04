package com.devforge.app.ui.module4.hardware

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.ui.components.DevForgeToolScaffold
import com.devforge.app.ui.components.PipeTargetSheet
import com.devforge.app.ui.components.SectionCard
import com.devforge.app.ui.components.StatusPill
import com.devforge.app.ui.components.TerminalOutputCard
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun HardwareProfilerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: HardwareProfilerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose { viewModel.stopSensors() }
    }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.HARDWARE_PROFILER,
        onBack = onBack,
        outputPayload = outputPayload,
        compatiblePipeTargets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.HARDWARE_PROFILER),
        onPipeToTool = onPipeToTool
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionCard(
                    title = "SYSTEM & HARDWARE TEE",
                    trailing = {
                        StatusPill(state.keystoreLevel.name, EmeraldTerminal, EmeraldDim)
                    }
                ) {
                    Text(state.model, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(state.androidVersion, style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                    Text("CPU Cores: ${state.cpuCores} • ABIs: ${state.abis}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = String.format(Locale.US, "Storage: %.1f GB free / %.1f GB total", state.freeStorageGb, state.totalStorageGb),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                SectionCard(
                    title = "MEMORY TELEMETRY",
                    trailing = {
                        StatusPill("${state.usedRamPercent}% USED", CyanElectric, CyanDim.copy(alpha = 0.5f))
                    }
                ) {
                    LinearProgressIndicator(
                        progress = { (state.usedRamPercent / 100f).coerceIn(0f, 1f) },
                        color = CyanElectric,
                        trackColor = AmoledBlack,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Avail: ${state.availableRamMb} MB", style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal)
                        Text("Total: ${state.totalRamMb} MB", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item {
                SectionCard(title = "LIVE SENSOR STREAMS") {
                    Text(
                        text = "Accelerometer (m/s²): " + (state.accel?.let {
                            String.format(Locale.US, "X=%.2f  Y=%.2f  Z=%.2f", it.first, it.second, it.third)
                        } ?: "Unavailable"),
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldTerminal
                    )
                    Text(
                        text = "Gyroscope (rad/s): " + (state.gyro?.let {
                            String.format(Locale.US, "X=%.3f  Y=%.3f  Z=%.3f", it.first, it.second, it.third)
                        } ?: "Unavailable"),
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanElectric
                    )
                    Text(
                        text = "Magnetometer (µT): " + (state.magnet?.let {
                            String.format(Locale.US, "X=%.1f  Y=%.1f  Z=%.1f", it.first, it.second, it.third)
                        } ?: "Unavailable"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                TerminalOutputCard(
                    title = "HARDWARE SNAPSHOT JSON",
                    content = outputPayload.data,
                    mimeType = PipePayload.MIME_JSON,
                    onPipeOutput = { showPipeSheet = true }
                )
            }
        }
    }

    if (showPipeSheet) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.HARDWARE_PROFILER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
