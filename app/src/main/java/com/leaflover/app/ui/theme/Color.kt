package com.leaflover.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
data class LeafLoverPalette(
    val bg: Color,
    val bgDeep: Color,
    val header: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val card: Color,
    val cardBorder: Color,
    val divider: Color,
    val gold: Color,
    val goldBright: Color,
    val goldDeep: Color,
    val goldMuted: Color,
    val onGold: Color,
    val cream: Color,
    val creamMuted: Color,
    val sage: Color,
    val sageDim: Color,
    val leafGreen: Color,
    val chipGreenBg: Color,
    val chipGreenText: Color,
    val chipAmberBg: Color,
    val chipAmberText: Color,
    val chatUserBubble: Color,
    val chatPlantBubble: Color,
    val danger: Color,
    val dangerBg: Color,
)

enum class AppThemeId(
    val key: String,
    val title: String,
    val subtitle: String,
    val isLight: Boolean,
    val palette: LeafLoverPalette,
) {
    BOTANICAL_FOREST(
        key = "botanical_forest",
        title = "Botanical Forest",
        subtitle = "Dunkles Tannengrün & warmes Gold",
        isLight = false,
        palette = LeafLoverPalette(
            bg = Color(0xFF0B1713),
            bgDeep = Color(0xFF08120F),
            header = Color(0xFF0E1E18),
            surface = Color(0xFF11231C),
            surfaceHigh = Color(0xFF172E25),
            card = Color(0xFF13261F),
            cardBorder = Color(0xFF2A4438),
            divider = Color(0xFF22392F),
            gold = Color(0xFFD8B36B),
            goldBright = Color(0xFFEDD09A),
            goldDeep = Color(0xFFB58E4C),
            goldMuted = Color(0xFF7A6644),
            onGold = Color(0xFF1A2418),
            cream = Color(0xFFF4F1E7),
            creamMuted = Color(0xFFD9D5C9),
            sage = Color(0xFFA3B1A8),
            sageDim = Color(0xFF7C8F85),
            leafGreen = Color(0xFF73AB8E),
            chipGreenBg = Color(0xFF1F3A2D),
            chipGreenText = Color(0xFF93C9A8),
            chipAmberBg = Color(0xFF3A3121),
            chipAmberText = Color(0xFFE4BE77),
            chatUserBubble = Color(0xFF2C4639),
            chatPlantBubble = Color(0xFF172C24),
            danger = Color(0xFFE58C7B),
            dangerBg = Color(0xFF3B211D),
        ),
    ),
    MIDNIGHT_MOSS(
        key = "midnight_moss",
        title = "Midnight Moss",
        subtitle = "Tiefes Waldmoor & warmes Kupfer",
        isLight = false,
        palette = LeafLoverPalette(
            bg = Color(0xFF0E1311),
            bgDeep = Color(0xFF090D0B),
            header = Color(0xFF131A17),
            surface = Color(0xFF17201C),
            surfaceHigh = Color(0xFF1F2B25),
            card = Color(0xFF1A241F),
            cardBorder = Color(0xFF324339),
            divider = Color(0xFF27352D),
            gold = Color(0xFFD9956A),
            goldBright = Color(0xFFF0B791),
            goldDeep = Color(0xFFB3744D),
            goldMuted = Color(0xFF7B5742),
            onGold = Color(0xFF1D1510),
            cream = Color(0xFFF5EFE7),
            creamMuted = Color(0xFFD9D0C5),
            sage = Color(0xFFA8B4AA),
            sageDim = Color(0xFF7F8E82),
            leafGreen = Color(0xFF7FB38A),
            chipGreenBg = Color(0xFF213628),
            chipGreenText = Color(0xFF9CD0A8),
            chipAmberBg = Color(0xFF3C2B20),
            chipAmberText = Color(0xFFEDA97E),
            chatUserBubble = Color(0xFF2C3B31),
            chatPlantBubble = Color(0xFF19241E),
            danger = Color(0xFFE8867A),
            dangerBg = Color(0xFF3D211E),
        ),
    ),
    TERRACOTTA_ATELIER(
        key = "terracotta_atelier",
        title = "Terracotta Atelier",
        subtitle = "Dunkler Ton, Espresso & Bernstein",
        isLight = false,
        palette = LeafLoverPalette(
            bg = Color(0xFF17110E),
            bgDeep = Color(0xFF110C09),
            header = Color(0xFF1F1713),
            surface = Color(0xFF241B16),
            surfaceHigh = Color(0xFF2E231D),
            card = Color(0xFF281E18),
            cardBorder = Color(0xFF47372D),
            divider = Color(0xFF3A2C24),
            gold = Color(0xFFE39E68),
            goldBright = Color(0xFFF5BE92),
            goldDeep = Color(0xFFBC7946),
            goldMuted = Color(0xFF82593B),
            onGold = Color(0xFF21140C),
            cream = Color(0xFFF7EFE6),
            creamMuted = Color(0xFFDCCFC2),
            sage = Color(0xFFB8ACA0),
            sageDim = Color(0xFF8F8276),
            leafGreen = Color(0xFF82B389),
            chipGreenBg = Color(0xFF243526),
            chipGreenText = Color(0xFFA2CFA6),
            chipAmberBg = Color(0xFF432D1F),
            chipAmberText = Color(0xFFF0B482),
            chatUserBubble = Color(0xFF3D2C22),
            chatPlantBubble = Color(0xFF261C17),
            danger = Color(0xFFEB877B),
            dangerBg = Color(0xFF42211D),
        ),
    ),
    NORDIC_SAGE(
        key = "nordic_sage",
        title = "Nordic Eucalyptus",
        subtitle = "Tiefes Fjord-Petrol & Salbei-Silber",
        isLight = false,
        palette = LeafLoverPalette(
            bg = Color(0xFF0B1519),
            bgDeep = Color(0xFF070F12),
            header = Color(0xFF0F1D22),
            surface = Color(0xFF13242B),
            surfaceHigh = Color(0xFF1A3039),
            card = Color(0xFF152830),
            cardBorder = Color(0xFF2B4954),
            divider = Color(0xFF213B45),
            gold = Color(0xFFC5D6A8),
            goldBright = Color(0xFFDEECC4),
            goldDeep = Color(0xFF9CB07E),
            goldMuted = Color(0xFF6B7B58),
            onGold = Color(0xFF131D14),
            cream = Color(0xFFEEF4F3),
            creamMuted = Color(0xFFC9D6D5),
            sage = Color(0xFF98B0B5),
            sageDim = Color(0xFF708B91),
            leafGreen = Color(0xFF72C2A8),
            chipGreenBg = Color(0xFF193B36),
            chipGreenText = Color(0xFF96DEC6),
            chipAmberBg = Color(0xFF353724),
            chipAmberText = Color(0xFFDCE4A4),
            chatUserBubble = Color(0xFF213F47),
            chatPlantBubble = Color(0xFF152930),
            danger = Color(0xFFEA8E84),
            dangerBg = Color(0xFF3C2223),
        ),
    ),
    ORCHID_TWILIGHT(
        key = "orchid_twilight",
        title = "Orchid Twilight",
        subtitle = "Nacht-Orchidee & warmes Roségold",
        isLight = false,
        palette = LeafLoverPalette(
            bg = Color(0xFF140F17),
            bgDeep = Color(0xFF0E0A11),
            header = Color(0xFF1B1420),
            surface = Color(0xFF201826),
            surfaceHigh = Color(0xFF2A2032),
            card = Color(0xFF231A29),
            cardBorder = Color(0xFF42334D),
            divider = Color(0xFF34273D),
            gold = Color(0xFFE1B19B),
            goldBright = Color(0xFFF4CEBC),
            goldDeep = Color(0xFFBA8A75),
            goldMuted = Color(0xFF815F52),
            onGold = Color(0xFF1F1418),
            cream = Color(0xFFF6F0F5),
            creamMuted = Color(0xFFD8CED7),
            sage = Color(0xFFB0A3B5),
            sageDim = Color(0xFF877A8D),
            leafGreen = Color(0xFF84B89B),
            chipGreenBg = Color(0xFF1F362C),
            chipGreenText = Color(0xFFA0D4B7),
            chipAmberBg = Color(0xFF3E2C2D),
            chipAmberText = Color(0xFFF0BCA6),
            chatUserBubble = Color(0xFF372740),
            chatPlantBubble = Color(0xFF221928),
            danger = Color(0xFFEF8B88),
            dangerBg = Color(0xFF422126),
        ),
    ),
    SUNLIT_GREENHOUSE(
        key = "sunlit_greenhouse",
        title = "Sunlit Greenhouse",
        subtitle = "Helles Gewächshaus-Leinen & Waldgrün",
        isLight = true,
        palette = LeafLoverPalette(
            bg = Color(0xFFF4F1E6),
            bgDeep = Color(0xFFE9E4D5),
            header = Color(0xFFECE7D8),
            surface = Color(0xFFFAF8F2),
            surfaceHigh = Color(0xFFFFFFFF),
            card = Color(0xFFFCFBF7),
            cardBorder = Color(0xFFD5CEBC),
            divider = Color(0xFFDFD9C9),
            gold = Color(0xFF2E6B4F),
            goldBright = Color(0xFF21543D),
            goldDeep = Color(0xFF1D4734),
            goldMuted = Color(0xFF6B8E7B),
            onGold = Color(0xFFFAF8F2),
            cream = Color(0xFF1B2B22),
            creamMuted = Color(0xFF3A4D42),
            sage = Color(0xFF53695C),
            sageDim = Color(0xFF778B7E),
            leafGreen = Color(0xFF3A7D5C),
            chipGreenBg = Color(0xFFDCEEE2),
            chipGreenText = Color(0xFF1E563B),
            chipAmberBg = Color(0xFFF4E4C5),
            chipAmberText = Color(0xFF805414),
            chatUserBubble = Color(0xFFDCEAD9),
            chatPlantBubble = Color(0xFFFFFFFF),
            danger = Color(0xFFC44536),
            dangerBg = Color(0xFFFCE4E1),
        ),
    );

    companion object {
        fun fromKey(key: String?): AppThemeId =
            entries.firstOrNull { it.key == key } ?: BOTANICAL_FOREST
    }
}

internal var ActivePalette: LeafLoverPalette by mutableStateOf(AppThemeId.BOTANICAL_FOREST.palette)

val ForestBg: Color get() = ActivePalette.bg
val ForestBgDeep: Color get() = ActivePalette.bgDeep
val ForestHeader: Color get() = ActivePalette.header
val ForestSurface: Color get() = ActivePalette.surface
val ForestSurfaceHigh: Color get() = ActivePalette.surfaceHigh
val ForestCard: Color get() = ActivePalette.card
val ForestCardBorder: Color get() = ActivePalette.cardBorder
val ForestDivider: Color get() = ActivePalette.divider

val Gold: Color get() = ActivePalette.gold
val GoldBright: Color get() = ActivePalette.goldBright
val GoldDeep: Color get() = ActivePalette.goldDeep
val GoldMuted: Color get() = ActivePalette.goldMuted
val OnGold: Color get() = ActivePalette.onGold

val Cream: Color get() = ActivePalette.cream
val CreamMuted: Color get() = ActivePalette.creamMuted
val Sage: Color get() = ActivePalette.sage
val SageDim: Color get() = ActivePalette.sageDim

val LeafGreen: Color get() = ActivePalette.leafGreen
val ChipGreenBg: Color get() = ActivePalette.chipGreenBg
val ChipGreenText: Color get() = ActivePalette.chipGreenText
val ChipAmberBg: Color get() = ActivePalette.chipAmberBg
val ChipAmberText: Color get() = ActivePalette.chipAmberText

val ChatUserBubble: Color get() = ActivePalette.chatUserBubble
val ChatPlantBubble: Color get() = ActivePalette.chatPlantBubble
val Danger: Color get() = ActivePalette.danger
val DangerBg: Color get() = ActivePalette.dangerBg

/** Slightly lighter green than the header for the unobtrusive settings gear. */
fun settingsGearTint(header: Color, leafGreen: Color): Color = lerp(header, leafGreen, 0.55f)

/** Dedicated industrial service-room palette for the Backroom console. */
object IndustrialColors {
    val Bg = Color(0xFF101317)
    val BgDeep = Color(0xFF0A0C0F)
    val Header = Color(0xFF161A20)
    val Panel = Color(0xFF1B2027)
    val PanelHigh = Color(0xFF232A33)
    val Border = Color(0xFF343E4B)
    val Divider = Color(0xFF28303B)
    val Amber = Color(0xFFF5A623)
    val AmberBright = Color(0xFFFFC14D)
    val AmberBg = Color(0xFF332611)
    val OnAmber = Color(0xFF15120A)
    val Text = Color(0xFFE6ECF2)
    val TextMuted = Color(0xFF93A1B2)
    val TextDim = Color(0xFF667486)
    val LedGreen = Color(0xFF4ADE80)
    val LedGreenBg = Color(0xFF142E20)
    val AlertRed = Color(0xFFF87171)
    val AlertRedBg = Color(0xFF35191A)
    val SteelBlue = Color(0xFF60A5FA)
}
