package com.cafeboober.naver.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cafeboober.naver.CafeApp
import com.cafeboober.naver.core.capability.AppPaths
import com.cafeboober.naver.core.capability.FeatureFlag
import com.cafeboober.naver.core.capability.LatLon
import com.cafeboober.naver.core.routing.RouteResult
import com.cafeboober.naver.core.routing.RoutingException
import com.cafeboober.naver.core.routing.RoutingProfile
import com.cafeboober.naver.core.tts.SpanishDistance
import com.cafeboober.naver.feature.elevation.ElevationProfile
import com.cafeboober.naver.feature.navigation.Fix
import com.cafeboober.naver.feature.navigation.NavigationSession
import com.cafeboober.naver.feature.search.QuickCategory
import com.cafeboober.naver.feature.search.SearchResult
import com.cafeboober.naver.feature.speedalerts.SpeedAlertEngine
import com.cafeboober.naver.feature.speedalerts.SpeedAlertEvent
import com.cafeboober.naver.feature.speedalerts.SpeedAlertState
import com.cafeboober.naver.feature.traffic.TomTomTrafficProvider
import com.cafeboober.naver.feature.traffic.TrafficInfo
import com.cafeboober.naver.feature.waypoints.Gpx
import com.cafeboober.naver.feature.waypoints.Waypoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Panel { NONE, SEARCH, FAVORITES, SETTINGS }

data class UiState(
    val setupDone: Boolean = false,
    val fix: Fix? = null,
    val destination: LatLon? = null,
    val destinationName: String? = null,
    val routing: Boolean = false,
    val message: String? = null,
    val panel: Panel = Panel.NONE,
    val profile: RoutingProfile = RoutingProfile.MOTO,
    val searchResults: List<SearchResult> = emptyList(),
    val searching: Boolean = false,
    val speed: SpeedAlertState = SpeedAlertState(),
    val traffic: TrafficInfo? = null,
    val elevation: ElevationProfile? = null,
    val render3d: Boolean = false,
    val following: Boolean = true,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val c = (app as CafeApp).container
    val flags: Set<FeatureFlag> get() = c.flags

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    val nav = NavigationSession(c.voice) { from, bearing -> reroute(from, bearing) }
    private val speedEngine by lazy { SpeedAlertEngine(c.cameras) }
    private var locationJob: Job? = null
    private var trafficJob: Job? = null
    private var routeJob: Job? = null

    /** Lo observa la UI para dibujar la ruta en el mapa. */
    private val _route = MutableStateFlow<RouteResult?>(null)
    val route: StateFlow<RouteResult?> = _route.asStateFlow()

    init {
        val p = c.prefs.getString("profile", RoutingProfile.MOTO.name)!!
        _ui.update { it.copy(profile = RoutingProfile.valueOf(p), setupDone = c.data.mapReady() && c.data.routingReady()) }
        c.data.installBundledProfiles()
    }

    fun setupFinished() { _ui.update { it.copy(setupDone = c.data.mapReady() && c.data.routingReady()) } }

    fun startLocation() {
        if (locationJob != null) return
        locationJob = viewModelScope.launch { c.location.fixes().collect(::onFix) }
        startTraffic()
    }

    private fun onFix(fix: Fix) {
        nav.onFix(fix)
        val ns = nav.state.value
        val speed = if (FeatureFlag.SPEED_ALERTS in flags)
            speedEngine.update(fix.pos, fix.speedKmh, fix.bearing, ns.route, ns.progressIndex, ::onSpeedEvent)
        else SpeedAlertState(fix.speedKmh.toInt())
        _ui.update { it.copy(fix = fix, speed = speed) }
    }

    private fun onSpeedEvent(e: SpeedAlertEvent) = when (e) {
        is SpeedAlertEvent.Camera -> c.voice.speak("Radar en ${SpanishDistance.spoken(e.distanceM.toDouble())}" + (e.limit?.let { ", límite $it" } ?: ""))
        is SpeedAlertEvent.Overspeed -> c.voice.speak("Exceso de velocidad, límite ${e.limit}")
    }

    // ---------- Ruteo ----------

    fun setDestination(p: LatLon, name: String? = null) {
        _ui.update { it.copy(destination = p, destinationName = name, panel = Panel.NONE) }
        val from = _ui.value.fix?.pos ?: c.location.lastKnown()?.pos
        if (from == null) { toast("Esperando señal GPS…"); return }
        calculate(from, p, _ui.value.fix?.bearing, announce = true)
    }

    /** Botón grande "Desvío": recalcula desde donde estás (p.ej. si tomaste otra calle a propósito). */
    fun detour() {
        val dest = _ui.value.destination ?: return toast("No hay destino")
        val fix = _ui.value.fix ?: return toast("Sin GPS")
        c.voice.speak("Recalculando ruta")
        calculate(fix.pos, dest, fix.bearing, announce = false)
    }

    private fun reroute(from: LatLon, bearing: Float?) {
        val dest = _ui.value.destination ?: return
        calculate(from, dest, bearing, announce = false)
    }

    private fun calculate(from: LatLon, to: LatLon, bearing: Float?, announce: Boolean) {
        routeJob?.cancel()
        nav.markRerouting()
        _ui.update { it.copy(routing = true, message = null) }
        routeJob = viewModelScope.launch {
            try {
                if (!c.data.hasTileFor(from) || !c.data.hasTileFor(to)) {
                    toast("Faltan datos de ruteo para esa zona. Descárgalos en Ajustes."); return@launch
                }
                val r = c.routing.route(from, to, _ui.value.profile, startBearing = bearing?.toInt())
                _route.value = r
                nav.start(r, announce)
                val elev = if (FeatureFlag.ELEVATION in flags) ElevationProfile.from(r) else null
                _ui.update { it.copy(elevation = elev, following = true) }
            } catch (e: RoutingException) {
                toast(e.message ?: "Error de ruteo"); c.voice.speak("No se pudo calcular la ruta")
            } catch (e: OutOfMemoryError) {
                toast("Memoria insuficiente para esta ruta; prueba un destino más cercano")
            } finally {
                _ui.update { it.copy(routing = false) }
            }
        }
    }

    fun cancelRoute() {
        routeJob?.cancel(); c.routing.cancel(); nav.stop(); _route.value = null
        _ui.update { it.copy(destination = null, destinationName = null, elevation = null) }
    }

    fun setProfile(p: RoutingProfile) {
        c.prefs.edit().putString("profile", p.name).apply()
        _ui.update { it.copy(profile = p) }
        _ui.value.destination?.let { d -> _ui.value.fix?.let { f -> calculate(f.pos, d, f.bearing, false) } }
    }

    // ---------- Búsqueda / favoritos ----------

    fun openPanel(p: Panel) = _ui.update { it.copy(panel = if (it.panel == p) Panel.NONE else p) }

    private fun here() = _ui.value.fix?.pos ?: c.location.lastKnown()?.pos ?: LatLon(19.4326, -99.1332)

    fun search(text: String) = viewModelScope.launch {
        _ui.update { it.copy(searching = true) }
        val res = c.poi.search(text, here())
        val favs = c.favorites.items.value.filter { text.isNotBlank() && it.name.contains(text, true) }
            .map { SearchResult("★ " + it.name, it.pos, here().distanceTo(it.pos), "fav") }
        _ui.update { it.copy(searchResults = favs + res, searching = false) }
        if (!c.poi.isAvailable) toast("Falta mexico.poi: solo se buscan favoritos y coordenadas")
    }

    fun searchCategory(cat: QuickCategory) = viewModelScope.launch {
        _ui.update { it.copy(searching = true) }
        _ui.update { it.copy(searchResults = c.poi.nearby(cat, here()), searching = false) }
    }

    fun saveHere() {
        val p = _ui.value.fix?.pos ?: return toast("Sin GPS")
        val name = "Favorito " + SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("es-MX")).format(Date())
        c.favorites.add(Waypoint(name, p)); toast("Guardado: $name")
    }

    fun deleteFavorite(w: Waypoint) = c.favorites.remove(w)

    fun importGpx(uri: Uri) = viewModelScope.launch {
        runCatching {
            val data = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { Gpx.read(it) }
            c.favorites.addAll(data.waypoints)
            // Si el GPX trae track, se navega a su último punto pasando por el primero.
            data.track.lastOrNull()?.let { setDestination(it.first, data.name ?: "Track GPX") }
            toast("GPX: ${data.waypoints.size} puntos, ${data.track.size} de track")
        }.onFailure { toast("GPX inválido: ${it.message}") }
    }

    fun exportGpx() = viewModelScope.launch {
        runCatching {
            val dir = AppPaths.gpx(getApplication())
            val f = File(dir, "cafeboober_" + SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date()) + ".gpx")
            val track = _route.value?.points?.map { it.latLon to it.elevation }.orEmpty()
            f.bufferedWriter().use { Gpx.write(it, "CafeBooberNaver", c.favorites.items.value, track) }
            toast("Exportado a ${f.absolutePath}")
        }.onFailure { toast("No se pudo exportar: ${it.message}") }
    }

    // ---------- 3D / tráfico / ajustes ----------

    fun set3d(on: Boolean) = _ui.update { it.copy(render3d = on) }
    fun setFollowing(on: Boolean) = _ui.update { it.copy(following = on) }

    fun trafficKey(): String = c.prefs.getString("tomtom_key", "")!!
    fun setTrafficKey(k: String) { c.prefs.edit().putString("tomtom_key", k.trim()).apply(); trafficJob?.cancel(); trafficJob = null; startTraffic() }

    private fun startTraffic() {
        if (trafficJob != null) return
        trafficJob = viewModelScope.launch {
            while (true) {
                c.refreshCapabilities()
                val key = trafficKey()
                val pos = _ui.value.fix?.pos
                if (FeatureFlag.TRAFFIC in flags && key.isNotBlank() && pos != null) {
                    _ui.update { it.copy(traffic = TomTomTrafficProvider(key).flowAt(pos)) }
                } else _ui.update { it.copy(traffic = null) }
                delay(60_000)
            }
        }
    }

    fun toast(m: String) = _ui.update { it.copy(message = m) }
    fun clearMessage() = _ui.update { it.copy(message = null) }

    override fun onCleared() { c.voice.shutdown(); c.poi.close() }
}
