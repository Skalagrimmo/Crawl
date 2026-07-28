package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Custom CRT Shader & Scanline Overlay Composable.
 * Applies authentic retro CRT cathode-ray tube effects:
 * - Horizontal scanlines
 * - Vertical aperture shadow mask
 * - Rolling CRT electron beam sweep
 * - Screen voltage frame micro-flicker
 * - Convex glass lens vignette shadow
 * - Outer phosphor glass reflection frame
 */
@Composable
fun CrtTerminalOverlay(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    flickerEnabled: Boolean = true,
    scanlineSpacingDp: Float = 3.5f,
    content: @Composable () -> Unit
) {
    if (!enabled) {
        Box(modifier = modifier) {
            content()
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "CrtShaderTransition")

    // Rolling CRT Electron Beam Sweep (Top to Bottom)
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CrtBeamSweep"
    )

    // Micro-flicker voltage oscillation
    val flickerCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f, // 2 * PI
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 180, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CrtFlickerCycle"
    )

    // Slow ambient breathing pulse
    val breathingPulse by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CrtBreathingPulse"
    )

    // Calculate dynamic flicker alpha
    val flickerAlpha = if (flickerEnabled) {
        val baseFlicker = (sin(flickerCycle * 3f) * 0.015f) + (sin(flickerCycle * 7f) * 0.01f)
        (0.025f + baseFlicker).coerceIn(0.005f, 0.06f)
    } else {
        0.015f
    }

    Box(modifier = modifier) {
        // Base Content
        content()

        // CRT Shader Overlay Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val scanlineStep = scanlineSpacingDp.dp.toPx()

            // 1. Horizontal Scanlines
            val scanlineColor = Color.Black.copy(alpha = 0.22f)
            var y = 0f
            while (y < h) {
                drawLine(
                    color = scanlineColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.2f
                )
                y += scanlineStep
            }

            // 2. Aperture Shadow Mask (Vertical Subpixel Grid)
            val apertureColor = Color.Black.copy(alpha = 0.08f)
            var x = 0f
            val apertureStep = 3.dp.toPx()
            while (x < w) {
                drawLine(
                    color = apertureColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 0.8f
                )
                x += apertureStep
            }

            // 3. Rolling CRT Beam Sweep Line & Phosphor Glow Tail
            val beamY = beamProgress * (h + 80f) - 40f
            if (beamY in -50f..(h + 50f)) {
                val tailHeight = 45.dp.toPx()
                val tailTop = (beamY - tailHeight).coerceAtLeast(0f)
                val tailLength = (beamY - tailTop).coerceAtLeast(1f)

                // Beam Glow Tail
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f * breathingPulse),
                            Color.White.copy(alpha = 0.18f * breathingPulse)
                        ),
                        startY = tailTop,
                        endY = beamY
                    ),
                    topLeft = Offset(0f, tailTop),
                    size = Size(w, tailLength)
                )

                // Leading Beam Sweep Line
                drawLine(
                    color = Color.White.copy(alpha = 0.35f * breathingPulse),
                    start = Offset(0f, beamY),
                    end = Offset(w, beamY),
                    strokeWidth = 2f
                )
            }

            // 4. CRT Glass Lens Convex Vignette (Dark Outer Corners)
            val maxRadius = kotlin.math.hypot(w / 2f, h / 2f)
            if (maxRadius > 0f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.15f),
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.75f)
                        ),
                        center = Offset(w / 2f, h / 2f),
                        radius = maxRadius * 0.95f
                    ),
                    topLeft = Offset.Zero,
                    size = size
                )
            }

            // 5. Voltage Flicker Overlay Layer
            if (flickerAlpha > 0f) {
                drawRect(
                    color = Color.Black.copy(alpha = flickerAlpha),
                    topLeft = Offset.Zero,
                    size = size
                )
            }

            // 6. CRT Phosphor Tube Glass Curved Inner Reflection Border
            val innerBorderPad = 2.dp.toPx()
            drawRect(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(innerBorderPad, innerBorderPad),
                size = Size(w - innerBorderPad * 2f, h - innerBorderPad * 2f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}
