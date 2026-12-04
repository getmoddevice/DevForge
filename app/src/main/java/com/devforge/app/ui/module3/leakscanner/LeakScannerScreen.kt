package com.devforge.app.ui.module3.leakscanner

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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary

@Composable
fun LeakScannerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: LeakScannerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.SECRET_LEAK_SCANNER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.SECRET_LEAK_SCANNER)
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
                    title = "CODE / CONFIG AUDIT INPUT",
                    trailing = {
                        StatusPill(
                            text = if (state.findings.isEmpty()) "CLEAN" else "${state.findings.size} LEAKS",
                            color = if (state.findings.isEmpty()) EmeraldTerminal else CoralError,
                            containerColor = if (state.findings.isEmpty()) EmeraldDim else CoralDim
                        )
                    }
                ) {
                    DevMonoTextField(
                        value = state.sourceText,
                        onValueChange = viewModel::scanText,
                        label = "Paste logs, .env, or code (100% offline scan)",
                        singleLine = false,
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.testTag("leak_scanner_input")
                    )

                    if (state.findings.isNotEmpty()) {
                        Button(
                            onClick = viewModel::applyRedaction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberMetric,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("leak_redact_button")
                        ) {
                            Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Redact All Detected Secrets", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (state.findings.isEmpty()) {
                item {
                    Surface(
                        color = EmeraldDim.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldTerminal)
                            Text(
                                text = "No AWS keys, GitHub PATs, private keys, or Bearer tokens detected.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldTerminal
                            )
                        }
                    }
                }
            } else {
                items(state.findings) { finding ->
                    val (sevColor, sevBg) = when (finding.severity) {
                        FindingSeverity.CRITICAL -> CoralError to CoralDim
                        FindingSeverity.HIGH -> AmberMetric to AmberDim
                        FindingSeverity.MEDIUM -> AmberMetric to SurfaceObsidian
                    }
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(finding.ruleName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Line ${finding.lineNumber} • ${finding.maskedPreview}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            StatusPill(finding.severity.name, sevColor, sevBg)
                        }
                    }
                }
            }

            if (state.findings.isNotEmpty()) {
                item {
                    TerminalOutputCard(
                        title = "REDACTED OUTPUT",
                        content = state.redactedText,
                        mimeType = PipePayload.MIME_TEXT_PLAIN,
                        onPipeOutput = { showPipeSheet = true }
                    )
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.SECRET_LEAK_SCANNER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
