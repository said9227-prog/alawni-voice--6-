package com.example.command

import com.example.data.local.CommandAliasEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class CommandParser(
    private val appResolver: AppResolver
) {
    private val json = Json { encodeDefaults = false }

    fun parse(
        rawText: String,
        aliases: List<CommandAliasEntity>,
        asrConfidence: Float = 0.90f
    ): ParsedCommand? {
        val normalized = TextNormalizer.normalize(rawText)
        if (normalized.isBlank()) return null

        // 1. Exact alias match
        val exactAlias = aliases.firstOrNull { it.normalizedPhrase == normalized }
        if (exactAlias != null) {
            val action = ActionType.fromStringOrNull(exactAlias.actionType) ?: return null
            return buildValidatedCommand(
                action = action,
                target = exactAlias.actionTarget,
                rawText = rawText,
                normalizedText = normalized,
                confidence = asrConfidence,
                matchedAlias = exactAlias.phrase
            )
        }

        // 2. Dynamic pattern matching for parameterized commands
        val openPrefixes = listOf("open ", "launch ", "start ", "show ")
        for (prefix in openPrefixes) {
            if (normalized.startsWith(prefix)) {
                val target = normalized.removePrefix(prefix).trim()
                if (target.isNotBlank()) {
                    // Check if a built-in alias matches e.g. "open notifications"
                    val aliasFallback = aliases.firstOrNull { it.normalizedPhrase == normalized }
                    if (aliasFallback != null) {
                        val action = ActionType.fromStringOrNull(aliasFallback.actionType)
                        if (action != null) {
                            return buildValidatedCommand(action, aliasFallback.actionTarget, rawText, normalized, asrConfidence, aliasFallback.phrase)
                        }
                    }
                    return buildValidatedCommand(
                        action = ActionType.OPEN_APP,
                        target = target,
                        rawText = rawText,
                        normalizedText = normalized,
                        confidence = asrConfidence * 0.95f,
                        matchedAlias = "${prefix.trim()} <app>"
                    )
                }
            }
        }

        val closePrefixes = listOf("close ", "exit ", "quit ", "leave ")
        for (prefix in closePrefixes) {
            if (normalized.startsWith(prefix)) {
                val target = normalized.removePrefix(prefix).trim()
                if (target in listOf("app", "current app", "this app", "application", "this application")) {
                    return buildValidatedCommand(
                        action = ActionType.CLOSE_CURRENT_APP,
                        target = "",
                        rawText = rawText,
                        normalizedText = normalized,
                        confidence = asrConfidence,
                        matchedAlias = "${prefix.trim()} current app"
                    )
                }
                if (target.isNotBlank()) {
                    return buildValidatedCommand(
                        action = ActionType.CLOSE_APP,
                        target = target,
                        rawText = rawText,
                        normalizedText = normalized,
                        confidence = asrConfidence * 0.95f,
                        matchedAlias = "${prefix.trim()} <app>"
                    )
                }
            }
        }

        val clickPrefixes = listOf("click ", "tap ", "press ")
        for (prefix in clickPrefixes) {
            if (normalized.startsWith(prefix)) {
                val label = normalized.removePrefix(prefix).trim()
                if (label.isNotBlank()) {
                    return buildValidatedCommand(
                        action = ActionType.ACCESSIBILITY_CLICK,
                        target = label,
                        rawText = rawText,
                        normalizedText = normalized,
                        confidence = asrConfidence * 0.90f,
                        matchedAlias = "${prefix.trim()} <control>"
                    )
                }
            }
        }

        val typePrefixes = listOf("type ", "write ", "enter ")
        for (prefix in typePrefixes) {
            if (normalized.startsWith(prefix)) {
                val content = rawText.trim().substringAfter(' ', "").trim()
                if (content.isNotBlank()) {
                    return buildValidatedCommand(
                        action = ActionType.ACCESSIBILITY_TYPE,
                        target = content,
                        rawText = rawText,
                        normalizedText = normalized,
                        confidence = asrConfidence * 0.90f,
                        matchedAlias = "${prefix.trim()} <text>"
                    )
                }
            }
        }

        // 3. Conservative token similarity match against known aliases (minimum 0.80 score)
        var bestAlias: CommandAliasEntity? = null
        var bestScore = 0.0
        val inputTokens = normalized.split(" ").filter { it.isNotBlank() }.toSet()
        if (inputTokens.isNotEmpty()) {
            for (alias in aliases) {
                val aliasTokens = alias.normalizedPhrase.split(" ").filter { it.isNotBlank() }.toSet()
                if (aliasTokens.isEmpty()) continue
                val intersection = inputTokens.intersect(aliasTokens).size.toDouble()
                val union = inputTokens.union(aliasTokens).size.toDouble()
                val jaccard = intersection / union
                if (jaccard > bestScore) {
                    bestScore = jaccard
                    bestAlias = alias
                }
            }
        }

        if (bestAlias != null && bestScore >= 0.80) {
            val action = ActionType.fromStringOrNull(bestAlias.actionType) ?: return null
            return buildValidatedCommand(
                action = action,
                target = bestAlias.actionTarget,
                rawText = rawText,
                normalizedText = normalized,
                confidence = (asrConfidence * bestScore.toFloat()).coerceIn(0f, 1f),
                matchedAlias = bestAlias.phrase
            )
        }

        return null
    }

    private fun buildValidatedCommand(
        action: ActionType,
        target: String,
        rawText: String,
        normalizedText: String,
        confidence: Float,
        matchedAlias: String
    ): ParsedCommand? {
        if (action.name !in ActionType.WHITELIST) return null
        if (action.requiresTarget && target.isBlank()) return null

        val resolvedApp = if (action == ActionType.OPEN_APP || action == ActionType.CLOSE_APP) {
            appResolver.findBestMatch(target)
        } else null

        val dto = when (action) {
            ActionType.OPEN_APP -> InternalCommandDto(
                action = action.name,
                target = target,
                `package` = resolvedApp?.packageName
            )
            ActionType.CLOSE_APP -> InternalCommandDto(
                action = action.name,
                target = target,
                `package` = resolvedApp?.packageName
            )
            ActionType.FLASHLIGHT_ON -> InternalCommandDto(action = "FLASHLIGHT", state = "ON")
            ActionType.FLASHLIGHT_OFF -> InternalCommandDto(action = "FLASHLIGHT", state = "OFF")
            else -> InternalCommandDto(
                action = action.name,
                target = target.takeIf { it.isNotBlank() }
            )
        }

        return ParsedCommand(
            action = action,
            target = target,
            packageName = resolvedApp?.packageName,
            rawText = rawText,
            normalizedText = normalizedText,
            confidence = confidence,
            matchedAlias = matchedAlias,
            jsonPayload = json.encodeToString(dto)
        )
    }
}
