package com.leaflover.app

import com.leaflover.app.data.PlantEntity
import com.leaflover.app.data.ReminderEntity
import com.leaflover.app.data.ReminderKind
import com.leaflover.app.data.VacationEntity
import com.leaflover.app.domain.PLANNER_VACATION
import com.leaflover.app.domain.PlannerEvent
import com.leaflover.app.domain.UPCOMING_HORIZON_DAYS
import com.leaflover.app.domain.formatPlannerActionTitle
import com.leaflover.app.domain.inferCareActionFromText
import com.leaflover.app.domain.initialPlannerSelectedDay
import com.leaflover.app.domain.nearbyPlantsForReschedule
import com.leaflover.app.domain.plannerEvents
import com.leaflover.app.domain.upcomingScheduleEntries
import com.leaflover.app.domain.vacationNeighborPlan
import com.leaflover.app.ui.NEIGHBOR_CALENDAR_EVENT_TITLE
import com.leaflover.app.ui.components.BOTTOM_BAR_ACTIVE_HEIGHT_DP
import com.leaflover.app.ui.components.BOTTOM_BAR_TAB_HORIZONTAL_INSET_DP
import com.leaflover.app.ui.components.BOTTOM_BAR_TOP_OFFSET_DP
import com.leaflover.app.ui.components.PolaroidOrnament
import com.leaflover.app.ui.components.PolaroidStyle
import com.leaflover.app.ui.components.PolaroidTapeLayout
import com.leaflover.app.ui.components.PolaroidVisualConfig
import com.leaflover.app.ui.components.polaroidStyleFor
import com.leaflover.app.ui.components.polaroidTapeStrips
import com.leaflover.app.ui.components.polaroidTapeStripsOverlap
import com.leaflover.app.ui.screens.HAUSMEISTER_BUBBLE_ACTION_SIZE_DP
import com.leaflover.app.ui.screens.HAUSMEISTER_SPEED_DIAL_BOTTOM_TO_TOP
import com.leaflover.app.ui.screens.PLANNER_CARD_CORNER_RADIUS_DP
import com.leaflover.app.ui.screens.PLANNER_CRESCENT_BASE_WIDTH_DP
import com.leaflover.app.ui.screens.PLANNER_CRESCENT_EXTRA_PX
import com.leaflover.app.ui.screens.plannerCategoryStyle
import com.leaflover.app.ui.screens.plannerCrescentThicknessPx
import com.leaflover.app.ui.theme.LEAF_GLASS_WOOD_DARK_BASE_ALPHA
import com.leaflover.app.ui.theme.LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs

/**
 * Regression suite for the v1.25.0 Hausmeister notes 1-13:
 * single centered TOP_CENTER sticker + never overlapping stickers, live visual tuners with
 * persistent freeze, S24 bottom-bar frame, Planner crescent/card polish, one-time watering
 * reschedule with nearby bundle, vacation "Netter Nachbar", 365-day "Kommende Termine",
 * edit/delete planner entries, upcoming-day start, and Hausmeister speed dial/bubble footer.
 */
class V125HausmeisterTest {

    companion object {
        private const val S24_DP_PER_MM = 360f / 66.0f // 5.4545 dp/mm at 3x
    }

    private fun plant(
        id: Long,
        next: Long,
        interval: Int = 7,
        nickname: String = "Pflanze $id",
        room: String = "Wohnzimmer",
        ml: Int = 100,
    ) = PlantEntity(
        id = id,
        nickname = nickname,
        scientificName = "Monstera deliciosa",
        room = room,
        waterAmountMl = ml,
        waterIntervalDays = interval,
        potType = "Ton",
        toxicToPets = false,
        light = "Hell",
        substrate = "Erde",
        fertilizeDays = 14,
        imageRes = "",
        heroImageRes = "",
        nextWateringEpochDay = next,
        ownYear = 2026,
        createdAtEpochMs = 0L,
    )

    private fun utcMsAt(epochDay: Long): Long =
        LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun note1_2_topCenterUsesOneCenteredStickerAndNoLayoutEverOverlaps() {
        val visualConfigs = listOf(
            PolaroidVisualConfig.Default,
            PolaroidVisualConfig(
                tapeLengthScale = 1.5f,
                tapeWidthScale = 1.5f,
                tapeAngleVariationDeg = 18f,
                polaroidAngleVariationDeg = 18f,
                plantInfoOpacity = 0.95f,
            ),
            PolaroidVisualConfig(
                tapeLengthScale = 0.5f,
                tapeWidthScale = 0.5f,
                tapeAngleVariationDeg = 0f,
                polaroidAngleVariationDeg = 0f,
                plantInfoOpacity = 0.15f,
            ),
            PolaroidVisualConfig(
                tapeLengthScale = 1.5f,
                tapeWidthScale = 0.5f,
                tapeAngleVariationDeg = 18f,
                polaroidAngleVariationDeg = 0f,
                plantInfoOpacity = 0.5f,
            ),
            PolaroidVisualConfig(
                tapeLengthScale = 0.5f,
                tapeWidthScale = 1.5f,
                tapeAngleVariationDeg = 0f,
                polaroidAngleVariationDeg = 18f,
                plantInfoOpacity = 0.7f,
            ),
        )

        var nonTopCenterPairSeen = false
        for (config in visualConfigs) {
            for (slot in 0 until PolaroidTapeLayout.entries.size) {
                for (seed in 1L..30L) {
                    val style = polaroidStyleFor(seed = seed, slotIndex = slot.toLong(), config = config)
                    val strips = polaroidTapeStrips(style, config)
                    if (style.tapeLayout == PolaroidTapeLayout.TOP_CENTER) {
                        assertEquals("TOP_CENTER must use exactly one sticker", 1, strips.size)
                        val only = strips.single()
                        assertFalse(only.radial)
                        assertTrue("TOP_CENTER x=${only.centerXFrac}", only.centerXFrac in 0.40f..0.60f)
                        assertTrue("TOP_CENTER y=${only.centerYFrac}", only.centerYFrac in -0.01f..0.03f)
                    } else {
                        assertTrue("non-TOP_CENTER needs at least one sticker", strips.isNotEmpty())
                        assertTrue(strips.size <= 2)
                        if (strips.size == 2) nonTopCenterPairSeen = true
                    }
                    for (i in strips.indices) {
                        for (j in i + 1 until strips.size) {
                            assertFalse(
                                "Overlapping stickers in ${style.tapeLayout} seed=$seed config=$config",
                                polaroidTapeStripsOverlap(strips[i], strips[j]),
                            )
                        }
                    }
                }
            }
        }
        assertTrue("Other four layouts should keep two separated stickers in normal cases", nonTopCenterPairSeen)

        // Sanity-check the SAT detector itself: two identical strips definitely overlap.
        val sample = polaroidStyleFor(seed = 1L, slotIndex = 0L)
        val topCenter = polaroidTapeStrips(sample).single()
        assertTrue(polaroidTapeStripsOverlap(topCenter, topCenter))
    }

    @Test
    fun note2_visualConfigNormalizesScalesAndDrivesGeometryAndOpacity() {
        val defaults = PolaroidVisualConfig.Default
        assertEquals(1f, defaults.tapeLengthScale, 0.0001f)
        assertEquals(1f, defaults.tapeWidthScale, 0.0001f)
        assertEquals(5f, defaults.tapeAngleVariationDeg, 0.0001f)
        assertEquals(9.4f, defaults.polaroidAngleVariationDeg, 0.0001f)
        assertEquals(LEAF_GLASS_WOOD_DARK_BASE_ALPHA, defaults.plantInfoOpacity, 0.0001f)

        val clampedLow = PolaroidVisualConfig(
            tapeLengthScale = -2f,
            tapeWidthScale = 0.01f,
            tapeAngleVariationDeg = -10f,
            polaroidAngleVariationDeg = -5f,
            plantInfoOpacity = -1f,
        ).normalized()
        assertEquals(PolaroidVisualConfig.MIN_TAPE_SCALE, clampedLow.tapeLengthScale, 0.0001f)
        assertEquals(PolaroidVisualConfig.MIN_TAPE_SCALE, clampedLow.tapeWidthScale, 0.0001f)
        assertEquals(0f, clampedLow.tapeAngleVariationDeg, 0.0001f)
        assertEquals(0f, clampedLow.polaroidAngleVariationDeg, 0.0001f)
        assertEquals(PolaroidVisualConfig.MIN_OPACITY, clampedLow.plantInfoOpacity, 0.0001f)

        val clampedHigh = PolaroidVisualConfig(
            tapeLengthScale = 99f,
            tapeWidthScale = 99f,
            tapeAngleVariationDeg = 99f,
            polaroidAngleVariationDeg = 99f,
            plantInfoOpacity = 99f,
        ).normalized()
        assertEquals(PolaroidVisualConfig.MAX_TAPE_SCALE, clampedHigh.tapeLengthScale, 0.0001f)
        assertEquals(PolaroidVisualConfig.MAX_TAPE_SCALE, clampedHigh.tapeWidthScale, 0.0001f)
        assertEquals(PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG, clampedHigh.tapeAngleVariationDeg, 0.0001f)
        assertEquals(PolaroidVisualConfig.MAX_ANGLE_VARIATION_DEG, clampedHigh.polaroidAngleVariationDeg, 0.0001f)
        assertEquals(PolaroidVisualConfig.MAX_OPACITY, clampedHigh.plantInfoOpacity, 0.0001f)

        val zeroAngles = defaults.copy(tapeAngleVariationDeg = 0f, polaroidAngleVariationDeg = 0f)
        for (seed in 1L..40L) {
            val style = polaroidStyleFor(seed = seed, slotIndex = seed, config = zeroAngles)
            assertEquals("Polaroid rotation must be zero at 0° variation", 0f, style.rotationDegrees, 0.0001f)
            assertEquals("Tape jitter must be zero at 0° variation", 0f, style.tapeAngleJitter, 0.0001f)
            polaroidTapeStrips(style, zeroAngles).forEach { strip ->
                assertTrue(
                    "Sticker must be tangential at 0° variation",
                    abs(strip.angleDeg - com.leaflover.app.ui.components.polaroidTapeTangentialAxisDeg(
                        strip.centerXFrac,
                        strip.centerYFrac,
                    )) < 0.01f || abs(abs(strip.angleDeg - com.leaflover.app.ui.components.polaroidTapeTangentialAxisDeg(
                        strip.centerXFrac,
                        strip.centerYFrac,
                    )) - 180f) < 0.01f,
                )
            }
        }

        val maxAngles = defaults.copy(tapeAngleVariationDeg = 18f, polaroidAngleVariationDeg = 18f)
        val maxStyles = (1L..80L).flatMap { seed ->
            (0 until 5).map { slot -> polaroidStyleFor(seed = seed, slotIndex = slot.toLong(), config = maxAngles) }
        }
        assertTrue("Max rotation must stay inside ±18°", maxStyles.all { abs(it.rotationDegrees) <= 18.01f })
        assertTrue("Max config should exceed the default ±9.4° band", maxStyles.any { abs(it.rotationDegrees) > 9.4f })
        assertTrue("Max config should widen tape angle jitter", maxStyles.any { abs(it.tapeAngleJitter) > 4.6f })

        val baseStyle = PolaroidStyle(
            rotationDegrees = 0f,
            tapeLayout = PolaroidTapeLayout.TOP_CENTER,
            tapeAngleJitter = 0f,
            ornament = PolaroidOrnament.LEAF_SPRIG,
            paperWarmthShift = 0f,
            tapeJitterX = 0f,
            tapeJitterY = 0f,
            tapeLengthScale = 1f,
            tapeEndSeed = 0.25f,
        )
        val defaultStrip = polaroidTapeStrips(baseStyle, defaults).single()
        val largeStrip = polaroidTapeStrips(
            baseStyle,
            PolaroidVisualConfig(tapeLengthScale = 1.5f, tapeWidthScale = 1.5f),
        ).single()
        val smallStrip = polaroidTapeStrips(
            baseStyle,
            PolaroidVisualConfig(tapeLengthScale = 0.5f, tapeWidthScale = 0.5f),
        ).single()
        assertEquals(defaultStrip.lengthScale * 1.5f, largeStrip.lengthScale, 0.0001f)
        assertEquals(defaultStrip.thicknessScale * 1.5f, largeStrip.thicknessScale, 0.0001f)
        assertEquals(defaultStrip.lengthScale * 0.5f, smallStrip.lengthScale, 0.0001f)
        assertEquals(defaultStrip.thicknessScale * 0.5f, smallStrip.thicknessScale, 0.0001f)

        // Family info card opacity: dark follows the slider directly, light keeps its base offset
        // and clamps inside the valid alpha range.
        assertEquals(LEAF_GLASS_WOOD_DARK_BASE_ALPHA, defaults.effectiveCardBaseAlpha(false), 0.0001f)
        assertEquals(LEAF_GLASS_WOOD_LIGHT_BASE_ALPHA, defaults.effectiveCardBaseAlpha(true), 0.0001f)
        val moreOpaque = defaults.copy(plantInfoOpacity = 0.8f)
        assertEquals(0.8f, moreOpaque.effectiveCardBaseAlpha(false), 0.0001f)
        assertEquals(0.94f, moreOpaque.effectiveCardBaseAlpha(true), 0.0001f)
        assertEquals(PolaroidVisualConfig.MAX_OPACITY, clampedHigh.effectiveCardBaseAlpha(true), 0.0001f)
        assertTrue(clampedLow.effectiveCardBaseAlpha(false) < defaults.effectiveCardBaseAlpha(false))
        assertTrue(clampedLow.effectiveCardBaseAlpha(true) < defaults.effectiveCardBaseAlpha(true))
    }

    @Test
    fun note3_bottomBarActiveFrameMatchesS24MillimetresWithFixedTopEdge() {
        // Top edge stays fixed at the previous 5.dp offset.
        assertEquals(5f, BOTTOM_BAR_TOP_OFFSET_DP, 0.0001f)

        // Previous active item: icon 22 + spacer 1 + label lineHeight 13 + top padding 3 + bottom 2 = 41 dp.
        val previousActiveHeightDp = 41f
        val heightGrowthDp = BOTTOM_BAR_ACTIVE_HEIGHT_DP - previousActiveHeightDp
        assertEquals(16.4f, heightGrowthDp, 0.05f)
        assertEquals(3f, heightGrowthDp / S24_DP_PER_MM, 0.05f)
        assertEquals(57.4f, BOTTOM_BAR_ACTIVE_HEIGHT_DP, 0.001f)

        // Frame shrinks by 2 mm on each side (old 3.dp inset -> 13.9 dp inset).
        val insetGrowthDp = BOTTOM_BAR_TAB_HORIZONTAL_INSET_DP - 3f
        assertEquals(10.9f, insetGrowthDp, 0.05f)
        assertEquals(2f, insetGrowthDp / S24_DP_PER_MM, 0.05f)
        assertEquals(13.9f, BOTTOM_BAR_TAB_HORIZONTAL_INSET_DP, 0.001f)
    }

    @Test
    fun note4_5_plannerCardsUse70PercentRadiusAndCrescentAccentBar() {
        assertEquals(9.8f, PLANNER_CARD_CORNER_RADIUS_DP, 0.001f)
        assertEquals(14f * 0.70f, PLANNER_CARD_CORNER_RADIUS_DP, 0.001f)
        assertEquals(5f, PLANNER_CRESCENT_BASE_WIDTH_DP, 0.001f)
        assertEquals(2f, PLANNER_CRESCENT_EXTRA_PX, 0.001f)

        val centerWidthPx = 9f
        assertEquals(0f, plannerCrescentThicknessPx(0f, centerWidthPx), 0.0001f)
        assertEquals(0f, plannerCrescentThicknessPx(1f, centerWidthPx), 0.0001f)
        assertEquals(centerWidthPx, plannerCrescentThicknessPx(0.5f, centerWidthPx), 0.0001f)
        val quarter = plannerCrescentThicknessPx(0.25f, centerWidthPx)
        val threeQuarter = plannerCrescentThicknessPx(0.75f, centerWidthPx)
        assertTrue(quarter > 0f && quarter < centerWidthPx)
        assertEquals(quarter, threeQuarter, 0.001f)
        for (step in 1..49) {
            assertTrue(
                plannerCrescentThicknessPx(step / 100f, centerWidthPx) <=
                    plannerCrescentThicknessPx((step + 1) / 100f, centerWidthPx) + 0.001f,
            )
        }
        for (step in 51..99) {
            assertTrue(
                plannerCrescentThicknessPx(step / 100f, centerWidthPx) <=
                    plannerCrescentThicknessPx((step - 1) / 100f, centerWidthPx) + 0.001f,
            )
        }

        // Unified compact category tokens shared by Planer cards and "Kommende Termine".
        val kinds = listOf(
            ReminderKind.WATER,
            PLANNER_VACATION,
            ReminderKind.TREATMENT,
            ReminderKind.PURCHASE,
            ReminderKind.NEIGHBOR,
            ReminderKind.CUTTING,
        )
        val styles = kinds.map { plannerCategoryStyle(it) }
        assertEquals(kinds.size, styles.map { it.accent }.toSet().size)
        assertEquals(kinds.size, styles.map { it.badgeLabel }.toSet().size)
        assertEquals("NETTER NACHBAR", plannerCategoryStyle(ReminderKind.NEIGHBOR).badgeLabel)
        styles.forEach { style ->
            assertTrue(style.badgeLabel.isNotBlank())
            assertNotNull(style.icon)
        }
    }

    @Test
    fun note6_rescheduleOffersNearbyPlantsWithinTwoDays() {
        val moved = plant(id = 1, next = 200)
        val plants = listOf(
            moved,
            plant(id = 2, next = 198, nickname = "Zwei"),
            plant(id = 3, next = 200, nickname = "Drei"),
            plant(id = 4, next = 203, nickname = "Vier"),
            plant(id = 5, next = 202, nickname = "Fünf"),
            plant(id = 6, next = 201, nickname = "Sechs"),
        )
        val nearby = nearbyPlantsForReschedule(plants, movedPlantId = 1, targetEpochDay = 200)
        // Excludes moved plant, exact target day (plant 3), and ±3 days (plant 4).
        // Sorted by distance, then earlier day, then nickname.
        assertEquals(listOf(6L, 2L, 5L), nearby.map { it.id })

        val customWindow = nearbyPlantsForReschedule(
            plants,
            movedPlantId = 1,
            targetEpochDay = 200,
            windowDays = 3L,
        )
        assertEquals(listOf(6L, 2L, 5L, 4L), customWindow.map { it.id })
    }

    @Test
    fun note7_longVacationCreatesMidVacationNeighborPlanForSensitivePlants() {
        val shortTripPlants = listOf(plant(id = 1, next = 100, interval = 7))
        assertNull(
            "5-day trip is shorter than a 7-day watering interval",
            vacationNeighborPlan(shortTripPlants, startEpochDay = 100, endEpochDay = 104),
        )

        val sensitiveShort = plant(id = 2, next = 100, interval = 5, nickname = "Farn", ml = 120)
        val sensitiveLong = plant(id = 3, next = 100, interval = 7, nickname = "Monstera", ml = 250)
        val tolerant = plant(id = 4, next = 100, interval = 20, nickname = "Kaktus", ml = 50)
        val tripPlants = listOf(sensitiveLong, tolerant, sensitiveShort)
        val plan = vacationNeighborPlan(tripPlants, startEpochDay = 100, endEpochDay = 115)
        assertNotNull(plan)
        plan!!
        // Only plants that need water before the end of the trip are sensitive.
        assertEquals(listOf(2L, 3L), plan.sensitivePlants.map { it.id })
        assertTrue(plan.visitEpochDays.isNotEmpty())
        assertTrue("Visit days must be strictly inside the vacation", plan.visitEpochDays.all { it in 101L..114L })
        assertEquals(plan.visitEpochDays.sorted(), plan.visitEpochDays)
        assertEquals(plan.visitEpochDays.distinct(), plan.visitEpochDays)
        assertEquals(plan.visitEpochDays.first(), plan.primaryVisitDay)
        assertTrue("Long trips should schedule a mid-vacation visit", plan.visitEpochDays.size >= 1)

        // Very long trips cap the generated visit days at 6 so the calendar stays readable.
        val veryLong = vacationNeighborPlan(tripPlants, startEpochDay = 100, endEpochDay = 300)
        assertNotNull(veryLong)
        assertTrue(veryLong!!.visitEpochDays.size in 1..6)
        assertTrue(veryLong.visitEpochDays.all { it in 101L..299L })
    }

    @Test
    fun note7_neighborReminderKeepsNetterNachbarTitleAndCalendarTitleIsExact() {
        val p = plant(id = 1, next = 105, nickname = "Farn", ml = 120)
        val neighbor = ReminderEntity(
            id = 9,
            plantId = 1,
            kind = ReminderKind.NEIGHBOR,
            dueAtEpochMs = utcMsAt(104),
            createdAtEpochMs = 0L,
            note = "Netter Nachbar: Farn (120 ml)",
        )
        val events = plannerEvents(listOf(p), listOf(neighbor), emptyList(), ZoneOffset.UTC)
        assertEquals(1, events.size)
        val event = events.single()
        assertTrue(event.isNeighbor)
        assertFalse(event.isVacation)
        assertEquals(ReminderKind.NEIGHBOR, event.kind)
        assertEquals(104L, event.startEpochDay)
        assertEquals(104L, event.endEpochDay)
        assertEquals("Netter Nachbar: Farn (120 ml)", event.title)
        assertEquals("Netter Nachbar: Farn (120 ml)", event.rawNote)
        assertEquals(1L, event.plantId)

        // Generic neighbor reminders still carry the special "Netter Nachbar" prefix/title.
        val custom = neighbor.copy(id = 10, note = "Nachbarn fragen")
        val customTitle = plannerEvents(listOf(p), listOf(custom), emptyList(), ZoneOffset.UTC).single().title
        assertTrue(customTitle.startsWith("Netter Nachbar"))
        assertTrue(customTitle.contains("Nachbarn fragen"))
        assertEquals("Netter Nachbar", formatPlannerActionTitle(ReminderKind.NEIGHBOR, ""))
        assertEquals("Netter Nachbar", inferCareActionFromText("", ReminderKind.NEIGHBOR))

        assertEquals("Nachbarn Pflanzen gießen fragen", NEIGHBOR_CALENDAR_EVENT_TITLE)
    }

    @Test
    fun note8_11_upcomingDialogProjectsAWholeYearOfWateringsAndEvents() {
        assertEquals(365L, UPCOMING_HORIZON_DAYS)
        val today = 200L
        val futurePlant = plant(id = 1, next = 202, interval = 7, nickname = "Monstera")
        val overduePlant = plant(id = 2, next = 199, interval = 14, nickname = "Überfällig")
        val vacation = VacationEntity(id = 3, startEpochDay = 250, endEpochDay = 260)
        val cutting = ReminderEntity(
            id = 11,
            plantId = 1,
            kind = ReminderKind.CUTTING,
            dueAtEpochMs = utcMsAt(today + 10),
            createdAtEpochMs = 0L,
            note = "Ableger schneiden",
        )
        val neighbor = ReminderEntity(
            id = 12,
            plantId = 1,
            kind = ReminderKind.NEIGHBOR,
            dueAtEpochMs = utcMsAt(today + 20),
            createdAtEpochMs = 0L,
            note = "Netter Nachbar: Monstera (100 ml)",
        )
        val waterReminder = ReminderEntity(
            id = 13,
            plantId = 1,
            kind = ReminderKind.WATER,
            dueAtEpochMs = utcMsAt(today + 2),
            createdAtEpochMs = 0L,
        )
        val events = plannerEvents(
            listOf(futurePlant, overduePlant),
            listOf(waterReminder, cutting, neighbor),
            listOf(vacation),
            ZoneOffset.UTC,
        )
        // WATER reminders are derived separately and must not duplicate as planner events.
        assertTrue(events.none { it.kind == ReminderKind.WATER })

        val entries = upcomingScheduleEntries(
            plants = listOf(futurePlant, overduePlant),
            events = events,
            vacations = listOf(vacation),
            preferredWateringDays = emptySet(),
            todayEpochDay = today,
        )
        assertEquals(52, entries.count { it.kind == ReminderKind.WATER && it.plantId == 1L })
        val overdueEntry = entries.first { it.plantId == 2L }
        assertEquals(today, overdueEntry.epochDay)
        assertTrue(overdueEntry.isOverdue)
        assertTrue(entries.any { it.kind == ReminderKind.CUTTING && it.event?.id == 11L })
        assertTrue(entries.any { it.kind == ReminderKind.NEIGHBOR && it.event?.id == 12L })
        assertTrue(entries.any { it.kind == PLANNER_VACATION && it.event?.id == 3L })
        assertTrue(entries.all { it.epochDay in today..(today + 365) })
        assertEquals(entries.size, entries.map { it.key }.toSet().size)

        // Overdue entries come first, then chronological order.
        val firstFresh = entries.indexOfFirst { !it.isOverdue }
        assertTrue(firstFresh > 0)
        assertTrue(entries.take(firstFresh).all { it.isOverdue })
        assertTrue(entries.drop(firstFresh).none { it.isOverdue })
        for (i in 1 until entries.size) {
            assertTrue(entries[i - 1].epochDay <= entries[i].epochDay)
        }

        // Projected waterings respect preferred watering days across the entire year.
        val monday = LocalDate.of(2027, 1, 4).toEpochDay()
        assertTrue(LocalDate.ofEpochDay(monday).dayOfWeek.value == 1)
        val preferredPlant = plant(id = 7, next = monday, interval = 7, nickname = "Montags")
        val preferredEntries = upcomingScheduleEntries(
            plants = listOf(preferredPlant),
            events = emptyList(),
            vacations = emptyList(),
            preferredWateringDays = setOf(1),
            todayEpochDay = monday - 3L,
        )
        val waterings = preferredEntries.filter { it.kind == ReminderKind.WATER }
        assertTrue(waterings.size > 45)
        assertTrue(
            waterings.all { LocalDate.ofEpochDay(it.epochDay).dayOfWeek.value == 1 },
        )
    }

    @Test
    fun note10_plannerStartsOnNextUpcomingWateringOrEventDay() {
        val today = 200L
        val later = plant(id = 1, next = 205)
        val sooner = plant(id = 2, next = 203)
        assertEquals(203L, initialPlannerSelectedDay(listOf(later, sooner), emptyList(), today))

        // Overdue or due-today plants open on today ("Heute").
        assertEquals(today, initialPlannerSelectedDay(listOf(plant(3, next = 199)), emptyList(), today))
        assertEquals(today, initialPlannerSelectedDay(listOf(plant(4, next = today)), emptyList(), today))

        // No watering due today: earliest future event opens, while overdue events open today.
        val futureEvent = PlannerEvent(
            id = 1,
            kind = ReminderKind.CUTTING,
            title = "Monstera · Abschneidung",
            startEpochDay = 204,
            endEpochDay = 204,
        )
        assertEquals(204L, initialPlannerSelectedDay(listOf(later), listOf(futureEvent), today))
        val overdueEvent = futureEvent.copy(id = 2, startEpochDay = 195, endEpochDay = 195)
        assertEquals(today, initialPlannerSelectedDay(listOf(later), listOf(overdueEvent), today))

        // Active vacation opens today; empty state falls back to today.
        val activeVacation = PlannerEvent(
            id = 3,
            kind = PLANNER_VACATION,
            title = "Urlaub",
            startEpochDay = 190,
            endEpochDay = 205,
        )
        assertEquals(today, initialPlannerSelectedDay(listOf(later), listOf(activeVacation), today))
        assertEquals(today, initialPlannerSelectedDay(emptyList(), emptyList(), today))
    }

    @Test
    fun note9_neighborAndPlannerEventsExposeRawNoteForEditableDialog() {
        val p = plant(id = 1, next = 105, nickname = "Monstera")
        val cutting = ReminderEntity(
            id = 21,
            plantId = 1,
            kind = ReminderKind.CUTTING,
            dueAtEpochMs = utcMsAt(106),
            createdAtEpochMs = 0L,
            note = "Ableger schneiden",
        )
        val event = plannerEvents(listOf(p), listOf(cutting), emptyList(), ZoneOffset.UTC).single()
        // A concrete custom note is kept verbatim and also preserved as rawNote for editing.
        assertEquals("Monstera · Ableger schneiden", event.title)
        assertEquals("Ableger schneiden", event.rawNote)
        assertEquals(106L, event.startEpochDay)
    }

    @Test
    fun note12_13_hausmeisterSpeedDialOrderAndBubbleTouchTargets() {
        // Bottom-to-top order exactly as requested.
        assertEquals(
            listOf("Teilen", "Exportieren", "Vorschau", "Leeren"),
            HAUSMEISTER_SPEED_DIAL_BOTTOM_TO_TOP.map { it.label },
        )
        // Visual top-to-bottom is the reverse: Leeren, Vorschau, Exportieren, Teilen.
        assertEquals(
            listOf("Leeren", "Vorschau", "Exportieren", "Teilen"),
            HAUSMEISTER_SPEED_DIAL_BOTTOM_TO_TOP.asReversed().map { it.label },
        )

        // Bubble edit/delete targets grew from 16 dp by 3 mm on S24 -> 32.5 dp.
        assertEquals(32.5f, HAUSMEISTER_BUBBLE_ACTION_SIZE_DP, 0.001f)
        val growthMm = (HAUSMEISTER_BUBBLE_ACTION_SIZE_DP - 16f) / S24_DP_PER_MM
        assertEquals(3f, growthMm, 0.05f)
    }
}
