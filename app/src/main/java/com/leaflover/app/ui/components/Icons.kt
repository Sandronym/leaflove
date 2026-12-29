package com.leaflover.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Lucide "stethoscope" (ISC license); the Material icon set has none. */
val StethoscopeIcon: ImageVector by lazy {
    val builder = ImageVector.Builder(
        name = "Stethoscope",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    listOf(
        "M11 2v2",
        "M5 2v2",
        "M5 3H4a2 2 0 0 0-2 2v4a6 6 0 0 0 12 0V5a2 2 0 0 0-2-2h-1",
        "M8 15a6 6 0 0 0 12 0v-3",
        "M22 10a2 2 0 1 1-4 0a2 2 0 1 1 4 0",
    ).forEach { path ->
        builder.addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    builder.build()
}

/** Custom minimalist watering can icon (matching Lucide 24x24 1.8 stroke style). */
val WateringCanIcon: ImageVector by lazy {
    val builder = ImageVector.Builder(
        name = "WateringCan",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    listOf(
        // Can body
        "M7 11h10a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2v-7Z",
        // Top & rear handle
        "M9 11V8a3.5 3.5 0 0 1 3.5-3.5h2A3.5 3.5 0 0 1 18 8v3",
        "M19 13h1.5a1.5 1.5 0 0 1 0 3H19",
        // Spout reaching left-up
        "M7 14L3.2 9.2",
        "M7 17.2L2.4 11.4",
        // Rose / shower head
        "M1.8 10.6l2.2-2.2",
    ).forEach { path ->
        builder.addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    builder.build()
}
