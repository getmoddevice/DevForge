package com.devforge.app.ui.module4.cron

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class CronPreset(val label: String, val expression: String)

data class CronUiState(
    val expression: String = "*/15 * * * *",
    val humanDescription: String = "",
    val nextRuns: List<String> = emptyList(),
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class CronParserViewModel @Inject constructor(
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    val presets = listOf(
        CronPreset("Every 15m", "*/15 * * * *"),
        CronPreset("Hourly", "0 * * * *"),
        CronPreset("Daily 02:00", "0 2 * * *"),
        CronPreset("Weekdays 09:00", "0 9 * * 1-5"),
        CronPreset("Monthly 1st", "0 0 1 * *")
    )

    private val _uiState = MutableStateFlow(CronUiState())
    val uiState: StateFlow<CronUiState> = _uiState.asStateFlow()

    private var evalJob: Job? = null

    init {
        evaluate(_uiState.value.expression)
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.CRON_PARSER)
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
        evaluate(payload.data.trim())
    }

    fun loadSampleCron() {
        evaluate("15 2 * * 1-5")
    }

    fun evaluate(expr: String) {
        _uiState.update { it.copy(expression = expr) }
        val parts = expr.trim().split(Regex("\\s+"))
        if (parts.size != 5) {
            evalJob?.cancel()
            _uiState.update {
                it.copy(
                    humanDescription = "",
                    nextRuns = emptyList(),
                    error = "Standard Cron requires 5 fields: min hour dom month dow"
                )
            }
            return
        }

        evalJob?.cancel()
        evalJob = viewModelScope.launch {
            val outcome = withContext(Dispatchers.Default) {
                runCatching {
                    val mins = parseField(parts[0], 0, 59)
                    val hours = parseField(parts[1], 0, 23)
                    val doms = parseField(parts[2], 1, 31)
                    val months = parseField(parts[3], 1, 12)
                    val dows = parseField(parts[4], 0, 6)

                    val desc = buildDescription(parts)
                    val runs = computeNextRuns(mins, hours, doms, months, dows, 10)
                    desc to runs
                }
            }
            outcome.fold(
                onSuccess = { (desc, runs) ->
                    _uiState.update {
                        it.copy(humanDescription = desc, nextRuns = runs, error = null)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(humanDescription = "", nextRuns = emptyList(), error = err.message ?: "Invalid Cron field")
                    }
                }
            )
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val s = _uiState.value
        if (s.nextRuns.isEmpty()) return null
        val json = JSONObject().apply {
            put("expression", s.expression)
            put("summary", s.humanDescription)
            put("nextRuns", JSONArray(s.nextRuns))
        }.toString(2)
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.CRON_PARSER.id)
    }

    private fun parseField(token: String, min: Int, max: Int): Set<Int> {
        val out = linkedSetOf<Int>()
        token.split(',').forEach { part ->
            val stepSplit = part.split('/')
            val rangePart = stepSplit[0]
            val step = if (stepSplit.size > 1) stepSplit[1].toInt().also { require(it > 0) } else 1
            val (start, end) = when {
                rangePart == "*" -> min to max
                '-' in rangePart -> {
                    val b = rangePart.split('-')
                    val s = b[0].toInt()
                    val e = b[1].toInt()
                    require(s in min..max && e in min..max && s <= e) { "Range out of bounds: $part" }
                    s to e
                }
                else -> {
                    val v = rangePart.toInt()
                    require(v in min..max) { "Value $v out of bounds [$min..$max]" }
                    v to v
                }
            }
            var cur = start
            while (cur <= end) {
                out.add(cur)
                cur += step
            }
        }
        return out
    }

    private fun computeNextRuns(
        mins: Set<Int>,
        hours: Set<Int>,
        doms: Set<Int>,
        months: Set<Int>,
        dows: Set<Int>,
        count: Int
    ): List<String> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, 1)
        }
        val fmt = SimpleDateFormat("EEE, yyyy-MM-dd HH:mm", Locale.US)
        val results = mutableListOf<String>()
        var iterations = 0
        while (results.size < count && iterations < 525_600) {
            iterations++
            val minute = cal.get(Calendar.MINUTE)
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val dom = cal.get(Calendar.DAY_OF_MONTH)
            val month = cal.get(Calendar.MONTH) + 1
            val dow = cal.get(Calendar.DAY_OF_WEEK) - 1

            if (minute in mins && hour in hours && dom in doms && month in months && dow in dows) {
                results.add(fmt.format(Date(cal.timeInMillis)))
            }
            cal.add(Calendar.MINUTE, 1)
        }
        return results
    }

    private fun buildDescription(p: List<String>): String {
        val minPart = if (p[0] == "*") "Every minute" else if (p[0].startsWith("*/")) "Every ${p[0].drop(2)} minutes" else "At minute ${p[0]}"
        val hrPart = if (p[1] == "*") "of every hour" else "at hour ${p[1]}"
        val domPart = if (p[2] == "*") "" else ", day ${p[2]} of month"
        val dowPart = if (p[4] == "*") "" else ", on weekday(s) ${p[4]}"
        return "$minPart $hrPart$domPart$dowPart"
    }
}
