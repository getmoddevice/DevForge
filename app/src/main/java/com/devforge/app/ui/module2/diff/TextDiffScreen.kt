package com.devforge.app.ui.module2.diff

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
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
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.JetBrainsMonoFamily
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun TextDiffScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: TextDiffViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.TEXT_DIFF_CHECKER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.TEXT_DIFF_CHECKER)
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
                    title = "INPUT BUFFERS",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = viewModel::loadSampleDiff,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("diff_load_sample_button")
                            ) {
                                Text("Sample", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                            TextButton(onClick = viewModel::swapSides) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Swap", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }
                    }
                ) {
                    DevMonoTextField(
                        value = state.originalText,
                        onValueChange = viewModel::setOriginalText,
                        label = "Original (Base)",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.testTag("diff_original_input")
                    )
                    DevMonoTextField(
                        value = state.modifiedText,
                        onValueChange = viewModel::setModifiedText,
                        label = "Modified (Target)",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.testTag("diff_modified_input")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LINE DIFF", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Spacer(Modifier.weight(1f))
                    StatusPill("+${state.addedCount} ADDED", EmeraldTerminal, EmeraldDim)
                    StatusPill("-${state.removedCount} REMOVED", CoralError, CoralDim)
                }
            }

            item {
                Surface(
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 8.dp)
                    ) {
                        state.diffLines.forEach { line ->
                            val (bg, fg, prefix) = when (line.type) {
                                DiffType.ADDED -> Triple(EmeraldDim.copy(alpha = 0.45f), EmeraldTerminal, "+")
                                DiffType.REMOVED -> Triple(CoralDim.copy(alpha = 0.45f), CoralError, "-")
                                DiffType.SAME -> Triple(Color.Transparent, TextSecondary, " ")
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${line.oldLineNum?.toString()?.padStart(3) ?: "   "} ${line.newLineNum?.toString()?.padStart(3) ?: "   "}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = TextMuted
                                )
                                Text(
                                    text = "$prefix ${line.content}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = fg
                                )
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.TEXT_DIFF_CHECKER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
