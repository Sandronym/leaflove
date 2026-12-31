package com.leaflover.app

import com.leaflover.app.ui.components.SwipePhysicsConfig
import com.leaflover.app.ui.components.periodicWoodWave
import com.leaflover.app.ui.components.seamlessTexturePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V118SwipePhysicsTest {

    @Test
    fun seamlessWoodTextureWrapsCleanlyAcrossTwoScreenWidths() {
        assertEquals(0f, seamlessTexturePhase(0f, 2f), 0.0001f)
        assertEquals(1.35f, seamlessTexturePhase(1.35f, 2f), 0.0001f)
        assertEquals(0f, seamlessTexturePhase(2f, 2f), 0.0001f)
        assertEquals(0.4f, seamlessTexturePhase(4.4f, 2f), 0.0001f)
        assertEquals(1.75f, seamlessTexturePhase(-0.25f, 2f), 0.0001f)

        // Strict mathematical seamlessness: value at u=0 matches u=period=2*W
        val period = 2160f
        val start = periodicWoodWave(0f, period, 1.9f, 0.7f, 18f)
        val end = periodicWoodWave(period, period, 1.9f, 0.7f, 18f)
        assertEquals(start, end, 0.001f)
    }

    @Test
    fun normalizedClampsOutOfRangeValues() {
        val raw = SwipePhysicsConfig(hardness = -0.5f, acceleration = 2.4f, deceleration = 1.2f)
        val clean = raw.normalized()
        assertEquals(0f, clean.hardness, 0.0001f)
        assertEquals(1f, clean.acceleration, 0.0001f)
        assertEquals(1f, clean.deceleration, 0.0001f)
    }

    @Test
    fun slidersScalePhysicsMonotonicallyWithinSafeBounds() {
        val soft = SwipePhysicsConfig(hardness = 0f, acceleration = 0f, deceleration = 0f)
        val balanced = SwipePhysicsConfig.Default
        val crisp = SwipePhysicsConfig(hardness = 1f, acceleration = 1f, deceleration = 1f)

        assertTrue(soft.snapPositionalThreshold < balanced.snapPositionalThreshold)
        assertTrue(balanced.snapPositionalThreshold < crisp.snapPositionalThreshold)
        assertTrue(soft.snapPositionalThreshold in 0.15f..0.20f)
        assertTrue(crisp.snapPositionalThreshold in 0.48f..0.56f)

        assertTrue(soft.springStiffness < balanced.springStiffness)
        assertTrue(balanced.springStiffness < crisp.springStiffness)

        assertTrue(soft.dampingRatio < balanced.dampingRatio)
        assertTrue(balanced.dampingRatio < crisp.dampingRatio)
        assertTrue(crisp.dampingRatio <= 1.0f)

        assertTrue(soft.decayFriction < balanced.decayFriction)
        assertTrue(balanced.decayFriction < crisp.decayFriction)
    }
}
