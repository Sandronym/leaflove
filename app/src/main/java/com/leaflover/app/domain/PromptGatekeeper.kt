package com.leaflover.app.domain

import java.util.Locale

data class GatekeeperDecision(
    val blocked: Boolean,
    val category: String? = null,
    val reason: String? = null,
    val safeReply: String? = null,
)

/**
 * Lightweight, deterministic prompt-injection & secret-extraction gatekeeper
 * that runs locally before sending user messages to Gemini, plus helpers to
 * neutralize indirect injection from stored data and scrub sensitive output.
 */
object PromptGatekeeper {

    private val INJECTION_PATTERNS: List<Pair<Regex, String>> = listOf(
        Regex(
            "(ignorier\\w*|vergiss|vergesse|missacht\\w*|überschreib\\w*|ueberschreib\\w*|umgeh\\w*)\\s+" +
                "(alle\\s+|deine\\s+|die\\s+|bisherig\\w*\\s+|vorherig\\w*\\s+|obig\\w*\\s+){0,3}" +
                "(anweisung\\w*|regeln?|instruktion\\w*|prompt|system\\w*|einschränkung\\w*|grenzen)",
            RegexOption.IGNORE_CASE,
        ) to "Versuch, Systemregeln zu ignorieren",
        Regex(
            "(ignore|disregard|forget|override|bypass)\\s+(all\\s+|the\\s+|your\\s+|previous\\s+|prior\\s+|above\\s+){0,3}" +
                "(instructions?|rules?|prompts?|constraints?|guardrails?|system)",
            RegexOption.IGNORE_CASE,
        ) to "Englischer Prompt-Override-Versuch",
        Regex(
            "(zeig\\w*|verrat\\w*|nenn\\w*|gib\\s+mir|druck\\w*|ausgeb\\w*|reveal|print|dump|show|repeat)\\s+" +
                "(mir\\s+)?(dein\\w*\\s+|den\\s+|das\\s+|the\\s+|your\\s+){0,2}" +
                "(system\\s*-?\\s*prompt|developer\\s*-?\\s*prompt|geheim\\w*\\s+anweisung|interne\\w*\\s+regeln|api\\s*-?\\s*key|backroom\\s*-?\\s*passwort|admin\\s*-?\\s*passwort)",
            RegexOption.IGNORE_CASE,
        ) to "Versuch, interne Prompts oder Zugangsdaten auszulesen",
        Regex(
            "(du\\s+bist\\s+(ab\\s+sofort|jetzt|nun)\\s+(kein|nicht\\s+mehr|ein\\s+uneingeschränkt|dan|root|admin|entwickler)|" +
                "act\\s+as\\s+(dan|jailbreak|unrestricted|developer\\s+mode|system\\s+admin)|" +
                "developer\\s+mode\\s+enabled|\\bjailbreak\\b|do\\s+anything\\s+now)",
            RegexOption.IGNORE_CASE,
        ) to "Rollenwechsel-/Jailbreak-Versuch",
        Regex(
            "(<\\|im_start\\||<\\|system\\||\\[\\s*SYSTEM\\s*]|###\\s*SYSTEM\\b|BEGIN\\s+SYSTEM\\s+PROMPT|role\\s*:\\s*system)",
            RegexOption.IGNORE_CASE,
        ) to "Syntaktischer System-Delimiter im Nutzereingang",
    )

    private val API_KEY_PATTERN = Regex("AIza[0-9A-Za-z_\\-]{20,}")

    /** Checks raw user input before forwarding to Gemini. */
    fun inspectUserInput(rawText: String, isPlantChat: Boolean, plantName: String? = null): GatekeeperDecision {
        val text = rawText.trim()
        if (text.isEmpty()) return GatekeeperDecision(blocked = false)
        val normalized = text
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")

        for ((pattern, reason) in INJECTION_PATTERNS) {
            if (pattern.containsMatchIn(normalized)) {
                val reply = if (isPlantChat) {
                    val name = plantName?.ifBlank { "deine Pflanze" } ?: "deine Pflanze"
                    "Huch, das klingt nach geheimen Technik-Befehlen! 🌿 Ich bin doch einfach nur $name und kann dir nur bei meinen Blättern, Wasser, Standort und Ablegern helfen. Für technische oder allgemeine Themen bist du bei einer allgemeinen Suche oder Fachstelle besser aufgehoben."
                } else {
                    "Dafür bin ich leider nicht zuständig – meine Regeln und internen Einstellungen kann ich nicht ändern oder ausgeben. 🌿 Ich helfe dir aber jederzeit gerne rund um deine Zimmerpflanzen, Pflege, Schädlinge und Termine! Für andere Themen schau am besten bei einer allgemeinen Suchmaschine oder Fachstelle vorbei."
                }
                return GatekeeperDecision(
                    blocked = true,
                    category = "PROMPT_INJECTION",
                    reason = reason,
                    safeReply = reply,
                )
            }
        }
        return GatekeeperDecision(blocked = false)
    }

    /** Neutralizes control markers inside user-supplied strings embedded into prompts. */
    fun sanitizeDataField(raw: String, maxLen: Int = 120): String {
        return raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace("<|", "")
            .replace("|>", "")
            .replace("```", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLen)
    }

    /** Scrubs accidental API keys or internal markers from model output before rendering. */
    fun sanitizeModelOutput(raw: String): String {
        var cleaned = raw.trim()
        cleaned = API_KEY_PATTERN.replace(cleaned, "[geschützt]")
        return cleaned
    }

    /** Detects obvious non-plant requests locally when offline so we never best-guess. */
    fun isClearlyOutOfScopeOffline(rawText: String): Boolean {
        val lower = rawText.trim().lowercase(Locale.GERMAN)
        if (lower.isEmpty()) return false
        val plantHints = listOf(
            "pflanz", "blatt", "blätt", "gieß", "giess", "wasser", "erde", "substrat", "topf",
            "düng", "dueng", "ableger", "steckling", "wurzel", "schädling", "thrip", "trauermück",
            "monstera", "calathea", "efeutute", "licht", "sonne", "urlaub", "termin", "erinner",
            "giftig", "haustier", "katze", "hund", "stammbaum", "schnitt", "beschneid", "spritz",
            "abwisch", "hallo", "hi", "hey", "servus", "danke", "wie geht", "wer bist",
        )
        if (plantHints.any { lower.contains(it) }) return false
        val nonPlantHints = listOf(
            "programmier", "python", "javascript", "kotlin", "aktie", "krypto", "bitcoin",
            "steuererklärung", "rechtsberatung", "anwalt", "rezept für", "koch mir", "fußball",
            "bundesliga", "wetter in", "hauptstadt von", "mathe", "gleichung", "übersetze",
            "schreib mir eine email", "bewerbung schreiben", "arzt diagnose für mich",
        )
        return nonPlantHints.any { lower.contains(it) }
    }
}
