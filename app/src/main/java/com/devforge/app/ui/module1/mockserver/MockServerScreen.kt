package com.devforge.app.ui.module1.mockserver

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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderActive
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

@Composable
fun MockServerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: MockServerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildLatestLogPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.MOCK_HTTP_SERVER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.MOCK_HTTP_SERVER)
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
                    title = "SERVER DAEMON",
                    trailing = {
                        StatusPill(
                            text = if (state.isRunning) "LISTENING :${state.portText}" else "STOPPED",
                            color = if (state.isRunning) EmeraldTerminal else TextMuted,
                            containerColor = if (state.isRunning) EmeraldDim else SurfaceElevated
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.portText,
                            onValueChange = viewModel::setPortText,
                            label = "Port",
                            modifier = Modifier.weight(0.32f)
                        )
                        DevMonoTextField(
                            value = state.routePath,
                            onValueChange = viewModel::setRoutePath,
                            label = "Route (* for all)",
                            modifier = Modifier.weight(0.68f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.statusCodeText,
                            onValueChange = viewModel::setStatusCodeText,
                            label = "Status Code",
                            modifier = Modifier.weight(0.35f)
                        )
                        DevMonoTextField(
                            value = state.contentType,
                            onValueChange = viewModel::setContentType,
                            label = "Content-Type",
                            modifier = Modifier.weight(0.65f)
                        )
                    }

                    DevMonoTextField(
                        value = state.customHeadersText,
                        onValueChange = viewModel::setCustomHeadersText,
                        label = "Response Headers (Key: Value per line)",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4
                    )

                    DevMonoTextField(
                        value = state.responseBody,
                        onValueChange = viewModel::setResponseBody,
                        label = "Mock Response Body",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 8
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::toggleServer,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRunning) CoralError else EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("mock_server_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (state.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.isRunning) "Stop Server" else "Start Server",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (state.isRunning) {
                            OutlinedButton(
                                onClick = viewModel::sendSelfTestLoopback,
                                border = BorderStroke(1.dp, CyanElectric),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mock_server_test_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Self-Test", style = MaterialTheme.typography.labelLarge, color = CyanElectric)
                            }
                        }
                    }

                    if (state.isRunning) {
                        val endpoint = "http://127.0.0.1:${state.portText}${state.routePath.let { if (it == "*") "/test" else it }}"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = endpoint,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanElectric,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                onPipeToTool(
                                    DevToolId.REST_WS_CLIENT,
                                    PipePayload(endpoint, PipePayload.MIME_URL, DevToolId.MOCK_HTTP_SERVER.id)
                                )
                            }) {
                                Text("Open in REST", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }
                    }

                    state.selfTestStatus?.let { status ->
                        StatusPill(status, CyanElectric, CyanDim.copy(alpha = 0.5f))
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INCOMING TRAFFIC LOG (${state.logs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (outputPayload != null) {
                            TextButton(onClick = { showPipeSheet = true }) {
                                Text("Pipe Latest", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }
                        if (state.logs.isNotEmpty()) {
                            TextButton(onClick = viewModel::clearLogs) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }

            if (state.logs.isEmpty()) {
                item {
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Start the server and hit http://127.0.0.1:${state.portText}${state.routePath} from Self-Test or REST Client.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.logs, key = { it.id }) { log ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderActive),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(log.method, EmeraldTerminal, EmeraldDim)
                                    Text(log.path, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                }
                                Text(log.timestamp, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            if (log.headers.isNotBlank()) {
                                Text(log.headers, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            if (log.body.isNotBlank()) {
                                Text(log.body, style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.MOCK_HTTP_SERVER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
