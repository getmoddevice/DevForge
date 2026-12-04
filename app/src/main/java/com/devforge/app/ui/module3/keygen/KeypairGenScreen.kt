package com.devforge.app.ui.module3.keygen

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
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.devforge.app.ui.components.BiometricVaultGate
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

@Composable
fun KeypairGenScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: KeypairGenViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.SSH_RSA_KEYGEN,
        onBack = onBack,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.SSH_RSA_KEYGEN)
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
                    sectionName = "SSH & RSA Keypair Vault",
                    promptSubtitle = "Verify identity to generate or inspect private keys"
                ) {
                    SectionCard(
                        title = "RSA KEYPAIR GENERATOR",
                        trailing = {
                            if (state.fingerprintSha256.isNotBlank()) {
                                StatusPill("LOCAL CSPRNG", EmeraldTerminal, EmeraldDim)
                            }
                        }
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KeySizeOption.entries.forEach { option ->
                                FilterChip(
                                    selected = state.keySize == option,
                                    onClick = { viewModel.setKeySize(option) },
                                    label = { Text(option.label, style = MaterialTheme.typography.labelLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanDim,
                                        selectedLabelColor = CyanElectric
                                    )
                                )
                            }
                        }

                        DevMonoTextField(
                            value = state.comment,
                            onValueChange = viewModel::setComment,
                            label = "SSH Key Comment"
                        )

                        Button(
                            onClick = viewModel::generateKeypair,
                            enabled = !state.isGenerating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("keygen_generate_button")
                        ) {
                            if (state.isGenerating) {
                                CircularProgressIndicator(color = AmoledBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Rounded.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate New Keypair", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (state.fingerprintSha256.isNotBlank()) {
                            Text(
                                text = state.fingerprintSha256,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanElectric
                            )
                        }
                    }

                    if (state.sshPublicKey.isNotBlank()) {
                        TerminalOutputCard(
                            title = "OPENSSH PUBLIC KEY",
                            content = state.sshPublicKey,
                            mimeType = PipePayload.MIME_TEXT_PLAIN,
                            onPipeOutput = { showPipeSheet = true }
                        )
                        TerminalOutputCard(
                            title = "PUBLIC KEY (PEM)",
                            content = state.publicPem,
                            mimeType = PipePayload.MIME_TEXT_PLAIN
                        )
                        TerminalOutputCard(
                            title = "PRIVATE KEY (PKCS#8 PEM)",
                            content = state.privatePem,
                            mimeType = PipePayload.MIME_TEXT_PLAIN
                        )
                    }
                }
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.SSH_RSA_KEYGEN),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
