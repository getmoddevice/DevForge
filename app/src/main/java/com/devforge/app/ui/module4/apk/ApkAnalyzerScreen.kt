package com.devforge.app.ui.module4.apk

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
fun ApkAnalyzerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: ApkAnalyzerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    val apkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.inspectApkUri(it) } }
    )

    DevForgeToolScaffold(
        toolId = DevToolId.APK_MANIFEST_ANALYZER,
        onBack = onBack,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.APK_MANIFEST_ANALYZER)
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
                SectionCard(title = "INSPECT APK OR INSTALLED APP") {
                    Button(
                        onClick = { apkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanElectric,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apk_pick_file_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Inspect .apk File via SAF", style = MaterialTheme.typography.labelLarge)
                    }

                    DevMonoTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        label = "Filter Installed Apps"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.includeSystemApps,
                            onClick = { viewModel.setIncludeSystemApps(!state.includeSystemApps) },
                            label = { Text("Include System Apps", style = MaterialTheme.typography.labelMedium) }
                        )
                        Text("${state.installedApps.size} apps", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }

                    if (state.isLoading) {
                        LinearProgressIndicator(color = CyanElectric, modifier = Modifier.fillMaxWidth())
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

            val selected = state.selectedDetails
            if (selected != null) {
                item {
                    SectionCard(
                        title = "MANIFEST ANALYSIS",
                        trailing = {
                            TextButton(onClick = viewModel::clearSelection) {
                                Text("Back to List", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }
                    ) {
                        Text(selected.appName, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(selected.packageName, style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("v${selected.versionName} (${selected.versionCode})", EmeraldTerminal, EmeraldDim)
                            StatusPill("minSdk ${selected.minSdk}", CyanElectric, CyanDim.copy(alpha = 0.5f))
                            StatusPill("targetSdk ${selected.targetSdk}", CyanElectric, CyanDim.copy(alpha = 0.5f))
                        }
                        Text("Signing Cert SHA-256:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(selected.signingSha256, style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal)
                        Text("Permissions (${selected.permissions.size}):", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = selected.permissions.joinToString("\n").ifBlank { "None" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text("Exported Activities (${selected.exportedActivities.size}):", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = selected.exportedActivities.joinToString("\n").ifBlank { "None" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                item {
                    TerminalOutputCard(
                        title = "MANIFEST JSON REPORT",
                        content = selected.reportJson,
                        mimeType = PipePayload.MIME_JSON,
                        onPipeOutput = { showPipeSheet = true },
                        horizontalScroll = true
                    )
                }
            } else {
                items(state.installedApps.take(80), key = { it.packageName }) { app ->
                    Surface(
                        color = SurfaceObsidian,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.inspectInstalledPackage(app.packageName) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Android, contentDescription = null, tint = EmeraldTerminal)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            if (app.isSystem) {
                                StatusPill("SYS", TextSecondary, SurfaceObsidian)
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.APK_MANIFEST_ANALYZER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
