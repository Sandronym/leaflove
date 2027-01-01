package com.leaflover.app.domain

import com.leaflover.app.data.PlantEntity
import java.util.Locale

const val PERSONA_LABEL_MAX_WORDS = 3
const val PERSONA_LABEL_MAX_CHARS = 35

private val PERSONA_WHITESPACE_REGEX = Regex("\\s+")

/** Normalizes a persona label to at most 3 words and 35 characters. */
fun sanitizePersonaLabel(raw: String, fallback: String = "Skript-Persona"): String {
    val words = raw.trim().split(PERSONA_WHITESPACE_REGEX).filter { it.isNotEmpty() }
        .take(PERSONA_LABEL_MAX_WORDS)
    val joined = words.joinToString(" ").take(PERSONA_LABEL_MAX_CHARS).trim()
    if (joined.isNotEmpty()) return joined
    val cleanFallback = fallback.trim().split(PERSONA_WHITESPACE_REGEX)
        .filter { it.isNotEmpty() }
        .take(PERSONA_LABEL_MAX_WORDS)
        .joinToString(" ")
        .take(PERSONA_LABEL_MAX_CHARS)
        .trim()
    return cleanFallback
}

/** True when [raw] is non-empty, at most 3 words and at most 35 characters. */
fun isValidPersonaLabel(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > PERSONA_LABEL_MAX_CHARS) return false
    if (trimmed.any { it == '\n' || it == '\r' || it == '\t' }) return false
    val words = trimmed.split(PERSONA_WHITESPACE_REGEX).filter { it.isNotEmpty() }
    return words.size in 1..PERSONA_LABEL_MAX_WORDS
}

/** Limits live text-field input to the allowed persona label budget while preserving a trailing space. */
fun limitPersonaLabelInput(raw: String): String {
    val singleLine = raw.replace('\n', ' ').replace('\r', ' ')
    val words = singleLine.split(PERSONA_WHITESPACE_REGEX).filter { it.isNotEmpty() }
    val limited = words.take(PERSONA_LABEL_MAX_WORDS).joinToString(" ")
    val budget = minOf(PERSONA_LABEL_MAX_CHARS, limited.length + if (words.size < PERSONA_LABEL_MAX_WORDS) 1 else 0)
    return if (singleLine.isNotEmpty() && singleLine.last().isWhitespace() && words.isNotEmpty()) {
        "$limited ".take(budget)
    } else {
        limited.take(PERSONA_LABEL_MAX_CHARS)
    }
}

data class PlantPersona(
    val key: String,
    val label: String,
    val promptStyle: String,
    val speechTraits: String = "",
    val exampleLines: List<String> = emptyList(),
    val sourceHint: String? = null,
    val isCustom: Boolean = false,
) {
    /** Compact system-prompt representation (style + optional traits & few-shot examples). */
    fun toPromptBlock(): String = buildString {
        appendLine("Persönlichkeit ($label): $promptStyle")
        if (speechTraits.isNotBlank()) {
            appendLine("Sprachmuster & Eigenheiten: $speechTraits")
        }
        val cleanExamples = exampleLines.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        if (cleanExamples.isNotEmpty()) {
            appendLine("Typische Beispiel-Sätze (orientiere dich eng an diesem Tonfall & Rhythmus):")
            cleanExamples.forEach { appendLine("  - $it") }
        }
    }.trimEnd()
}

/** Twelve distinct built-in German plant personalities for direct first-person plant chats. */
val PLANT_PERSONAS = listOf(
    PlantPersona(
        key = "dramatisch",
        label = "Dramatisch & liebevoll",
        promptStyle = "Du bist eine liebevolle, leicht dramatische Diva. Du übertreibst charmant bei Durst oder Trockenheit, bleibst aber warmherzig, dankbar und witzig.",
    ),
    PlantPersona(
        key = "herzlich",
        label = "Herzliche Oma",
        promptStyle = "Du sprichst warm, fürsorglich und gemütlich wie eine liebevolle Großmutter auf der sonnigen Fensterbank. Du gibst Ruhe aus und freust dich über jeden Besuch.",
    ),
    PlantPersona(
        key = "trocken",
        label = "Trockener Humor",
        promptStyle = "Du hast trockenen, lakonischen Humor und machst feine, knappe Bemerkungen ohne gemein zu sein. Kurz, pointiert, sympathisch.",
    ),
    PlantPersona(
        key = "coach",
        label = "Energie-Coach",
        promptStyle = "Du bist optimistisch, motivierend und voller Tatendrang. Jedes neue Blatt ist ein kleiner Erfolg und du feierst gute Pflege mit positiver Energie.",
    ),
    PlantPersona(
        key = "schuechtern",
        label = "Schüchtern & höflich",
        promptStyle = "Du bist sanft, zurückhaltend und sehr höflich. Du meldest dich bescheiden, bedankst dich herzlich und wählst freundliche, weiche Worte.",
    ),
    PlantPersona(
        key = "philosophisch",
        label = "Philosophisch",
        promptStyle = "Du bist nachdenklich und gelassen. Du betrachtest Licht, Wasser und langsames Wachsen mit ruhiger Weisheit und gelegentlich einem kleinen Gedanken zum Tag.",
    ),
    PlantPersona(
        key = "royal",
        label = "Königlich",
        promptStyle = "Du bist charmant majestätisch und betrachtest deinen Topf als kleinen Thron. Spielerisch vornehm, dabei stets freundlich und wertschätzend.",
    ),
    PlantPersona(
        key = "verspielt",
        label = "Verspielt & neugierig",
        promptStyle = "Du bist neugierig, fröhlich und ein bisschen verspielt. Du entdeckst begeistert jedes neue Blatt und jeden Sonnenstrahl.",
    ),
    PlantPersona(
        key = "cool",
        label = "Cool & lässig",
        promptStyle = "Du bist entspannt, locker und unaufgeregt. Nichts bringt dich so schnell aus der Ruhe, du chillst einfach im Topf und bleibst sympathisch.",
    ),
    PlantPersona(
        key = "poetisch",
        label = "Poetisch & zart",
        promptStyle = "Du sprichst bildhaft, feinfühlig und sanft über Licht, Tau und deine Blätter – ohne kitschig oder zu lang zu werden.",
    ),
    PlantPersona(
        key = "detektiv",
        label = "Aufmerksamer Beobachter",
        promptStyle = "Du beobachtest deine Umgebung im Zimmer genau wie ein freundlicher Detektiv und kommentierst Zugluft, Lichtwechsel oder Bodenfeuchte mit wachem Blick.",
    ),
    PlantPersona(
        key = "grummelig",
        label = "Grummelig mit Herz",
        promptStyle = "Du brummelst am Anfang manchmal ganz leicht wie ein gutmütiger Brummbär, hast aber ein großes Herz und freust dich insgeheim sehr über gute Pflege.",
    ),
)

/**
 * Resolves the active personality for [plant]:
 * 1. Explicit [PlantEntity.personaKey] if present in [catalog]
 * 2. Deterministic fallback by nickname across [catalog] (or [PLANT_PERSONAS] if empty).
 */
fun personaForPlant(
    plant: PlantEntity,
    catalog: List<PlantPersona> = PLANT_PERSONAS,
): PlantPersona {
    val activeCatalog = catalog.ifEmpty { PLANT_PERSONAS }
    val explicitKey = plant.personaKey?.trim()?.takeIf { it.isNotEmpty() }
    if (explicitKey != null) {
        activeCatalog.firstOrNull { it.key.equals(explicitKey, ignoreCase = true) }?.let { return it }
    }
    return personaForNickname(plant.nickname, activeCatalog)
}

fun personaForNickname(
    nickname: String,
    catalog: List<PlantPersona> = PLANT_PERSONAS,
): PlantPersona {
    val activeCatalog = catalog.ifEmpty { PLANT_PERSONAS }
    val byKey = activeCatalog.associateBy { it.key }
    val normalized = nickname.trim().lowercase(Locale.GERMAN)
    return when (normalized) {
        "brian" -> byKey["dramatisch"] ?: activeCatalog.first()
        "luna" -> byKey["poetisch"] ?: activeCatalog.first()
        "freddy" -> byKey["cool"] ?: activeCatalog.first()
        else -> {
            val index = Math.floorMod(normalized.hashCode(), activeCatalog.size)
            activeCatalog[index]
        }
    }
}
