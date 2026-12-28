package com.leaflover.app.data

import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.mergeSpecies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Looks up plants in the free GBIF backbone taxonomy (no key needed). */
class SpeciesSearch {
    /** Returns null if GBIF could not be reached. */
    suspend fun search(query: String): List<PlantSpecies>? = coroutineScope {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val byLatin = async { fetch("suggest?$PLANTS_ONLY&limit=10&q=$encoded") { JSONArray(it) } }
        val byGerman = async {
            fetch("search?$PLANTS_ONLY&limit=20&qField=VERNACULAR&q=$encoded") {
                JSONObject(it).getJSONArray("results")
            }
        }
        val latin = byLatin.await()
        val german = byGerman.await()
        if (latin == null && german == null) return@coroutineScope null
        mergeSpecies(
            german?.let { parse(it, requiredName = query.trim()) }.orEmpty(),
            latin?.let { withGermanNames(it) }.orEmpty(),
        )
    }

    private suspend fun fetch(path: String, read: (String) -> JSONArray): JSONArray? =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL("$BASE_URL/$path").openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                connection.readTimeout = 8_000
                try {
                    if (connection.responseCode != 200) return@runCatching null
                    read(connection.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }

    /** "suggest" has no German names, so they are loaded per plant. */
    private suspend fun withGermanNames(items: JSONArray): List<PlantSpecies> = coroutineScope {
        parse(items, requiredName = null).take(8).map { species ->
            async {
                val names = species.gbifKey?.let { key ->
                    fetch("$key/vernacularNames?limit=100") {
                        JSONObject(it).getJSONArray("results")
                    }
                }
                species.copy(germanName = germanNames(names).firstOrNull())
            }
        }.awaitAll()
    }

    /** With [requiredName], keeps only plants whose German name contains it. */
    private fun parse(items: JSONArray, requiredName: String?): List<PlantSpecies> = buildList {
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val name = item.optString("canonicalName")
            val status = item.optString("taxonomicStatus").ifBlank { item.optString("status") }
            if (name.isBlank() || item.optString("rank") !in RANKS || status != "ACCEPTED") continue
            val germanNames = germanNames(item.optJSONArray("vernacularNames"))
            val germanName = if (requiredName == null) {
                germanNames.firstOrNull()
            } else {
                germanNames.firstOrNull { it.contains(requiredName, ignoreCase = true) } ?: continue
            }
            add(
                PlantSpecies(
                    scientificName = name,
                    germanName = germanName,
                    family = item.optString("family").ifBlank { null },
                    gbifKey = item.optLong("key").takeIf { it > 0 },
                ),
            )
        }
    }

    private fun germanNames(names: JSONArray?): List<String> = buildList {
        for (i in 0 until (names?.length() ?: 0)) {
            val entry = names?.optJSONObject(i) ?: continue
            if (entry.optString("language") == "deu") {
                add(entry.optString("vernacularName").replaceFirstChar { it.uppercase() })
            }
        }
    }

    private companion object {
        const val BASE_URL = "https://api.gbif.org/v1/species"
        /** GBIF backbone dataset, kingdom Plantae. */
        const val PLANTS_ONLY =
            "datasetKey=d7dddbf4-2cf0-4f39-9b2a-bb099caae36c&highertaxonKey=6"
        val RANKS = setOf("GENUS", "SPECIES", "SUBSPECIES", "VARIETY")
    }
}
