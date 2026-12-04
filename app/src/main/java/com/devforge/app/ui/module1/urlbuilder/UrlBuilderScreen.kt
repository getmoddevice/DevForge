package com.devforge.app.ui.module1.urlbuilder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.devforge.app.ui.components.TerminalOutputCard
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun UrlBuilderScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: UrlBuilderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.URL_PARSER_BUILDER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.URL_PARSER_BUILDER),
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
                SectionCard(title = "RAW URL INPUT") {
                    DevMonoTextField(
                        value = state.rawUrl,
                        onValueChange = viewModel::parseRawUrl,
                        label = "Full URL",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.testTag("url_raw_input")
                    )
                    state.parseError?.let { err ->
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
                SectionCard(title = "URI COMPONENTS") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.scheme,
                            onValueChange = { viewModel.updateComponents(scheme = it) },
                            label = "Scheme",
                            modifier = Modifier.weight(0.3f)
                        )
                        DevMonoTextField(
                            value = state.host,
                            onValueChange = { viewModel.updateComponents(host = it) },
                            label = "Host",
                            modifier = Modifier.weight(0.48f)
                        )
                        DevMonoTextField(
                            value = state.port,
                            onValueChange = { viewModel.updateComponents(port = it) },
                            label = "Port",
                            modifier = Modifier.weight(0.22f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.path,
                            onValueChange = { viewModel.updateComponents(path = it) },
                            label = "Path",
                            modifier = Modifier.weight(0.65f)
                        )
                        DevMonoTextField(
                            value = state.fragment,
                            onValueChange = { viewModel.updateComponents(fragment = it) },
                            label = "Fragment",
                            modifier = Modifier.weight(0.35f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("URL-Encode Query Parameters", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Switch(
                            checked = state.urlEncodeValues,
                            onCheckedChange = { viewModel.updateComponents(encode = it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = AmoledBlack, checkedTrackColor = CyanElectric)
                        )
                    }
                }
            }

            item {
                SectionCard(
                    title = "QUERY PARAMETERS (${state.queryParams.size})",
                    trailing = {
                        TextButton(onClick = viewModel::addQueryParam) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Param", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                ) {
                    if (state.queryParams.isEmpty()) {
                        Text("No query parameters. Tap Add Param to append one.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        state.queryParams.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = item.enabled,
                                    onCheckedChange = { viewModel.updateQueryParam(idx, item.key, item.value, it) },
                                    colors = CheckboxDefaults.colors(checkedColor = CyanElectric, checkmarkColor = AmoledBlack)
                                )
                                DevMonoTextField(
                                    value = item.key,
                                    onValueChange = { viewModel.updateQueryParam(idx, it, item.value, item.enabled) },
                                    label = "Key",
                                    modifier = Modifier.weight(0.45f)
                                )
                                DevMonoTextField(
                                    value = item.value,
                                    onValueChange = { viewModel.updateQueryParam(idx, item.key, it, item.enabled) },
                                    label = "Value",
                                    modifier = Modifier.weight(0.55f)
                                )
                                IconButton(
                                    onClick = { viewModel.removeQueryParam(idx) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove parameter", tint = CoralError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                TerminalOutputCard(
                    title = "COMPILED URL",
                    content = state.rawUrl,
                    mimeType = PipePayload.MIME_URL,
                    onPipeOutput = { showPipeSheet = true },
                    horizontalScroll = true
                )
            }
        }
    }

    if (showPipeSheet) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.URL_PARSER_BUILDER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
