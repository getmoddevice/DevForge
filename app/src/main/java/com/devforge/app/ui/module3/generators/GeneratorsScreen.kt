package com.devforge.app.ui.module3.generators

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import kotlin.math.roundToInt

@Composable
fun GeneratorsScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: GeneratorsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.UUID_PASSWORD_GEN,
        onBack = onBack,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.UUID_PASSWORD_GEN)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenType.entries.forEach { t ->
                        FilterChip(
                            selected = state.type == t,
                            onClick = { viewModel.setType(t) },
                            label = { Text(t.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanDim,
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }
            }

            item {
                SectionCard(
                    title = "GENERATOR CONFIGURATION",
                    trailing = {
                        StatusPill("${state.entropyBits.roundToInt()} bits entropy", EmeraldTerminal, EmeraldDim)
                    }
                ) {
                    DevMonoTextField(
                        value = state.countText,
                        onValueChange = viewModel::setCountText,
                        label = "Bulk Count (1 - 50)"
                    )

                    if (state.type == GenType.PASSWORD) {
                        Text(
                            text = "Length: ${state.passwordLength} characters",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanElectric
                        )
                        Slider(
                            value = state.passwordLength.toFloat(),
                            onValueChange = { viewModel.setPasswordLength(it.roundToInt()) },
                            valueRange = 8f..64f,
                            colors = SliderDefaults.colors(
                                thumbColor = CyanElectric,
                                activeTrackColor = CyanElectric
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = state.includeUpper,
                                onClick = { viewModel.toggleOption(upper = !state.includeUpper) },
                                label = { Text("A-Z", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = state.includeLower,
                                onClick = { viewModel.toggleOption(lower = !state.includeLower) },
                                label = { Text("a-z", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = state.includeDigits,
                                onClick = { viewModel.toggleOption(digits = !state.includeDigits) },
                                label = { Text("0-9", style = MaterialTheme.typography.labelSmall) }
                            )
                            FilterChip(
                                selected = state.includeSymbols,
                                onClick = { viewModel.toggleOption(symbols = !state.includeSymbols) },
                                label = { Text("!@#", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Button(
                        onClick = viewModel::generate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldTerminal,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gen_run_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate ${state.type.label}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                TerminalOutputCard(
                    title = "GENERATED OUTPUT",
                    content = state.generatedOutput,
                    mimeType = PipePayload.MIME_TEXT_PLAIN,
                    onPipeOutput = if (state.generatedOutput.isNotBlank()) {
                        { showPipeSheet = true }
                    } else null
                )
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.UUID_PASSWORD_GEN),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
