package com.devforge.app.ui.module2.sqlite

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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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

@Composable
fun SqliteInspectorScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: SqliteInspectorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    val docLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.openDocumentUri(it) } }
    )

    DevForgeToolScaffold(
        toolId = DevToolId.SQLITE_INSPECTOR,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.SQLITE_INSPECTOR)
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
                    title = "DATABASE SOURCE (READ-ONLY)",
                    trailing = {
                        if (state.dbName.isNotBlank()) {
                            StatusPill(state.dbName, EmeraldTerminal, EmeraldDim)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { docLauncher.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanElectric,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sqlite_open_file_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open .db File", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = viewModel::openInternalAppDb,
                            border = BorderStroke(1.dp, BorderActive),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sqlite_open_app_db_button")
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("App DB", style = MaterialTheme.typography.labelLarge, color = EmeraldTerminal)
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

            if (state.tables.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("TABLES (${state.tables.size})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.tables.forEach { table ->
                                FilterChip(
                                    selected = state.selectedTable == table,
                                    onClick = { viewModel.selectTable(table) },
                                    label = { Text(table, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanDim,
                                        selectedLabelColor = CyanElectric
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (state.schema.isNotEmpty()) {
                item {
                    SectionCard(title = "SCHEMA (${state.selectedTable.orEmpty()})") {
                        state.schema.forEach { col ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(col.name, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (col.isPrimaryKey) StatusPill("PK", EmeraldTerminal, EmeraldDim)
                                    StatusPill(col.type, CyanElectric, CyanDim.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "READ-ONLY SQL QUERY") {
                    DevCodeEditor(
                        value = state.sqlQuery,
                        onValueChange = viewModel::setSqlQuery,
                        language = CodeLanguage.SQL,
                        label = "SELECT Query",
                        minHeight = 96.dp,
                        maxHeight = 180.dp,
                        fieldTestTag = "sqlite_query_input"
                    )
                    Button(
                        onClick = viewModel::executeReadOnlyQuery,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldTerminal,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sqlite_run_query_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run SELECT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (state.columns.isNotEmpty()) {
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
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                state.columns.forEach { col ->
                                    Text(
                                        text = col.padEnd(14).take(18),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CyanElectric
                                    )
                                }
                            }
                            HorizontalDivider(color = BorderHairline)
                            if (state.rows.isEmpty()) {
                                Text("0 rows returned", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            } else {
                                state.rows.forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell.replace("\n", " ").padEnd(14).take(18),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.resultJson.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "QUERY RESULT JSON",
                        content = state.resultJson,
                        mimeType = PipePayload.MIME_JSON,
                        onPipeOutput = { showPipeSheet = true },
                        horizontalScroll = true
                    )
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.SQLITE_INSPECTOR),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
