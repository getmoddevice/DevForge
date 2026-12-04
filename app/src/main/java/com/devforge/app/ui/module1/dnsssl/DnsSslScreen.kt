package com.devforge.app.ui.module1.dnsssl

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import com.devforge.app.ui.theme.AmberDim
import com.devforge.app.ui.theme.AmberMetric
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

@Composable
fun DnsSslScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: DnsSslViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.DNS_SSL_INSPECTOR,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.DNS_SSL_INSPECTOR)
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
                SectionCard(title = "TARGET & DOH RESOLVER") {
                    DevMonoTextField(
                        value = state.hostInput,
                        onValueChange = viewModel::setHostInput,
                        label = "Domain or URL",
                        placeholder = "github.com",
                        modifier = Modifier.testTag("dns_host_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DohProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = state.dohProvider == provider,
                                onClick = { viewModel.setDohProvider(provider) },
                                label = { Text(provider.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanDim,
                                    selectedLabelColor = CyanElectric
                                )
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::inspectDomain,
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanElectric,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dns_inspect_button")
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(color = AmoledBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Inspect DNS, TLS & RDAP", style = MaterialTheme.typography.labelLarge)
                        }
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

            state.sslInfo?.let { ssl ->
                item {
                    SectionCard(
                        title = "TLS / SSL CERTIFICATE",
                        trailing = {
                            val (color, bg) = when {
                                ssl.daysRemaining <= 7 -> CoralError to CoralDim
                                ssl.daysRemaining <= 30 -> AmberMetric to AmberDim
                                else -> EmeraldTerminal to EmeraldDim
                            }
                            StatusPill("${ssl.daysRemaining}d LEFT", color, bg)
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(16.dp))
                            Text("Valid: ${ssl.validFrom} -> ${ssl.validUntil}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        Text("Subject: ${ssl.subject}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("Issuer: ${ssl.issuer}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("Algorithm: ${ssl.signatureAlgorithm} • Serial: ${ssl.serialHex}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Text("SHA-256: ${ssl.sha256Fingerprint}", style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                        if (ssl.sans.isNotEmpty()) {
                            Text("SANs: ${ssl.sans.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }

            state.rdapInfo?.let { rdap ->
                item {
                    SectionCard(title = "RDAP / WHOIS REGISTRATION") {
                        Text("Registrar: ${rdap.registrar}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text("Created: ${rdap.registeredAt} • Expires: ${rdap.expiresAt}", style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                        if (rdap.statuses.isNotEmpty()) {
                            Text("Status: ${rdap.statuses.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        if (rdap.nameservers.isNotEmpty()) {
                            Text("Nameservers: ${rdap.nameservers.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                }
            }

            if (state.dnsRecords.isNotEmpty()) {
                item {
                    Text(
                        text = "DNS RECORDS (${state.dnsRecords.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                items(state.dnsRecords) { record ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(record.type, AmberMetric, AmberDim)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.value, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text("TTL ${record.ttl}s • ${record.name}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }

            if (state.reportJson.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "STRUCTURED JSON REPORT",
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.DNS_SSL_INSPECTOR),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
