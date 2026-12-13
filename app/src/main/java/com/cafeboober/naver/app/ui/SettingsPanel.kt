package com.cafeboober.naver.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cafeboober.naver.app.MainViewModel
import com.cafeboober.naver.core.capability.FeatureFlag
import com.cafeboober.naver.core.routing.RoutingProfile
import kotlinx.coroutines.launch

@Composable
fun SettingsPanel(vm: MainViewModel, modifier: Modifier = Modifier) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val prog by vm.c.data.progress.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var voiceOn by remember { mutableStateOf(vm.c.voice.enabled) }
    var key by remember { mutableStateOf(vm.trafficKey()) }

    Column(
        modifier.background(Color(0xF0101418)).padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Perfil", fontSize = 22.sp, color = Color(0xFFB0BEC5))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoutingProfile.entries.forEach { p ->
                val sel = p == ui.profile
                Button(
                    onClick = { vm.setProfile(p) }, modifier = Modifier.heightIn(min = 60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (sel) Color(0xFF00E5FF) else Color(0xFF37474F)),
                ) { Text(p.label, fontSize = 22.sp, color = if (sel) Color.Black else Color.White) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Voz", fontSize = 22.sp, color = Color.White)
            Switch(checked = voiceOn, onCheckedChange = { voiceOn = it; vm.c.voice.enabled = it })
            Text(vm.c.voice.lastLanguageStatus, fontSize = 16.sp, color = Color.Gray)
        }
        Text("Tráfico (opcional, requiere internet)", fontSize = 22.sp, color = Color(0xFFB0BEC5))
        OutlinedTextField(key, { key = it }, singleLine = true, label = { Text("API key TomTom") })
        Button(onClick = { vm.setTrafficKey(key) }, Modifier.heightIn(min = 56.dp)) { Text("Guardar", fontSize = 20.sp) }
        Text(if (FeatureFlag.TRAFFIC in vm.flags) "Internet: sí" else "Internet: no (tráfico desactivado)", fontSize = 16.sp, color = Color.Gray)

        Text("Datos", fontSize = 22.sp, color = Color(0xFFB0BEC5))
        Text("Tiles de ruteo: ${vm.c.data.tilesPresent().sorted().joinToString()}", fontSize = 16.sp, color = Color.White)
        Text("Radares OSM cargados: ${vm.c.cameras.count}", fontSize = 16.sp, color = Color.White)
        if (prog.running) Text("${prog.message} ${prog.currentFile} ${(prog.fileFraction * 100).toInt()}%", fontSize = 18.sp, color = Color(0xFFFFD600))
        else Button(onClick = {
            scope.launch { vm.c.data.downloadAll(vm.c.data.plan(ui.fix?.pos, wholeCountry = false)) }
        }, Modifier.heightIn(min = 56.dp)) { Text("Bajar tiles de mi zona actual", fontSize = 20.sp) }
        Text("Equipo: ${vm.c.capability.ramMb} MB · ${vm.c.capability.cpuArch} · GPU ${vm.c.capability.gpuTier}", fontSize = 16.sp, color = Color.Gray)
    }
}
