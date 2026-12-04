package com.devforge.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.security.BiometricCapability
import com.devforge.app.core.security.BiometricVaultManager
import com.devforge.app.core.security.KeystoreSecurityLevel
import com.devforge.app.ui.theme.AmberDim
import com.devforge.app.ui.theme.AmberMetric
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderActive
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextSecondary
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BiometricVaultEntryPoint {
    fun biometricVaultManager(): BiometricVaultManager
}

@Composable
fun BiometricVaultGate(
    sectionName: String,
    promptSubtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val activity = context as? FragmentActivity
    val manager = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            BiometricVaultEntryPoint::class.java
        ).biometricVaultManager()
    }

    val isUnlocked by manager.isUnlocked.collectAsStateWithLifecycle()
    val error by manager.lastError.collectAsStateWithLifecycle()
    var wasUnlocked by remember { mutableStateOf(isUnlocked) }
    LaunchedEffect(isUnlocked) {
        if (isUnlocked && !wasUnlocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasUnlocked = isUnlocked
    }
    val capability = remember(manager) { manager.checkCapability() }
    val securityLevel = remember(manager) { manager.securityLevel() }
    val hardwareBadge = when (securityLevel) {
        KeystoreSecurityLevel.STRONGBOX -> "STRONGBOX"
        KeystoreSecurityLevel.TEE_HARDWARE -> "TEE VAULT"
        KeystoreSecurityLevel.SOFTWARE -> "KEYSTORE"
    }

    if (isUnlocked) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = EmeraldDim.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = EmeraldTerminal,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$sectionName Unlocked ($hardwareBadge)",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldTerminal
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            manager.lockVault()
                        },
                        border = BorderStroke(1.dp, BorderActive),
                        modifier = Modifier.testTag("biometric_lock_vault_button")
                    ) {
                        Text("Lock", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
            content()
        }
    } else {
        Surface(
            color = SurfaceObsidian,
            border = BorderStroke(1.dp, BorderHairline),
            shape = RoundedCornerShape(14.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = AmberMetric,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "BIOMETRIC VAULT LOCKED",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberMetric
                        )
                    }
                    StatusPill(hardwareBadge, EmeraldTerminal, EmeraldDim)
                }

                Text(
                    text = "$sectionName is protected by Android Keystore & BiometricPrompt. Authenticate to access sensitive credentials.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = CoralError)
                }

                if (capability == BiometricCapability.STRONG_HARDWARE ||
                    capability == BiometricCapability.DEVICE_CREDENTIAL_ONLY
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (activity != null) {
                                manager.authenticate(
                                    activity = activity,
                                    title = "Unlock $sectionName",
                                    subtitle = promptSubtitle
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanElectric,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("biometric_unlock_button")
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Authenticate to Unlock", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Surface(
                        color = AmberDim.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, AmberMetric.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No screen lock or biometric enrolled on this device. Enroll fingerprint/PIN in System Settings for hardware enforcement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberMetric,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = manager::unlockWithoutEnrollmentFallback,
                        border = BorderStroke(1.dp, AmberMetric),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("biometric_fallback_unlock_button")
                    ) {
                        Text("Continue (Unenrolled Device)", style = MaterialTheme.typography.labelLarge, color = AmberMetric)
                    }
                }
            }
        }
    }
}
