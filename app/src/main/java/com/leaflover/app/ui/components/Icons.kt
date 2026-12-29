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

/**
 * Crisp, immediately recognizable water drop icon with subtle inner highlight
 * (replaces the thin watering-can glyph that was hard to read at small sizes).
 */
val WateringCanIcon: ImageVector by lazy {
    val builder = ImageVector.Builder(
        name = "WaterDropIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    // Bold clean droplet outline
    builder.addPath(
        pathData = addPathNodes("M12 2.6C12 2.6 5.4 10.1 5.4 14.8a6.6 6.6 0 0 0 13.2 0C18.6 10.1 12 2.6 12 2.6Z"),
        fill = SolidColor(Color.Black),
        fillAlpha = 0.22f,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.1f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
    // Crisp specular shine arc inside droplet
    builder.addPath(
        pathData = addPathNodes("M9.2 14.6a2.9 2.9 0 0 0 2.6 2.9"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.9f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
    builder.build()
}
