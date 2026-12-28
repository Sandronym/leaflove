package com.leaflover.app

import com.leaflover.app.domain.COMMON_HOUSEPLANTS
import com.leaflover.app.domain.PlantSpecies
import com.leaflover.app.domain.commonHouseplantMatches
import com.leaflover.app.domain.mergeSpecies
import com.leaflover.app.domain.plantImageFor
import com.leaflover.app.domain.speciesLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantSpeciesTest {
    @Test
    fun germanAndBotanicalNamesFindHouseplants() {
        assertEquals("Dracaena trifasciata", commonHouseplantMatches("bogenhanf").single().scientificName)
        assertEquals("Monstera deliciosa", commonHouseplantMatches("Monstera").single().scientificName)
        assertTrue(commonHouseplantMatches("Kaktus").size >= 5)
        assertTrue(commonHouseplantMatches("Ka").isEmpty())
        assertEquals(COMMON_HOUSEPLANTS.size, COMMON_HOUSEPLANTS.map { it.scientificName }.toSet().size)
    }

    @Test
    fun mergeKeepsFirstEntryPerSpecies() {
        val merged = mergeSpecies(
            listOf(PlantSpecies("Aloe vera", "Echte Aloe")),
            listOf(PlantSpecies("aloe vera"), PlantSpecies("Aloe arborescens")),
        )
        assertEquals(listOf("Aloe vera", "Aloe arborescens"), merged.map { it.scientificName })
    }

    @Test
    fun imageAndLabelHandleUnknownSpecies() {
        assertEquals("plant_brian", plantImageFor("Monstera adansonii"))
        assertEquals("plant_generic", plantImageFor(""))
        assertEquals("Art noch offen", speciesLabel(""))
        assertEquals("Fensterblatt (Monstera deliciosa)", speciesLabel("Monstera deliciosa"))
        assertEquals("Meins (Ficus x)", speciesLabel("Ficus x", "Meins"))
        assertEquals("Ficus x", speciesLabel("Ficus x"))
    }
}
