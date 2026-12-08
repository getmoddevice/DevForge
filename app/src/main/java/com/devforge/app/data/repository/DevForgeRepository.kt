package com.devforge.app.data.repository

import android.content.Context
import com.devforge.app.core.macro.MacroStep
import com.devforge.app.core.macro.MacroWorkflow
import com.devforge.app.core.pipe.DevToolId
import com.devforge.app.core.security.KeystoreCryptoManager
import com.devforge.app.data.local.DevForgeDao
import com.devforge.app.data.local.HttpRequestEntity
import com.devforge.app.data.local.MacroWorkflowEntity
import com.devforge.app.data.local.PinnedToolEntity
import com.devforge.app.data.local.SavedSnippetEntity
import com.devforge.app.data.local.TotpAccountEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

data class TotpAccountDecrypted(
    val id: Long,
    val issuer: String,
    val accountName: String,
    val secretBase32: String,
    val digits: Int,
    val periodSeconds: Int
)

enum class QuickTileActionMode(val label: String) {
    WEB_BRIDGE("Toggle Web-Bridge :9090"),
    FAVORITE_MACRO("Run Favorite Macro")
}

@Singleton
class DevForgeRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: DevForgeDao,
    private val cryptoManager: KeystoreCryptoManager,
    private val json: Json
) {
    private val securePrefs by lazy {
        context.getSharedPreferences("devforge_vault_prefs", Context.MODE_PRIVATE)
    }

    val pinnedToolIds: Flow<List<String>> = dao.observePinnedToolIds()
    val savedHttpRequests: Flow<List<HttpRequestEntity>> = dao.observeHttpRequests()

    val savedSnippets: Flow<List<SavedSnippetEntity>> = dao.observeSavedSnippets().map { list ->
        list.map { entity ->
            if (entity.isEncrypted) {
                val decrypted = runCatching { cryptoManager.decrypt(entity.content) }
                    .getOrDefault("[Encrypted payload unavailable]")
                entity.copy(content = decrypted)
            } else {
                entity
            }
        }
    }

    suspend fun getPublicSnippetsOnce(): List<SavedSnippetEntity> {
        return dao.observeSavedSnippets().first().filter { !it.isEncrypted }
    }

    val totpAccounts: Flow<List<TotpAccountDecrypted>> = dao.observeTotpAccounts().map { list ->
        list.mapNotNull { entity ->
            val decrypted = runCatching { cryptoManager.decrypt(entity.encryptedSecretBase32) }.getOrNull()
            if (decrypted != null) {
                TotpAccountDecrypted(
                    id = entity.id,
                    issuer = entity.issuer,
                    accountName = entity.accountName,
                    secretBase32 = decrypted,
                    digits = entity.digits,
                    periodSeconds = entity.periodSeconds
                )
            } else null
        }
    }

    val savedMacros: Flow<List<MacroWorkflow>> = dao.observeMacros().map { entities ->
        entities.map { it.toWorkflow() }
    }

    suspend fun getMacrosOnce(): List<MacroWorkflow> = dao.getMacrosOnce().map { it.toWorkflow() }

    suspend fun getFavoriteMacroOnce(): MacroWorkflow? {
        return dao.getFavoriteMacroOnce()?.toWorkflow() ?: dao.getMacrosOnce().firstOrNull()?.toWorkflow()
    }

    suspend fun ensureDefaultPins() {
        if (dao.pinnedCount() == 0) {
            dao.pinTool(PinnedToolEntity(DevToolId.REST_WS_CLIENT.id, 1L))
            dao.pinTool(PinnedToolEntity(DevToolId.JSON_YAML_FORMATTER.id, 2L))
            dao.pinTool(PinnedToolEntity(DevToolId.JWT_DEBUGGER.id, 3L))
            dao.pinTool(PinnedToolEntity(DevToolId.TOTP_AUTHENTICATOR.id, 4L))
        }
    }

    suspend fun ensureDefaultMacros() {
        if (dao.macroCount() == 0) {
            saveMacro(
                name = "JSON Pretty -> Base64",
                description = "Format JSON payload then encode to Base64",
                steps = listOf(
                    MacroStep(DevToolId.JSON_YAML_FORMATTER.id, "pretty"),
                    MacroStep(DevToolId.UNIVERSAL_ENCODER.id, "base64_encode")
                ),
                isFavorite = true
            )
            saveMacro(
                name = "Sanitize & SHA-256 Digest",
                description = "Scan text for secret leaks then hash output",
                steps = listOf(
                    MacroStep(DevToolId.SECRET_LEAK_SCANNER.id, "scan"),
                    MacroStep(DevToolId.CRYPTO_HASH_LAB.id, "sha256")
                ),
                isFavorite = false
            )
        }
    }

    suspend fun saveMacro(
        name: String,
        description: String,
        steps: List<MacroStep>,
        isFavorite: Boolean = false
    ): Long {
        val id = dao.insertMacro(
            MacroWorkflowEntity(
                name = name.trim().ifBlank { "Custom Macro" },
                description = description.trim().ifBlank { "${steps.size}-step tool chain" },
                stepsJson = json.encodeToString(steps),
                isFavorite = isFavorite
            )
        )
        if (isFavorite) {
            dao.setFavoriteMacro(id)
        }
        return id
    }

    suspend fun setFavoriteMacro(id: Long) = dao.setFavoriteMacro(id)

    suspend fun markMacroRun(id: Long) = dao.updateMacroLastRun(id, System.currentTimeMillis())

    suspend fun deleteMacro(id: Long) = dao.deleteMacro(id)

    private fun MacroWorkflowEntity.toWorkflow(): MacroWorkflow {
        val parsedSteps = runCatching {
            json.decodeFromString<List<MacroStep>>(stepsJson)
        }.getOrDefault(emptyList())
        return MacroWorkflow(
            id = id,
            name = name,
            description = description,
            steps = parsedSteps,
            isFavorite = isFavorite,
            lastRunAt = lastRunAt
        )
    }

    suspend fun togglePin(toolId: String, currentlyPinned: Boolean) {
        if (currentlyPinned) {
            dao.unpinTool(toolId)
        } else {
            dao.pinTool(PinnedToolEntity(toolId = toolId))
        }
    }

    suspend fun saveHttpRequest(
        name: String,
        method: String,
        url: String,
        headersJson: String,
        body: String
    ): Long {
        return dao.saveHttpRequest(
            HttpRequestEntity(
                name = name.ifBlank { "$method $url" },
                method = method,
                url = url,
                headersJson = headersJson,
                body = body
            )
        )
    }

    suspend fun deleteHttpRequest(id: Long) = dao.deleteHttpRequest(id)

    suspend fun saveSnippet(
        toolId: String,
        title: String,
        content: String,
        mimeType: String,
        encrypt: Boolean = false
    ): Long {
        val storedContent = if (encrypt) cryptoManager.encrypt(content) else content
        return dao.saveSnippet(
            SavedSnippetEntity(
                toolId = toolId,
                title = title,
                content = storedContent,
                mimeType = mimeType,
                isEncrypted = encrypt
            )
        )
    }

    suspend fun deleteSnippet(id: Long) = dao.deleteSnippet(id)

    suspend fun addTotpAccount(
        issuer: String,
        accountName: String,
        secretBase32: String,
        digits: Int = 6,
        periodSeconds: Int = 30
    ): Long {
        val encrypted = cryptoManager.encrypt(secretBase32)
        return dao.insertTotpAccount(
            TotpAccountEntity(
                issuer = issuer.ifBlank { "DevForge" },
                accountName = accountName.ifBlank { "developer@device.local" },
                encryptedSecretBase32 = encrypted,
                digits = digits,
                periodSeconds = periodSeconds
            )
        )
    }

    suspend fun deleteTotpAccount(id: Long) = dao.deleteTotpAccount(id)

    fun saveEncryptedGithubPat(pat: String) {
        val trimmed = pat.trim()
        if (trimmed.isEmpty()) {
            securePrefs.edit().remove(KEY_GITHUB_PAT).apply()
        } else {
            val enc = cryptoManager.encrypt(trimmed)
            securePrefs.edit().putString(KEY_GITHUB_PAT, enc).apply()
        }
    }

    fun getDecryptedGithubPat(): String {
        val enc = securePrefs.getString(KEY_GITHUB_PAT, null) ?: return ""
        return runCatching { cryptoManager.decrypt(enc) }.getOrDefault("")
    }

    fun setTileActionMode(mode: QuickTileActionMode) {
        securePrefs.edit().putString(KEY_TILE_ACTION_MODE, mode.name).apply()
    }

    fun getTileActionMode(): QuickTileActionMode {
        val name = securePrefs.getString(KEY_TILE_ACTION_MODE, QuickTileActionMode.WEB_BRIDGE.name)
        return QuickTileActionMode.entries.firstOrNull { it.name == name } ?: QuickTileActionMode.WEB_BRIDGE
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        securePrefs.edit().putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled).apply()
    }

    fun isBiometricLockEnabled(): Boolean {
        return securePrefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, true)
    }

    fun saveLocalModelPath(path: String, displayName: String) {
        securePrefs.edit()
            .putString(KEY_AI_MODEL_PATH, path)
            .putString(KEY_AI_MODEL_NAME, displayName)
            .apply()
    }

    fun getLocalModelPath(): Pair<String, String>? {
        val path = securePrefs.getString(KEY_AI_MODEL_PATH, null) ?: return null
        val name = securePrefs.getString(KEY_AI_MODEL_NAME, "model.task") ?: "model.task"
        return path to name
    }

    fun clearLocalModelPath() {
        securePrefs.edit()
            .remove(KEY_AI_MODEL_PATH)
            .remove(KEY_AI_MODEL_NAME)
            .apply()
    }

    companion object {
        private const val KEY_GITHUB_PAT = "enc_github_pat"
        private const val KEY_TILE_ACTION_MODE = "qs_tile_action_mode"
        private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_vault_enabled"
        private const val KEY_AI_MODEL_PATH = "local_ai_model_path"
        private const val KEY_AI_MODEL_NAME = "local_ai_model_name"
    }
}
