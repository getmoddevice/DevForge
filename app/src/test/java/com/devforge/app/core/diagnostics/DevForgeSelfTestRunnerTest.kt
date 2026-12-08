package com.devforge.app.core.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.devforge.app.core.ai.McpToolBridge
import com.devforge.app.core.net.ProtobufWireDecoder
import com.devforge.app.core.plugins.SandboxedScriptEngine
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
    fun `all 32 self-test engine diagnostics pass cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val crypto = KeystoreCryptoManager(context)
        val biometric = BiometricVaultManager(context, crypto)
        val runner = DevForgeSelfTestRunner(
            context = context,
            okHttpClient = OkHttpClient(),
            keystoreCryptoManager = crypto,
            biometricVaultManager = biometric,
            mcpToolBridge = McpToolBridge(),
            sandboxedScriptEngine = SandboxedScriptEngine(),
            protobufWireDecoder = ProtobufWireDecoder()
        )

        val finalState = runner.runAllChecks().last()
        assertEquals(32, finalState.totalCount)
        assertEquals(32, finalState.results.size)
        val failed = finalState.results.filter { !it.passed }
        assertTrue(
            "Expected all checks to pass, failed: ${failed.joinToString { "${it.name}: ${it.errorDetail}" }}",
            failed.isEmpty()
        )
    }
}
