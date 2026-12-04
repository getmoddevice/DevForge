package com.devforge.app.ui.module4.colorwcag

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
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
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralDim
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ColorWcagScreen(
    onBack: () -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    viewModel: ColorWcagViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPipeSheet by remember { mutableStateOf(false) }
    val outputPayload = viewModel.buildOutputPayload()

    DevForgeToolScaffold(
        toolId = DevToolId.COLOR_WCAG_CHECKER,
        onBack = onBack,
        activePipePayload = state.activePipe,
        onApplyActivePipe = viewModel::applyPipePayload,
        outputPayload = outputPayload,
        compatiblePipeTargets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.COLOR_WCAG_CHECKER),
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
                val fg = viewModel.fgComposeColor()
                val bg = viewModel.bgComposeColor()
                Surface(
                    color = bg,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "WCAG Contrast %.2f : 1", state.contrastRatio),
                            style = MaterialTheme.typography.headlineMedium,
                            color = fg
                        )
                        Text(
                            text = "The quick brown fox jumps over the lazy developer.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = fg
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WcagBadge("AA Normal", state.aaNormal, Modifier.weight(1f))
                    WcagBadge("AA Large", state.aaLarge, Modifier.weight(1f))
                    WcagBadge("AAA Norm", state.aaaNormal, Modifier.weight(1f))
                    WcagBadge("AAA Lrg", state.aaaLarge, Modifier.weight(1f))
                }
            }

            item {
                SectionCard(
                    title = "FOREGROUND & BACKGROUND",
                    trailing = {
                        TextButton(onClick = viewModel::swapColors) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Swap", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DevMonoTextField(
                            value = state.fgHexInput,
                            onValueChange = viewModel::setFgHex,
                            label = "FG HEX",
                            modifier = Modifier.weight(1f)
                        )
                        DevMonoTextField(
                            value = state.bgHexInput,
                            onValueChange = viewModel::setBgHex,
                            label = "BG HEX",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Foreground RGB Tuning", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    ColorSlider("R", state.fgBreakdown.r, Color(0xFFFF5252)) { r ->
                        viewModel.setFgRgb(r, state.fgBreakdown.g, state.fgBreakdown.b)
                    }
                    ColorSlider("G", state.fgBreakdown.g, Color(0xFF00E676)) { g ->
                        viewModel.setFgRgb(state.fgBreakdown.r, g, state.fgBreakdown.b)
                    }
                    ColorSlider("B", state.fgBreakdown.b, Color(0xFF00B0FF)) { b ->
                        viewModel.setFgRgb(state.fgBreakdown.r, state.fgBreakdown.g, b)
                    }

                    Text("RGB: (${state.fgBreakdown.r}, ${state.fgBreakdown.g}, ${state.fgBreakdown.b})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("HSL: ${state.fgBreakdown.hsl}", style = MaterialTheme.typography.bodySmall, color = CyanElectric)
                    Text("CMYK: ${state.fgBreakdown.cmyk}", style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal)
                }
            }

            item {
                TerminalOutputCard(
                    title = "COLOR & WCAG JSON",
                    content = outputPayload.data,
                    mimeType = PipePayload.MIME_JSON,
                    onPipeOutput = { showPipeSheet = true }
                )
            }
        }
    }

    if (showPipeSheet) {
        PipeTargetSheet(
            payload = outputPayload,
            targets = viewModel.toolPipeEngine.compatibleTargets(outputPayload, DevToolId.COLOR_WCAG_CHECKER),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, outputPayload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }
}

@Composable
private fun WcagBadge(label: String, passed: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (passed) EmeraldDim else CoralDim,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            StatusPill(
                text = if (passed) "PASS" else "FAIL",
                color = if (passed) EmeraldTerminal else CoralError,
                containerColor = Color.Transparent
            )
        }
    }
}

@Composable
private fun ColorSlider(label: String, value: Int, color: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label ${value.toString().padStart(3)}", style = MaterialTheme.typography.labelMedium, color = color)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color),
            modifier = Modifier.weight(1f)
        )
    }
}
