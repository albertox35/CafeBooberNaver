package com.cafeboober.naver.feature.elevation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ElevationChart(profile: ElevationProfile, traveledM: Double, modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width; val h = size.height
            val total = profile.distances.last().coerceAtLeast(1f)
            val span = (profile.maxM - profile.minM).coerceAtLeast(20f)
            fun x(d: Float) = d / total * w
            fun y(e: Float) = h - (e - profile.minM) / span * h * 0.9f
            val p = Path().apply {
                moveTo(0f, h)
                profile.distances.indices.forEach { lineTo(x(profile.distances[it]), y(profile.elevations[it])) }
                lineTo(w, h); close()
            }
            drawPath(p, Color(0x6600B8D4))
            val cx = x(traveledM.toFloat().coerceIn(0f, total))
            drawLine(Color(0xFFFFD600), Offset(cx, 0f), Offset(cx, h), strokeWidth = 4f)
        }
        Text(
            "↑${profile.ascentM} m  ↓${profile.descentM} m  ${profile.minM.toInt()}–${profile.maxM.toInt()} msnm",
            fontSize = 16.sp, color = Color(0xFFB0BEC5), modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
        )
    }
}
