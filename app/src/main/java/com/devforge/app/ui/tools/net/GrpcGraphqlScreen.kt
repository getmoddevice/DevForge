package com.devforge.app.ui.tools.net

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.net.ProtobufFieldNode
import com.devforge.app.core.net.WirePayloadEncoding
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.ui.components.CodeLanguage
import com.devforge.app.ui.components.DevCodeEditor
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
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import com.devforge.app.ui.theme.VioletAccent
import com.devforge.app.ui.theme.VioletDim

@Composable
fun GrpcGraphqlScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: GrpcGraphqlViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.GRPC_GRAPHQL_LAB,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.GRPC_GRAPHQL_LAB)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GrpcGraphqlTab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanDim,
                                selectedLabelColor = CyanElectric
                            ),
                            modifier = Modifier.testTag("grpc_gql_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            state.error?.let { err ->
                item {
                    Surface(
                        color = CoralDim.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, CoralError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = CoralError, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            if (state.selectedTab == GrpcGraphqlTab.PROTOBUF) {
                item {
                    SectionCard(
                        title = "SCHEMA-LESS PROTOBUF WIRE DECODER",
                        trailing = {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.loadSampleWirePayload()
                                },
                                border = BorderStroke(1.dp, BorderActive),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("proto_load_sample_button")
                            ) {
                                Text("Sample", style = MaterialTheme.typography.labelMedium, color = CyanElectric)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WirePayloadEncoding.entries.forEach { enc ->
                                FilterChip(
                                    selected = state.wireEncoding == enc,
                                    onClick = { viewModel.setWireEncoding(enc) },
                                    label = { Text(enc.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VioletDim,
                                        selectedLabelColor = VioletAccent
                                    )
                                )
                            }
                        }

                        DevMonoTextField(
                            value = state.wireInput,
                            onValueChange = viewModel::setWireInput,
                            label = "Raw Hex or Base64 gRPC / Protobuf Wire Payload",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 8,
                            modifier = Modifier.testTag("proto_wire_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Auto-strip 5-byte gRPC HTTP/2 length frame",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Switch(
                                checked = state.detectGrpcFrame,
                                onCheckedChange = viewModel::setDetectGrpcFrame,
                                colors = SwitchDefaults.colors(checkedThumbColor = AmoledBlack, checkedTrackColor = EmeraldTerminal)
                            )
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.decodeProtobuf()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("proto_decode_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Decode Wire Tree", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                state.decodedMessage?.let { decoded ->
                    item {
                        SectionCard(
                            title = "WIRE FIELD TREE (${decoded.fields.size} ROOT FIELDS)",
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (decoded.hasGrpcFrameHeader) {
                                        StatusPill(
                                            text = if (decoded.grpcCompressed) "gRPC COMP" else "gRPC FRAME",
                                            color = VioletAccent,
                                            containerColor = VioletDim
                                        )
                                    }
                                    StatusPill(
                                        text = "${decoded.byteCount} B",
                                        color = CyanElectric,
                                        containerColor = CyanDim
                                    )
                                }
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                decoded.fields.forEach { node ->
                                    ProtobufNodeItem(node = node, depth = 0)
                                }
                            }
                        }
                    }

                    item {
                        TerminalOutputCard(
                            title = "DECODED PROTOBUF AST JSON",
                            content = state.decodedJson,
                            mimeType = PipePayload.MIME_JSON,
                            onPipeOutput = { showPipeSheet = true },
                            horizontalScroll = true
                        )
                    }
                }
            } else {
                item {
                    SectionCard(
                        title = "GRAPHQL QUERY & INTROSPECTION LAB",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.loadIntrospectionQuery()
                                    },
                                    border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("gql_introspection_button")
                                ) {
                                    Icon(Icons.Rounded.Schema, contentDescription = null, tint = VioletAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("__schema", style = MaterialTheme.typography.labelSmall, color = VioletAccent)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.loadSampleGraphqlQuery()
                                    },
                                    border = BorderStroke(1.dp, BorderActive),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("gql_load_sample_button")
                                ) {
                                    Text("Sample", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                                }
                            }
                        }
                    ) {
                        DevMonoTextField(
                            value = state.gqlEndpoint,
                            onValueChange = viewModel::setGqlEndpoint,
                            label = "GraphQL HTTPS Endpoint",
                            modifier = Modifier.testTag("gql_endpoint_input")
                        )

                        DevCodeEditor(
                            value = state.gqlQuery,
                            onValueChange = viewModel::setGqlQuery,
                            language = CodeLanguage.PLAIN,
                            label = "Operation (query / mutation)",
                            minHeight = 140.dp,
                            fieldTestTag = "gql_query_editor"
                        )

                        DevCodeEditor(
                            value = state.gqlVariablesJson,
                            onValueChange = viewModel::setGqlVariablesJson,
                            language = CodeLanguage.JSON,
                            label = "Variables JSON",
                            minHeight = 80.dp,
                            fieldTestTag = "gql_variables_editor"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("HEADERS (${state.gqlHeaders.size})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            TextButton(onClick = viewModel::addHeader) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Header", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }

                        state.gqlHeaders.forEachIndexed { idx, header ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = header.enabled,
                                    onCheckedChange = { viewModel.updateHeader(idx, header.key, header.value, it) },
                                    colors = CheckboxDefaults.colors(checkedColor = EmeraldTerminal)
                                )
                                DevMonoTextField(
                                    value = header.key,
                                    onValueChange = { viewModel.updateHeader(idx, it, header.value, header.enabled) },
                                    label = "Header",
                                    modifier = Modifier.weight(1f)
                                )
                                DevMonoTextField(
                                    value = header.value,
                                    onValueChange = { viewModel.updateHeader(idx, header.key, it, header.enabled) },
                                    label = "Value",
                                    modifier = Modifier.weight(1.2f)
                                )
                                IconButton(onClick = { viewModel.removeHeader(idx) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove header", tint = CoralError)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.executeGraphqlQuery()
                            },
                            enabled = !state.isExecutingGraphql,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gql_execute_button")
                        ) {
                            if (state.isExecutingGraphql) {
                                CircularProgressIndicator(color = AmoledBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Executing GraphQL POST...", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Execute GraphQL Operation", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                state.gqlResponse?.let { resp ->
                    item {
                        SectionCard(
                            title = "RESPONSE TELEMETRY",
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = "HTTP ${resp.statusCode}",
                                        color = if (resp.statusCode in 200..299) EmeraldTerminal else AmberMetric,
                                        containerColor = if (resp.statusCode in 200..299) EmeraldDim else AmberDim
                                    )
                                    StatusPill(
                                        text = "${resp.latencyMs}ms • ${resp.sizeBytes}B",
                                        color = CyanElectric,
                                        containerColor = CyanDim
                                    )
                                }
                            }
                        ) {
                            val responsePayload = PipePayload(
                                data = resp.formattedBody,
                                mimeType = PipePayload.MIME_JSON,
                                sourceToolId = DevToolId.GRPC_GRAPHQL_LAB.id
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPipeToTool(DevToolId.JSON_YAML_FORMATTER, responsePayload)
                                    },
                                    border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("gql_pipe_formatter_button")
                                ) {
                                    Icon(Icons.Rounded.DataObject, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Format JSON", style = MaterialTheme.typography.labelMedium, color = EmeraldTerminal)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPipeToTool(DevToolId.JSON_TO_CODE, responsePayload)
                                    },
                                    border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("gql_pipe_code_button")
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("To Code", style = MaterialTheme.typography.labelMedium, color = CyanElectric)
                                }
                            }
                        }
                    }

                    item {
                        TerminalOutputCard(
                            title = "GRAPHQL RESPONSE JSON",
                            content = resp.formattedBody,
                            mimeType = PipePayload.MIME_JSON,
                            onPipeOutput = { showPipeSheet = true },
                            horizontalScroll = true
                        )
                    }
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.GRPC_GRAPHQL_LAB),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}

@Composable
private fun ProtobufNodeItem(
    node: ProtobufFieldNode,
    depth: Int
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 14).dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = "#${node.fieldNumber}",
                        color = CyanElectric,
                        containerColor = CyanDim
                    )
                    Text(
                        text = node.rawSummary,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = TextPrimary
                    )
                }
                StatusPill(
                    text = node.wireType.label.uppercase(),
                    color = AmberMetric,
                    containerColor = AmberDim
                )
            }
            if (node.interpretations.isNotEmpty()) {
                Text(
                    text = node.interpretations.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = TextSecondary
                )
            }
            node.nestedFields.forEach { child ->
                ProtobufNodeItem(node = child, depth = depth + 1)
            }
        }
    }
}
