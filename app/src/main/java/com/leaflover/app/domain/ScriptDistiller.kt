package com.leaflover.app.domain

import java.util.Locale

data class ScriptExtractionResult(
    val sampleText: String,
    val matchedLines: Int,
    val totalLines: Int,
    val filteredByCharacter: Boolean,
)

/**
 * Pre-processes film scripts, subtitles (.srt), book excerpts, or raw quote lists
 * before sending a compact, representative sample to Gemini for one-shot persona
 * style distillation. Also provides a clean offline fallback draft when no API key is set.
 */
object ScriptDistiller {
    private const val DEFAULT_MAX_CHARS = 12_000

    private val SRT_INDEX_REGEX = Regex("^\\d+$")
    private val SRT_TIME_REGEX = Regex("^\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}\\s*-->\\s*\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}.*$")
    private val STAGE_ONLY_REGEX = Regex("^\\s*[(\\[].*[)\\]]\\s*$")
    private val INLINE_STAGE_REGEX = Regex("\\([^)]{1,45}\\)")

    /**
     * Extracts dialogue lines from [rawText]. When [characterName] is provided,
     * supports both `CHAR: Dialogue` and screenplay block format (`CHAR\nDialogue...`),
     * and samples evenly across the whole script so opening, middle, and ending lines
     * are all represented within [maxChars].
     */
    fun extractSample(
        rawText: String,
        characterName: String? = null,
        maxChars: Int = DEFAULT_MAX_CHARS,
    ): ScriptExtractionResult {
        val cleanedLines = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .map { it.replace(Regex("<[^>]+>"), "").trim() }
            .filter { line ->
                !SRT_INDEX_REGEX.matches(line) && !SRT_TIME_REGEX.matches(line)
            }

        val nonEmptyLines = cleanedLines.filter { it.isNotEmpty() }
        val target = characterName?.trim()?.takeIf { it.isNotEmpty() }
        if (target == null) {
            val sampled = sampleEvenly(nonEmptyLines, maxChars)
            return ScriptExtractionResult(
                sampleText = sampled,
                matchedLines = nonEmptyLines.size,
                totalLines = nonEmptyLines.size,
                filteredByCharacter = false,
            )
        }

        val extracted = extractDialogueForCharacter(cleanedLines, target)
        val effectiveLines = if (extracted.isNotEmpty()) {
            extracted
        } else {
            // Fallback: lines mentioning the character name or general text if script has no cues.
            val mentions = nonEmptyLines.filter { it.contains(target, ignoreCase = true) }
            mentions.ifEmpty { nonEmptyLines }
        }
        val sampled = sampleEvenly(effectiveLines, maxChars)
        return ScriptExtractionResult(
            sampleText = sampled,
            matchedLines = extracted.size,
            totalLines = nonEmptyLines.size,
            filteredByCharacter = extracted.isNotEmpty(),
        )
    }

    private fun extractDialogueForCharacter(lines: List<String>, characterName: String): List<String> {
        val targetLower = characterName.lowercase(Locale.GERMAN)
        val colonRegex = Regex(
            "^${Regex.escape(characterName)}(?:\\s*\\([^)]*\\))?\\s*:\\s*(.+)$",
            RegexOption.IGNORE_CASE,
        )
        val cueHeaderRegex = Regex(
            "^${Regex.escape(characterName)}(?:\\s*\\([^)]*\\))?\\s*:?$",
            RegexOption.IGNORE_CASE,
        )

        val result = mutableListOf<String>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val colonMatch = colonRegex.matchEntire(line)
            if (colonMatch != null) {
                val utterance = cleanUtterance(colonMatch.groupValues[1])
                if (utterance.isNotEmpty()) result += utterance
                i++
                continue
            }

            if (cueHeaderRegex.matches(line)) {
                val block = mutableListOf<String>()
                var j = i + 1
                while (j < lines.size) {
                    val next = lines[j]
                    if (next.isEmpty()) break
                    // Stop if another speaker cue starts (ALL CAPS short line or "Name: ...")
                    if (looksLikeNextSpeakerCue(next, targetLower)) break
                    if (!STAGE_ONLY_REGEX.matches(next)) {
                        val cleaned = cleanUtterance(next)
                        if (cleaned.isNotEmpty()) block += cleaned
                    }
                    j++
                }
                if (block.isNotEmpty()) {
                    result += block.joinToString(" ")
                }
                i = j
                continue
            }
            i++
        }
        return result.distinct()
    }

    private fun looksLikeNextSpeakerCue(line: String, currentSpeakerLower: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length in 2..32 && trimmed.endsWith(":")) return true
        val beforeColon = trimmed.substringBefore(":", "")
        if (beforeColon.length in 2..28 && !beforeColon.contains(".") && trimmed.contains(":")) return true
        val letters = trimmed.filter { it.isLetter() }
        if (letters.length in 2..24 &&
            letters.all { it.isUpperCase() } &&
            !trimmed.endsWith(".") &&
            !trimmed.endsWith("!") &&
            !trimmed.endsWith("?") &&
            trimmed.lowercase(Locale.GERMAN) != currentSpeakerLower
        ) {
            return true
        }
        return false
    }

    private fun cleanUtterance(raw: String): String =
        INLINE_STAGE_REGEX.replace(raw, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Picks lines evenly across start, middle, and end so the sample stays within [maxChars]. */
    internal fun sampleEvenly(lines: List<String>, maxChars: Int): String {
        if (lines.isEmpty()) return ""
        val joined = lines.joinToString("\n")
        if (joined.length <= maxChars) return joined

        val avgLen = (joined.length / lines.size).coerceAtLeast(24)
        val targetCount = (maxChars / (avgLen + 1)).coerceAtLeast(10).coerceAtMost(lines.size)
        val step = lines.size.toDouble() / targetCount.toDouble()
        val picked = buildString {
            var idx = 0.0
            while (idx < lines.size) {
                val line = lines[idx.toInt().coerceIn(lines.indices)]
                if (length + line.length + 1 > maxChars) break
                if (isNotEmpty()) append('\n')
                append(line)
                idx += step
            }
        }
        return picked.ifEmpty { joined.take(maxChars) }
    }

    /** Builds a clean editable fallback persona when offline / without Gemini API key. */
    fun buildOfflineFallbackPersona(
        key: String,
        requestedName: String,
        characterName: String?,
        sample: ScriptExtractionResult,
        extraNotes: String?,
    ): PlantPersona {
        val label = sanitizePersonaLabel(
            raw = requestedName.trim()
                .ifBlank { characterName?.trim().orEmpty() }
                .ifBlank { "Skript-Persönlichkeit" },
            fallback = "Skript-Persönlichkeit",
        )
        val sampleLines = sample.sampleText
            .lines()
            .map { it.trim() }
            .filter { it.length in 12..140 }
            .take(4)
        val noteBit = extraNotes?.trim()?.takeIf { it.isNotEmpty() }?.let { " Zusatzvorgabe: $it." }.orEmpty()
        return PlantPersona(
            key = key,
            label = label,
            promptStyle = "Du übernimmst Tonfall, Rhythmus und Charakter von „$label“ – charmant übertragen auf eine Zimmerpflanze in der Ich-Perspektive.$noteBit",
            speechTraits = "Orientiere dich in Satzlänge, Wortwahl und Ausdruck eng an den gespeicherten Beispielsätzen.",
            exampleLines = sampleLines,
            sourceHint = characterName?.trim()?.takeIf { it.isNotEmpty() }?.let { "Textvorlage ($it)" } ?: "Textvorlage",
            isCustom = true,
        )
    }
}
