package com.devforge.app.ui.module3.jwt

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
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun JwtDebuggerScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: JwtDebuggerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.JWT_DEBUGGER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.JWT_DEBUGGER)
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
                    title = "ENCODED JWT TOKEN",
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(
                                onClick = viewModel::loadSampleJwt,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("jwt_load_sample_button")
                            ) {
                                Text("Sample", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                            state.signatureVerified?.let { verified ->
                                StatusPill(
                                    text = if (verified) "SIG VALID" else "INVALID SIG",
                                    color = if (verified) EmeraldTerminal else CoralError,
                                    containerColor = if (verified) EmeraldDim else CoralDim
                                )
                            }
                            state.isExpired?.let { exp ->
                                StatusPill(
                                    text = if (exp) "EXPIRED" else "ACTIVE",
                                    color = if (exp) AmberMetric else EmeraldTerminal,
                                    containerColor = if (exp) AmberDim else EmeraldDim
                                )
                            }
                        }
                    }
                ) {
                    DevMonoTextField(
                        value = state.tokenInput,
                        onValueChange = viewModel::setTokenInput,
                        label = "JWT (header.payload.signature)",
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.testTag("jwt_token_input")
                    )

                    if (state.iatFormatted != null || state.expFormatted != null) {
                        Text(
                            text = buildString {
                                state.iatFormatted?.let { append("iat: $it  ") }
                                state.expFormatted?.let { append("exp: $it") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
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
                }
            }

            item {
                SectionCard(title = "SIGNING & VERIFICATION") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JwtAlg.entries.forEach { alg ->
                            FilterChip(
                                selected = state.selectedAlg == alg,
                                onClick = { viewModel.setAlg(alg) },
                                label = { Text(alg.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanDim,
                                    selectedLabelColor = CyanElectric
                                )
                            )
                        }
                    }
                    DevMonoTextField(
                        value = state.secret,
                        onValueChange = viewModel::setSecret,
                        label = "HMAC Secret"
                    )
                    DevMonoTextField(
                        value = state.payloadJson,
                        onValueChange = viewModel::setPayloadJson,
                        label = "Editable Claims Payload (JSON)",
                        singleLine = false,
                        minLines = 4,
                        maxLines = 8
                    )
                    Button(
                        onClick = viewModel::signJwt,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldTerminal,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("jwt_sign_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign & Encode JWT", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                TerminalOutputCard(
                    title = "HEADER",
                    content = state.headerJson,
                    mimeType = PipePayload.MIME_JSON
                )
            }

            item {
                TerminalOutputCard(
                    title = "DECODED PAYLOAD",
                    content = state.payloadJson,
                    mimeType = PipePayload.MIME_JSON,
                    onPipeOutput = { showPipeSheet = true }
                )
            }
        }
    }

    if (showPipeSheet && outputPayload != null) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.JWT_DEBUGGER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
