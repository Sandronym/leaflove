package com.leaflover.app

import com.leaflover.app.data.AppSettings
import com.leaflover.app.domain.PlantTemplateCatalog
import com.leaflover.app.domain.decodePlantTemplatesJson
import com.leaflover.app.domain.filterPlantTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V115FeaturesTest {

    private fun loadBundledTemplatesJson(): String {
        val candidates = listOf(
            File("src/main/assets/plant_templates.json"),
            File("app/src/main/assets/plant_templates.json"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("plant_templates.json not found in ${candidates.map { it.absolutePath }}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun bundledTemplateCatalogHas200DistinctHouseplantsWithPhotosAcrossAllCategories() {
        val templates = decodePlantTemplatesJson(loadBundledTemplatesJson())
        assertEquals(200, templates.size)
        assertEquals(200, templates.map { it.id }.toSet().size)
        assertEquals(200, templates.map { it.scientificName.lowercase() }.toSet().size)
        assertTrue(templates.all { it.germanName.isNotBlank() && it.scientificName.isNotBlank() })
        assertTrue(templates.all { it.imageUrl.startsWith("https://") })

        val categoriesPresent = templates.map { it.category }.toSet()
        PlantTemplateCatalog.CATEGORIES.filter { it != "Alle" }.forEach { expected ->
            assertTrue("Missing category: $expected", expected in categoriesPresent)
        }
    }

    @Test
    fun filterPlantTemplatesSearchesGermanBotanicalAndCategory() {
        val templates = decodePlantTemplatesJson(loadBundledTemplatesJson())

        val bogenhanf = filterPlantTemplates(templates, query = "bogenhanf")
        assertTrue(bogenhanf.any { it.scientificName.equals("Dracaena trifasciata", ignoreCase = true) })

        val monstera = filterPlantTemplates(templates, query = "Monstera")
        assertTrue(monstera.size >= 4)

        val cacti = filterPlantTemplates(templates, category = "Kakteen")
        assertTrue(cacti.size >= 10)
        assertTrue(cacti.all { it.category == "Kakteen" })

        val multiToken = filterPlantTemplates(templates, query = "ficus geigen")
        assertTrue(multiToken.any { it.scientificName.equals("Ficus lyrata", ignoreCase = true) })
    }

    @Test
    fun hausmeisterRepliesSettingDefaultsTrueAndCanBeDisabled() {
        assertTrue(AppSettings().hausmeisterRepliesEnabled)
        assertFalse(AppSettings(hausmeisterRepliesEnabled = false).hausmeisterRepliesEnabled)
    }
}
