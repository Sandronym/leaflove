package com.leaflover.app.domain

import com.leaflover.app.data.PlantEntity
import org.json.JSONArray
import org.json.JSONObject

data class LineageChildInfo(
    val name: String,
    val year: Int?,
    val plantId: Long? = null,
    val imageRes: String? = null,
)

data class ParsedLineageShare(
    val nickname: String,
    val species: String,
    val germanName: String? = null,
    val ownYear: Int? = null,
    val parentName: String? = null,
    val parentYear: Int? = null,
    val children: List<LineageChildInfo> = emptyList(),
)

/**
 * Encodes and decodes LeafLover plant lineages into a human-friendly share text
 * with an embedded structured block so any other LeafLover Plant Chat or Doc Chat
 * can parse and extend its own Stammbaum reliably (online or offline).
 */
object LineageCodec {
    private const val START_TAG = "[LEAFLOVER-LINEAGE-V1]"
    private const val END_TAG = "[/LEAFLOVER-LINEAGE-V1]"

    /** Collects all known children of [plant] from the live fleet plus any legacy childName. */
    fun childrenOf(plant: PlantEntity, allPlants: List<PlantEntity>): List<LineageChildInfo> {
        val fromFleet = allPlants
            .filter {
                it.id != plant.id &&
                    !it.parentName.isNullOrBlank() &&
                    it.parentName.equals(plant.nickname, ignoreCase = true)
            }
            .map { child ->
                LineageChildInfo(
                    name = child.nickname,
                    year = child.ownYear,
                    plantId = child.id,
                    imageRes = child.imageRes,
                )
            }
        val legacyNames = plant.childName
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val seen = fromFleet.map { it.name.lowercase() }.toMutableSet()
        val extras = legacyNames
            .filter { seen.add(it.lowercase()) }
            .map { name -> LineageChildInfo(name = name, year = plant.childYear) }
        return fromFleet + extras
    }

    /** Formats a shareable, readable AND machine-parseable lineage block. */
    fun encodeShareText(plant: PlantEntity, allPlants: List<PlantEntity>): String {
        val children = childrenOf(plant, allPlants)
        val speciesText = speciesLabel(plant.scientificName, plant.germanName)
        val chain = buildList {
            plant.parentName?.takeIf { it.isNotBlank() }?.let {
                add(if (plant.parentYear != null) "$it (${plant.parentYear})" else it)
            }
            add("${plant.nickname} (${plant.ownYear})")
            if (children.isNotEmpty()) {
                add(children.joinToString(", ") { c -> if (c.year != null) "${c.name} (${c.year})" else c.name })
            }
        }.joinToString(" → ")

        val childrenJson = JSONArray()
        children.forEach { child ->
            childrenJson.put(
                JSONObject()
                    .put("name", child.name)
                    .put("year", child.year ?: JSONObject.NULL),
            )
        }
        val payload = JSONObject()
            .put("v", 1)
            .put("nickname", plant.nickname)
            .put("species", plant.scientificName)
            .put("german_name", plant.germanName ?: JSONObject.NULL)
            .put("year", plant.ownYear)
            .put("parent", plant.parentName ?: JSONObject.NULL)
            .put("parent_year", plant.parentYear ?: JSONObject.NULL)
            .put("children", childrenJson)

        return buildString {
            appendLine("🌿 LeafLover Stammbaum: ${plant.nickname} ($speciesText)")
            appendLine("Linie: $chain")
            appendLine("Einfach in einen LeafLover Pflanzen-Chat oder den Doc einfügen, um den Stammbaum zu erweitern.")
            appendLine()
            appendLine(START_TAG)
            appendLine(payload.toString())
            append(END_TAG)
        }
    }

    /** Parses a pasted LeafLover lineage share block from chat text, or null if absent. */
    fun parseShareText(rawText: String): ParsedLineageShare? {
        val startIdx = rawText.indexOf(START_TAG)
        val endIdx = rawText.indexOf(END_TAG)
        if (startIdx < 0 || endIdx <= startIdx) return null
        val jsonStr = rawText.substring(startIdx + START_TAG.length, endIdx).trim()
        return runCatching {
            val obj = JSONObject(jsonStr)
            val nickname = obj.optString("nickname").trim()
            if (nickname.isEmpty()) return@runCatching null
            val species = obj.optString("species").trim()
            val germanName = if (obj.isNull("german_name")) null else obj.optString("german_name").trim().ifBlank { null }
            val ownYear = if (obj.isNull("year")) null else obj.optInt("year", 0).takeIf { it > 1900 }
            val parent = if (obj.isNull("parent")) null else obj.optString("parent").trim().ifBlank { null }
            val parentYear = if (obj.isNull("parent_year")) null else obj.optInt("parent_year", 0).takeIf { it > 1900 }
            val childrenArr = obj.optJSONArray("children")
            val children = buildList {
                if (childrenArr != null) {
                    for (i in 0 until childrenArr.length()) {
                        val c = childrenArr.optJSONObject(i) ?: continue
                        val cName = c.optString("name").trim()
                        if (cName.isNotBlank()) {
                            val cYear = if (c.isNull("year")) null else c.optInt("year", 0).takeIf { it > 1900 }
                            add(LineageChildInfo(name = cName, year = cYear))
                        }
                    }
                }
            }
            ParsedLineageShare(
                nickname = nickname,
                species = species,
                germanName = germanName,
                ownYear = ownYear,
                parentName = parent,
                parentYear = parentYear,
                children = children,
            )
        }.getOrNull()
    }
}
