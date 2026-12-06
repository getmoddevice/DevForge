package com.devforge.app.core.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.devforge.app.core.security.BiometricVaultManager
import com.devforge.app.core.security.KeystoreCryptoManager
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevForgeSelfTestRunnerTest {

    @Test
    fun `all 29 self-test engine diagnostics pass cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val crypto = KeystoreCryptoManager(context)
        val biometric = BiometricVaultManager(context, crypto)
        val runner = DevForgeSelfTestRunner(
            context = context,
            okHttpClient = OkHttpClient(),
            keystoreCryptoManager = crypto,
            biometricVaultManager = biometric
        )

        val finalState = runner.runAllChecks().last()
        assertEquals(29, finalState.totalCount)
        assertEquals(29, finalState.results.size)
        val failed = finalState.results.filter { !it.passed }
        assertTrue(
            "Expected all checks to pass, failed: ${failed.joinToString { "${it.name}: ${it.errorDetail}" }}",
            failed.isEmpty()
        )
    }
}
