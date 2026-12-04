package com.devforge.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DevForgeDao {
    @Query("SELECT toolId FROM pinned_tools ORDER BY pinnedAt ASC")
    fun observePinnedToolIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pinTool(entity: PinnedToolEntity)

    @Query("DELETE FROM pinned_tools WHERE toolId = :toolId")
    suspend fun unpinTool(toolId: String)

    @Query("SELECT COUNT(*) FROM pinned_tools")
    suspend fun pinnedCount(): Int

    @Query("SELECT * FROM http_requests ORDER BY updatedAt DESC")
    fun observeHttpRequests(): Flow<List<HttpRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveHttpRequest(entity: HttpRequestEntity): Long

    @Query("DELETE FROM http_requests WHERE id = :id")
    suspend fun deleteHttpRequest(id: Long)

    @Query("SELECT * FROM saved_snippets ORDER BY createdAt DESC LIMIT 50")
    fun observeSavedSnippets(): Flow<List<SavedSnippetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnippet(entity: SavedSnippetEntity): Long

    @Query("DELETE FROM saved_snippets WHERE id = :id")
    suspend fun deleteSnippet(id: Long)

    @Query("SELECT * FROM totp_accounts ORDER BY createdAt ASC")
    fun observeTotpAccounts(): Flow<List<TotpAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTotpAccount(entity: TotpAccountEntity): Long

    @Query("DELETE FROM totp_accounts WHERE id = :id")
    suspend fun deleteTotpAccount(id: Long)

    @Query("SELECT * FROM macro_workflows ORDER BY isFavorite DESC, createdAt DESC")
    fun observeMacros(): Flow<List<MacroWorkflowEntity>>

    @Query("SELECT * FROM macro_workflows ORDER BY isFavorite DESC, createdAt DESC")
    suspend fun getMacrosOnce(): List<MacroWorkflowEntity>

    @Query("SELECT * FROM macro_workflows WHERE isFavorite = 1 LIMIT 1")
    suspend fun getFavoriteMacroOnce(): MacroWorkflowEntity?

    @Query("SELECT COUNT(*) FROM macro_workflows")
    suspend fun macroCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMacro(entity: MacroWorkflowEntity): Long

    @Query("UPDATE macro_workflows SET isFavorite = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setFavoriteMacro(id: Long)

    @Query("UPDATE macro_workflows SET lastRunAt = :timestamp WHERE id = :id")
    suspend fun updateMacroLastRun(id: Long, timestamp: Long)

    @Query("DELETE FROM macro_workflows WHERE id = :id")
    suspend fun deleteMacro(id: Long)
}
