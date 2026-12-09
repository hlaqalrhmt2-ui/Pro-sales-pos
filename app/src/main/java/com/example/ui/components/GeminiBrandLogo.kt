package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Authentic 4-pointed curved Google Gemini brand sparkle mark.
 * Use [monochromeColor] when placing inside a colored pill or gradient container,
 * or leave null to render Gemini's full signature blue-cyan-purple-rose gradient.
 */
@Composable
fun GeminiBrandLogo(
    size: Dp = 20.dp,
    monochromeColor: Color? = null,
    contentDescriptionText: String? = "شعار جيميناي",
    modifier: Modifier = Modifier
) {
    val semanticsModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Canvas(
        modifier = semanticsModifier.size(size)
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val pad = w * 0.04f

        // Smooth concave 4-point Gemini sparkle curves
        val path = Path().apply {
            moveTo(cx, pad)
            cubicTo(
                cx + w * 0.03f, cy - h * 0.25f,
                cx + w * 0.25f, cy - h * 0.03f,
                w - pad, cy
            )
            cubicTo(
                cx + w * 0.25f, cy + h * 0.03f,
                cx + w * 0.03f, cy + h * 0.25f,
                cx, h - pad
            )
            cubicTo(
                cx - w * 0.03f, cy + h * 0.25f,
                cx - w * 0.25f, cy + h * 0.03f,
                pad, cy
            )
            cubicTo(
                cx - w * 0.25f, cy - h * 0.03f,
                cx - w * 0.03f, cy - h * 0.25f,
                cx, pad
            )
            close()
        }

        if (monochromeColor != null) {
            drawPath(path = path, color = monochromeColor)
        } else {
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1BA1E3),
                        Color(0xFF4285F4),
                        Color(0xFF9B72CB),
                        Color(0xFFD96570)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )
        }
    }
}
