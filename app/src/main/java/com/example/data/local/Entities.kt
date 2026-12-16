package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_aliases")
data class CommandAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val phrase: String,
    val normalizedPhrase: String,
    val actionType: String,
    val actionTarget: String = "",
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val recognizedText: String,
    val extractedCommandJson: String,
    val actionType: String,
    val executionResult: String,
    val success: Boolean,
    val recognitionTimeMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)
