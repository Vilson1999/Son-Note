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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

val LocalWaterDropUiEnabled = staticCompositionLocalOf { true }

private fun Outline.toWaterDropPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
}

/**
 * Draws a translucent liquid Water Drop finish (tinted refractive body, upper-left dome highlight,
 * crisp droplet glint, lower caustic bounce glow, and luminous glass rim) strictly on icons & pills.
 */
fun Modifier.waterDropGlass(
    enabled: Boolean,
    shape: Shape,
    tintColor: Color,
    isDark: Boolean,
    borderWidth: Dp = 1.dp,
    tintAlpha: Float = if (isDark) 0.34f else 0.72f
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

        clipPath(path) {
            // Translucent liquid droplet body
            val topTint = if (isDark) {
                tintColor.copy(alpha = (tintAlpha * 0.92f).coerceIn(0.18f, 0.78f))
            } else {
                tintColor.copy(alpha = (tintAlpha * 0.95f).coerceIn(0.28f, 0.88f))
            }
            val bottomTint = if (isDark) {
                tintColor.copy(alpha = (tintAlpha * 1.18f).coerceIn(0.24f, 0.92f))
            } else {
                tintColor.copy(alpha = (tintAlpha * 1.05f).coerceIn(0.35f, 0.95f))
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(topTint, bottomTint)
                )
            )

            // Soft upper dome sheen for liquid depth
            val domeCenter = Offset(w * 0.32f, h * 0.18f)
            val domeRadius = maxOf(w, h) * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.24f else 0.62f),
                        Color.White.copy(alpha = if (isDark) 0.06f else 0.14f),
                        Color.Transparent
                    ),
                    center = domeCenter,
                    radius = domeRadius
                ),
                center = domeCenter,
                radius = domeRadius
            )

            // Subtle lower caustic bounce glow inside the droplet
            val causticCenter = Offset(w * 0.72f, h * 0.88f)
            val causticRadius = maxOf(w, h) * 0.56f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.16f else 0.42f),
                        Color.Transparent
                    ),
                    center = causticCenter,
                    radius = causticRadius
                ),
                center = causticCenter,
                radius = causticRadius
            )
        }

        drawContent()

        // Crisp refractive glass rim + subtle top-left specular droplet glint
        val strokePx = borderWidth.toPx()
        val rimBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.42f else 0.88f),
                tintColor.copy(alpha = if (isDark) 0.32f else 0.45f),
                Color.White.copy(alpha = if (isDark) 0.18f else 0.52f)
            )
        )
        drawPath(
            path = path,
            brush = rimBrush,
            style = Stroke(width = strokePx)
        )

        val glintW = (minOf(w, h) * 0.26f).coerceIn(3f, 14f)
        val glintH = (minOf(w, h) * 0.12f).coerceIn(1.5f, 6f)
        drawRoundRect(
            color = Color.White.copy(alpha = if (isDark) 0.46f else 0.78f),
            topLeft = Offset(
                x = (w * 0.18f).coerceAtLeast(strokePx * 2f),
                y = (h * 0.13f).coerceAtLeast(strokePx * 2f)
            ),
            size = Size(glintW, glintH),
            cornerRadius = CornerRadius(glintH / 2f, glintH / 2f)
        )
    }
}

/**
 * Adds a delicate liquid glass rim & specular dome highlight on top of an image/logo icon.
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

        clipPath(path) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.20f else 0.36f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.28f, h * 0.16f),
                    radius = maxOf(w, h) * 0.58f
                ),
                center = Offset(w * 0.28f, h * 0.16f),
                radius = maxOf(w, h) * 0.58f
            )
        }

        drawOutline(
            outline = outline,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.55f else 0.90f),
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.28f),
                    Color.White.copy(alpha = if (isDark) 0.32f else 0.62f)
                )
            ),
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
    shadowElevation: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }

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
                    if (waterDropEnabled && shadowElevation > 0.dp) {
                        Modifier.shadow(
                            elevation = shadowElevation,
                            shape = shape,
                            ambientColor = containerColor.copy(alpha = 0.25f),
                            spotColor = containerColor.copy(alpha = 0.28f)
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
                            tintAlpha = if (isDark) 0.42f else 0.80f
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
                        tintAlpha = if (isDark) 0.58f else 0.88f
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
    shadowElevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    tintAlpha: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val resolvedAlpha = tintAlpha ?: if (isDark) 0.56f else 0.86f

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        ambientColor = containerColor.copy(alpha = 0.30f),
                        spotColor = containerColor.copy(alpha = 0.35f)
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
                        tintAlpha = resolvedAlpha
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
