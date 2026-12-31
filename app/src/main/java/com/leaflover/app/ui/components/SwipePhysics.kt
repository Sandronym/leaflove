package com.leaflover.app.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember

/**
 * User-tunable swipe physics for both main-tab swiping and plant-to-plant side-sliding.
 *
 * Each normalized slider lives in `0f..1f` (`0.50f` = balanced default):
 * - [hardness]: snap threshold / resistance before committing to the next page (`0.16` loose .. `0.52` firm)
 * - [acceleration]: spring stiffness / pull-in speed (`140` calm .. `1500` crisp & fast)
 * - [deceleration]: damping & decay friction when landing (`0.56` softly bouncy .. `1.00` crisp stop)
 */
@Immutable
data class SwipePhysicsConfig(
    val hardness: Float = DEFAULT_VALUE,
    val acceleration: Float = DEFAULT_VALUE,
    val deceleration: Float = DEFAULT_DECELERATION,
) {
    fun normalized(): SwipePhysicsConfig = SwipePhysicsConfig(
        hardness = hardness.coerceIn(0f, 1f),
        acceleration = acceleration.coerceIn(0f, 1f),
        deceleration = deceleration.coerceIn(0f, 1f),
    )

    /** Fraction of page width required to commit a slow drag (lower = switches easily, higher = firmer). */
    val snapPositionalThreshold: Float
        get() = 0.16f + hardness.coerceIn(0f, 1f) * 0.36f

    /** Spring stiffness driving both fling snap-in and programmatic page transitions. */
    val springStiffness: Float
        get() {
            val a = acceleration.coerceIn(0f, 1f)
            val h = hardness.coerceIn(0f, 1f)
            return 140f + (a * a) * 1240f + h * 180f
        }

    /** Spring damping ratio controlling settle overshoot vs. crisp brake. */
    val dampingRatio: Float
        get() = 0.56f + deceleration.coerceIn(0f, 1f) * 0.44f

    /** Exponential decay friction controlling how fast a fling slows down. */
    val decayFriction: Float
        get() = 0.75f + deceleration.coerceIn(0f, 1f) * 2.85f

    fun snapSpringSpec(): AnimationSpec<Float> = spring(
        dampingRatio = dampingRatio,
        stiffness = springStiffness,
    )

    companion object {
        const val DEFAULT_VALUE = 0.50f
        const val DEFAULT_DECELERATION = 0.36f
        val Default = SwipePhysicsConfig()
    }
}

@Composable
fun rememberLeafPagerFlingBehavior(
    pagerState: PagerState,
    physics: SwipePhysicsConfig,
): TargetedFlingBehavior {
    val clean = remember(physics) { physics.normalized() }
    val snapSpec = remember(clean) { clean.snapSpringSpec() }
    val decaySpec = remember(clean) {
        exponentialDecay<Float>(frictionMultiplier = clean.decayFriction)
    }
    return PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        decayAnimationSpec = decaySpec,
        snapAnimationSpec = snapSpec,
        snapPositionalThreshold = clean.snapPositionalThreshold,
    )
}
