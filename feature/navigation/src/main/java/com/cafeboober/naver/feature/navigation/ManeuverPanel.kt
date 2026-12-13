package com.cafeboober.naver.feature.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafeboober.naver.core.routing.ManeuverType
import com.cafeboober.naver.core.tts.SpanishDistance

/** Próxima maniobra en grande: ícono + distancia (≥ 40 sp) + texto (≥ 24 sp). */
@Composable
fun ManeuverPanel(state: NavState, modifier: Modifier = Modifier) {
    val m = state.nextManeuver
    Row(modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m == null) {
            Text("Sin ruta", fontSize = 28.sp, color = MaterialTheme.colorScheme.onSurface)
            return@Row
        }
        ManeuverIcon(m.type, size = 96.dp, color = if (state.offRoute) Color(0xFFFF5252) else Color(0xFF00E5FF))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Text(
                if (state.rerouting) "Recalculando…" else SpanishDistance.short(state.distanceToNextM),
                fontSize = 44.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1,
            )
            Text(Instructions.title(m), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB0BEC5), maxLines = 1)
            Text(
                "${SpanishDistance.short(state.remainingM)} · ${state.remainingSec / 60} min",
                fontSize = 24.sp, color = Color(0xFF78909C), maxLines = 1,
            )
        }
    }
}

@Composable
fun ManeuverIcon(type: ManeuverType, size: Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val w = this.size.minDimension
        val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Offset(w / 2, w / 2)
        when (type) {
            ManeuverType.ARRIVE -> {
                drawCircle(color, radius = w * 0.3f, center = c, style = stroke)
                drawCircle(color, radius = w * 0.1f, center = c)
            }
            ManeuverType.ROUNDABOUT -> {
                drawCircle(color, radius = w * 0.22f, center = Offset(c.x, c.y - w * 0.05f), style = stroke)
                drawLine(color, Offset(c.x, w * 0.92f), Offset(c.x, c.y + w * 0.17f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            ManeuverType.UTURN -> {
                val p = Path().apply {
                    moveTo(w * 0.65f, w * 0.9f); lineTo(w * 0.65f, w * 0.4f)
                    cubicTo(w * 0.65f, w * 0.1f, w * 0.3f, w * 0.1f, w * 0.3f, w * 0.4f); lineTo(w * 0.3f, w * 0.7f)
                    moveTo(w * 0.15f, w * 0.55f); lineTo(w * 0.3f, w * 0.72f); lineTo(w * 0.45f, w * 0.55f)
                }
                drawPath(p, color, style = stroke)
            }
            else -> {
                // Tallo vertical desde abajo + flecha girada según la maniobra.
                drawLine(color, Offset(c.x, w * 0.92f), c, strokeWidth = stroke.width, cap = StrokeCap.Round)
                rotate(Instructions.arrowAngle(type), pivot = c) {
                    val p = Path().apply {
                        moveTo(c.x, c.y); lineTo(c.x, w * 0.12f)
                        moveTo(c.x - w * 0.18f, w * 0.3f); lineTo(c.x, w * 0.1f); lineTo(c.x + w * 0.18f, w * 0.3f)
                    }
                    drawPath(p, color, style = stroke)
                }
            }
        }
    }
}
