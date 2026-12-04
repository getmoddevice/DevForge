package com.devforge.app.ui.module4.gist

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
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.ui.components.BiometricVaultGate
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

@Composable
fun GistSyncScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: GistSyncViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.GITHUB_GIST_SYNC,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.GITHUB_GIST_SYNC)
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
                BiometricVaultGate(
                    sectionName = "GitHub PAT Vault",
                    promptSubtitle = "Verify identity to view or update your encrypted GitHub PAT"
                ) {
                    SectionCard(
                        title = "GITHUB PAT VAULT (OPTIONAL)",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(14.dp))
                                StatusPill(
                                    text = if (state.hasSavedPat) "PAT LOCKED" else "NOT SET",
                                    color = if (state.hasSavedPat) EmeraldTerminal else TextMuted,
                                    containerColor = if (state.hasSavedPat) EmeraldDim else SurfaceObsidian
                                )
                            }
                        }
                    ) {
                        DevMonoTextField(
                            value = state.patInput,
                            onValueChange = viewModel::setPatInput,
                            label = "GitHub Personal Access Token (gist scope)",
                            placeholder = "ghp_..."
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = viewModel::savePat,
                                border = BorderStroke(1.dp, EmeraldTerminal)
                            ) {
                                Text("Encrypt & Save PAT", style = MaterialTheme.typography.labelMedium, color = EmeraldTerminal)
                            }
                            if (state.hasSavedPat) {
                                TextButton(onClick = viewModel::wipePat) {
                                    Text("Wipe PAT", style = MaterialTheme.typography.labelMedium, color = CoralError)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "GIST PAYLOAD") {
                    DevMonoTextField(
                        value = state.fileName,
                        onValueChange = viewModel::setFileName,
                        label = "Filename"
                    )
                    DevMonoTextField(
                        value = state.description,
                        onValueChange = viewModel::setDescription,
                        label = "Description"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Public Gist (unchecked = Secret)", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Switch(
                            checked = state.isPublic,
                            onCheckedChange = viewModel::setIsPublic,
                            colors = SwitchDefaults.colors(checkedThumbColor = AmoledBlack, checkedTrackColor = CyanElectric)
                        )
                    }
                    DevMonoTextField(
                        value = state.content,
                        onValueChange = viewModel::setContent,
                        label = "Snippet Content",
                        singleLine = false,
                        minLines = 5,
                        maxLines = 10
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::pushToGist,
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(color = AmoledBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push Gist", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        OutlinedButton(
                            onClick = viewModel::fetchMyGists,
                            enabled = !state.isBusy,
                            border = BorderStroke(1.dp, BorderActive),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("List", style = MaterialTheme.typography.labelLarge, color = CyanElectric)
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

            if (state.lastCreatedUrl.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "CREATED GIST URL",
                        content = state.lastCreatedUrl,
                        mimeType = PipePayload.MIME_URL,
                        onPipeOutput = { showPipeSheet = true }
                    )
                }
            }

            if (state.gists.isNotEmpty()) {
                item {
                    Text("RECENT GISTS (${state.gists.size})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                items(state.gists, key = { it.id }) { gist ->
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
                                Text(gist.fileName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                StatusPill(
                                    text = if (gist.isPublic) "PUBLIC" else "SECRET",
                                    color = if (gist.isPublic) CyanElectric else EmeraldTerminal,
                                    containerColor = if (gist.isPublic) CyanDim else EmeraldDim
                                )
                            }
                            Text(gist.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(gist.htmlUrl, style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                        }
                    }
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.GITHUB_GIST_SYNC),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
