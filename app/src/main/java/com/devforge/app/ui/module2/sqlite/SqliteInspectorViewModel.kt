package com.devforge.app.ui.module2.sqlite

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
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
import javax.inject.Inject

data class SqliteColumnInfo(
    val name: String,
    val type: String,
    val isPrimaryKey: Boolean
)

data class SqliteUiState(
    val dbName: String = "",
    val tables: List<String> = emptyList(),
    val selectedTable: String? = null,
    val schema: List<SqliteColumnInfo> = emptyList(),
    val sqlQuery: String = "SELECT name, type FROM sqlite_master WHERE type IN ('table','view');",
    val columns: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val resultJson: String = "",
    val error: String? = null,
    val activePipe: PipePayload? = null
)

@HiltViewModel
class SqliteInspectorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val toolPipeEngine: ToolPipeEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(SqliteUiState())
    val uiState: StateFlow<SqliteUiState> = _uiState.asStateFlow()

    private var activeTempFile: File? = null

    init {
        val staged = toolPipeEngine.consumeStagedPayload(DevToolId.SQLITE_INSPECTOR)
        if (staged != null && staged.data.trim().uppercase().startsWith("SELECT")) {
            _uiState.update { it.copy(sqlQuery = staged.data.trim()) }
        }
        viewModelScope.launch {
            toolPipeEngine.activePayload.collect { active ->
                _uiState.update { it.copy(activePipe = active) }
            }
        }
    }

    fun applyPipePayload(payload: PipePayload) {
        val candidate = payload.data.trim()
        if (candidate.uppercase().startsWith("SELECT") || candidate.uppercase().startsWith("PRAGMA")) {
            _uiState.update { it.copy(sqlQuery = candidate, error = null) }
        }
    }

    fun setSqlQuery(q: String) = _uiState.update { it.copy(sqlQuery = q, error = null) }

    fun openDocumentUri(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val tempFile = File(context.cacheDir, "inspect_target.db")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to read selected file")
                    activeTempFile = tempFile
                    val label = uri.lastPathSegment?.substringAfterLast('/') ?: "external.db"
                    loadDatabaseMetadata(tempFile, label)
                }
            }
            res.onFailure { err ->
                _uiState.update { it.copy(error = err.message ?: "Failed to open SQLite file") }
            }
        }
    }

    fun openInternalAppDb() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val source = context.getDatabasePath("devforge_local.db")
                    if (!source.exists()) error("Local database has not been initialized yet")
                    val tempFile = File(context.cacheDir, "inspect_devforge.db")
                    source.copyTo(tempFile, overwrite = true)
                    activeTempFile = tempFile
                    loadDatabaseMetadata(tempFile, "devforge_local.db")
                }
            }
            res.onFailure { err ->
                _uiState.update { it.copy(error = err.message ?: "Unable to inspect local DB") }
            }
        }
    }

    private fun loadDatabaseMetadata(dbFile: File, displayName: String) {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        db.use { sqlite ->
            val tables = mutableListOf<String>()
            sqlite.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name ASC",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    tables.add(cursor.getString(0))
                }
            }
            val firstTable = tables.firstOrNull()
            val query = if (firstTable != null) {
                val safeId = quoteIdentifier(firstTable)
                "SELECT * FROM $safeId LIMIT 50"
            } else {
                "SELECT name, type FROM sqlite_master"
            }
            _uiState.update {
                it.copy(
                    dbName = displayName,
                    tables = tables,
                    selectedTable = firstTable,
                    sqlQuery = query,
                    error = null
                )
            }
            if (firstTable != null) {
                inspectTableInternal(sqlite, firstTable)
            }
        }
    }

    fun selectTable(tableName: String) {
        val file = activeTempFile ?: return
        val safeId = quoteIdentifier(tableName)
        val query = "SELECT * FROM $safeId LIMIT 50"
        _uiState.update { it.copy(selectedTable = tableName, sqlQuery = query, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { sqlite ->
                    inspectTableInternal(sqlite, tableName)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(error = err.message ?: "Failed to read table") }
            }
        }
    }

    private fun inspectTableInternal(sqlite: SQLiteDatabase, tableName: String) {
        val safeId = quoteIdentifier(tableName)
        val cols = mutableListOf<SqliteColumnInfo>()
        sqlite.rawQuery("PRAGMA table_info($safeId)", null).use { c ->
            while (c.moveToNext()) {
                cols.add(
                    SqliteColumnInfo(
                        name = c.getString(1),
                        type = c.getString(2).ifBlank { "ANY" },
                        isPrimaryKey = c.getInt(5) > 0
                    )
                )
            }
        }
        _uiState.update { it.copy(schema = cols) }
        executeReadOnlyQueryInternal(sqlite, "SELECT * FROM $safeId LIMIT 50")
    }

    fun executeReadOnlyQuery() {
        val file = activeTempFile
        if (file == null || !file.exists()) {
            _uiState.update { it.copy(error = "Open a .db/.sqlite file first") }
            return
        }
        val query = _uiState.value.sqlQuery.trim()
        val validationError = validateReadOnlyQuery(query)
        if (validationError != null) {
            _uiState.update { it.copy(error = validationError) }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { sqlite ->
                    executeReadOnlyQueryInternal(sqlite, query)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(error = err.message ?: "SQL execution failed") }
            }
        }
    }

    private fun executeReadOnlyQueryInternal(sqlite: SQLiteDatabase, query: String) {
        sqlite.rawQuery(query, null).use { cursor ->
            val colNames = cursor.columnNames.toList()
            val rowList = mutableListOf<List<String>>()
            val jsonArr = JSONArray()
            while (cursor.moveToNext() && rowList.size < 200) {
                val rowValues = mutableListOf<String>()
                val rowJson = JSONObject()
                for (i in colNames.indices) {
                    val v = when (cursor.getType(i)) {
                        android.database.Cursor.FIELD_TYPE_NULL -> "NULL"
                        android.database.Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i).toString()
                        android.database.Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i).toString()
                        android.database.Cursor.FIELD_TYPE_BLOB -> "<BLOB ${cursor.getBlob(i).size}B>"
                        else -> cursor.getString(i) ?: ""
                    }
                    rowValues.add(v)
                    rowJson.put(colNames[i], v)
                }
                rowList.add(rowValues)
                jsonArr.put(rowJson)
            }
            val jsonText = jsonArr.toString(2)
            _uiState.update {
                it.copy(
                    columns = colNames,
                    rows = rowList,
                    resultJson = jsonText,
                    error = null
                )
            }
            toolPipeEngine.stageOutput(PipePayload(jsonText, PipePayload.MIME_JSON, DevToolId.SQLITE_INSPECTOR.id))
        }
    }

    fun buildOutputPayload(): PipePayload? {
        val json = _uiState.value.resultJson
        return if (json.isBlank()) null else PipePayload(json, PipePayload.MIME_JSON, DevToolId.SQLITE_INSPECTOR.id)
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            File(context.cacheDir, "inspect_target.db").delete()
            File(context.cacheDir, "inspect_devforge.db").delete()
        }
    }

    private fun quoteIdentifier(name: String): String {
        return "\"${name.replace("\"", "\"\"")}\""
    }

    private fun validateReadOnlyQuery(query: String): String? {
        if (query.isBlank()) return "SQL query cannot be empty"
        val cleaned = query.trim().removeSuffix(";").trim()
        if (';' in cleaned) return "Multiple SQL statements are prohibited"
        val upper = cleaned.uppercase()
        if (!upper.startsWith("SELECT ") && !upper.startsWith("PRAGMA ")) {
            return "Only read-only SELECT or PRAGMA queries are permitted"
        }
        val forbidden = listOf("INSERT ", "UPDATE ", "DELETE ", "DROP ", "ALTER ", "ATTACH ", "DETACH ", "REPLACE ", "CREATE ")
        if (forbidden.any { it in upper }) {
            return "Mutating SQL keywords are blocked in read-only mode"
        }
        return null
    }
}
