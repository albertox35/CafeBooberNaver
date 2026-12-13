package com.cafeboober.naver.feature.traffic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TrafficBadge(info: TrafficInfo?, modifier: Modifier = Modifier) {
    val i = info ?: return
    val color = when (i.level) {
        TrafficLevel.FREE -> Color(0xFF2E7D32)
        TrafficLevel.MODERATE -> Color(0xFFF9A825)
        TrafficLevel.HEAVY -> Color(0xFFEF6C00)
        TrafficLevel.JAM -> Color(0xFFC62828)
        TrafficLevel.UNKNOWN -> Color.DarkGray
    }
    Text(
        "Tráfico: ${i.level.label}" + (i.currentKmh?.let { " · $it km/h" } ?: ""),
        fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
        modifier = modifier.background(color, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
