package com.devforge.app.ui.module1.ping

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.ui.components.DevForgeToolScaffold
import com.devforge.app.ui.components.DevMonoTextField
import com.devforge.app.ui.components.PipeTargetSheet
import com.devforge.app.ui.components.SectionCard
import com.devforge.app.ui.components.StatusPill
import com.devforge.app.ui.components.TerminalOutputCard
import com.devforge.app.ui.theme.AmberMetric
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderActive
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary

@Composable
fun LatencyMonitorScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: LatencyMonitorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.PING_LATENCY_MONITOR,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.PING_LATENCY_MONITOR)
        } ?: emptyList(),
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
                    title = "PROBE TARGET",
                    trailing = {
                        StatusPill(
                            text = if (state.isRunning) "LIVE" else "IDLE",
                            color = if (state.isRunning) EmeraldTerminal else TextMuted,
                            containerColor = if (state.isRunning) EmeraldDim else SurfaceObsidian
                        )
                    }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProbeProtocol.entries.forEach { proto ->
                            FilterChip(
                                selected = state.protocol == proto,
                                onClick = { viewModel.setProtocol(proto) },
                                label = { Text("${proto.name} Probe", style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanDim,
                                    selectedLabelColor = CyanElectric
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.targetInput,
                            onValueChange = viewModel::setTargetInput,
                            label = if (state.protocol == ProbeProtocol.TCP) "Host / IP" else "HTTP/HTTPS URL",
                            modifier = Modifier
                                .weight(if (state.protocol == ProbeProtocol.TCP) 0.72f else 1f)
                                .testTag("ping_target_input")
                        )
                        if (state.protocol == ProbeProtocol.TCP) {
                            DevMonoTextField(
                                value = state.portText,
                                onValueChange = viewModel::setPortText,
                                label = "Port",
                                modifier = Modifier.weight(0.28f)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Interval:", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        listOf(500L to "0.5s", 1000L to "1s", 2000L to "2s").forEach { (ms, label) ->
                            FilterChip(
                                selected = state.intervalMs == ms,
                                onClick = { viewModel.setIntervalMs(ms) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::toggleMonitor,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRunning) CoralError else EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ping_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (state.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isRunning) "Pause Probe" else "Start Probe", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = viewModel::resetSamples,
                            border = BorderStroke(1.dp, BorderActive),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset samples", tint = TextPrimary)
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox("NOW", state.latestMs?.let { "${it}ms" } ?: "--", CyanElectric, Modifier.weight(1f))
                    MetricBox("AVG", state.avgMs?.let { "${it}ms" } ?: "--", EmeraldTerminal, Modifier.weight(1f))
                    MetricBox("JITTER", state.jitterMs?.let { "${it}ms" } ?: "--", AmberMetric, Modifier.weight(1f))
                    MetricBox("LOSS", "${state.lossPercent}%", if (state.lossPercent > 0) CoralError else TextPrimary, Modifier.weight(1f))
                }
            }

            item {
                SectionCard(
                    title = "RTT TELEMETRY GRAPH (${state.samples.size} SAMPLES)",
                    trailing = {
                        val rangeText = if (state.minMs != null && state.maxMs != null) {
                            "${state.minMs}–${state.maxMs} ms"
                        } else "No data"
                        Text(rangeText, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                ) {
                    LatencyCanvasGraph(
                        samples = state.samples,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                }
            }

            if (outputPayload != null) {
                item {
                    TerminalOutputCard(
                        title = "TELEMETRY JSON",
                        content = outputPayload.data,
                        mimeType = PipePayload.MIME_JSON,
                        onPipeOutput = { showPipeSheet = true },
                        horizontalScroll = true
                    )
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.PING_LATENCY_MONITOR),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = valueColor)
        }
    }
}

@Composable
private fun LatencyCanvasGraph(
    samples: List<LatencySample>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AmoledBlack,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val w = size.width
            val h = size.height

            val gridColor = Color(0xFF1E293B)
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (samples.isEmpty()) return@Canvas

            val maxRtt = (samples.maxOfOrNull { it.rttMs } ?: 100L).coerceAtLeast(25L).toFloat() * 1.2f
            val stepX = if (samples.size <= 1) w else w / (samples.size - 1).toFloat()

            val linePath = Path()
            val fillPath = Path()

            samples.forEachIndexed { idx, sample ->
                val x = idx * stepX
                val y = if (sample.success) {
                    h - ((sample.rttMs.toFloat() / maxRtt) * h).coerceIn(0f, h)
                } else {
                    h
                }
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == samples.lastIndex) {
                    fillPath.lineTo(x, h)
                    fillPath.close()
                }
            }

            if (samples.size >= 2) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(CyanElectric.copy(alpha = 0.28f), Color.Transparent),
                        startY = 0f,
                        endY = h
                    )
                )
                drawPath(
                    path = linePath,
                    color = CyanElectric,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            samples.forEachIndexed { idx, sample ->
                val x = idx * stepX
                val y = if (sample.success) {
                    h - ((sample.rttMs.toFloat() / maxRtt) * h).coerceIn(0f, h)
                } else {
                    h - 4.dp.toPx()
                }
                val dotColor = when {
                    !sample.success -> CoralError
                    sample.rttMs < 80 -> EmeraldTerminal
                    sample.rttMs < 200 -> AmberMetric
                    else -> CoralError
                }
                drawCircle(
                    color = dotColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }
    }
}
