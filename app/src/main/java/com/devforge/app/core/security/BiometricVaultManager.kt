package com.devforge.app.core.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

enum class BiometricCapability {
    STRONG_HARDWARE,
    DEVICE_CREDENTIAL_ONLY,
    NOT_ENROLLED,
    UNAVAILABLE
}

@Singleton
class BiometricVaultManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreCryptoManager: KeystoreCryptoManager
) {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val bioKeyAlias = "${context.packageName}.devforge_biometric_gate_key"

    fun securityLevel(): KeystoreSecurityLevel = keystoreCryptoManager.detectSecurityLevel()

    fun checkCapability(): BiometricCapability {
        val manager = BiometricManager.from(context)
        val strongStatus = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        if (strongStatus == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricCapability.STRONG_HARDWARE
        }
        val credentialStatus = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return when (credentialStatus) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.DEVICE_CREDENTIAL_ONLY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NOT_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun lockVault() {
        _isUnlocked.value = false
        _lastError.value = null
    }

    fun unlockWithoutEnrollmentFallback() {
        val cap = checkCapability()
        if (cap == BiometricCapability.NOT_ENROLLED || cap == BiometricCapability.UNAVAILABLE) {
            _isUnlocked.value = true
            _lastError.value = null
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit = {}
    ) {
        _lastError.value = null
        val capability = checkCapability()
        if (capability == BiometricCapability.NOT_ENROLLED || capability == BiometricCapability.UNAVAILABLE) {
            _lastError.value = "No screen lock or biometric enrolled on this device."
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    _isUnlocked.value = true
                    _lastError.value = null
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        _lastError.value = errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    _lastError.value = "Biometric not recognized. Try again."
                }
            }
        )

        if (capability == BiometricCapability.STRONG_HARDWARE) {
            val cryptoObject = runCatching { buildBiometricCryptoObject() }.getOrNull()
            if (cryptoObject != null) {
                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setNegativeButtonText("Use Device PIN / Cancel")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .build()
                prompt.authenticate(promptInfo, cryptoObject)
                return
            }
        }

        val fallbackInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(fallbackInfo)
    }

    private fun buildBiometricCryptoObject(): BiometricPrompt.CryptoObject {
        val key = getOrCreateBiometricKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return BiometricPrompt.CryptoObject(cipher)
    }

    private fun getOrCreateBiometricKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getEntry(bioKeyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            bioKeyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                builder.setIsStrongBoxBacked(true)
                keyGen.init(builder.build())
                return keyGen.generateKey()
            } catch (_: ProviderException) {
                builder.setIsStrongBoxBacked(false)
            } catch (_: GeneralSecurityException) {
                builder.setIsStrongBoxBacked(false)
            }
        }
        keyGen.init(builder.build())
        return keyGen.generateKey()
    }
}
