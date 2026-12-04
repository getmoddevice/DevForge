package com.devforge.app.ui.module4.apk

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

data class AppSummaryItem(
    val appName: String,
    val packageName: String,
    val isSystem: Boolean
)

data class ApkManifestDetails(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val exportedActivities: List<String>,
    val signingSha256: String,
    val reportJson: String
)

data class ApkAnalyzerUiState(
    val searchQuery: String = "",
    val includeSystemApps: Boolean = false,
    val installedApps: List<AppSummaryItem> = emptyList(),
    val selectedDetails: ApkManifestDetails? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ApkAnalyzerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ApkAnalyzerUiState())
    val uiState: StateFlow<ApkAnalyzerUiState> = _uiState.asStateFlow()

    private var allAppsCache: List<AppSummaryItem> = emptyList()

    init {
        loadInstalledApps()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        applyFilter()
    }

    fun setIncludeSystemApps(include: Boolean) {
        _uiState.update { it.copy(includeSystemApps = include) }
        applyFilter()
    }

    fun loadInstalledApps() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .map { appInfo ->
                        AppSummaryItem(
                            appName = appInfo.loadLabel(pm).toString(),
                            packageName = appInfo.packageName,
                            isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        )
                    }
                    .sortedBy { it.appName.lowercase() }
            }
            allAppsCache = apps
            _uiState.update { it.copy(isLoading = false) }
            applyFilter()
        }
    }

    private fun applyFilter() {
        val s = _uiState.value
        val q = s.searchQuery.trim().lowercase()
        val filtered = allAppsCache.filter { item ->
            (s.includeSystemApps || !item.isSystem) &&
                (q.isEmpty() || item.appName.lowercase().contains(q) || item.packageName.lowercase().contains(q))
        }
        _uiState.update { it.copy(installedApps = filtered) }
    }

    fun inspectInstalledPackage(packageName: String) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val details = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = context.packageManager
                    val flags = buildFlags()
                    val pkgInfo = pm.getPackageInfo(packageName, flags)
                    extractDetails(pm, pkgInfo, pkgInfo.applicationInfo?.loadLabel(pm)?.toString() ?: packageName)
                }
            }
            details.fold(
                onSuccess = { d ->
                    _uiState.update { it.copy(isLoading = false, selectedDetails = d) }
                    toolPipeEngine.stageOutput(PipePayload(d.reportJson, PipePayload.MIME_JSON, DevToolId.APK_MANIFEST_ANALYZER.id))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, error = err.message ?: "Failed to inspect package") }
                }
            )
        }
    }

    fun inspectApkUri(uri: Uri) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val details = withContext(Dispatchers.IO) {
                runCatching {
                    val tempApk = File(context.cacheDir, "inspect_archive.apk")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempApk.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Could not read APK stream")
                    val pm = context.packageManager
                    val pkgInfo = pm.getPackageArchiveInfo(tempApk.absolutePath, buildFlags())
                        ?: error("Invalid APK archive")
                    pkgInfo.applicationInfo?.sourceDir = tempApk.absolutePath
                    pkgInfo.applicationInfo?.publicSourceDir = tempApk.absolutePath
                    val label = pkgInfo.applicationInfo?.loadLabel(pm)?.toString() ?: pkgInfo.packageName
                    extractDetails(pm, pkgInfo, label)
                }
            }
            details.fold(
                onSuccess = { d ->
                    _uiState.update { it.copy(isLoading = false, selectedDetails = d) }
                    toolPipeEngine.stageOutput(PipePayload(d.reportJson, PipePayload.MIME_JSON, DevToolId.APK_MANIFEST_ANALYZER.id))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, error = err.message ?: "APK parse failed") }
                }
            )
        }
    }

    fun clearSelection() = _uiState.update { it.copy(selectedDetails = null) }

    fun buildOutputPayload(): PipePayload? {
        val json = _uiState.value.selectedDetails?.reportJson ?: return null
        return PipePayload(json, PipePayload.MIME_JSON, DevToolId.APK_MANIFEST_ANALYZER.id)
    }

    private fun buildFlags(): Int {
        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or sigFlag
    }

    private fun extractDetails(pm: PackageManager, pkgInfo: PackageInfo, label: String): ApkManifestDetails {
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        val appInfo = pkgInfo.applicationInfo
        val minSdk = appInfo?.minSdkVersion ?: 0
        val targetSdk = appInfo?.targetSdkVersion ?: 0
        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        val exported = pkgInfo.activities?.filter { it.exported }?.map { it.name }.orEmpty()

        val sigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        val sha256 = sigBytes?.let { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(":") { "%02X".format(it) }
        } ?: "Unavailable"

        val report = JSONObject().apply {
            put("appName", label)
            put("packageName", pkgInfo.packageName)
            put("versionName", pkgInfo.versionName ?: "")
            put("versionCode", versionCode)
            put("minSdk", minSdk)
            put("targetSdk", targetSdk)
            put("signingSha256", sha256)
            put("permissions", JSONArray(perms))
            put("exportedActivities", JSONArray(exported))
        }.toString(2)

        return ApkManifestDetails(
            appName = label,
            packageName = pkgInfo.packageName,
            versionName = pkgInfo.versionName ?: "N/A",
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = perms,
            exportedActivities = exported,
            signingSha256 = sha256,
            reportJson = report
        )
    }
}
