package com.devforge.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pinned_tools")
data class PinnedToolEntity(
    @PrimaryKey val toolId: String,
    val pinnedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_snippets")
data class SavedSnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolId: String,
    val title: String,
    val content: String,
    val mimeType: String,
    val isEncrypted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "http_requests")
data class HttpRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val method: String,
    val url: String,
    val headersJson: String,
    val body: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "totp_accounts")
data class TotpAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val issuer: String,
    val accountName: String,
    val encryptedSecretBase32: String,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "macro_workflows")
data class MacroWorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val stepsJson: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastRunAt: Long = 0L
)
