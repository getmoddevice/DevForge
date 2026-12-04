package com.devforge.app.ui.module4.gist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.repository.DevForgeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

data class GistSummary(
    val id: String,
    val description: String,
    val htmlUrl: String,
    val fileName: String,
    val isPublic: Boolean
)

data class GistSyncUiState(
    val patInput: String = "",
    val hasSavedPat: Boolean = false,
    val fileName: String = "devforge_snippet.json",
    val description: String = "Synced from DevForge Android",
    val content: String = "{\n  \"source\": \"DevForge\",\n  \"synced\": true\n}",
    val isPublic: Boolean = false,
    val isBusy: Boolean = false,
    val lastCreatedUrl: String = "",
    val gists: List<GistSummary> = emptyList(),
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class GistSyncViewModel @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val repository: DevForgeRepository,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(GistSyncUiState())
    val uiState: StateFlow<GistSyncUiState> = _uiState.asStateFlow()

    init {
        val savedPat = repository.getDecryptedGithubPat()
        if (savedPat.isNotEmpty()) {
            _uiState.update { it.copy(patInput = savedPat, hasSavedPat = true) }
        }
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.GITHUB_GIST_SYNC)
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
        val ext = when (payload.mimeType) {
            PipePayload.MIME_JSON -> "json"
            PipePayload.MIME_MARKDOWN -> "md"
            PipePayload.MIME_CODE -> "kt"
            else -> "txt"
        }
        _uiState.update {
            it.copy(
                fileName = "devforge_pipe.$ext",
                content = payload.data,
                error = null
            )
        }
    }

    fun setPatInput(v: String) = _uiState.update { it.copy(patInput = v, error = null) }
    fun setFileName(v: String) = _uiState.update { it.copy(fileName = v) }
    fun setDescription(v: String) = _uiState.update { it.copy(description = v) }
    fun setContent(v: String) = _uiState.update { it.copy(content = v) }
    fun setIsPublic(pub: Boolean) = _uiState.update { it.copy(isPublic = pub) }

    fun savePat() {
        val pat = _uiState.value.patInput.trim()
        repository.saveEncryptedGithubPat(pat)
        _uiState.update { it.copy(hasSavedPat = pat.isNotEmpty(), error = null) }
    }

    fun wipePat() {
        repository.saveEncryptedGithubPat("")
        _uiState.update { it.copy(patInput = "", hasSavedPat = false) }
    }

    fun pushToGist() {
        val s = _uiState.value
        val pat = s.patInput.trim()
        if (pat.isEmpty()) {
            _uiState.update { it.copy(error = "Enter a GitHub Personal Access Token (gist scope)") }
            return
        }
        if (s.content.isBlank() || s.fileName.isBlank()) {
            _uiState.update { it.copy(error = "Filename and content cannot be empty") }
            return
        }

        _uiState.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("description", s.description.trim())
                        put("public", s.isPublic)
                        put("files", JSONObject().apply {
                            put(s.fileName.trim(), JSONObject().apply {
                                put("content", s.content)
                            })
                        })
                    }.toString()

                    val req = Request.Builder()
                        .url("https://api.github.com/gists")
                        .addHeader("Accept", "application/vnd.github+json")
                        .addHeader("Authorization", "Bearer $pat")
                        .addHeader("X-GitHub-Api-Version", "2022-11-28")
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()

                    okHttpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            error("GitHub API ${resp.code}: ${body.take(180)}")
                        }
                        JSONObject(body).getString("html_url")
                    }
                }
            }

            result.fold(
                onSuccess = { url ->
                    _uiState.update { it.copy(isBusy = false, lastCreatedUrl = url, error = null) }
                    toolPipeEngine.stageOutput(PipePayload(url, PipePayload.MIME_URL, DevToolId.GITHUB_GIST_SYNC.id))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, error = err.message ?: "Failed to create Gist") }
                }
            )
        }
    }

    fun fetchMyGists() {
        val pat = _uiState.value.patInput.trim()
        if (pat.isEmpty()) {
            _uiState.update { it.copy(error = "Enter your GitHub PAT first") }
            return
        }
        _uiState.update { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder()
                        .url("https://api.github.com/gists?per_page=15")
                        .addHeader("Accept", "application/vnd.github+json")
                        .addHeader("Authorization", "Bearer $pat")
                        .addHeader("X-GitHub-Api-Version", "2022-11-28")
                        .get()
                        .build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) error("GitHub API ${resp.code}")
                        val arr = JSONArray(body)
                        (0 until arr.length()).map { idx ->
                            val obj = arr.getJSONObject(idx)
                            val filesObj = obj.optJSONObject("files")
                            val firstFile = filesObj?.keys()?.asSequence()?.firstOrNull() ?: "snippet"
                            GistSummary(
                                id = obj.getString("id"),
                                description = obj.optString("description").ifBlank { "(No description)" },
                                htmlUrl = obj.getString("html_url"),
                                fileName = firstFile,
                                isPublic = obj.optBoolean("public", false)
                            )
                        }
                    }
                }
            }
            result.fold(
                onSuccess = { list -> _uiState.update { it.copy(isBusy = false, gists = list) } },
                onFailure = { err -> _uiState.update { it.copy(isBusy = false, error = err.message ?: "Fetch failed") } }
            )
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val url = _uiState.value.lastCreatedUrl
        return if (url.isBlank()) null else PipePayload(url, PipePayload.MIME_URL, DevToolId.GITHUB_GIST_SYNC.id)
    }
}
