package com.devforge.app.ui.module4.colorwcag

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class ColorBreakdown(
    val hex: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val hsl: String,
    val cmyk: String
)

data class ColorWcagUiState(
    val fgHexInput: String = "#00E676",
    val bgHexInput: String = "#000000",
    val fgBreakdown: ColorBreakdown = ColorBreakdown("#00E676", 0, 230, 118, "151°, 100%, 45%", "100%, 0%, 49%, 10%"),
    val bgBreakdown: ColorBreakdown = ColorBreakdown("#000000", 0, 0, 0, "0°, 0%, 0%", "0%, 0%, 0%, 100%"),
    val contrastRatio: Double = 12.63,
    val aaNormal: Boolean = true,
    val aaLarge: Boolean = true,
    val aaaNormal: Boolean = true,
    val aaaLarge: Boolean = true,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class ColorWcagViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ColorWcagUiState())
    val uiState: StateFlow<ColorWcagUiState> = _uiState.asStateFlow()

    init {
        recalculate("#00E676", "#000000")
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.COLOR_WCAG_CHECKER)
        if (staged != null) {
            applyPipePayload(staged)
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        val hexMatch = Regex("#?[0-9a-fA-F]{6}").find(payload.data)?.value ?: return
        val normalized = if (hexMatch.startsWith("#")) hexMatch else "#$hexMatch"
        setFgHex(normalized.uppercase(Locale.US))
    }

    fun setFgHex(hex: String) {
        _uiState.update { it.copy(fgHexInput = hex) }
        val fg = parseHexColor(hex) ?: return
        val bg = _uiState.value.bgBreakdown
        recalculate(fg, Triple(bg.r, bg.g, bg.b))
    }

    fun setBgHex(hex: String) {
        _uiState.update { it.copy(bgHexInput = hex) }
        val bg = parseHexColor(hex) ?: return
        val fg = _uiState.value.fgBreakdown
        recalculate(Triple(fg.r, fg.g, fg.b), bg)
    }

    fun setFgRgb(r: Int, g: Int, b: Int) {
        val hex = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        val bg = _uiState.value.bgBreakdown
        _uiState.update { it.copy(fgHexInput = hex) }
        recalculate(Triple(r, g, b), Triple(bg.r, bg.g, bg.b))
    }

    fun swapColors() {
        val fg = _uiState.value.fgBreakdown
        val bg = _uiState.value.bgBreakdown
        _uiState.update { it.copy(fgHexInput = bg.hex, bgHexInput = fg.hex) }
        recalculate(Triple(bg.r, bg.g, bg.b), Triple(fg.r, fg.g, fg.b))
    }

    private fun recalculate(fgHex: String, bgHex: String) {
        val fg = parseHexColor(fgHex) ?: return
        val bg = parseHexColor(bgHex) ?: return
        recalculate(fg, bg)
    }

    private fun recalculate(fgRgb: Triple<Int, Int, Int>, bgRgb: Triple<Int, Int, Int>) {
        val fgInfo = buildBreakdown(fgRgb.first, fgRgb.second, fgRgb.third)
        val bgInfo = buildBreakdown(bgRgb.first, bgRgb.second, bgRgb.third)
        val l1 = relativeLuminance(fgRgb.first, fgRgb.second, fgRgb.third)
        val l2 = relativeLuminance(bgRgb.first, bgRgb.second, bgRgb.third)
        val ratio = (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
        _uiState.update {
            it.copy(
                fgBreakdown = fgInfo,
                bgBreakdown = bgInfo,
                contrastRatio = ratio,
                aaNormal = ratio >= 4.5,
                aaLarge = ratio >= 3.0,
                aaaNormal = ratio >= 7.0,
                aaaLarge = ratio >= 4.5
            )
        }
    }

    fun fgComposeColor(): Color {
        val c = _uiState.value.fgBreakdown
        return Color(c.r, c.g, c.b)
    }

    fun bgComposeColor(): Color {
        val c = _uiState.value.bgBreakdown
        return Color(c.r, c.g, c.b)
    }

    fun buildOutputPayload(): PipePayload {
        val s = _uiState.value
        val json = JSONObject().apply {
            put("foreground", JSONObject().apply {
                put("hex", s.fgBreakdown.hex)
                put("rgb", "${s.fgBreakdown.r}, ${s.fgBreakdown.g}, ${s.fgBreakdown.b}")
                put("hsl", s.fgBreakdown.hsl)
                put("cmyk", s.fgBreakdown.cmyk)
            })
            put("background", JSONObject().apply {
                put("hex", s.bgBreakdown.hex)
                put("rgb", "${s.bgBreakdown.r}, ${s.bgBreakdown.g}, ${s.bgBreakdown.b}")
            })
            put("contrastRatio", String.format(Locale.US, "%.2f:1", s.contrastRatio))
            put("wcagAA", s.aaNormal)
            put("wcagAAA", s.aaaNormal)
        }.toString(2)
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.COLOR_WCAG_CHECKER.id)
    }

    private fun parseHexColor(input: String): Triple<Int, Int, Int>? {
        val clean = input.trim().removePrefix("#")
        if (clean.length != 6 || !clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        return Triple(r, g, b)
    }

    private fun buildBreakdown(r: Int, g: Int, b: Int): ColorBreakdown {
        val hex = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        val rf = r / 255.0
        val gf = g / 255.0
        val bf = b / 255.0

        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val l = (maxC + minC) / 2.0
        val s = if (delta == 0.0) 0.0 else delta / (1.0 - kotlin.math.abs(2.0 * l - 1.0))
        val h = when {
            delta == 0.0 -> 0.0
            maxC == rf -> 60.0 * (((gf - bf) / delta) % 6.0)
            maxC == gf -> 60.0 * (((bf - rf) / delta) + 2.0)
            else -> 60.0 * (((rf - gf) / delta) + 4.0)
        }.let { if (it < 0) it + 360.0 else it }
        val hsl = "${h.roundToInt()}°, ${(s * 100).roundToInt()}%, ${(l * 100).roundToInt()}%"

        val k = 1.0 - maxC
        val cmyk = if (k >= 1.0) {
            "0%, 0%, 0%, 100%"
        } else {
            val c = ((1.0 - rf - k) / (1.0 - k) * 100).roundToInt()
            val m = ((1.0 - gf - k) / (1.0 - k) * 100).roundToInt()
            val y = ((1.0 - bf - k) / (1.0 - k) * 100).roundToInt()
            "$c%, $m%, $y%, ${(k * 100).roundToInt()}%"
        }

        return ColorBreakdown(hex, r, g, b, hsl, cmyk)
    }

    private fun relativeLuminance(r: Int, g: Int, b: Int): Double {
        fun channel(v: Int): Double {
            val srgb = v / 255.0
            return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }
}
