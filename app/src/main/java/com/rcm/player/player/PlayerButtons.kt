package com.rcm.player.player

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class PlayerGlyph { BACK, MORE, PLAY, PAUSE, PREVIOUS, NEXT, REWIND, FORWARD, LOCK, ROTATE, ASPECT, REPEAT, PIP }

@Composable
internal fun PlayerAction(
    glyph: PlayerGlyph,
    @StringRes label: Int,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) = PlayerAction(glyph, stringResource(label), enabled, highlighted, onClick)

@Composable
internal fun PlayerAction(
    glyph: PlayerGlyph,
    label: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val color = when {
        highlighted -> Color(0xFF0D2820)
        enabled -> Color.White
        else -> Color.White.copy(alpha = 0.35f)
    }
    val modifier = if (highlighted) Modifier.background(Color(0xFF9AF0CB), CircleShape) else Modifier
    IconButton(onClick, modifier.semantics { contentDescription = label }, enabled = enabled) {
        Canvas(Modifier.size(24.dp)) {
            val scale = size.width / 24f
            val thickness = 1.8f * scale
            fun line(x1: Int, y1: Int, x2: Int, y2: Int) = drawLine(
                color, Offset(x1 * scale, y1 * scale), Offset(x2 * scale, y2 * scale), thickness, StrokeCap.Round,
            )
            fun dot(x: Int, y: Int, radius: Float) = drawCircle(color, radius * scale, Offset(x * scale, y * scale))
            fun triangle(x1: Int, y1: Int, tip: Int, height: Int) = drawPath(Path().apply {
                moveTo(x1 * scale, y1 * scale)
                lineTo(tip * scale, (y1 + height / 2f) * scale)
                lineTo(x1 * scale, (y1 + height) * scale)
                close()
            }, color)
            fun rectangle(x: Int, y: Int, width: Int, height: Int) = drawRoundRect(
                color,
                Offset(x * scale, y * scale),
                Size(width * scale, height * scale),
                CornerRadius(scale * 2f),
                style = Stroke(thickness),
            )
            fun arc(x: Int, y: Int, width: Int, height: Int, start: Float, sweep: Float) = drawArc(
                color, start, sweep, false, Offset(x * scale, y * scale), Size(width * scale, height * scale),
                style = Stroke(thickness, cap = StrokeCap.Round),
            )
            when (glyph) {
                PlayerGlyph.BACK -> {
                    line(4, 12, 20, 12)
                    line(4, 12, 11, 5)
                    line(4, 12, 11, 19)
                }
                PlayerGlyph.MORE -> listOf(5, 12, 19).forEach { dot(12, it, 1.4f) }
                PlayerGlyph.PLAY -> triangle(8, 4, 20, 16)
                PlayerGlyph.PAUSE -> {
                    drawRoundRect(color, Offset(6 * scale, 4 * scale), Size(4 * scale, 16 * scale), CornerRadius(scale))
                    drawRoundRect(color, Offset(14 * scale, 4 * scale), Size(4 * scale, 16 * scale), CornerRadius(scale))
                }
                PlayerGlyph.NEXT -> {
                    triangle(5, 6, 16, 12)
                    line(19, 5, 19, 19)
                }
                PlayerGlyph.PREVIOUS -> {
                    triangle(19, 6, 8, 12)
                    line(5, 5, 5, 19)
                }
                PlayerGlyph.REWIND -> {
                    arc(4, 4, 16, 16, 215f, -290f)
                    line(4, 7, 4, 3)
                    line(4, 7, 9, 7)
                    triangle(15, 9, 10, 6)
                }
                PlayerGlyph.FORWARD -> {
                    arc(4, 4, 16, 16, 325f, 290f)
                    line(20, 7, 20, 3)
                    line(20, 7, 15, 7)
                    triangle(9, 9, 14, 6)
                }
                PlayerGlyph.LOCK -> {
                    rectangle(5, 10, 14, 11)
                    arc(8, 3, 8, 12, 180f, 180f)
                    dot(12, 15, 1.4f)
                }
                PlayerGlyph.ROTATE -> {
                    rectangle(6, 6, 12, 12)
                    arc(2, 2, 20, 20, 200f, 115f)
                    line(20, 5, 20, 9)
                    line(20, 9, 16, 9)
                }
                PlayerGlyph.ASPECT -> {
                    rectangle(3, 5, 18, 14)
                    line(7, 10, 7, 14)
                    line(7, 10, 11, 10)
                    line(17, 14, 17, 10)
                    line(17, 14, 13, 14)
                }
                PlayerGlyph.REPEAT -> {
                    line(3, 8, 20, 8)
                    line(17, 5, 20, 8)
                    line(17, 11, 20, 8)
                    line(21, 16, 4, 16)
                    line(7, 13, 4, 16)
                    line(7, 19, 4, 16)
                }
                PlayerGlyph.PIP -> {
                    rectangle(3, 5, 18, 14)
                    drawRoundRect(
                        color,
                        Offset(12 * scale, 12 * scale),
                        Size(6 * scale, 4 * scale),
                        CornerRadius(scale),
                    )
                }
            }
        }
    }
}
