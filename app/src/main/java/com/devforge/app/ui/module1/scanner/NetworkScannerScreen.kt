package com.devforge.app.ui.module1.scanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import com.devforge.app.ui.theme.VioletAccent
import com.devforge.app.ui.theme.VioletDim

@Composable
fun NetworkScannerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: NetworkScannerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.NETWORK_PORT_SCANNER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.NETWORK_PORT_SCANNER)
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
                Surface(
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("LOCAL INTERFACE (${state.localInterfaceName})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text("${state.localIp} • ${state.subnetPrefix}.0/24", style = MaterialTheme.typography.titleSmall, color = CyanElectric)
                        }
                        StatusPill("IPV4", EmeraldTerminal, EmeraldDim)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.activeTab == ScanTab.PORT_SCAN,
                        onClick = { viewModel.setTab(ScanTab.PORT_SCAN) },
                        label = { Text("TCP Port Scan", style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VioletDim,
                            selectedLabelColor = VioletAccent
                        )
                    )
                    FilterChip(
                        selected = state.activeTab == ScanTab.SUBNET_DISCOVERY,
                        onClick = { viewModel.setTab(ScanTab.SUBNET_DISCOVERY) },
                        label = { Text("Subnet /24 Sweep", style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VioletDim,
                            selectedLabelColor = VioletAccent
                        )
                    )
                }
            }

            item {
                SectionCard(title = if (state.activeTab == ScanTab.PORT_SCAN) "PORT SCANNER" else "SUBNET DISCOVERY") {
                    if (state.activeTab == ScanTab.PORT_SCAN) {
                        DevMonoTextField(
                            value = state.targetHost,
                            onValueChange = viewModel::setTargetHost,
                            label = "Target Host / IP",
                            placeholder = "127.0.0.1",
                            modifier = Modifier.testTag("scanner_host_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PortProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = state.selectedProfile == profile,
                                    onClick = { viewModel.setProfile(profile) },
                                    label = { Text(profile.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanDim,
                                        selectedLabelColor = CyanElectric
                                    )
                                )
                            }
                        }

                        if (state.selectedProfile == PortProfile.CUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DevMonoTextField(
                                    value = state.rangeStart,
                                    onValueChange = viewModel::setRangeStart,
                                    label = "Start Port",
                                    modifier = Modifier.weight(1f)
                                )
                                DevMonoTextField(
                                    value = state.rangeEnd,
                                    onValueChange = viewModel::setRangeEnd,
                                    label = "End Port",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Probing ${state.subnetPrefix}.1 – ${state.subnetPrefix}.254 via ICMP + TCP (80, 443, 22, 8080)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    DevMonoTextField(
                        value = state.timeoutMsText,
                        onValueChange = viewModel::setTimeoutMs,
                        label = "Socket Timeout (ms)"
                    )

                    Button(
                        onClick = {
                            if (state.isScanning) {
                                viewModel.cancelScan()
                            } else if (state.activeTab == ScanTab.PORT_SCAN) {
                                viewModel.startPortScan()
                            } else {
                                viewModel.startSubnetScan()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isScanning) CoralError else VioletAccent,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("scanner_start_button")
                    ) {
                        Icon(
                            imageVector = if (state.isScanning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state.isScanning) "Abort Scan" else if (state.activeTab == ScanTab.PORT_SCAN) "Scan Ports" else "Discover LAN Hosts",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (state.isScanning || state.progress > 0f) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            color = VioletAccent,
                            trackColor = SurfaceObsidian,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    state.error?.let { err ->
                        Surface(
                            color = CoralDim.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, CoralError),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(err, style = MaterialTheme.typography.bodySmall, color = CoralError, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }

            if (state.activeTab == ScanTab.PORT_SCAN) {
                item {
                    Text(
                        text = "OPEN PORTS (${state.openPorts.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                items(state.openPorts, key = { it.port }) { port ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill("PORT ${port.port}", EmeraldTerminal, EmeraldDim)
                                Text(port.service, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            Text("${port.rttMs} ms", style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "DISCOVERED HOSTS (${state.discoveredHosts.size}) • TAP TO PORT-SCAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                items(state.discoveredHosts, key = { it.ip }) { host ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectHostForPortScan(host.ip) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(host.ip, style = MaterialTheme.typography.titleSmall, color = CyanElectric)
                                Text(
                                    text = buildString {
                                        append(host.hostname)
                                        if (host.openHintPorts.isNotEmpty()) {
                                            append(" • Open: ${host.openHintPorts.joinToString(",")}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill("${host.rttMs} ms", EmeraldTerminal, EmeraldDim)
                        }
                    }
                }
            }

            if (state.reportJson.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "SCAN JSON REPORT",
                        content = state.reportJson,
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.NETWORK_PORT_SCANNER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
