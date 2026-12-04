package com.devforge.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PinnedToolEntity::class,
        SavedSnippetEntity::class,
        HttpRequestEntity::class,
        TotpAccountEntity::class,
        MacroWorkflowEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class DevForgeDatabase : RoomDatabase() {
    abstract fun devForgeDao(): DevForgeDao
}
