package com.example.zip3d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Matching in-app TileWeave brand emblem: 4 beveled ceramic 3D tiles woven together
 * by a glossy mango -> berry pink -> aqua ribbon with glossy start/end pins.
 */
@Composable
fun TileWeaveLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension
        val cr = s * 0.24f

        // Background rounded square gradient matching the launcher icon
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF2F1F7A), Color(0xFF1E164A), Color(0xFF120D2B))
            ),
            size = Size(s, s),
            cornerRadius = CornerRadius(cr, cr)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFBE3D), Color(0xFFFF4D8D), Color(0xFF22D3EE))
            ),
            size = Size(s, s),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = s * 0.045f)
        )

        // 2x2 ceramic 3D tiles
        val pad = s * 0.16f
        val gap = s * 0.08f
        val tileW = (s - pad * 2f - gap) * 0.5f
        val tileCr = CornerRadius(s * 0.075f, s * 0.075f)
        val bevel = s * 0.045f

        val positions = listOf(
            Offset(pad, pad),
            Offset(pad + tileW + gap, pad),
            Offset(pad, pad + tileW + gap),
            Offset(pad + tileW + gap, pad + tileW + gap)
        )
        positions.forEachIndexed { idx, p ->
            drawRoundRect(
                color = if (idx == 0 || idx == 3) Color(0xFFABA3D4) else Color(0xFF9A91C7),
                topLeft = Offset(p.x, p.y + bevel),
                size = Size(tileW, tileW),
                cornerRadius = tileCr
            )
            drawRoundRect(
                color = if (idx == 0 || idx == 3) Color.White else Color(0xFFF0ECFF),
                topLeft = p,
                size = Size(tileW, tileW),
                cornerRadius = tileCr
            )
        }

        // Woven S-ribbon (1 -> 2 -> 4 -> 3)
        val c1 = Offset(pad + tileW * 0.5f, pad + tileW * 0.5f)
        val c2 = Offset(pad + tileW * 1.5f + gap, pad + tileW * 0.5f)
        val c3 = Offset(pad + tileW * 0.5f, pad + tileW * 1.5f + gap)
        val c4 = Offset(pad + tileW * 1.5f + gap, pad + tileW * 1.5f + gap)

        val ribbon = Path().apply {
            moveTo(c1.x, c1.y)
            lineTo(c2.x, c2.y)
            lineTo(c4.x, c4.y)
            lineTo(c3.x, c3.y)
        }
        drawPath(
            path = ribbon,
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFBE3D), Color(0xFFFF4D8D), Color(0xFF22D3EE)),
                start = c1,
                end = c3
            ),
            style = Stroke(width = s * 0.145f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = ribbon,
            color = Color.White.copy(alpha = 0.55f),
            style = Stroke(width = s * 0.036f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Start pin (coral) + End pin (mint)
        val pinR = s * 0.092f
        drawCircle(Color(0xFFFF3D77), radius = pinR, center = c1)
        drawCircle(Color.White, radius = pinR * 0.30f, center = Offset(c1.x - pinR * 0.28f, c1.y - pinR * 0.28f))

        drawCircle(Color(0xFF34D399), radius = pinR, center = c3)
        drawCircle(Color.White, radius = pinR * 0.30f, center = Offset(c3.x - pinR * 0.28f, c3.y - pinR * 0.28f))
    }
}
