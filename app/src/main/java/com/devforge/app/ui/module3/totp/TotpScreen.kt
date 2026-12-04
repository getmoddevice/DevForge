package com.devforge.app.ui.module3.totp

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.devforge.app.ui.theme.AmberMetric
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
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary

@Composable
fun TotpScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: TotpViewModel = hiltViewModel()
) {
    val form by viewModel.formState.collectAsStateWithLifecycle()
    val items by viewModel.liveItems.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var showPipeSheet by remember { mutableStateOf(false) }

    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.TOTP_AUTHENTICATOR,
        onBack = onBack,
        activePipePayload = form.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = outputPayload?.let {
            viewModel.toolPipeEngine.compatibleTargets(it, DevToolId.TOTP_AUTHENTICATOR)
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
                    sectionName = "Dev 2FA TOTP Vault",
                    promptSubtitle = "Verify identity to reveal 2FA authenticator codes"
                ) {
                    SectionCard(
                        title = "ADD ENCRYPTED 2FA SEED",
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldTerminal, modifier = Modifier.size(14.dp))
                                StatusPill("KEYSTORE AES-GCM", EmeraldTerminal, EmeraldDim)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DevMonoTextField(
                                value = form.issuerInput,
                                onValueChange = viewModel::setIssuer,
                                label = "Issuer (e.g. GitHub)",
                                modifier = Modifier.weight(1f)
                            )
                            DevMonoTextField(
                                value = form.accountInput,
                                onValueChange = viewModel::setAccount,
                                label = "Account",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        DevMonoTextField(
                            value = form.secretInput,
                            onValueChange = viewModel::setSecret,
                            label = "Base32 Secret or otpauth:// URI",
                            placeholder = "JBSWY3DPEHPK3PXP",
                            modifier = Modifier.testTag("totp_secret_input")
                        )

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.addAccount()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldTerminal,
                                contentColor = AmoledBlack
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("totp_add_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save to Keystore Vault", style = MaterialTheme.typography.labelLarge)
                        }

                        form.error?.let { err ->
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

                    Text(
                        text = "ACTIVE TOTP TOKENS (${items.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )

                    if (items.isEmpty()) {
                        Surface(
                            color = SurfaceObsidian,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No TOTP secrets stored yet. Add a Base32 seed above (stored encrypted via hardware-backed Android Keystore).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items.forEach { item ->
                            val accent = if (item.remainingSeconds <= 5) CoralError else CyanElectric
                            Surface(
                                color = SurfaceObsidian,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(item.issuer, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(item.accountName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill("${item.remainingSeconds}s", if (item.remainingSeconds <= 5) CoralError else AmberMetric, SurfaceObsidian)
                                            IconButton(onClick = {
                                                clipboard.setText(AnnotatedString(item.code))
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OTP", tint = CyanElectric)
                                            }
                                            IconButton(onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.deleteAccount(item.id)
                                            }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete OTP", tint = CoralError)
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${item.code.take(3)} ${item.code.drop(3)}",
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontSize = 32.sp,
                                            letterSpacing = 3.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = accent
                                    )
                                    LinearProgressIndicator(
                                        progress = { item.progress },
                                        color = accent,
                                        trackColor = AmoledBlack,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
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
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.TOTP_AUTHENTICATOR),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}
