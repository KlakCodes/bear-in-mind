package com.example.bearinmind.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.example.bearinmind.ui.theme.AvatarPolygons

// Small Expressive building blocks, copied from RecipeBox's ui/components/ExpressiveComponents.kt.

/** A decorative polygon (Sunny, Cookie…) filled with [color], optionally rotated, with content upright on top. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DecorShape(
    polygon: RoundedPolygon,
    color: Color,
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .matchParentSize()
                .rotate(rotation)
                .background(color, polygon.toShape()),
        )
        content()
    }
}

/** 48dp icon button on surfaceContainerHigh, for back and delete. */
@Composable
fun TonalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        shape = shape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

/** A friend's initial on an Expressive polygon. [index] picks the polygon so friends look different. */
@Composable
fun PolygonAvatar(
    name: String,
    index: Int,
    containerColor: Color,
    contentColor: Color,
    size: Dp,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    DecorShape(
        polygon = AvatarPolygons[index.mod(AvatarPolygons.size)],
        color = containerColor,
        modifier = modifier.size(size),
    ) {
        Text(initialOf(name), style = style, color = contentColor)
    }
}

/** A plain initial in a circle, for small chips. */
@Composable
fun InitialDot(name: String, size: Dp, style: TextStyle, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initialOf(name), style = style, color = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

fun initialOf(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
