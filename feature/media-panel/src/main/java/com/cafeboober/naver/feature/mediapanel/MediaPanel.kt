package com.cafeboober.naver.feature.mediapanel

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cafeboober.naver.core.media.MediaSessionController
import com.cafeboober.naver.core.media.MediaState

/**
 * Panel de música para guantes: botones de 64 dp, sin gestos finos.
 * Si no hay sesión activa no dibuja nada (el panel se oculta).
 */
@Composable
fun MediaPanel(
    state: MediaState?,
    controller: MediaSessionController,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!hasPermission) {
        TextButton(onClick = onRequestPermission, modifier = modifier) {
            Text("🎵 Activar control de música", fontSize = 20.sp, color = Color(0xFF80DEEA))
        }
        return
    }
    val s = state ?: return
    Row(modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF263238)), contentAlignment = Alignment.Center) {
            val art = s.art
            if (art != null) Image(art.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp))
            else Text("♪", fontSize = 36.sp, color = Color.Gray)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title ?: s.appLabel, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
            Text(s.artist ?: s.appLabel, fontSize = 20.sp, color = Color(0xFF90A4AE), maxLines = 1)
            Slider(
                value = s.volume.toFloat(), valueRange = 0f..s.maxVolume.coerceAtLeast(1).toFloat(),
                onValueChange = { controller.setVolume(it.toInt()) }, modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Big("⏮") { controller.previous() }
            Big(if (s.isPlaying) "⏸" else "▶") { controller.playPause() }
            Big("⏭") { controller.next() }
        }
    }
}

@Composable
private fun Big(label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick, modifier = Modifier.size(64.dp), shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFF37474F)),
    ) { Text(label, fontSize = 28.sp, color = Color.White) }
}
