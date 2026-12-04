package com.devforge.app.ui.module4.hardware

import android.app.ActivityManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.core.security.KeystoreCryptoManager
import com.devforge.app.core.security.KeystoreSecurityLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import javax.inject.Inject

data class HardwareUiState(
    val model: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val abis: String = Build.SUPPORTED_ABIS.joinToString(", "),
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val usedRamPercent: Int = 0,
    val freeStorageGb: Double = 0.0,
    val totalStorageGb: Double = 0.0,
    val keystoreLevel: KeystoreSecurityLevel = KeystoreSecurityLevel.SOFTWARE,
    val accel: Triple<Float, Float, Float>? = null,
    val gyro: Triple<Float, Float, Float>? = null,
    val magnet: Triple<Float, Float, Float>? = null
)

@HiltViewModel
class HardwareProfilerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel(), SensorEventListener {

    private val _uiState = MutableStateFlow(HardwareUiState())
    val uiState: StateFlow<HardwareUiState> = _uiState.asStateFlow()

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    init {
        _uiState.update { it.copy(keystoreLevel = keystoreCryptoManager.detectSecurityLevel()) }
        viewModelScope.launch {
            while (isActive) {
                refreshTelemetry()
                delay(1000L)
            }
        }
    }

    fun startSensors() {
        listOf(
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD
        ).forEach { type ->
            sensorManager.getDefaultSensor(type)?.let { sensor ->
                sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    fun stopSensors() {
        sensorManager.unregisterListener(this)
    }

    private fun refreshTelemetry() {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedPct = if (totalMb > 0) (((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100).toInt() else 0

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalGb = (stat.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
        val freeGb = (stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0))

        _uiState.update {
            it.copy(
                totalRamMb = totalMb,
                availableRamMb = availMb,
                usedRamPercent = usedPct,
                totalStorageGb = totalGb,
                freeStorageGb = freeGb
            )
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val t = Triple(event.values[0], event.values[1], event.values[2])
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> _uiState.update { it.copy(accel = t) }
            Sensor.TYPE_GYROSCOPE -> _uiState.update { it.copy(gyro = t) }
            Sensor.TYPE_MAGNETIC_FIELD -> _uiState.update { it.copy(magnet = t) }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun buildOutputPayload(): PipePayload {
        val s = _uiState.value
        val json = JSONObject().apply {
            put("model", s.model)
            put("os", s.androidVersion)
            put("abis", s.abis)
            put("cpuCores", s.cpuCores)
            put("ramTotalMb", s.totalRamMb)
            put("ramAvailableMb", s.availableRamMb)
            put("keystoreLevel", s.keystoreLevel.name)
            s.accel?.let { put("accelerometer", "${it.first}, ${it.second}, ${it.third}") }
        }.toString(2)
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.HARDWARE_PROFILER.id)
    }

    override fun onCleared() {
        super.onCleared()
        stopSensors()
    }
}
