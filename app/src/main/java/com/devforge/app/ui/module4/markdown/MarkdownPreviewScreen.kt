package com.devforge.app.ui.module4.markdown

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.ui.components.CodeLanguage
import com.devforge.app.ui.components.DevCodeEditor
import com.devforge.app.ui.components.DevForgeToolScaffold
import com.devforge.app.ui.components.PipeTargetSheet
import com.devforge.app.ui.components.SectionCard
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderActive
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.JetBrainsMonoFamily
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun MarkdownPreviewScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: MarkdownPreviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.MARKDOWN_PREVIEWER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.MARKDOWN_PREVIEWER)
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
                    MarkdownViewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.viewMode == mode,
                            onClick = { viewModel.setViewMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanDim,
                                selectedLabelColor = CyanElectric
                            )
                        )
                    }
                }
            }

            if (state.viewMode != MarkdownViewMode.PREVIEW) {
                item {
                    SectionCard(
                        title = "MARKDOWN EDITOR",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = viewModel::insertTableSnippet,
                                    border = BorderStroke(1.dp, BorderActive),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Table", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = viewModel::insertCodeBlockSnippet,
                                    border = BorderStroke(1.dp, BorderActive),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Code", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    ) {
                        DevCodeEditor(
                            value = state.markdownText,
                            onValueChange = viewModel::setMarkdownText,
                            language = CodeLanguage.MARKDOWN,
                            label = "Markdown Source",
                            minHeight = 160.dp,
                            maxHeight = 300.dp,
                            fieldTestTag = "markdown_editor_input"
                        )
                    }
                }
            }

            if (state.viewMode != MarkdownViewMode.EDITOR) {
                item {
                    SectionCard(title = "LIVE RENDERED PREVIEW") {
                        MarkdownRenderedBody(markdown = state.markdownText)
                    }
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.MARKDOWN_PREVIEWER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}

@Composable
private fun MarkdownRenderedBody(markdown: String) {
    val lines = remember(markdown) { markdown.lines() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var idx = 0
        while (idx < lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") -> {
                    val codeLines = mutableListOf<String>()
                    idx++
                    while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                        codeLines.add(lines[idx])
                        idx++
                    }
                    Surface(
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = codeLines.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = EmeraldTerminal,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }
                trimmed.startsWith("|") && idx + 1 < lines.size && lines[idx + 1].trim().contains("---") -> {
                    val tableRows = mutableListOf<List<String>>()
                    while (idx < lines.size && lines[idx].trim().startsWith("|")) {
                        val rowStr = lines[idx].trim()
                        if (!Regex("^\\|[\\s:\\-|]+\\|$").matches(rowStr)) {
                            tableRows.add(rowStr.trim('|').split('|').map { it.trim() })
                        }
                        idx++
                    }
                    idx--
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tableRows.forEachIndexed { rIdx, cells ->
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    cells.forEach { cell ->
                                        Text(
                                            text = renderInlineMarkdown(cell.padEnd(12)),
                                            style = if (rIdx == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                                            color = if (rIdx == 0) CyanElectric else TextSecondary
                                        )
                                    }
                                }
                                if (rIdx == 0) HorizontalDivider(color = BorderHairline)
                            }
                        }
                    }
                }
                trimmed.startsWith("### ") -> Text(renderInlineMarkdown(trimmed.drop(4)), style = MaterialTheme.typography.titleMedium, color = CyanElectric)
                trimmed.startsWith("## ") -> Text(renderInlineMarkdown(trimmed.drop(3)), style = MaterialTheme.typography.titleLarge, color = CyanElectric)
                trimmed.startsWith("# ") -> Text(renderInlineMarkdown(trimmed.drop(2)), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                trimmed == "---" || trimmed == "***" -> HorizontalDivider(color = BorderHairline)
                trimmed.startsWith("> ") -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .background(CyanElectric)
                                .padding(vertical = 10.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = renderInlineMarkdown(trimmed.drop(2)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    Text(
                        text = buildAnnotatedString {
                            append("• ")
                            append(renderInlineMarkdown(trimmed.drop(2)))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
                trimmed.isNotEmpty() -> {
                    Text(
                        text = renderInlineMarkdown(trimmed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
            idx++
        }
    }
}

private fun renderInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary))
                        append(text.substring(i + 2, end))
                        pop()
                        i = end + 2
                    } else {
                        append(text[i]); i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        pushStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFamily,
                                background = SurfaceElevated,
                                color = EmeraldTerminal
                            )
                        )
                        append(" ${text.substring(i + 1, end)} ")
                        pop()
                        i = end + 1
                    } else {
                        append(text[i]); i++
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1) {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = TextSecondary))
                        append(text.substring(i + 1, end))
                        pop()
                        i = end + 1
                    } else {
                        append(text[i]); i++
                    }
                }
                else -> {
                    append(text[i]); i++
                }
            }
        }
    }
}
