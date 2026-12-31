package com.pulsevault.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Minimalist custom "Ai" monogram where the dot above the lowercase "i"
 * is rendered as a crisp 4-point sparkle/star.
 */
@Composable
fun AiSparkleIcon(
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        modifier
    }

    Canvas(modifier = semanticsModifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = (w * 0.105f).coerceAtLeast(1.8.dp.toPx())

        // Letter "A" (left side, grounded baseline at y = 0.80h)
        val aLeft = w * 0.10f
        val aApexX = w * 0.36f
        val aRight = w * 0.62f
        val aTop = h * 0.24f
        val baseline = h * 0.80f

        val aPath = Path().apply {
            moveTo(aLeft, baseline)
            lineTo(aApexX, aTop)
            lineTo(aRight, baseline)
        }
        drawPath(
            path = aPath,
            color = tint,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Crossbar of "A"
        val barY = h * 0.60f
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, barY),
            end = Offset(w * 0.52f, barY),
            strokeWidth = strokeWidth * 0.92f,
            cap = StrokeCap.Round
        )

        // Stem of lowercase "i" (right side)
        val iX = w * 0.80f
        drawLine(
            color = tint,
            start = Offset(iX, h * 0.48f),
            end = Offset(iX, baseline),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        // 4-point sparkle/star dot above the "i" stem
        val starCx = iX
        val starCy = h * 0.23f
        val outerR = w * 0.145f
        val innerR = outerR * 0.28f

        val starPath = Path().apply {
            moveTo(starCx, starCy - outerR)
            quadraticTo(starCx + innerR * 0.35f, starCy - innerR * 0.35f, starCx + outerR, starCy)
            quadraticTo(starCx + innerR * 0.35f, starCy + innerR * 0.35f, starCx, starCy + outerR)
            quadraticTo(starCx - innerR * 0.35f, starCy + innerR * 0.35f, starCx - outerR, starCy)
            quadraticTo(starCx - innerR * 0.35f, starCy - innerR * 0.35f, starCx, starCy - outerR)
            close()
        }
        drawPath(path = starPath, color = tint)
    }
}
