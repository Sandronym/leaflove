package com.leaflover.app.domain

/** Care values PlantDoc can suggest; [wireKey] is the JSON field name. */
enum class CareField(val wireKey: String, val needsPotSize: Boolean = false) {
    WATER_AMOUNT("water_amount_ml", needsPotSize = false),
    WATER_INTERVAL("water_interval_days", needsPotSize = false),
    FERTILIZE("fertilizer_interval_days"),
    LIGHT("light_level"),
    SUBSTRATE("substrate_type"),
    POT("pot_material"),
    TOXIC_TO_PETS("toxic_to_pets"),
}

data class CareSuggestion(val value: String, val reason: String)

/** Everything PlantDoc bases a suggestion on. */
data class CareFacts(
    val scientificName: String,
    val room: String,
    val light: String,
    val substrate: String,
    val pot: String,
    val potSizeCm: Int?,
    val leafCount: Int?,
    val leafSizeCm: Int?,
) {
    /** What is still missing for a suggestion, or null if everything is there. */
    fun missingFor(field: CareField): String? = when {
        scientificName.isBlank() -> "Art fehlt"
        field.needsPotSize && potSizeCm == null -> "Topfgröße fehlt"
        else -> null
    }
}
