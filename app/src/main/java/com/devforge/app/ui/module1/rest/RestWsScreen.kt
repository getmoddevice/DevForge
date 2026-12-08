package com.devforge.app.ui.module1.rest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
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
fun RestWsScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: RestWsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedRequests by viewModel.savedRequests.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var showCurlImport by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showSavedList by remember { mutableStateOf(false) }
    var showPipeSheet by remember { mutableStateOf(false) }
    var responseTab by remember { mutableStateOf(0) }

    val outputPayload = viewModel.buildCurrentOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.REST_WS_CLIENT,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.REST_WS_CLIENT)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RestMode.entries.forEach { m ->
                        FilterChip(
                            selected = state.mode == m,
                            onClick = { viewModel.setMode(m) },
                            label = { Text(m.name, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanDim,
                                selectedLabelColor = CyanElectric,
                                containerColor = SurfaceObsidian,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("mode_chip_${m.name}")
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (state.mode == RestMode.HTTP) {
                        OutlinedButton(
                            onClick = { showCurlImport = true },
                            border = BorderStroke(1.dp, BorderActive),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("cURL", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { showSavedList = true },
                            border = BorderStroke(1.dp, BorderActive),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${savedRequests.size}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (state.error != null) {
                item {
                    Surface(
                        color = CoralDim.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, CoralError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.error ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (state.mode == RestMode.HTTP) {
                item {
                    SectionCard(
                        title = "REQUEST",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(
                                    onClick = viewModel::loadSampleRequest,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("rest_load_sample_button")
                                ) {
                                    Text("Sample", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                                }
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(viewModel.exportCurl()))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy cURL", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = { showSaveDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Save", style = MaterialTheme.typography.labelSmall, color = EmeraldTerminal)
                                }
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HttpMethod.entries.forEach { method ->
                                FilterChip(
                                    selected = state.method == method,
                                    onClick = { viewModel.setMethod(method) },
                                    label = { Text(method.name, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldDim,
                                        selectedLabelColor = EmeraldTerminal,
                                        containerColor = AmoledBlack,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("http_method_${method.name}")
                                )
                            }
                        }

                        DevMonoTextField(
                            value = state.url,
                            onValueChange = viewModel::setUrl,
                            label = "Endpoint URL",
                            placeholder = "https://httpbin.org/get",
                            modifier = Modifier.testTag("http_url_input")
                        )

                        Button(
                            onClick = viewModel::executeHttpRequest,
                            enabled = !state.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanElectric,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("http_send_button")
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    color = AmoledBlack,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Request", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                item {
                    SectionCard(
                        title = "HEADERS (${state.headers.size})",
                        trailing = {
                            TextButton(onClick = viewModel::addHeader) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    ) {
                        state.headers.forEachIndexed { idx, header ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DevMonoTextField(
                                    value = header.key,
                                    onValueChange = { viewModel.updateHeader(idx, it, header.value, header.enabled) },
                                    label = "Key",
                                    modifier = Modifier.weight(0.42f)
                                )
                                DevMonoTextField(
                                    value = header.value,
                                    onValueChange = { viewModel.updateHeader(idx, header.key, it, header.enabled) },
                                    label = "Value",
                                    modifier = Modifier.weight(0.48f)
                                )
                                IconButton(
                                    onClick = { viewModel.removeHeader(idx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Remove header",
                                        tint = CoralError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.method.hasBody) {
                    item {
                        SectionCard(title = "BODY PAYLOAD") {
                            DevMonoTextField(
                                value = state.requestBody,
                                onValueChange = viewModel::setRequestBody,
                                label = "JSON / Raw Body",
                                singleLine = false,
                                minLines = 4,
                                maxLines = 10,
                                modifier = Modifier.testTag("http_body_input")
                            )
                        }
                    }
                }

                state.httpResult?.let { res ->
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val (scColor, scBg) = when (res.statusCode) {
                                    in 200..299 -> EmeraldTerminal to EmeraldDim
                                    in 300..399 -> AmberMetric to AmberDim
                                    else -> CoralError to CoralDim
                                }
                                StatusPill("${res.statusCode} ${res.statusMessage}", scColor, scBg)
                                StatusPill("${res.latencyMs} ms", CyanElectric, CyanDim.copy(alpha = 0.5f))
                                StatusPill("${res.sizeBytes} B", TextPrimary, SurfaceElevated)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = responseTab == 0,
                                    onClick = { responseTab = 0 },
                                    label = { Text("Body", style = MaterialTheme.typography.labelMedium) }
                                )
                                FilterChip(
                                    selected = responseTab == 1,
                                    onClick = { responseTab = 1 },
                                    label = { Text("Headers", style = MaterialTheme.typography.labelMedium) }
                                )
                            }

                            TerminalOutputCard(
                                title = if (responseTab == 0) "RESPONSE BODY" else "RESPONSE HEADERS",
                                content = if (responseTab == 0) res.bodyText else res.headersText,
                                mimeType = if (responseTab == 0 && res.isJson) PipePayload.MIME_JSON else PipePayload.MIME_TEXT_PLAIN,
                                onPipeOutput = { showPipeSheet = true },
                                horizontalScroll = true
                            )
                        }
                    }
                }
            } else {
                item {
                    SectionCard(
                        title = "WEBSOCKET STREAM",
                        trailing = {
                            StatusPill(
                                text = when {
                                    state.wsConnected -> "CONNECTED"
                                    state.wsConnecting -> "CONNECTING"
                                    else -> "OFFLINE"
                                },
                                color = if (state.wsConnected) EmeraldTerminal else TextSecondary,
                                containerColor = if (state.wsConnected) EmeraldDim else SurfaceElevated
                            )
                        }
                    ) {
                        DevMonoTextField(
                            value = state.wsUrl,
                            onValueChange = viewModel::setWsUrl,
                            label = "WebSocket URI (ws:// or wss://)",
                            modifier = Modifier.testTag("ws_url_input")
                        )

                        Button(
                            onClick = viewModel::toggleWebSocketConnection,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.wsConnected || state.wsConnecting) CoralError else EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ws_connect_button")
                        ) {
                            Icon(
                                imageVector = if (state.wsConnected || state.wsConnecting) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.wsConnected || state.wsConnecting) "Disconnect" else "Connect WebSocket",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DevMonoTextField(
                                value = state.wsOutboundText,
                                onValueChange = viewModel::setWsOutboundText,
                                label = "Outbound Message",
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = viewModel::sendWebSocketMessage,
                                enabled = state.wsConnected,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanElectric,
                                    contentColor = AmoledBlack
                                ),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send WS message")
                            }
                        }
                    }
                }

                item {
                    val transcript = state.wsLogs.joinToString("\n") { "[${it.direction}] ${it.message}" }
                    TerminalOutputCard(
                        title = "STREAM LOG (${state.wsLogs.size})",
                        content = transcript,
                        mimeType = PipePayload.MIME_TEXT_PLAIN,
                        onPipeOutput = if (transcript.isNotBlank()) {
                            { showPipeSheet = true }
                        } else null
                    )
                }
            }
        }
    }

    if (showCurlImport) {
        var curlText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCurlImport = false },
            containerColor = SurfaceObsidian,
            title = { Text("Import cURL Command", style = MaterialTheme.typography.titleLarge) },
            text = {
                DevMonoTextField(
                    value = curlText,
                    onValueChange = { curlText = it },
                    label = "Paste cURL",
                    placeholder = "curl -X POST https://httpbin.org/post -H 'Content-Type: application/json' -d '{\"a\":1}'",
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importCurl(curlText)
                    showCurlImport = false
                }) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCurlImport = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveDialog) {
        var reqName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = SurfaceObsidian,
            title = { Text("Save Request", style = MaterialTheme.typography.titleLarge) },
            text = {
                DevMonoTextField(
                    value = reqName,
                    onValueChange = { reqName = it },
                    label = "Collection Label",
                    placeholder = "Auth Health Check"
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCurrentRequest(reqName)
                    showSaveDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSavedList) {
        AlertDialog(
            onDismissRequest = { showSavedList = false },
            containerColor = SurfaceObsidian,
            title = { Text("Saved Requests", style = MaterialTheme.typography.titleLarge) },
            text = {
                if (savedRequests.isEmpty()) {
                    Text("No saved requests yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(260.dp)
                    ) {
                        items(savedRequests, key = { it.id }) { item ->
                            Surface(
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.loadSavedRequest(item)
                                        showSavedList = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("${item.method} ${item.url}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { viewModel.deleteSavedRequest(item.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CoralError)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedList = false }) { Text("Close") }
            }
        )
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.REST_WS_CLIENT),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
