package com.devforge.app.core.plugins

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.PipeRecipeCodec
import com.devforge.app.core.pipe.ToolPipeEngine
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CommunityPluginAndRecipeTest {

    @Test
    fun `base58 encodes and decodes with leading zero preservation`() {
        val payload = byteArrayOf(0, 0, 42, 99, -12)
        val encoded = CommunityPluginEngine.encodeBase58(payload)
        assertTrue(encoded.startsWith("11"))
        val decoded = CommunityPluginEngine.decodeBase58(encoded)
        assertArrayEquals(payload, decoded)
    }

    @Test
    fun `bech32 verifies checksum and rejects bit flip`() {
        val encoded = CommunityPluginEngine.encodeBech32("df", "devforge-recipe".toByteArray(Charsets.UTF_8))
        val (hrp, bytes) = CommunityPluginEngine.decodeBech32(encoded)
        assertEquals("df", hrp)
        assertEquals("devforge-recipe", String(bytes, Charsets.UTF_8))

        val corrupted = encoded.dropLast(1) + if (encoded.last() == 'q') 'p' else 'q'
        val result = runCatching { CommunityPluginEngine.decodeBech32(corrupted) }
        assertTrue(result.isFailure)
    }

    @Test
    fun `plugin engine imports custom manifest and executes pipeline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = CommunityPluginEngine(context, OkHttpClient())
        val manifestJson = """
            {
              "id": "unit_test_pipeline",
              "name": "Slug Normalizer",
              "steps": [
                { "type": "TRIM_LINES" },
                { "type": "REGEX_REPLACE", "pattern": "\\s+", "replacement": "-" },
                { "type": "TEMPLATE_FORMAT", "template": "{{lower}}" }
              ]
            }
        """.trimIndent()

        val imported = engine.importManifestJson(manifestJson)
        assertTrue(imported.isSuccess)
        val manifest = imported.getOrThrow().single()
        val execution = engine.executePlugin(manifest, "  DevForge Plugin Hub  ").getOrThrow()
        assertEquals("devforge-plugin-hub", execution.output)
        engine.removeCustomPlugin(manifest.id)
    }

    @Test
    fun `pipe recipe codec round-trips deep link and qr json`() {
        val macro = MacroWorkflow(
            name = "Sanitize & Hash",
            description = "Scrub secrets then format",
            steps = listOf(
                MacroStep(DevToolId.SECRET_LEAK_SCANNER.id, "scan"),
                MacroStep(DevToolId.JSON_YAML_FORMATTER.id, "pretty"),
                MacroStep(DevToolId.PLUGIN_HUB.id, "bech32")
            )
        )

        val deepLink = PipeRecipeCodec.encodeToDeepLink(macro)
        assertTrue(deepLink.startsWith("devforge://pipe?recipe="))
        val fromLink = PipeRecipeCodec.decode(deepLink).getOrThrow()
        assertEquals(macro.name, fromLink.name)
        assertEquals(macro.steps, fromLink.steps)

        val qrJson = PipeRecipeCodec.encodeToQrJson(macro)
        val fromQr = PipeRecipeCodec.decode(qrJson).getOrThrow()
        assertEquals(macro.steps, fromQr.steps)
    }

    @Test
    fun `pipe recipe codec rejects malformed token and unknown tool`() {
        val badToken = PipeRecipeCodec.decode("devforge://pipe?recipe=not-valid-gzip")
        assertTrue(badToken.isFailure)

        val badToolJson = """
            {
              "v": 1,
              "name": "Invalid",
              "steps": [{ "toolId": "non_existent_tool", "operation": "auto" }]
            }
        """.trimIndent()
        val badToolResult = PipeRecipeCodec.decode(badToolJson)
        assertTrue(badToolResult.isFailure)
    }

    @Test
    fun `tool pipe engine sample pipeline preset stages valid json and workflow`() {
        val pipeEngine = ToolPipeEngine()
        val staged = pipeEngine.stageSamplePipelinePreset()
        assertEquals(PipePayload.MIME_JSON, staged.mimeType)
        assertEquals(ToolPipeEngine.SAMPLE_RAW_JSON, pipeEngine.activePayload.value?.data)

        val workflow = pipeEngine.samplePipelineWorkflow()
        assertEquals(2, workflow.steps.size)
        assertEquals(DevToolId.JSON_YAML_FORMATTER.id, workflow.steps[0].toolId)
        assertEquals(DevToolId.JSON_TO_CODE.id, workflow.steps[1].toolId)
    }
}
