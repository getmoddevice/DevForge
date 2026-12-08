package com.devforge.app.ui.module2.regex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.JetBrainsMonoFamily
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun RegexTesterScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: RegexTesterViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.REGEX_TESTER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.REGEX_TESTER)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    viewModel.presets.forEach { preset ->
                        FilterChip(
                            selected = state.pattern == preset.pattern,
                            onClick = { viewModel.applyPreset(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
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
                    title = "REGEX PATTERN",
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(
                                onClick = viewModel::loadSampleData,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("regex_load_sample_button")
                            ) {
                                Text("Sample", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                            StatusPill(
                                text = "${state.matches.size} MATCHES",
                                color = if (state.matches.isNotEmpty()) EmeraldTerminal else TextMuted,
                                containerColor = if (state.matches.isNotEmpty()) EmeraldDim else SurfaceObsidian
                            )
                        }
                    }
                ) {
                    DevCodeEditor(
                        value = state.pattern,
                        onValueChange = viewModel::setPattern,
                        language = CodeLanguage.REGEX,
                        label = "Regex Pattern",
                        minHeight = 84.dp,
                        maxHeight = 140.dp,
                        fieldTestTag = "regex_pattern_input"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.ignoreCase,
                            onClick = viewModel::toggleIgnoreCase,
                            label = { Text("i (Case)", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = state.multiline,
                            onClick = viewModel::toggleMultiline,
                            label = { Text("m (Multiline)", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = state.dotAll,
                            onClick = viewModel::toggleDotAll,
                            label = { Text("s (DotAll)", style = MaterialTheme.typography.labelSmall) }
                        )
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

                    DevMonoTextField(
                        value = state.testText,
                        onValueChange = viewModel::setTestText,
                        label = "Test Input String",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.testTag("regex_test_input")
                    )
                }
            }

            item {
                SectionCard(title = "HIGHLIGHTED PREVIEW") {
                    val annotated = remember(state.testText, state.matches) {
                        buildAnnotatedString {
                            append(state.testText)
                            state.matches.forEach { m ->
                                if (m.start in 0 until m.end && m.end <= state.testText.length) {
                                    addStyle(
                                        SpanStyle(
                                            background = EmeraldDim,
                                            color = EmeraldTerminal,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        start = m.start,
                                        end = m.end
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (state.matches.isNotEmpty()) {
                item {
                    Text(
                        text = "CAPTURE GROUPS & INDICES",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                items(state.matches, key = { "${it.index}_${it.start}" }) { match ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill("Match #${match.index + 1}", CyanElectric, CyanDim.copy(alpha = 0.5f))
                                Text("[${match.start}..${match.end}]", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Text(match.fullMatch, style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal)
                            match.groups.forEachIndexed { gIdx, gVal ->
                                Text("  $${gIdx + 1}: $gVal", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.REGEX_TESTER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
