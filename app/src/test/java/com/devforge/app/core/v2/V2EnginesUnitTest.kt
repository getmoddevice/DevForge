package com.devforge.app.core.v2

import com.devforge.app.core.ai.McpToolBridge
import com.devforge.app.core.net.ProtoWireType
import com.devforge.app.core.net.ProtobufWireDecoder
import com.devforge.app.core.net.WirePayloadEncoding
import com.devforge.app.core.plugins.SandboxedScriptEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V2EnginesUnitTest {

    @Test
    fun `mcp bridge parses @tool JSON and routes offline fallback prompts`() = runTest {
        val bridge = McpToolBridge()
        val call = bridge.parseToolCall(
            """Sure, decoding now: @tool {"tool":"jwt_decode","args":{"token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJkZXZmb3JnZSIsImV4cCI6MTk5OTk5OTk5OX0.sig"}}"""
        )
        requireNotNull(call)
        assertEquals("jwt_decode", call.tool)

        val res = bridge.invokeTool(call)
        assertTrue(res.success)
        assertTrue("devforge" in res.outputJson)

        val routed = bridge.routeOfflinePrompt("calculate cron next run 0 */6 * * *")
        assertTrue(routed.usedFallbackRouter)
        assertEquals(1, routed.toolCalls.size)
        assertEquals(McpToolBridge.TOOL_CRON_NEXT, routed.toolCalls.first().tool)
        assertTrue(routed.toolCalls.first().success)
    }

    @Test
    fun `sandboxed script engine executes pipelines, jsonpath, bitwise hex, and blocks unsafe APIs`() {
        val engine = SandboxedScriptEngine()

        val jsonPathPreset = SandboxedScriptEngine.PRESETS[0]
        val presetRes = engine.execute(jsonPathPreset.script, jsonPathPreset.sampleInput).getOrThrow()
        assertTrue(presetRes.output.startsWith("nodes_b58="))

        val bitwiseRes = engine.execute(
            """
            let mask = ((0xAB ^ 0xFF) << 2) & 0xFF;
            "0x" + toHex(mask) + ":" + xorHex("4865", toHex(mask))
            """.trimIndent(),
            ""
        ).getOrThrow()
        assertEquals("0x50:1835", bitwiseRes.output)

        val forbidden = engine.execute("""ProcessBuilder("sh")""", "probe")
        assertTrue(forbidden.isFailure)
        assertTrue(forbidden.exceptionOrNull() is SecurityException)
    }

    @Test
    fun `protobuf wire decoder decodes varint, nested submessages, and gRPC 5-byte frame`() {
        val decoder = ProtobufWireDecoder()
        val msg = decoder.decode(ProtobufWireDecoder.SAMPLE_WIRE_HEX, WirePayloadEncoding.HEX).getOrThrow()

        assertFalse(msg.hasGrpcFrameHeader)
        assertEquals(4, msg.fields.size)
        assertEquals(ProtoWireType.VARINT, msg.fields[0].wireType)
        assertTrue(msg.fields[0].rawSummary.contains("150"))
        assertEquals("DevForge-gRPC", msg.fields[1].utf8Preview)
        assertEquals(2, msg.fields[2].nestedFields.size)
        assertEquals(ProtoWireType.FIXED32, msg.fields[3].wireType)

        val grpcHex = "00" + "%08x".format(ProtobufWireDecoder.SAMPLE_WIRE_HEX.length / 2) +
            ProtobufWireDecoder.SAMPLE_WIRE_HEX
        val grpcMsg = decoder.decode(grpcHex).getOrThrow()
        assertTrue(grpcMsg.hasGrpcFrameHeader)
        assertFalse(grpcMsg.grpcCompressed)
        assertEquals(4, grpcMsg.fields.size)

        val truncated = decoder.decode("0880", WirePayloadEncoding.HEX)
        assertTrue(truncated.isFailure)
    }
}
