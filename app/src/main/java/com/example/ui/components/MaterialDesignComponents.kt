package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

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
