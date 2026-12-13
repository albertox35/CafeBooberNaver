package com.cafeboober.naver.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cafeboober.naver.app.MainViewModel
import com.cafeboober.naver.app.Panel
import com.cafeboober.naver.core.capability.AppPaths
import com.cafeboober.naver.core.capability.FeatureFlag
import com.cafeboober.naver.core.capability.LatLon
import com.cafeboober.naver.core.maps.MapController
import com.cafeboober.naver.core.maps.VtmMap
import com.cafeboober.naver.feature.elevation.ElevationChart
import com.cafeboober.naver.feature.mediapanel.MediaPanel
import com.cafeboober.naver.feature.navigation.ManeuverPanel
import com.cafeboober.naver.feature.render3d.Render3d
import com.cafeboober.naver.feature.search.SearchPanel
import com.cafeboober.naver.feature.speedalerts.SpeedBadge
import com.cafeboober.naver.feature.traffic.TrafficBadge
import com.cafeboober.naver.feature.waypoints.FavoritesPanel
import kotlinx.coroutines.delay

/**
 * Pantalla de manejo (landscape):
 * ┌───────────────────────────────────────────┐
 * │ MAPA (70 %)            velocidad  [DESVÍO]│
 * │                                   [🔍][★] │
 * ├───────────────────────┬───────────────────┤
 * │ ↱ 300 m  Derecha      │ ♪ canción  ⏮⏯⏭  │  30 %
 * └───────────────────────┴───────────────────┘
 */
@Composable
fun MainScreen(vm: MainViewModel, pickGpx: () -> Unit) {
    val ctx = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val nav by vm.nav.state.collectAsStateWithLifecycle()
    val route by vm.route.collectAsStateWithLifecycle()
    val media by vm.c.media.state.collectAsStateWithLifecycle()
    val favorites by vm.c.favorites.items.collectAsStateWithLifecycle()
    val flags = vm.flags

    val map = remember { MapController(ctx) }
    val render3d = remember { if (FeatureFlag.RENDER_3D in flags) Render3d(map) else null }

    LaunchedEffect(Unit) {
        vm.startLocation()
        if (!map.load(AppPaths.mapFile(ctx))) vm.toast("No se pudo abrir mexico.map")
        (ui.fix?.pos ?: vm.c.location.lastKnown()?.pos ?: LatLon(19.4326, -99.1332)).let { map.centerOn(it) }
        map.onLongPress = { vm.setDestination(it, "Punto en mapa") }
    }
    DisposableEffect(Unit) { onDispose { map.onDestroy() } }
    LaunchedEffect(route) { route?.let { r -> map.showRoute(r.points.map { it.latLon }) } ?: map.clearRoute() }
    LaunchedEffect(ui.fix, ui.following) {
        ui.fix?.let { map.setFollow(ui.following); map.updateLocation(it.pos, it.accuracyM, it.bearing, it.speedKmh) }
    }
    LaunchedEffect(ui.render3d) { render3d?.let { if (ui.render3d) it.enable() else if (it.enabled) it.disable() } }
    LaunchedEffect(ui.message) { if (ui.message != null) { delay(4000); vm.clearMessage() } }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        // ---------- 70 % mapa ----------
        Box(Modifier.fillMaxWidth().weight(0.7f)) {
            VtmMap(map, Modifier.fillMaxSize())

            Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeedBadge(ui.speed)
                TrafficBadge(ui.traffic)
            }

            Column(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ui.destination != null) {
                    Button(
                        onClick = vm::detour,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6D00)),
                        modifier = Modifier.size(width = 170.dp, height = 76.dp), shape = RoundedCornerShape(18.dp),
                    ) { Text(if (ui.routing) "…" else "DESVÍO", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.Black) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoundButton("🔍") { vm.openPanel(Panel.SEARCH) }
                    RoundButton("★") { vm.openPanel(Panel.FAVORITES) }
                    RoundButton("⚙") { vm.openPanel(Panel.SETTINGS) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (render3d != null) RoundButton(if (ui.render3d) "2D" else "3D") { vm.set3d(!ui.render3d) }
                    if (!ui.following) RoundButton("◎") { vm.setFollowing(true) }
                    if (ui.destination != null) RoundButton("✕") { vm.cancelRoute() }
                }
            }

            ui.elevation?.let {
                ElevationChart(it, nav.traveledM, Modifier.align(Alignment.BottomStart).fillMaxWidth(0.45f).height(70.dp).background(Color(0xAA000000)))
            }

            when (ui.panel) {
                Panel.SEARCH -> SearchPanel(
                    results = ui.searchResults, showCategories = FeatureFlag.OFFLINE_POI in flags, busy = ui.searching,
                    onSearch = vm::search, onCategory = vm::searchCategory,
                    onPick = { vm.setDestination(it.pos, it.name) },
                    modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.55f),
                )
                Panel.FAVORITES -> FavoritesPanel(
                    items = favorites, gpxEnabled = FeatureFlag.GPX_EXPORT in flags,
                    onPick = { vm.setDestination(it.pos, it.name) }, onSaveHere = vm::saveHere, onDelete = vm::deleteFavorite,
                    onImportGpx = pickGpx, onExportGpx = { vm.exportGpx() },
                    modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.55f),
                )
                Panel.SETTINGS -> SettingsPanel(vm, Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.55f))
                Panel.NONE -> Unit
            }

            ui.message?.let {
                Text(it, fontSize = 22.sp, color = Color.White, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
                    .background(Color(0xDD263238), RoundedCornerShape(12.dp)).padding(12.dp))
            }
        }

        // ---------- 30 % panel inferior ----------
        Row(Modifier.fillMaxWidth().weight(0.3f).background(Color(0xFF0E1114)), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                if (nav.route != null) ManeuverPanel(nav)
                else Text(
                    if (ui.routing) "Calculando ruta…" else "Mantén presionado el mapa o busca un destino",
                    fontSize = 24.sp, color = Color(0xFF90A4AE), modifier = Modifier.padding(12.dp),
                )
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF263238)))
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                MediaPanel(media, vm.c.media, vm.c.media.hasPermission, { ctx.startActivity(vm.c.media.permissionIntent()) })
            }
        }
    }
}

@Composable
private fun RoundButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick, shape = CircleShape, modifier = Modifier.size(68.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xE6263238)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) { Text(label, fontSize = 26.sp, color = Color.White) }
}
