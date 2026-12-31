package com.leaflover.app

import com.leaflover.app.data.AppSettings
import com.leaflover.app.data.buildCandidateModels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V116ChatPreloadTest {

    @Test
    fun defaultGeminiModelIsStableFlash() {
        assertEquals("gemini-2.5-flash", AppSettings.DEFAULT_GEMINI_MODEL)
    }

    @Test
    fun buildCandidateModelsPrioritizesVerifiedLiveModelsAndSkipsUnavailable() {
        val live = listOf(
            "models/gemini-2.5-flash",
            "models/gemini-2.5-flash-lite",
            "models/gemini-2.5-flash-tts",
            "models/gemini-2.0-flash",
        )
        // Even if a stale/preview model is saved as preferred, verified live models go first
        val ordered = buildCandidateModels(
            preferredModel = "gemini-3.5-flash-lite",
            cachedAvailableModels = live,
        )
        assertEquals("gemini-2.5-flash", ordered.first())
        assertTrue("gemini-2.5-flash-lite" in ordered)
        assertTrue("gemini-2.0-flash" in ordered)
        assertFalse("TTS model must be excluded", ordered.any { it.contains("tts") })
        assertFalse("Dead preview model skipped when live list known", "gemini-3.5-flash-lite" in ordered)
    }

    @Test
    fun buildCandidateModelsFallsBackToDefaultOrderBeforePrewarm() {
        val ordered = buildCandidateModels(
            preferredModel = "gemini-2.5-flash",
            cachedAvailableModels = emptyList(),
        )
        assertEquals("gemini-2.5-flash", ordered.first())
        assertTrue(ordered.size >= 4)
        assertEquals(ordered.size, ordered.distinct().size)
    }
}
