package com.devforge.app.core.macro

import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import kotlinx.serialization.Serializable

@Serializable
data class MacroStep(
    val toolId: String,
    val operation: String = DEFAULT_OP
) {
    companion object {
        const val DEFAULT_OP = "auto"
    }
}

@Serializable
data class MacroWorkflow(
    val id: Long = 0,
    val name: String,
    val description: String,
    val steps: List<MacroStep>,
    val isFavorite: Boolean = false,
    val lastRunAt: Long = 0L
) {
    fun resolveTools(): List<DevToolId> = steps.mapNotNull { DevToolId.fromId(it.toolId) }
}

data class MacroExecutionResult(
    val macroName: String,
    val stepLogs: List<String>,
    val outputPayload: PipePayload,
    val success: Boolean,
    val error: String? = null
)
