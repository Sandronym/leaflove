package com.leavelover.app.domain

enum class MessageScopeType(val wire: String) {
    PLANT("plant"),
    GENUS("genus"),
    USER("user"),
}

data class MessageScope(
    val type: MessageScopeType,
    val key: String,
)

object MessageSender {
    const val PLANT = "plant"
    const val USER = "user"
    const val PLANTDOC = "plantdoc"
}

object MessageKind {
    const val TEXT = "text"
    const val PHOTO_QUESTION = "photo_question"
    const val HEALTH_CARD = "health_card"
}

/** Chat surface stored on each message so Chat and PlantDoc timelines stay separate. */
enum class ChatMode(val wire: String) {
    CHAT("chat"),
    PLANTDOC("plantdoc"),
}

const val AI_DISCLAIMER = "KI-Einschätzung ohne Gewähr"

object MessageScopes {
    const val LOCAL_USER = "local"

    fun plant(plantId: Long): MessageScope =
        MessageScope(MessageScopeType.PLANT, plantId.toString())

    fun genus(rawGenus: String): MessageScope =
        MessageScope(MessageScopeType.GENUS, normalizeGenus(rawGenus))

    fun user(key: String = LOCAL_USER): MessageScope =
        MessageScope(MessageScopeType.USER, key.trim().lowercase())

    fun forPlant(plantId: Long, scientificName: String): MessageScope =
        plant(plantId)

    fun forGenus(scientificName: String): MessageScope =
        genus(normalizeGenus(scientificName))
}

fun normalizeGenus(value: String): String {
    return value.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
}

/** Hidden priority marker. It is persisted but never rendered in the UI. */
object HiddenPriority {
    const val NORMAL = 0
    const val IMPORTANT = 1
    const val HEALTH = 2
}

private val HEALTH_KEYWORDS = listOf(
    "braun",
    "gelb",
    "fleck",
    "schimmel",
    "welk",
    "trocken",
    "tropfen",
    "thrip",
    "milbe",
    "laus",
    "schädling",
    "schaedling",
    "tierchen",
    "insekt",
    "pilz",
    "fäul",
    "faeul",
    "faul",
    "krank",
    "symptom",
    "verbrannt",
    "riss",
    "loch",
    "verfärb",
    "verfaerb",
    "roll",
    "wellig",
)

fun isHealthRelevant(text: String): Boolean {
    val normalized = text.trim().lowercase()
    if (normalized.isEmpty()) return false
    return HEALTH_KEYWORDS.any { normalized.contains(it) }
}

fun hiddenPriorityFor(text: String, healthRelevant: Boolean = isHealthRelevant(text)): Int {
    if (!healthRelevant) return HiddenPriority.NORMAL
    val urgent = listOf(
        "schädling",
        "schaedling",
        "tierchen",
        "insekt",
        "pilz",
        "schimmel",
        "fäul",
        "faeul",
        "faul",
        "thrip",
        "milbe",
        "laus",
    )
    return if (urgent.any { text.lowercase().contains(it) }) {
        HiddenPriority.HEALTH
    } else {
        HiddenPriority.IMPORTANT
    }
}
