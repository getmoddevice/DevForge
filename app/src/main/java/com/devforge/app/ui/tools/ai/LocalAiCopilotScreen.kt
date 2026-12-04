package com.devforge.app.ui.tools.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
fun LocalAiCopilotScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: LocalAiCopilotViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.importModelUri(it) } }
    )

    DevForgeToolScaffold(
        toolId = DevToolId.LOCAL_AI_COPILOT,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.LOCAL_AI_COPILOT)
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
                    title = "ON-DEVICE LLM ENGINE (MEDIAPIPE)",
                    trailing = {
                        StatusPill(
                            text = when {
                                state.isEngineReady -> "READY • ${state.activeBackendLabel}"
                                state.modelName != null -> "MODEL CACHED"
                                else -> "NO MODEL"
                            },
                            color = if (state.isEngineReady) EmeraldTerminal else VioletAccent,
                            containerColor = if (state.isEngineReady) EmeraldDim else VioletDim
                        )
                    }
                ) {
                    Text(
                        text = "Load any local MediaPipe .task / .bin model (e.g., Gemma 2B, Gemma 3, Qwen) directly from phone storage. 100% offline inference with zero network calls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    if (state.modelName != null) {
                        Surface(
                            color = SurfaceObsidian,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(state.modelName.orEmpty(), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("${state.modelSizeMb} MB • Private app vault", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                OutlinedButton(
                                    onClick = viewModel::removeLocalModel,
                                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove model", tint = CoralError, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Unload", style = MaterialTheme.typography.labelSmall, color = CoralError)
                                }
                            }
                        }
                    }

                    if (state.isImportingModel || state.isInitializingEngine) {
                        LinearProgressIndicator(
                            color = CyanElectric,
                            trackColor = AmoledBlack,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (state.isImportingModel) state.importProgressText else "Allocating MediaPipe NPU/GPU session...",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanElectric
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
                            enabled = !state.isImportingModel && !state.isGenerating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanElectric,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_pick_model_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick .task / .bin", style = MaterialTheme.typography.labelLarge)
                        }

                        if (state.modelName != null && !state.isEngineReady) {
                            OutlinedButton(
                                onClick = viewModel::initializeEngine,
                                enabled = !state.isInitializingEngine && !state.isImportingModel,
                                border = BorderStroke(1.dp, EmeraldTerminal),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ai_init_engine_button")
                            ) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Load Runtime", style = MaterialTheme.typography.labelLarge, color = EmeraldTerminal)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Prefer GPU / NPU Delegate (auto-fallback CPU)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Switch(
                            checked = state.useGpuBackend,
                            onCheckedChange = viewModel::setUseGpuBackend,
                            colors = SwitchDefaults.colors(checkedThumbColor = AmoledBlack, checkedTrackColor = EmeraldTerminal)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(512, 1024, 2048).forEach { limit ->
                            FilterChip(
                                selected = state.maxTokens == limit,
                                onClick = { viewModel.setMaxTokens(limit) },
                                label = { Text("$limit ctx", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanDim,
                                    selectedLabelColor = CyanElectric
                                )
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(
                    title = "DEVELOPER PROMPT & PRESETS",
                    trailing = {
                        if (state.metricsLabel.isNotBlank()) {
                            StatusPill(state.metricsLabel, EmeraldTerminal, EmeraldDim)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CopilotPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.selectedPreset == preset,
                                onClick = { viewModel.selectPreset(preset) },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VioletDim,
                                    selectedLabelColor = VioletAccent
                                )
                            )
                        }
                    }

                    DevMonoTextField(
                        value = state.promptText,
                        onValueChange = viewModel::setPromptText,
                        label = "Prompt / Code / Stack Trace",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.testTag("ai_prompt_input")
                    )

                    Button(
                        onClick = viewModel::generateResponse,
                        enabled = !state.isGenerating && !state.isImportingModel,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldTerminal,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_generate_button")
                    ) {
                        if (state.isGenerating) {
                            CircularProgressIndicator(color = AmoledBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generating Locally...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run Offline Inference", style = MaterialTheme.typography.labelLarge)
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

            if (state.outputText.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "LOCAL AI RESPONSE",
                        content = state.outputText,
                        mimeType = PipePayload.MIME_TEXT_PLAIN,
                        onPipeOutput = { showPipeSheet = true },
                        horizontalScroll = false
                    )
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.LOCAL_AI_COPILOT),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
