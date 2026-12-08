package com.devforge.app.ui.tools.plugins

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun PluginHubScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: PluginHubViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showPipeSheet by remember { mutableStateOf(false) }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importManifestUri(uri)
        }
    }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.PLUGIN_HUB,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.PLUGIN_HUB)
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
                    PluginHubTab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldDim,
                                selectedLabelColor = EmeraldTerminal
                            ),
                            modifier = Modifier.testTag("plugin_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            state.statusMessage?.let { msg ->
                item {
                    Surface(
                        color = EmeraldDim.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = EmeraldTerminal,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            state.error?.let { err ->
                item {
                    Surface(
                        color = CoralDim.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, CoralError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (state.selectedTab == PluginHubTab.SANDBOX) {
                item {
                    SectionCard(
                        title = "INSTALLED PLUGINS (${state.plugins.size})",
                        trailing = {
                            StatusPill(
                                text = "SANDBOXED",
                                color = EmeraldTerminal,
                                containerColor = EmeraldDim
                            )
                        }
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.plugins, key = { it.id }) { plugin ->
                                val selected = plugin.id == state.selectedPlugin?.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectPlugin(plugin) },
                                    label = {
                                        Text(
                                            text = "${plugin.name} [${plugin.badge}]",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanDim,
                                        selectedLabelColor = CyanElectric
                                    ),
                                    modifier = Modifier.testTag("plugin_chip_${plugin.id}")
                                )
                            }
                        }

                        state.selectedPlugin?.let { active ->
                            Surface(
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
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
                                        Text(
                                            text = "${active.name} v${active.version}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        StatusPill(
                                            text = "${active.steps.size} STEP(S)",
                                            color = AmberMetric,
                                            containerColor = AmberDim
                                        )
                                    }
                                    Text(
                                        text = "${active.description} • Author: ${active.author}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = active.steps.joinToString(" -> ") { it.type.label },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanElectric
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = "INPUT PAYLOAD") {
                        DevCodeEditor(
                            value = state.inputText,
                            onValueChange = viewModel::setInputText,
                            language = CodeLanguage.PLAIN,
                            minHeight = 130.dp,
                            placeholder = "Enter text, JSON, Base58, or Bech32 payload..."
                        )

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.executeSelectedPlugin()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("plugin_execute_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Execute Plugin Pipeline", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                state.lastResult?.let { result ->
                    item {
                        SectionCard(
                            title = "EXECUTION TRACE",
                            trailing = {
                                StatusPill(
                                    text = "${result.durationMs} ms",
                                    color = CyanElectric,
                                    containerColor = CyanDim
                                )
                            }
                        ) {
                            result.stepLogs.forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    item {
                        TerminalOutputCard(
                            title = "PLUGIN OUTPUT (${result.pluginName.uppercase()})",
                            content = result.output,
                            mimeType = result.outputMime,
                            onPipeOutput = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showPipeSheet = true
                            }
                        )
                    }
                }
            } else if (state.selectedTab == PluginHubTab.SCRIPT) {
                item {
                    SectionCard(
                        title = "SANDBOXED SCRIPT PRESETS (ISOLATED)",
                        trailing = {
                            StatusPill(
                                text = "NO FS/NET",
                                color = EmeraldTerminal,
                                containerColor = EmeraldDim
                            )
                        }
                    ) {
                        Text(
                            text = "Deterministic JS-like DSL, bitwise/hex ops, and JSONPath queries bounded to 2,000 steps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.scriptPresets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = preset.id == state.selectedScriptPresetId,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectScriptPreset(preset)
                                    },
                                    label = {
                                        Text("${preset.title} [${preset.badge}]", style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanDim,
                                        selectedLabelColor = CyanElectric
                                    ),
                                    modifier = Modifier.testTag("script_preset_${preset.id}")
                                )
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = "SCRIPT SOURCE (`input` BOUND)") {
                        DevCodeEditor(
                            value = state.scriptSource,
                            onValueChange = viewModel::setScriptSource,
                            language = CodeLanguage.KOTLIN,
                            label = "DSL / JSONPath / Bitwise",
                            minHeight = 120.dp,
                            placeholder = "let val = jsonPath(input, \"$.id\"); val |> base58Encode()",
                            fieldTestTag = "plugin_script_editor"
                        )

                        DevCodeEditor(
                            value = state.scriptInput,
                            onValueChange = viewModel::setScriptInput,
                            language = CodeLanguage.PLAIN,
                            label = "input",
                            minHeight = 90.dp,
                            placeholder = "Payload bound to 'input'...",
                            fieldTestTag = "plugin_script_input"
                        )

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.executeSandboxedScript()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("plugin_script_run_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Execute Sandboxed Script", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                state.scriptResult?.let { sRes ->
                    item {
                        SectionCard(
                            title = "SANDBOX EXECUTION TRACE",
                            trailing = {
                                StatusPill(
                                    text = "${sRes.stepCount} STEPS • ${sRes.durationMs}ms",
                                    color = AmberMetric,
                                    containerColor = AmberDim
                                )
                            }
                        ) {
                            sRes.traceLogs.forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    item {
                        TerminalOutputCard(
                            title = "SANDBOX SCRIPT OUTPUT",
                            content = sRes.output,
                            mimeType = sRes.outputMime,
                            onPipeOutput = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showPipeSheet = true
                            }
                        )
                    }
                }
            } else {
                item {
                    SectionCard(
                        title = "OPEN-SOURCE REGISTRY SYNC",
                        trailing = {
                            StatusPill("HTTPS", CyanElectric, CyanDim)
                        }
                    ) {
                        DevMonoTextField(
                            value = state.registryUrl,
                            onValueChange = viewModel::setRegistryUrl,
                            label = "GitHub Raw Registry URL (githubusercontent.com)"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.syncFromRegistry()
                                },
                                enabled = !state.isSyncing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanElectric,
                                    contentColor = AmoledBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("plugin_sync_registry_button")
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = AmoledBlack
                                    )
                                } else {
                                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Registry", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                border = BorderStroke(1.dp, BorderActive),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("plugin_open_json_button")
                            ) {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import .json", style = MaterialTheme.typography.labelLarge, color = EmeraldTerminal)
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = "INSTALL MANIFEST FROM JSON") {
                        DevCodeEditor(
                            value = state.manifestJsonInput,
                            onValueChange = viewModel::setManifestJsonInput,
                            language = CodeLanguage.JSON,
                            minHeight = 180.dp,
                            placeholder = "Paste plugin manifest JSON..."
                        )

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.importManifestFromText()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("plugin_install_json_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Install JSON Plugin", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                items(state.plugins, key = { "manage_${it.id}" }) { plugin ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = if (plugin.isBuiltIn) CyanElectric else EmeraldTerminal,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "${plugin.name} v${plugin.version}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${plugin.author} • ${plugin.steps.size} step(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            if (plugin.isBuiltIn) {
                                StatusPill("BUILT-IN", TextSecondary, SurfaceElevated)
                            } else {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.removeCustomPlugin(plugin.id)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove plugin", tint = CoralError)
                                }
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.PLUGIN_HUB),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
