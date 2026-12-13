package com.cafeboober.naver.feature.waypoints

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FavoritesPanel(
    items: List<Waypoint>,
    gpxEnabled: Boolean,
    onPick: (Waypoint) -> Unit,
    onSaveHere: () -> Unit,
    onDelete: (Waypoint) -> Unit,
    onImportGpx: () -> Unit,
    onExportGpx: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(Color(0xF0101418)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSaveHere, Modifier.heightIn(min = 60.dp)) { Text("★ Guardar aquí", fontSize = 22.sp) }
            if (gpxEnabled) {
                Button(onClick = onImportGpx, Modifier.heightIn(min = 60.dp)) { Text("Importar GPX", fontSize = 20.sp) }
                Button(onClick = onExportGpx, Modifier.heightIn(min = 60.dp)) { Text("Exportar GPX", fontSize = 20.sp) }
            }
        }
        if (items.isEmpty()) Text("Sin favoritos todavía", fontSize = 22.sp, color = Color.Gray)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(items) { w ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(w) }.background(Color(0xFF1E262C)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("★ ${w.name}", fontSize = 24.sp, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onDelete(w) }) { Text("Borrar", fontSize = 18.sp, color = Color(0xFFFF8A80)) }
                }
            }
        }
    }
}
