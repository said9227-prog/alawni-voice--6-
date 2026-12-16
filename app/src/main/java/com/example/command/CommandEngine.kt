package com.example.command

import com.example.data.local.CommandAliasDao
import com.example.data.local.CommandHistoryDao
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.SettingsRepository
import kotlinx.coroutines.flow.first

class CommandEngine(
    private val aliasDao: CommandAliasDao,
    private val historyDao: CommandHistoryDao,
    private val settingsRepository: SettingsRepository,
    private val parser: CommandParser,
    private val executor: AndroidActionExecutor
) {
    suspend fun ensureSeededAliases() {
        if (aliasDao.count() == 0) {
            aliasDao.insertAll(DefaultAliases.createSeedList())
        }
    }

    suspend fun processTranscript(
        recognizedText: String,
        confidence: Float,
        recognitionTimeMs: Long
    ): CommandExecutionResult {
        ensureSeededAliases()
        val aliases = aliasDao.getAll()
        val parsed = parser.parse(recognizedText, aliases, confidence)

        val result = if (parsed == null) {
            CommandExecutionResult(
                success = false,
                message = if (recognizedText.isBlank()) {
                    "No speech detected."
                } else {
                    "Unknown command: \"$recognizedText\""
                },
                parsedCommand = null
            )
        } else {
            executor.execute(parsed)
        }

        val saveHistory = settingsRepository.settingsFlow.first().saveHistoryEnabled
        if (saveHistory) {
            historyDao.insert(
                CommandHistoryEntity(
                    recognizedText = recognizedText.ifBlank { "(empty)" },
                    extractedCommandJson = parsed?.jsonPayload ?: "{}",
                    actionType = parsed?.action?.name ?: "UNKNOWN",
                    executionResult = result.message,
                    success = result.success,
                    recognitionTimeMs = recognitionTimeMs
                )
            )
        }

        return result
    }
}
