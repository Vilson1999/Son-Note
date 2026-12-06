package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.ui.draw.shadow

val LocalWaterDropUiEnabled = staticCompositionLocalOf { true }

private fun Outline.toWaterDropPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
}

/**
 * Draws a rich translucent liquid water-drop finish with curved top meniscus specular dome,
 * inner caustic light refraction, and a beveled glass rim.
 */
fun Modifier.waterDropGlass(
    enabled: Boolean,
    shape: Shape,
    tintColor: Color,
    isDark: Boolean,
    borderWidth: Dp = 1.dp,
    tintAlpha: Float = if (isDark) 0.42f else 0.78f,
    showLightEffects: Boolean = true
): Modifier {
    if (!enabled) return this
    return this.drawWithContent {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            drawContent()
            return@drawWithContent
        }

        val outline = shape.createOutline(size, layoutDirection, this)
        val path = outline.toWaterDropPath()

        val resolvedAlpha = if (isDark) {
            tintAlpha.coerceIn(0.26f, 0.86f)
        } else {
            tintAlpha.coerceIn(0.45f, 0.90f)
        }

        clipPath(path) {
            if (showLightEffects) {
                val topTint = tintColor.copy(alpha = (resolvedAlpha + if (isDark) 0.06f else 0.08f).coerceAtMost(0.94f))
                val midTint = tintColor.copy(alpha = resolvedAlpha)
                val bottomTint = tintColor.copy(alpha = (resolvedAlpha - 0.10f).coerceAtLeast(0.20f))

                // 1. Translucent liquid base body gradient
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        0.0f to topTint,
                        0.55f to midTint,
                        1.0f to bottomTint
                    )
                )

                // 2. Soft internal liquid caustic glow near bottom-right meniscus
                val minDim = minOf(w, h)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.34f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.62f, h * 0.84f),
                        radius = (minDim * 0.78f).coerceAtLeast(1f)
                    ),
                    center = Offset(w * 0.62f, h * 0.84f),
                    radius = (minDim * 0.78f).coerceAtLeast(1f)
                )

                // 3. Top convex dome sheen
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.28f else 0.56f),
                            Color.White.copy(alpha = if (isDark) 0.06f else 0.12f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.56f
                    )
                )

                // 4. Crisp upper-left water droplet specular glint
                val glintRadius = (minDim * 0.42f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.38f else 0.72f),
                            Color.White.copy(alpha = if (isDark) 0.10f else 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.28f, h * 0.20f),
                        radius = glintRadius
                    ),
                    center = Offset(w * 0.28f, h * 0.20f),
                    radius = glintRadius
                )
            } else {
                drawPath(
                    path = path,
                    color = tintColor.copy(alpha = resolvedAlpha)
                )
            }
        }

        drawContent()

        // 5. Crisp glass rim stroke
        val strokePx = borderWidth.toPx()
        if (showLightEffects) {
            val rimBrush = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = 0.52f),
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.28f)
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.62f)
                    )
                },
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
            drawPath(
                path = path,
                brush = rimBrush,
                style = Stroke(width = strokePx)
            )
        } else {
            val cleanRimColor = if (isDark) {
                Color.White.copy(alpha = 0.22f)
            } else {
                Color.White.copy(alpha = 0.55f)
            }
            drawPath(
                path = path,
                color = cleanRimColor,
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Adds a glossy convex water-drop dome sheen, droplet glint, and refractive glass rim on app icon logos.
 */
fun Modifier.waterDropIconRim(
    enabled: Boolean,
    shape: Shape = CircleShape,
    isDark: Boolean,
    borderWidth: Dp = 1.5.dp
): Modifier {
    if (!enabled) return this
    return this.drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithContent

        val outline = shape.createOutline(size, layoutDirection, this)
        val path = outline.toWaterDropPath()
        val minDim = minOf(w, h)

        clipPath(path) {
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.26f else 0.34f),
                        Color.White.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = h * 0.48f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.42f else 0.52f),
                        Color.White.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.27f, h * 0.22f),
                    radius = (minDim * 0.38f).coerceAtLeast(1f)
                ),
                center = Offset(w * 0.27f, h * 0.22f),
                radius = (minDim * 0.38f).coerceAtLeast(1f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.16f else 0.24f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.68f, h * 0.84f),
                    radius = (minDim * 0.55f).coerceAtLeast(1f)
                ),
                center = Offset(w * 0.68f, h * 0.84f),
                radius = (minDim * 0.55f).coerceAtLeast(1f)
            )
        }

        val rimBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.62f else 0.82f),
                Color.White.copy(alpha = if (isDark) 0.18f else 0.30f),
                Color.White.copy(alpha = if (isDark) 0.42f else 0.58f)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        drawOutline(
            outline = outline,
            brush = rimBrush,
            style = Stroke(width = borderWidth.toPx())
        )
    }
}

@Composable
fun WaterDropIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    waterDropEnabled: Boolean = LocalWaterDropUiEnabled.current,
    visualSize: Dp = 40.dp,
    touchSize: Dp = 48.dp,
    shape: Shape = CircleShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shadowElevation: Dp = 4.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedShadow = if (waterDropEnabled) shadowElevation else 0.dp

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = touchSize, minHeight = touchSize)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = touchSize / 2),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .then(
                    if (resolvedShadow > 0.dp) {
                        Modifier.shadow(
                            elevation = resolvedShadow,
                            shape = shape,
                            clip = false,
                            ambientColor = containerColor.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.25f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .then(
                    if (waterDropEnabled) {
                        Modifier.waterDropGlass(
                            enabled = true,
                            shape = shape,
                            tintColor = containerColor,
                            isDark = isDark,
                            borderWidth = 1.dp,
                            tintAlpha = if (isDark) 0.48f else 0.78f
                        )
                    } else {
                        Modifier.background(containerColor)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

@Composable
fun WaterDropIconBadge(
    modifier: Modifier = Modifier,
    waterDropEnabled: Boolean = LocalWaterDropUiEnabled.current,
    shape: Shape = RoundedCornerShape(12.dp),
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (waterDropEnabled) {
                    Modifier.waterDropGlass(
                        enabled = true,
                        shape = shape,
                        tintColor = containerColor,
                        isDark = isDark,
                        borderWidth = 1.dp,
                        tintAlpha = if (isDark) 0.58f else 0.84f
                    )
                } else {
                    Modifier.background(containerColor)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun WaterDropPillSurface(
    modifier: Modifier = Modifier,
    waterDropEnabled: Boolean = LocalWaterDropUiEnabled.current,
    shape: Shape = RoundedCornerShape(50),
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    shadowElevation: Dp = 3.dp,
    borderWidth: Dp = 1.dp,
    tintAlpha: Float? = null,
    showLightEffects: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val resolvedAlpha = tintAlpha ?: if (isDark) 0.56f else 0.84f
    val resolvedShadow = if (waterDropEnabled) shadowElevation else 0.dp

    Box(
        modifier = modifier
            .then(
                if (resolvedShadow > 0.dp) {
                    Modifier.shadow(
                        elevation = resolvedShadow,
                        shape = shape,
                        clip = false,
                        ambientColor = containerColor.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.25f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .then(
                if (waterDropEnabled) {
                    Modifier.waterDropGlass(
                        enabled = true,
                        shape = shape,
                        tintColor = containerColor,
                        isDark = isDark,
                        borderWidth = borderWidth,
                        tintAlpha = resolvedAlpha,
                        showLightEffects = showLightEffects
                    )
                } else {
                    Modifier.background(containerColor)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun MaterialAppBackground(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val baseColor = if (enabled) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.background
    }
    val primaryWash = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    val tertiaryWash = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.34f)
    val secondaryWash = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .then(
                if (enabled) {
                    Modifier.drawBehind {
                        val width = size.width
                        val height = size.height
                        if (width > 0f && height > 0f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(primaryWash, Color.Transparent),
                                    center = Offset(width * 0.9f, height * 0.08f),
                                    radius = width * 0.78f
                                ),
                                radius = width * 0.78f,
                                center = Offset(width * 0.9f, height * 0.08f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(tertiaryWash, Color.Transparent),
                                    center = Offset(width * 0.1f, height * 0.45f),
                                    radius = width * 0.68f
                                ),
                                radius = width * 0.68f,
                                center = Offset(width * 0.1f, height * 0.45f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(secondaryWash, Color.Transparent),
                                    center = Offset(width * 0.8f, height * 0.92f),
                                    radius = width * 0.72f
                                ),
                                radius = width * 0.72f,
                                center = Offset(width * 0.8f, height * 0.92f)
                            )
                        }
                    }
                } else {
                    Modifier
                }
            ),
        content = content
    )
}
