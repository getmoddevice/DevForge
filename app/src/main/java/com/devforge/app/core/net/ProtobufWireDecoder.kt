package com.devforge.app.core.net

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class WirePayloadEncoding(val label: String) {
    AUTO("Auto (Hex/B64)"),
    HEX("Hex"),
    BASE64("Base64")
}

enum class ProtoWireType(val code: Int, val label: String) {
    VARINT(0, "varint"),
    FIXED64(1, "fixed64"),
    LENGTH_DELIMITED(2, "len-delim"),
    START_GROUP(3, "sgroup"),
    END_GROUP(4, "egroup"),
    FIXED32(5, "fixed32");

    companion object {
        fun fromCode(code: Int): ProtoWireType? = entries.firstOrNull { it.code == code }
    }
}

data class ProtobufFieldNode(
    val fieldNumber: Int,
    val wireType: ProtoWireType,
    val rawSummary: String,
    val interpretations: List<String>,
    val nestedFields: List<ProtobufFieldNode> = emptyList(),
    val utf8Preview: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("field", fieldNumber)
        put("wireType", wireType.label)
        put("summary", rawSummary)
        if (interpretations.isNotEmpty()) put("values", JSONArray(interpretations))
        if (utf8Preview != null) put("utf8", utf8Preview)
        if (nestedFields.isNotEmpty()) {
            put("nested", JSONArray().apply { nestedFields.forEach { put(it.toJson()) } })
        }
    }
}

data class ProtobufDecodedMessage(
    val byteCount: Int,
    val hasGrpcFrameHeader: Boolean,
    val grpcCompressed: Boolean,
    val fields: List<ProtobufFieldNode>
) {
    fun toJsonString(): String = JSONObject().apply {
        put("byteCount", byteCount)
        put("grpcFramed", hasGrpcFrameHeader)
        if (hasGrpcFrameHeader) put("grpcCompressed", grpcCompressed)
        put("fieldCount", fields.size)
        put("fields", JSONArray().apply { fields.forEach { put(it.toJson()) } })
    }.toString(2)
}

/**
 * Schema-less Protobuf & gRPC HTTP/2 binary wire-format decoder.
 * Recursively decodes varint, fixed32/64, and length-delimited frames without requiring `.proto` schemas.
 */
@Singleton
class ProtobufWireDecoder @Inject constructor() {

    fun decode(
        rawInput: String,
        encoding: WirePayloadEncoding = WirePayloadEncoding.AUTO,
        detectGrpcFrame: Boolean = true
    ): Result<ProtobufDecodedMessage> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Wire payload input cannot be empty"))
        }

        return try {
            val rawBytes = parsePayloadBytes(trimmed, encoding)
            require(rawBytes.isNotEmpty()) { "Decoded payload contains 0 bytes" }
            require(rawBytes.size <= MAX_WIRE_BYTES) {
                "Payload exceeds ${MAX_WIRE_BYTES / 1024} KB safety cap"
            }

            var grpcFramed = false
            var grpcCompressed = false
            val messageBytes = if (detectGrpcFrame && isProbableGrpcFrame(rawBytes)) {
                grpcFramed = true
                grpcCompressed = rawBytes[0].toInt() == 1
                rawBytes.copyOfRange(5, rawBytes.size)
            } else {
                rawBytes
            }

            val fields = decodeMessage(messageBytes, depth = 0)
            require(fields.isNotEmpty()) { "No valid Protobuf wire fields found" }

            Result.success(
                ProtobufDecodedMessage(
                    byteCount = messageBytes.size,
                    hasGrpcFrameHeader = grpcFramed,
                    grpcCompressed = grpcCompressed,
                    fields = fields
                )
            )
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    private fun parsePayloadBytes(raw: String, encoding: WirePayloadEncoding): ByteArray {
        val chosen = when (encoding) {
            WirePayloadEncoding.HEX, WirePayloadEncoding.BASE64 -> encoding
            WirePayloadEncoding.AUTO -> {
                val stripped = raw.replace(Regex("[\\s:-]"), "").removePrefix("0x").removePrefix("0X")
                if (stripped.isNotEmpty() && stripped.length % 2 == 0 && stripped.all { it in HEX_CHARS }) {
                    WirePayloadEncoding.HEX
                } else {
                    WirePayloadEncoding.BASE64
                }
            }
        }
        return when (chosen) {
            WirePayloadEncoding.HEX -> {
                val clean = raw.replace(Regex("[\\s:-]"), "").removePrefix("0x").removePrefix("0X")
                require(clean.isNotEmpty() && clean.length % 2 == 0 && clean.all { it in HEX_CHARS }) {
                    "Malformed hex wire payload"
                }
                ByteArray(clean.length / 2) { idx ->
                    clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
                }
            }
            WirePayloadEncoding.BASE64 -> {
                val normalized = raw.replace('-', '+').replace('_', '/').replace(Regex("\\s+"), "")
                val decoded = Base64.decode(normalized, Base64.DEFAULT)
                require(decoded.isNotEmpty()) { "Malformed Base64 wire payload" }
                decoded
            }
            WirePayloadEncoding.AUTO -> ByteArray(0)
        }
    }

    private fun isProbableGrpcFrame(bytes: ByteArray): Boolean {
        if (bytes.size < 6) return false
        val flag = bytes[0].toInt() and 0xFF
        if (flag != 0 && flag != 1) return false
        val frameLen = ByteBuffer.wrap(bytes, 1, 4).order(ByteOrder.BIG_ENDIAN).int
        return frameLen > 0 && frameLen == bytes.size - 5
    }

    private fun decodeMessage(bytes: ByteArray, depth: Int): List<ProtobufFieldNode> {
        require(depth <= MAX_DEPTH) { "Protobuf nested message exceeds max recursion depth ($MAX_DEPTH)" }
        val fields = mutableListOf<ProtobufFieldNode>()
        var offset = 0

        while (offset < bytes.size) {
            val (tag, afterTag) = readVarint(bytes, offset)
            offset = afterTag
            val fieldNumber = (tag ushr 3).toInt()
            val wireCode = (tag and 0x07L).toInt()
            require(fieldNumber > 0) { "Invalid field number 0 at offset $offset" }
            val wireType = ProtoWireType.fromCode(wireCode)
                ?: throw IllegalArgumentException("Unsupported wire type $wireCode for field #$fieldNumber")

            when (wireType) {
                ProtoWireType.VARINT -> {
                    val (v, nextOffset) = readVarint(bytes, offset)
                    offset = nextOffset
                    val zigzag = (v ushr 1) xor -(v and 1L)
                    val interp = buildList {
                        add("uint=$v")
                        if (v < 0 || zigzag != v) add("sint=$zigzag")
                        if (v == 0L || v == 1L) add("bool=${v == 1L}")
                    }
                    fields.add(
                        ProtobufFieldNode(
                            fieldNumber = fieldNumber,
                            wireType = wireType,
                            rawSummary = v.toString(),
                            interpretations = interp
                        )
                    )
                }

                ProtoWireType.FIXED64 -> {
                    require(offset + 8 <= bytes.size) { "Truncated fixed64 field #$fieldNumber" }
                    val buf = ByteBuffer.wrap(bytes, offset, 8).order(ByteOrder.LITTLE_ENDIAN)
                    val i64 = buf.long
                    val dbl = ByteBuffer.wrap(bytes, offset, 8).order(ByteOrder.LITTLE_ENDIAN).double
                    val hex = bytes.sliceHex(offset, 8)
                    offset += 8
                    val interp = buildList {
                        add("int64=$i64")
                        if (dbl.isFinite()) add(String.format(Locale.US, "double=%.6g", dbl))
                        add("hex=0x$hex")
                    }
                    fields.add(
                        ProtobufFieldNode(
                            fieldNumber = fieldNumber,
                            wireType = wireType,
                            rawSummary = if (dbl.isFinite()) String.format(Locale.US, "%.6g", dbl) else i64.toString(),
                            interpretations = interp
                        )
                    )
                }

                ProtoWireType.LENGTH_DELIMITED -> {
                    val (lenLong, afterLen) = readVarint(bytes, offset)
                    val len = lenLong.toInt()
                    require(lenLong in 0..Int.MAX_VALUE.toLong() && afterLen + len <= bytes.size) {
                        "Truncated length-delimited field #$fieldNumber (declared $lenLong bytes)"
                    }
                    val slice = bytes.copyOfRange(afterLen, afterLen + len)
                    offset = afterLen + len

                    val nested = if (slice.isNotEmpty() && depth < MAX_DEPTH) {
                        runCatching { decodeMessage(slice, depth + 1) }.getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                    } else null

                    val utf8 = slice.takeIf { it.isNotEmpty() }?.let { decodePrintableUtf8(it) }
                    val hexPreview = slice.sliceHex(0, slice.size.coerceAtMost(24))
                    val summary = when {
                        nested != null -> "{${nested.size} nested field(s), ${slice.size}B}"
                        utf8 != null -> "\"$utf8\""
                        else -> "<${slice.size} bytes>"
                    }
                    val interp = buildList {
                        add("${slice.size} bytes")
                        if (utf8 != null) add("utf8=\"$utf8\"")
                        if (slice.isNotEmpty()) add("hex=$hexPreview${if (slice.size > 24) "..." else ""}")
                    }
                    fields.add(
                        ProtobufFieldNode(
                            fieldNumber = fieldNumber,
                            wireType = wireType,
                            rawSummary = summary,
                            interpretations = interp,
                            nestedFields = nested.orEmpty(),
                            utf8Preview = utf8
                        )
                    )
                }

                ProtoWireType.FIXED32 -> {
                    require(offset + 4 <= bytes.size) { "Truncated fixed32 field #$fieldNumber" }
                    val i32 = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int
                    val flt = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).float
                    val hex = bytes.sliceHex(offset, 4)
                    offset += 4
                    val interp = buildList {
                        add("int32=$i32")
                        if (flt.isFinite()) add(String.format(Locale.US, "float=%.6g", flt))
                        add("hex=0x$hex")
                    }
                    fields.add(
                        ProtobufFieldNode(
                            fieldNumber = fieldNumber,
                            wireType = wireType,
                            rawSummary = if (flt.isFinite()) String.format(Locale.US, "%.6g", flt) else i32.toString(),
                            interpretations = interp
                        )
                    )
                }

                ProtoWireType.START_GROUP, ProtoWireType.END_GROUP -> {
                    fields.add(
                        ProtobufFieldNode(
                            fieldNumber = fieldNumber,
                            wireType = wireType,
                            rawSummary = wireType.label,
                            interpretations = listOf("Legacy group marker")
                        )
                    )
                }
            }
        }
        return fields
    }

    private fun readVarint(bytes: ByteArray, startOffset: Int): Pair<Long, Int> {
        var result = 0L
        var shift = 0
        var offset = startOffset
        while (shift < 64) {
            require(offset < bytes.size) { "Truncated varint at byte $offset" }
            val b = bytes[offset++].toInt() and 0xFF
            result = result or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) {
                return result to offset
            }
            shift += 7
        }
        throw IllegalArgumentException("Varint exceeds 64-bit maximum length")
    }

    private fun decodePrintableUtf8(slice: ByteArray): String? {
        val text = String(slice, Charsets.UTF_8)
        if (text.contains('\uFFFD')) return null
        val printableRatio = text.count { !it.isISOControl() || it == '\n' || it == '\t' }.toDouble() / text.length
        return if (printableRatio >= 0.90) text.take(200) else null
    }

    private fun ByteArray.sliceHex(start: Int, count: Int): String =
        (start until (start + count).coerceAtMost(size)).joinToString("") { "%02x".format(this[it]) }

    companion object {
        private const val MAX_WIRE_BYTES = 262_144
        private const val MAX_DEPTH = 16
        private val HEX_CHARS = "0123456789abcdefABCDEF".toSet()

        /** Nested sample wire payload (field 1=150, field 2="DevForge-gRPC", field 3={1:42, 2:99.5d}, field 4=1.0f). */
        const val SAMPLE_WIRE_HEX =
            "089601120d446576466f7267652d675250431a0b082a110000000000e05840250000803f"
    }
}
