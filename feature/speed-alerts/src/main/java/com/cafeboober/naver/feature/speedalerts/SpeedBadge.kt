package com.cafeboober.naver.feature.speedalerts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SpeedBadge(s: SpeedAlertState, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(84.dp).background(if (s.overspeed) Color(0xFFD50000) else Color(0xCC000000), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) { Text("${s.speedKmh}", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White) }
        s.limitKmh?.let {
            Box(
                Modifier.size(72.dp).background(Color.White, CircleShape).border(7.dp, Color(0xFFE53935), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("$it", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.Black) }
        }
        s.cameraAheadM?.let {
            Text("📷 ${it} m", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD600),
                modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(8.dp)).padding(6.dp))
        }
    }
}
