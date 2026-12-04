package com.devforge.app.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.devforge.app.core.bridge.LocalWebBridgeServer
import com.devforge.app.core.macro.MacroEngine
import com.devforge.app.data.repository.DevForgeRepository
import com.devforge.app.data.repository.QuickTileActionMode
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DevForgeTileEntryPoint {
    fun webBridgeServer(): LocalWebBridgeServer
    fun macroEngine(): MacroEngine
    fun repository(): DevForgeRepository
}

class DevForgeTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    private val entryPoint: DevForgeTileEntryPoint by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DevForgeTileEntryPoint::class.java)
    }

    override fun onStartListening() {
        super.onStartListening()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        refreshTileState()
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val mode = entryPoint.repository().getTileActionMode()
        when (mode) {
            QuickTileActionMode.WEB_BRIDGE -> {
                entryPoint.webBridgeServer().toggle()
                refreshTileState()
            }

            QuickTileActionMode.FAVORITE_MACRO -> {
                val scope = tileScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)
                scope.launch(Dispatchers.IO) {
                    entryPoint.repository().ensureDefaultMacros()
                    val fav = entryPoint.repository().getFavoriteMacroOnce()
                    if (fav != null) {
                        val result = entryPoint.macroEngine().executeMacro(fav)
                        updateTileForMacro(fav.name, result.success)
                    } else {
                        updateTileForMacro("No Macro", false)
                    }
                }
            }
        }
    }

    private fun refreshTileState() {
        val tile = qsTile ?: return
        val mode = entryPoint.repository().getTileActionMode()
        when (mode) {
            QuickTileActionMode.WEB_BRIDGE -> {
                val bridgeState = entryPoint.webBridgeServer().state.value
                tile.state = if (bridgeState.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.label = if (bridgeState.isRunning) "Bridge :${bridgeState.port}" else "Web-Bridge"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (bridgeState.isRunning) {
                        "${bridgeState.localIp}:${bridgeState.port}"
                    } else {
                        "Tap to start"
                    }
                }
            }

            QuickTileActionMode.FAVORITE_MACRO -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Run Macro"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Favorite workflow"
                }
            }
        }
        tile.updateTile()
    }

    private fun updateTileForMacro(macroName: String, success: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (success) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = macroName.take(18)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (success) "Staged in Pipe" else "Failed"
        }
        tile.updateTile()
    }
}
