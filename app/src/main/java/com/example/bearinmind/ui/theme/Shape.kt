package com.example.bearinmind.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Fixed shapes from the Expressive mockups, beyond the five [Shapes] slots. */
object BearShapes {
    /** Reminder rows. */
    val Row = RoundedCornerShape(24.dp)
    /** Cards, text fields, friend tiles. */
    val Card = RoundedCornerShape(28.dp)
    /** The "Next up" and friend-code hero cards. */
    val Hero = RoundedCornerShape(36.dp)
    /** Small icon tiles in settings rows. */
    val Squircle = RoundedCornerShape(14.dp)
}

/** Expressive polygons for avatars and decoration, used in turn so friends look different. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val AvatarPolygons = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.SoftBurst,
)
