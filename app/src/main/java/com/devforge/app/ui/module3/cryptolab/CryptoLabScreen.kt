package com.devforge.app.ui.module3.cryptolab

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.devforge.app.ui.components.TerminalOutputCard
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldTerminal

@Composable
fun CryptoLabScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: CryptoLabViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.CRYPTO_HASH_LAB,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.CRYPTO_HASH_LAB)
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
                    FilterChip(
                        selected = state.tab == CryptoLabTab.HASH_HMAC,
                        onClick = { viewModel.setTab(CryptoLabTab.HASH_HMAC) },
                        label = { Text("Hashes & HMAC", style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanDim,
                            selectedLabelColor = CyanElectric
                        )
                    )
                    FilterChip(
                        selected = state.tab == CryptoLabTab.AES_256_GCM,
                        onClick = { viewModel.setTab(CryptoLabTab.AES_256_GCM) },
                        label = { Text("AES-256-GCM", style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanDim,
                            selectedLabelColor = CyanElectric
                        )
                    )
                }
            }

            item {
                SectionCard(title = "INPUT PAYLOAD") {
                    DevMonoTextField(
                        value = state.inputText,
                        onValueChange = viewModel::setInputText,
                        label = if (state.tab == CryptoLabTab.AES_256_GCM) "Plaintext or v1:... Ciphertext" else "Text to Hash",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 7,
                        modifier = Modifier.testTag("crypto_input")
                    )

                    if (state.tab == CryptoLabTab.HASH_HMAC) {
                        DevMonoTextField(
                            value = state.hmacKey,
                            onValueChange = viewModel::setHmacKey,
                            label = "HMAC-SHA256 Secret Key"
                        )
                    } else {
                        DevMonoTextField(
                            value = state.aesPassphrase,
                            onValueChange = viewModel::setAesPassphrase,
                            label = "AES-256-GCM Passphrase (PBKDF2 65k)"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = viewModel::encryptAes256Gcm,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldTerminal,
                                    contentColor = AmoledBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("aes_encrypt_button")
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Encrypt", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = viewModel::decryptAes256Gcm,
                                border = BorderStroke(1.dp, CyanElectric),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("aes_decrypt_button")
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Decrypt", style = MaterialTheme.typography.labelLarge, color = CyanElectric)
                            }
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

            if (state.tab == CryptoLabTab.HASH_HMAC) {
                item {
                    TerminalOutputCard(
                        title = "SHA-256",
                        content = state.sha256,
                        mimeType = PipePayload.MIME_TEXT_PLAIN,
                        onPipeOutput = { showPipeSheet = true }
                    )
                }
                item { TerminalOutputCard(title = "HMAC-SHA256", content = state.hmacSha256, mimeType = PipePayload.MIME_TEXT_PLAIN) }
                item { TerminalOutputCard(title = "SHA-512", content = state.sha512, mimeType = PipePayload.MIME_TEXT_PLAIN) }
                item { TerminalOutputCard(title = "SHA-1", content = state.sha1, mimeType = PipePayload.MIME_TEXT_PLAIN) }
                item { TerminalOutputCard(title = "MD5", content = state.md5, mimeType = PipePayload.MIME_TEXT_PLAIN) }
            } else if (state.aesOutput.isNotBlank()) {
                item {
                    TerminalOutputCard(
                        title = "AES-256-GCM OUTPUT",
                        content = state.aesOutput,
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.CRYPTO_HASH_LAB),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
