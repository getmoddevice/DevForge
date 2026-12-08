package com.devforge.app.ui.dashboard

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Schema
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devforge.app.core.bridge.WebBridgeState
import com.devforge.app.core.macro.MacroExecutionResult
import com.devforge.app.core.macro.MacroWorkflow
import com.devforge.app.core.pipe.DevModule
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.security.KeystoreSecurityLevel
import com.devforge.app.data.repository.QuickTileActionMode
import com.devforge.app.service.DevForgeTileService
import com.devforge.app.ui.components.DevMonoTextField
import com.devforge.app.ui.components.PipeTargetSheet
import com.devforge.app.ui.components.StatusPill
import com.devforge.app.ui.theme.AmberDim
import com.devforge.app.ui.theme.AmberMetric
import com.devforge.app.ui.theme.AmoledBlack
import com.devforge.app.ui.theme.BorderActive
import com.devforge.app.ui.theme.BorderHairline
import com.devforge.app.ui.theme.CoralError
import com.devforge.app.ui.theme.CyanDim
import com.devforge.app.ui.theme.CyanElectric
import com.devforge.app.ui.theme.EmeraldDim
import com.devforge.app.ui.theme.EmeraldTerminal
import com.devforge.app.ui.theme.SurfaceCard
import com.devforge.app.ui.theme.SurfaceElevated
import com.devforge.app.ui.theme.SurfaceObsidian
import com.devforge.app.ui.theme.TextMuted
import com.devforge.app.ui.theme.TextPrimary
import com.devforge.app.ui.theme.TextSecondary
import com.devforge.app.ui.theme.VioletAccent
import com.devforge.app.ui.theme.VioletDim
import com.example.R

@Composable
fun DashboardScreen(
    onOpenTool: (DevToolId) -> Unit,
    onPipeToTool: (DevToolId, PipePayload) -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showPipeSheet by remember { mutableStateOf(false) }
    var showMacrosSheet by remember { mutableStateOf(false) }
    var showWebBridgeDetails by remember { mutableStateOf(false) }
    var tileRequestNotice by remember { mutableStateOf<String?>(null) }

    val groupedTools = remember(state.implementedTools) {
        DevModule.entries.mapNotNull { module ->
            val tools = state.implementedTools.filter { it.module == module }
            if (tools.isEmpty()) null else module to tools
        }
    }

    Scaffold(
        containerColor = AmoledBlack,
        contentWindowInsets = WindowInsets.statusBars
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledBlack)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    DevForgeHeader(
                        keystoreLevel = state.keystoreLevel,
                        totalTools = DevToolId.entries.count { it.isImplemented },
                        onOpenAbout = onOpenAbout,
                        onOpenDiagnostics = onOpenDiagnostics
                    )
                }

                state.recipeFeedback?.let { feedback ->
                    item {
                        Surface(
                            color = EmeraldDim.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, EmeraldTerminal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recipe_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feedback,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldTerminal,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::clearRecipeFeedback) {
                                    Text("OK", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                                }
                            }
                        }
                    }
                }

                item {
                    SearchToolBar(
                        query = state.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChange
                    )
                }

                item {
                    QuickPipeBar(
                        activePayload = state.activePipePayload,
                        isRecordingMacro = state.isRecordingMacro,
                        recordedCount = state.recordedChain.size,
                        onPasteClipboard = {
                            clipboard.getText()?.text?.let { viewModel.stageQuickPipeText(it) }
                        },
                        onRunSamplePipe = viewModel::runSamplePipelinePreset,
                        onOpenPipeSheet = { showPipeSheet = true },
                        onClearPipe = viewModel::clearActivePipe,
                        onOpenMacros = { showMacrosSheet = true }
                    )
                }

                if (state.searchQuery.isBlank() && state.selectedModule == null) {
                    item {
                        FlagshipLocalAiCard(
                            onOpenAi = { onOpenTool(DevToolId.LOCAL_AI_COPILOT) }
                        )
                    }

                    item {
                        CompanionAndMacrosStrip(
                            bridgeState = state.bridgeState,
                            macrosCount = state.macros.size,
                            expandedBridge = showWebBridgeDetails,
                            onToggleExpandBridge = { showWebBridgeDetails = !showWebBridgeDetails },
                            onToggleBridge = viewModel::toggleWebBridge,
                            onToggleRequirePin = viewModel::setBridgeRequirePin,
                            onCopyBridgeUrl = {
                                clipboard.setText(AnnotatedString(state.bridgeState.companionUrl))
                            },
                            onOpenMacros = { showMacrosSheet = true }
                        )
                    }
                }

                if (state.pinnedTools.isNotEmpty() && state.searchQuery.isBlank() && state.selectedModule == null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "PINNED WORKBENCH",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.pinnedTools, key = { "pin_${it.id}" }) { tool ->
                                    PinnedToolChip(
                                        tool = tool,
                                        onClick = { onOpenTool(tool) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    ModuleFilterStrip(
                        selectedModule = state.selectedModule,
                        totalTools = DevToolId.entries.count { it.isImplemented },
                        onSelectModule = viewModel::onSelectModule
                    )
                }

                if (groupedTools.isEmpty()) {
                    item {
                        Surface(
                            color = SurfaceObsidian,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No matching developer tools",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Try searching HTTP, JSON, JWT, RSA, APK, Cron, AI, or Gist",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                } else {
                    groupedTools.forEach { (module, tools) ->
                        item(key = "module_${module.number}") {
                            val accent = moduleAccent(module)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "MODULE ${module.number} • ${module.title.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                    StatusPill(
                                        text = "${tools.size} TOOLS",
                                        color = accent,
                                        containerColor = accent.copy(alpha = 0.14f)
                                    )
                                }

                                BentoToolGrid(
                                    tools = tools,
                                    pinnedIds = state.pinnedIdsSet,
                                    onOpenTool = onOpenTool,
                                    onTogglePin = { tool ->
                                        viewModel.togglePin(tool, tool.id in state.pinnedIdsSet)
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    WorkbenchStatusFooter(
                        totalTools = DevToolId.entries.count { it.isImplemented },
                        onOpenAbout = onOpenAbout
                    )
                }
            }
        }
    }

    val payload = state.activePipePayload
    if (showPipeSheet && payload != null) {
        PipeTargetSheet(
            payload = payload,
            targets = viewModel.toolPipeEngine.compatibleTargets(payload),
            onSelectTarget = { target ->
                showPipeSheet = false
                onPipeToTool(target, payload)
            },
            onDismiss = { showPipeSheet = false }
        )
    }

    if (showMacrosSheet) {
        MacrosAndTileSheet(
            macros = state.macros,
            isRecording = state.isRecordingMacro,
            recordedChain = state.recordedChain,
            lastResult = state.lastMacroResult,
            recipeFeedback = state.recipeFeedback,
            tileMode = state.tileActionMode,
            tileRequestNotice = tileRequestNotice,
            onStartRecording = viewModel::startRecordingMacro,
            onStopRecording = viewModel::stopRecordingMacro,
            onSaveMacro = { name, steps, fav -> viewModel.saveCustomMacro(name, steps, fav) },
            onRunMacro = viewModel::runMacro,
            onSetFavorite = viewModel::setFavoriteMacro,
            onDeleteMacro = viewModel::deleteMacro,
            onExportRecipeLink = viewModel::exportMacroRecipeLink,
            onExportRecipeQrJson = viewModel::exportMacroQrJson,
            onImportRecipe = viewModel::importPipeRecipe,
            onClearRecipeFeedback = viewModel::clearRecipeFeedback,
            onClearResult = viewModel::clearMacroResult,
            onChangeTileMode = viewModel::setTileActionMode,
            onRequestAddQuickTile = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val sbm = context.getSystemService(StatusBarManager::class.java)
                    sbm?.requestAddTileService(
                        ComponentName(context, DevForgeTileService::class.java),
                        context.getString(R.string.tile_devforge_label),
                        Icon.createWithResource(context, R.drawable.ic_tile_devforge),
                        ContextCompat.getMainExecutor(context)
                    ) { status ->
                        tileRequestNotice = when (status) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "DevForge tile added to Quick Settings."
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "DevForge tile is already in Quick Settings."
                            else -> "Tile request status: $status"
                        }
                    }
                } else {
                    tileRequestNotice = "Swipe Quick Settings -> Edit -> Drag 'DevForge' tile."
                }
            },
            onDismiss = { showMacrosSheet = false }
        )
    }
}

@Composable
private fun DevForgeHeader(
    keystoreLevel: KeystoreSecurityLevel,
    totalTools: Int,
    onOpenAbout: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CyanElectric.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.9f, size.height * 0.15f),
                            radius = size.width * 0.6f
                        )
                    )
                }
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                brush = Brush.linearGradient(
                                    listOf(CyanElectric.copy(alpha = 0.22f), EmeraldTerminal.copy(alpha = 0.18f))
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = "DevForge Logo",
                            tint = CyanElectric,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "DevForge",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "$totalTools Offline Engines • Zero Telemetry",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val levelLabel = when (keystoreLevel) {
                        KeystoreSecurityLevel.STRONGBOX -> "STRONGBOX"
                        KeystoreSecurityLevel.TEE_HARDWARE -> "TEE VAULT"
                        KeystoreSecurityLevel.SOFTWARE -> "KEYSTORE"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Hardware Keystore Status",
                            tint = EmeraldTerminal,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        StatusPill(
                            text = levelLabel,
                            color = EmeraldTerminal,
                            containerColor = EmeraldDim
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = CyanDim.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clickable(onClick = onOpenDiagnostics)
                                .testTag("dashboard_diagnostics_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                                    contentDescription = "System Diagnostics & Self-Test",
                                    tint = EmeraldTerminal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "32 CHECKS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanElectric
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenAbout,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_about_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "About GETMODDEVICE and Legal Info",
                                tint = CyanElectric,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagshipLocalAiCard(
    onOpenAi: () -> Unit
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, VioletAccent.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAi)
            .testTag("flagship_local_ai_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(VioletAccent.copy(alpha = 0.14f), CyanElectric.copy(alpha = 0.06f))
                        )
                    )
                }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(VioletAccent.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Local AI Co-Pilot",
                        tint = VioletAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Local AI Co-Pilot",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        StatusPill("FLAGSHIP #25", VioletAccent, VioletDim)
                    }
                    Text(
                        text = "Offline MediaPipe .task/.bin LLMs + Agentic MCP @tool host",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun CompanionAndMacrosStrip(
    bridgeState: WebBridgeState,
    macrosCount: Int,
    expandedBridge: Boolean,
    onToggleExpandBridge: () -> Unit,
    onToggleBridge: () -> Unit,
    onToggleRequirePin: (Boolean) -> Unit,
    onCopyBridgeUrl: () -> Unit,
    onOpenMacros: () -> Unit
) {
    Surface(
        color = SurfaceCard,
        border = BorderStroke(
            1.dp,
            if (bridgeState.isRunning) EmeraldTerminal.copy(alpha = 0.55f) else BorderHairline
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, if (bridgeState.isRunning) EmeraldTerminal.copy(alpha = 0.5f) else BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onToggleExpandBridge)
                        .testTag("web_bridge_card_toggle")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lan,
                                contentDescription = "Web-Bridge",
                                tint = if (bridgeState.isRunning) EmeraldTerminal else CyanElectric,
                                modifier = Modifier.size(18.dp)
                            )
                            StatusPill(
                                text = if (bridgeState.isRunning) "LIVE :${bridgeState.port}" else "OFF",
                                color = if (bridgeState.isRunning) EmeraldTerminal else TextMuted,
                                containerColor = if (bridgeState.isRunning) EmeraldDim else SurfaceElevated
                            )
                        }
                        Text("PC Web-Bridge", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = if (bridgeState.isRunning) bridgeState.localIp else "Wi-Fi companion :9090",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = SurfaceObsidian,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenMacros)
                        .testTag("macros_tile_card_button")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = "Macro Workflows",
                                tint = AmberMetric,
                                modifier = Modifier.size(18.dp)
                            )
                            StatusPill(
                                text = "$macrosCount SAVED",
                                color = AmberMetric,
                                containerColor = AmberDim.copy(alpha = 0.7f)
                            )
                        }
                        Text("Macros & QS Tile", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(
                            text = "Chain tools & Quick Tile",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expandedBridge) {
                Surface(
                    color = AmoledBlack,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "http://${bridgeState.localIp}:${bridgeState.port}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanElectric
                                )
                                Text(
                                    text = bridgeState.lastEvent,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = bridgeState.isRunning,
                                onCheckedChange = { onToggleBridge() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AmoledBlack,
                                    checkedTrackColor = EmeraldTerminal
                                ),
                                modifier = Modifier.testTag("web_bridge_switch")
                            )
                        }

                        if (bridgeState.isRunning) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (bridgeState.requirePin) {
                                        StatusPill("PIN: ${bridgeState.sessionPin}", AmberMetric, AmberDim)
                                    } else {
                                        StatusPill("OPEN LAN", CoralError, SurfaceElevated)
                                    }
                                    TextButton(onClick = onCopyBridgeUrl) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy URL", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                                    }
                                }
                                TextButton(onClick = { onToggleRequirePin(!bridgeState.requirePin) }) {
                                    Text(
                                        text = if (bridgeState.requirePin) "Disable PIN" else "Require PIN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        bridgeState.error?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = CoralError)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MacrosAndTileSheet(
    macros: List<MacroWorkflow>,
    isRecording: Boolean,
    recordedChain: List<DevToolId>,
    lastResult: MacroExecutionResult?,
    recipeFeedback: String?,
    tileMode: QuickTileActionMode,
    tileRequestNotice: String?,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSaveMacro: (String, List<DevToolId>, Boolean) -> Unit,
    onRunMacro: (MacroWorkflow) -> Unit,
    onSetFavorite: (Long) -> Unit,
    onDeleteMacro: (Long) -> Unit,
    onExportRecipeLink: (MacroWorkflow) -> String,
    onExportRecipeQrJson: (MacroWorkflow) -> String,
    onImportRecipe: (String) -> Unit,
    onClearRecipeFeedback: () -> Unit,
    onClearResult: () -> Unit,
    onChangeTileMode: (QuickTileActionMode) -> Unit,
    onRequestAddQuickTile: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var macroName by remember { mutableStateOf("") }
    var recipeImportInput by remember { mutableStateOf("") }
    var exportedRecipeTitle by remember { mutableStateOf<String?>(null) }
    var exportedDeepLink by remember { mutableStateOf<String?>(null) }
    var exportedQrJson by remember { mutableStateOf<String?>(null) }
    val builderSteps = remember { mutableStateListOf<DevToolId>() }
    if (builderSteps.isEmpty() && recordedChain.isNotEmpty()) {
        builderSteps.addAll(recordedChain)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceObsidian,
        contentColor = TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Visual Macros & Quick Tile", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }

            item {
                Surface(
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ANDROID QUICK SETTINGS TILE", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            OutlinedButton(
                                onClick = onRequestAddQuickTile,
                                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Rounded.Widgets, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add QS Tile", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickTileActionMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = tileMode == mode,
                                    onClick = { onChangeTileMode(mode) },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldDim,
                                        selectedLabelColor = EmeraldTerminal
                                    )
                                )
                            }
                        }

                        tileRequestNotice?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal)
                        }
                    }
                }
            }

            item {
                Surface(
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, if (isRecording) AmberMetric else BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CREATE / RECORD MACRO", style = MaterialTheme.typography.labelSmall, color = AmberMetric)
                            OutlinedButton(
                                onClick = { if (isRecording) onStopRecording() else onStartRecording() },
                                border = BorderStroke(1.dp, if (isRecording) CoralError else AmberMetric)
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                    contentDescription = null,
                                    tint = if (isRecording) CoralError else AmberMetric,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRecording) "Stop Rec (${recordedChain.size})" else "Record Pipes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRecording) CoralError else AmberMetric
                                )
                            }
                        }

                        DevMonoTextField(
                            value = macroName,
                            onValueChange = { macroName = it },
                            label = "Macro Name",
                            placeholder = "e.g. Pretty JSON -> Base64"
                        )

                        Text("Tap tools to append chain:", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val macroTools = listOf(
                                DevToolId.JSON_YAML_FORMATTER,
                                DevToolId.UNIVERSAL_ENCODER,
                                DevToolId.CRYPTO_HASH_LAB,
                                DevToolId.SECRET_LEAK_SCANNER,
                                DevToolId.JWT_DEBUGGER,
                                DevToolId.URL_PARSER_BUILDER,
                                DevToolId.MARKDOWN_PREVIEWER,
                                DevToolId.UUID_PASSWORD_GEN
                            )
                            items(macroTools) { tool ->
                                FilterChip(
                                    selected = false,
                                    onClick = { builderSteps.add(tool) },
                                    label = { Text("+ ${tool.badge}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        if (builderSteps.isNotEmpty()) {
                            Text(
                                text = builderSteps.joinToString(" -> ") { it.title },
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldTerminal
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onSaveMacro(macroName, builderSteps.toList(), false)
                                        macroName = ""
                                        builderSteps.clear()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTerminal, contentColor = AmoledBlack),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Macro", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(onClick = { builderSteps.clear() }) {
                                    Text("Clear", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            if (lastResult != null) {
                item {
                    Surface(
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, if (lastResult.success) EmeraldTerminal else CoralError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LAST RUN: ${lastResult.macroName}", style = MaterialTheme.typography.labelSmall, color = EmeraldTerminal)
                                TextButton(onClick = onClearResult) {
                                    Text("Dismiss", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            lastResult.stepLogs.forEach { log ->
                                Text("• $log", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Text(
                                text = lastResult.outputPayload.data.take(220),
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanElectric
                            )
                        }
                    }
                }
            }

            if (exportedDeepLink != null && exportedQrJson != null) {
                item {
                    Surface(
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, CyanElectric),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SHAREABLE RECIPE: ${exportedRecipeTitle.orEmpty()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanElectric
                                )
                                TextButton(onClick = {
                                    exportedDeepLink = null
                                    exportedQrJson = null
                                }) {
                                    Text("Close", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                            Text(
                                text = exportedDeepLink.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldTerminal,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(exportedDeepLink.orEmpty()))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Copy devforge://", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(exportedQrJson.orEmpty()))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Copy QR JSON", style = MaterialTheme.typography.labelSmall, color = AmberMetric)
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "DevForge Pipe Recipe: ${exportedRecipeTitle.orEmpty()}")
                                            putExtra(Intent.EXTRA_TEXT, exportedDeepLink.orEmpty())
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Pipe Recipe"))
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share deep link", tint = EmeraldTerminal, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("IMPORT PIPE RECIPE (devforge:// OR QR JSON)", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                        DevMonoTextField(
                            value = recipeImportInput,
                            onValueChange = { recipeImportInput = it },
                            label = "Paste devforge://pipe?recipe=... or JSON",
                            placeholder = "devforge://pipe?recipe=..."
                        )
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onImportRecipe(recipeImportInput)
                                recipeImportInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = AmoledBlack),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_pipe_recipe_button")
                        ) {
                            Text("Import Workflow Recipe", style = MaterialTheme.typography.labelMedium)
                        }
                        recipeFeedback?.let { msg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = EmeraldTerminal, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearRecipeFeedback) {
                                    Text("Dismiss", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("SAVED MACRO WORKFLOWS (${macros.size})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }

            items(macros, key = { it.id }) { macro ->
                Surface(
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, if (macro.isFavorite) AmberMetric.copy(alpha = 0.6f) else BorderHairline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(macro.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = macro.resolveTools().joinToString(" -> ") { it.title },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanElectric
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    exportedRecipeTitle = macro.name
                                    exportedDeepLink = onExportRecipeLink(macro)
                                    exportedQrJson = onExportRecipeQrJson(macro)
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share Recipe", tint = CyanElectric)
                                }
                                IconButton(onClick = { onSetFavorite(macro.id) }) {
                                    Icon(
                                        imageVector = if (macro.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Favorite for Quick Tile",
                                        tint = if (macro.isFavorite) AmberMetric else TextMuted
                                    )
                                }
                                IconButton(onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRunMacro(macro)
                                }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Run Macro", tint = EmeraldTerminal)
                                }
                                IconButton(onClick = { onDeleteMacro(macro.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Macro", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleFilterStrip(
    selectedModule: DevModule?,
    totalTools: Int,
    onSelectModule: (DevModule?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            FilterChip(
                selected = selectedModule == null,
                onClick = { onSelectModule(null) },
                label = {
                    Text(
                        text = "ALL ($totalTools)",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EmeraldDim,
                    selectedLabelColor = EmeraldTerminal,
                    containerColor = SurfaceObsidian,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedModule == null,
                    borderColor = BorderHairline,
                    selectedBorderColor = EmeraldTerminal
                ),
                modifier = Modifier.testTag("module_filter_all")
            )
        }

        items(DevModule.entries) { module ->
            val accent = moduleAccent(module)
            val isSelected = selectedModule == module
            FilterChip(
                selected = isSelected,
                onClick = { onSelectModule(if (isSelected) null else module) },
                label = {
                    Text(
                        text = "M${module.number} ${module.shortLabel}",
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.2f),
                    selectedLabelColor = accent,
                    containerColor = SurfaceObsidian,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = BorderHairline,
                    selectedBorderColor = accent
                ),
                modifier = Modifier.testTag("module_filter_${module.number}")
            )
        }
    }
}

@Composable
private fun SearchToolBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search tools",
                tint = CyanElectric
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "Clear search",
                        tint = TextSecondary
                    )
                }
            }
        },
        placeholder = {
            Text(
                text = "Filter 27 tools (gRPC, GraphQL, HTTP, JSON, JWT, AI, Plugins)...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SurfaceObsidian,
            unfocusedContainerColor = SurfaceObsidian,
            focusedBorderColor = CyanElectric,
            unfocusedBorderColor = BorderHairline,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = CyanElectric
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_search_input")
    )
}

@Composable
private fun QuickPipeBar(
    activePayload: PipePayload?,
    isRecordingMacro: Boolean,
    recordedCount: Int,
    onPasteClipboard: () -> Unit,
    onRunSamplePipe: () -> Unit,
    onOpenPipeSheet: () -> Unit,
    onClearPipe: () -> Unit,
    onOpenMacros: () -> Unit
) {
    Surface(
        color = SurfaceCard,
        border = BorderStroke(
            1.dp,
            if (activePayload != null) CyanElectric.copy(alpha = 0.6f) else BorderHairline
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = CyanElectric,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "UNIX PIPE BUS",
                        style = MaterialTheme.typography.titleSmall,
                        color = CyanElectric
                    )
                    if (isRecordingMacro) {
                        StatusPill("REC ($recordedCount)", AmberMetric, AmberDim)
                    }
                }

                if (activePayload != null) {
                    StatusPill(
                        text = "${activePayload.mimeType} • ${activePayload.byteSize} B",
                        color = EmeraldTerminal,
                        containerColor = EmeraldDim
                    )
                } else {
                    StatusPill(
                        text = "IDLE",
                        color = TextMuted,
                        containerColor = SurfaceElevated
                    )
                }
            }

            if (activePayload != null) {
                Surface(
                    color = AmoledBlack,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activePayload.data.replace("\n", " ").take(120),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenPipeSheet,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanElectric,
                            contentColor = AmoledBlack
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_pipe_route_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pipe Output To...", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onOpenMacros,
                        border = BorderStroke(1.dp, AmberMetric.copy(alpha = 0.6f))
                    ) {
                        Text("Macros", style = MaterialTheme.typography.labelMedium, color = AmberMetric)
                    }
                    OutlinedButton(
                        onClick = onClearPipe,
                        border = BorderStroke(1.dp, BorderActive),
                        modifier = Modifier.testTag("quick_pipe_clear_button")
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Stage clipboard text or run the sample JSON -> Kotlin pipeline across 27 tools.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRunSamplePipe,
                            border = BorderStroke(1.dp, EmeraldTerminal.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_pipe_sample_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Run sample JSON pipeline",
                                tint = EmeraldTerminal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sample Pipe", style = MaterialTheme.typography.labelMedium, color = EmeraldTerminal)
                        }
                        OutlinedButton(
                            onClick = onPasteClipboard,
                            border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_pipe_paste_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Stage from clipboard",
                                tint = CyanElectric,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Stage", style = MaterialTheme.typography.labelMedium, color = CyanElectric)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedToolChip(
    tool: DevToolId,
    onClick: () -> Unit
) {
    val accent = toolAccent(tool)
    Surface(
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderActive),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("pinned_tool_${tool.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = toolIcon(tool),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = tool.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun BentoToolGrid(
    tools: List<DevToolId>,
    pinnedIds: Set<String>,
    onOpenTool: (DevToolId) -> Unit,
    onTogglePin: (DevToolId) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val hero = tools.firstOrNull()
        if (hero != null) {
            BentoToolCard(
                tool = hero,
                isHero = true,
                isPinned = hero.id in pinnedIds,
                accentColor = toolAccent(hero),
                onOpen = { onOpenTool(hero) },
                onTogglePin = { onTogglePin(hero) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        val rest = tools.drop(1)
        rest.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tool ->
                    BentoToolCard(
                        tool = tool,
                        isHero = false,
                        isPinned = tool.id in pinnedIds,
                        accentColor = toolAccent(tool),
                        onOpen = { onOpenTool(tool) },
                        onTogglePin = { onTogglePin(tool) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BentoToolCard(
    tool: DevToolId,
    isHero: Boolean,
    isPinned: Boolean,
    accentColor: Color,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .clickable(onClick = onOpen)
            .testTag("tool_card_${tool.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.08f), Color.Transparent)
                        )
                    )
                }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isHero) 40.dp else 36.dp)
                        .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = toolIcon(tool),
                        contentDescription = tool.title,
                        tint = accentColor,
                        modifier = Modifier.size(if (isHero) 22.dp else 20.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StatusPill(
                        text = tool.badge,
                        color = accentColor,
                        containerColor = accentColor.copy(alpha = 0.14f)
                    )
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pin_button_${tool.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (isPinned) "Unpin tool" else "Pin tool",
                            tint = if (isPinned) AmberMetric else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tool.title,
                    style = if (isHero) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WorkbenchStatusFooter(
    totalTools: Int,
    onOpenAbout: () -> Unit
) {
    Surface(
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenAbout)
            .testTag("workbench_about_footer")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "ALL 4 MODULES • $totalTools ENGINES READY",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "GETMODDEVICE • Md Jubair • github.com/getmoddevice/DevForge",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            StatusPill(
                text = "32 CHECKS • LOCAL",
                color = EmeraldTerminal,
                containerColor = EmeraldDim.copy(alpha = 0.6f)
            )
        }
    }
}

private fun moduleAccent(module: DevModule): Color = when (module) {
    DevModule.NETWORKING -> CyanElectric
    DevModule.DATA_PARSING -> EmeraldTerminal
    DevModule.SECURITY_CRYPTO -> AmberMetric
    DevModule.SYSTEM_UTILITIES -> VioletAccent
}

private fun toolIcon(tool: DevToolId): ImageVector = when (tool) {
    DevToolId.REST_WS_CLIENT -> Icons.Rounded.Http
    DevToolId.MOCK_HTTP_SERVER -> Icons.Rounded.Storage
    DevToolId.DNS_SSL_INSPECTOR -> Icons.Rounded.Dns
    DevToolId.NETWORK_PORT_SCANNER -> Icons.Rounded.Radar
    DevToolId.URL_PARSER_BUILDER -> Icons.Rounded.Link
    DevToolId.PING_LATENCY_MONITOR -> Icons.Rounded.NetworkCheck
    DevToolId.GRPC_GRAPHQL_LAB -> Icons.Rounded.Schema
    DevToolId.JSON_YAML_FORMATTER -> Icons.Rounded.DataObject
    DevToolId.JSON_TO_CODE -> Icons.Rounded.Code
    DevToolId.REGEX_TESTER -> Icons.AutoMirrored.Rounded.ManageSearch
    DevToolId.TEXT_DIFF_CHECKER -> Icons.AutoMirrored.Rounded.CompareArrows
    DevToolId.UNIVERSAL_ENCODER -> Icons.Rounded.Transform
    DevToolId.SQLITE_INSPECTOR -> Icons.Rounded.TableChart
    DevToolId.JWT_DEBUGGER -> Icons.Rounded.Token
    DevToolId.CRYPTO_HASH_LAB -> Icons.Rounded.EnhancedEncryption
    DevToolId.SSH_RSA_KEYGEN -> Icons.Rounded.Key
    DevToolId.TOTP_AUTHENTICATOR -> Icons.Rounded.VerifiedUser
    DevToolId.UUID_PASSWORD_GEN -> Icons.Rounded.Password
    DevToolId.SECRET_LEAK_SCANNER -> Icons.Rounded.Policy
    DevToolId.APK_MANIFEST_ANALYZER -> Icons.Rounded.Android
    DevToolId.HARDWARE_PROFILER -> Icons.Rounded.Memory
    DevToolId.CRON_PARSER -> Icons.Rounded.Schedule
    DevToolId.COLOR_WCAG_CHECKER -> Icons.Rounded.Palette
    DevToolId.MARKDOWN_PREVIEWER -> Icons.Rounded.Description
    DevToolId.GITHUB_GIST_SYNC -> Icons.Rounded.CloudUpload
    DevToolId.LOCAL_AI_COPILOT -> Icons.Rounded.AutoAwesome
    DevToolId.PLUGIN_HUB -> Icons.Rounded.Extension
}

private fun toolAccent(tool: DevToolId): Color = when (tool) {
    DevToolId.REST_WS_CLIENT -> CyanElectric
    DevToolId.MOCK_HTTP_SERVER -> EmeraldTerminal
    DevToolId.DNS_SSL_INSPECTOR -> AmberMetric
    DevToolId.NETWORK_PORT_SCANNER -> VioletAccent
    DevToolId.URL_PARSER_BUILDER -> CyanElectric
    DevToolId.PING_LATENCY_MONITOR -> EmeraldTerminal
    DevToolId.GRPC_GRAPHQL_LAB -> VioletAccent

    DevToolId.JSON_YAML_FORMATTER -> EmeraldTerminal
    DevToolId.JSON_TO_CODE -> CyanElectric
    DevToolId.REGEX_TESTER -> AmberMetric
    DevToolId.TEXT_DIFF_CHECKER -> VioletAccent
    DevToolId.UNIVERSAL_ENCODER -> CyanElectric
    DevToolId.SQLITE_INSPECTOR -> EmeraldTerminal

    DevToolId.JWT_DEBUGGER -> AmberMetric
    DevToolId.CRYPTO_HASH_LAB -> EmeraldTerminal
    DevToolId.SSH_RSA_KEYGEN -> CyanElectric
    DevToolId.TOTP_AUTHENTICATOR -> EmeraldTerminal
    DevToolId.UUID_PASSWORD_GEN -> VioletAccent
    DevToolId.SECRET_LEAK_SCANNER -> AmberMetric

    DevToolId.APK_MANIFEST_ANALYZER -> EmeraldTerminal
    DevToolId.HARDWARE_PROFILER -> CyanElectric
    DevToolId.CRON_PARSER -> VioletAccent
    DevToolId.COLOR_WCAG_CHECKER -> AmberMetric
    DevToolId.MARKDOWN_PREVIEWER -> CyanElectric
    DevToolId.GITHUB_GIST_SYNC -> VioletAccent
    DevToolId.LOCAL_AI_COPILOT -> VioletAccent
    DevToolId.PLUGIN_HUB -> EmeraldTerminal
}
