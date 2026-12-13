package com.cafeboober.naver.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cafeboober.naver.app.MainViewModel
import com.cafeboober.naver.core.capability.AppPaths
import com.cafeboober.naver.core.capability.FeatureFlag
import com.cafeboober.naver.core.routing.RoutingTiles
import kotlinx.coroutines.launch

/** Primer arranque: muestra el hardware detectado y descarga los datos de la zona. */
@Composable
fun SetupScreen(vm: MainViewModel, requestLocation: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val prog by vm.c.data.progress.collectAsStateWithLifecycle()
    val cap = vm.c.capability
    val here = ui.fix?.pos ?: vm.c.location.lastKnown()?.pos
    val canWholeCountry = cap.ramMb >= 3600

    Row(Modifier.fillMaxSize().background(Color.Black).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("CafeBooberNaver", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFF00E5FF))
            Text("Equipo: ${cap.ramMb} MB RAM · ${cap.cpuArch} · GPU nivel ${cap.gpuTier} · ${cap.storageFreeMb} MB libres", fontSize = 20.sp, color = Color.White)
            Text("Activado:", fontSize = 22.sp, color = Color(0xFFB0BEC5))
            FeatureFlag.entries.forEach { f ->
                Text((if (f in vm.flags) "✅ " else "❌ ") + f.name.lowercase().replace('_', ' '), fontSize = 18.sp, color = Color.White)
            }
            Text("Datos en: ${AppPaths.root(ctx).absolutePath}", fontSize = 16.sp, color = Color.Gray)
        }
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val zone = here?.let { RoutingTiles.stateAt(it.lat, it.lon) }
            Text(
                if (here == null) "Ubicación: esperando GPS…" else "Tu zona: ${zone ?: "fuera de México"} ($here)",
                fontSize = 22.sp, color = Color.White,
            )
            val hasLocation = androidx.core.content.ContextCompat.checkSelfPermission(
                ctx, android.Manifest.permission.ACCESS_FINE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!hasLocation) BigButton("📍 Permitir ubicación") { requestLocation() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !android.os.Environment.isExternalStorageManager()) {
                OutlinedButton(onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Guardar en /sdcard/CafeBooberNaver (opcional)", fontSize = 18.sp) }
            }
            if (!vm.c.media.hasPermission) {
                OutlinedButton(onClick = { ctx.startActivity(vm.c.media.permissionIntent()) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("🎵 Permitir control de música", fontSize = 18.sp)
                }
            }
            if (prog.running) {
                Text(prog.message, fontSize = 24.sp, color = Color(0xFFFFD600))
                Text("${prog.currentFile} (${prog.doneFiles + 1}/${prog.totalFiles})", fontSize = 20.sp, color = Color.White)
                LinearProgressIndicator(progress = { prog.fileFraction }, modifier = Modifier.fillMaxWidth())
                LinearProgressIndicator(progress = { prog.doneFiles.toFloat() / prog.totalFiles.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            } else {
                prog.error?.let { Text(it, fontSize = 20.sp, color = Color(0xFFFF5252)) }
                BigButton(if (here == null) "⬇ Descargar México (sin GPS)" else "⬇ Descargar mapa de mi zona") {
                    scope.launch { vm.c.data.downloadAll(vm.c.data.plan(here, wholeCountry = here == null)); vm.setupFinished() }
                }
                if (canWholeCountry && here != null) {
                    OutlinedButton(onClick = {
                        scope.launch { vm.c.data.downloadAll(vm.c.data.plan(here, wholeCountry = true)); vm.setupFinished() }
                    }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Descargar todo México (~2.5 GB)", fontSize = 18.sp) }
                }
                if (vm.c.data.mapReady() && vm.c.data.routingReady()) BigButton("▶ Continuar") { vm.setupFinished() }
            }
            Text("Mapa: ~690 MB (México completo). Ruteo: ~60 MB por tile de 5°.", fontSize = 16.sp, color = Color.Gray)
        }
    }
}

@Composable
internal fun BigButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

