package com.leaflover.app.domain

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale

data class PlantTemplate(
    val id: String,
    val scientificName: String,
    val germanName: String,
    val family: String,
    val category: String,
    val imageUrl: String,
) {
    fun toSpecies(): PlantSpecies = PlantSpecies(
        scientificName = scientificName,
        germanName = germanName,
        family = family,
    )
}

fun decodePlantTemplatesJson(rawJson: String): List<PlantTemplate> = runCatching {
    val array = JSONArray(rawJson)
    buildList(array.length()) {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val scientific = obj.optString("scientific_name").trim()
            val german = obj.optString("german_name").trim()
            if (scientific.isEmpty()) continue
            add(
                PlantTemplate(
                    id = obj.optString("id").trim().ifBlank { "tpl_$i" },
                    scientificName = scientific,
                    germanName = german.ifBlank { scientific },
                    family = obj.optString("family").trim(),
                    category = obj.optString("category").trim().ifBlank { "Blattpflanzen" },
                    imageUrl = obj.optString("image_url").trim(),
                ),
            )
        }
    }
}.getOrDefault(emptyList())

fun filterPlantTemplates(
    templates: List<PlantTemplate>,
    query: String = "",
    category: String? = null,
): List<PlantTemplate> {
    val cleanCat = category?.trim()?.takeIf { it.isNotEmpty() && !it.equals("Alle", ignoreCase = true) }
    val needle = query.trim().lowercase(Locale.GERMAN)
    val tokens = needle.split(Regex("\\s+")).filter { it.isNotBlank() }
    return templates.filter { tpl ->
        val catOk = cleanCat == null || tpl.category.equals(cleanCat, ignoreCase = true)
        if (!catOk) return@filter false
        if (tokens.isEmpty()) return@filter true
        val haystack = "${tpl.germanName} ${tpl.scientificName} ${tpl.family} ${tpl.category}".lowercase(Locale.GERMAN)
        tokens.all { haystack.contains(it) }
    }
}

/**
 * Curated offline catalog of 200 typical indoor houseplants loaded from
 * `assets/plant_templates.json` with German & botanical names and Wikimedia photos.
 */
object PlantTemplateCatalog {
    const val ASSET_NAME = "plant_templates.json"
    val CATEGORIES = listOf(
        "Alle",
        "Blattpflanzen",
        "Rankpflanzen",
        "Blühpflanzen",
        "Sukkulenten",
        "Kakteen",
        "Farne",
        "Palmen",
        "Kräuter & Besonderes",
    )

    private val _templates = MutableStateFlow<List<PlantTemplate>>(emptyList())
    val templates: StateFlow<List<PlantTemplate>> = _templates.asStateFlow()

    @Volatile
    private var loaded = false

    suspend fun preload(context: Context): List<PlantTemplate> {
        if (loaded && _templates.value.isNotEmpty()) return _templates.value
        val parsed = withContext(Dispatchers.IO) {
            runCatching {
                context.applicationContext.assets.open(ASSET_NAME)
                    .bufferedReader(Charsets.UTF_8)
                    .use { decodePlantTemplatesJson(it.readText()) }
            }.getOrDefault(emptyList())
        }
        if (parsed.isNotEmpty()) {
            _templates.value = parsed
            loaded = true
        }
        return _templates.value
    }

    /** Fast offline species lookup across all 200 curated templates for SpeciesPicker. */
    fun matchSpecies(query: String): List<PlantSpecies> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        return filterPlantTemplates(_templates.value, query = clean)
            .take(10)
            .map { it.toSpecies() }
    }
}
