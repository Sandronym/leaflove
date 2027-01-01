package com.leaflover.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WaterDrop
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
 * Water action glyph shared by floating detail buttons, planner overlays and
 * watering controls. Uses the same Material Outlined family as the other
 * floating-button icons so stroke weight and silhouette match exactly.
 */
val WateringCanIcon: ImageVector by lazy { Icons.Outlined.WaterDrop }
