package com.cafeboober.naver.core.maps

import android.content.Context
import android.util.Log
import com.cafeboober.naver.core.capability.LatLon
import org.oscim.android.MapView
import org.oscim.backend.CanvasAdapter
import org.oscim.core.GeoPoint
import org.oscim.core.MapPosition
import org.oscim.layers.LocationLayer
import org.oscim.layers.PathLayer
import org.oscim.layers.tile.buildings.BuildingLayer
import org.oscim.layers.tile.vector.VectorTileLayer
import org.oscim.layers.tile.vector.labeling.LabelLayer
import org.oscim.map.Map
import org.oscim.theme.internal.VtmThemes
import org.oscim.tiling.source.mapfile.MapFileTileSource
import java.io.File

/**
 * Mapa 2D offline con Mapsforge VTM (OpenGL ES 2, liviano).
 * Capas: base vectorial (.map) → [edificios 3D opcional] → etiquetas → ruta → posición.
 */
class MapController(context: Context) {

    val mapView: MapView = MapView(context)
    val map: Map get() = mapView.map()

    private var baseLayer: VectorTileLayer? = null
    private var buildingLayer: BuildingLayer? = null
    private val routeLayer = PathLayer(map, ROUTE_COLOR, 8f * CanvasAdapter.getScale())
    private val locationLayer = LocationLayer(map)
    private var followMode = true

    var isLoaded = false
        private set

    /** Destino elegido con long-press. */
    var onLongPress: ((LatLon) -> Unit)? = null

    /** Carga el .map de Mapsforge v5. Devuelve false si el archivo no existe o es inválido. */
    fun load(mapFile: File): Boolean {
        if (!mapFile.exists()) return false
        val src = MapFileTileSource()
        if (!src.setMapFile(mapFile.absolutePath)) return false
        val result = src.open()
        if (!result.isSuccess) {
            Log.e(TAG, "No se pudo abrir ${mapFile.name}: ${result.errorMessage}")
            return false
        }
        val base = map.setBaseMap(src)
        baseLayer = base
        map.layers().add(LabelLayer(map, base))
        map.layers().add(routeLayer)
        map.layers().add(locationLayer)
        map.layers().add(MapGestureLayer(map) { onLongPress?.invoke(it) })
        map.setTheme(VtmThemes.TRONRENDER)
        isLoaded = true
        return true
    }

    /** Edificios extruidos: solo se agrega si el CapabilityDetector habilitó RENDER_3D. */
    fun setBuildings3d(enabled: Boolean) {
        val base = baseLayer ?: return
        if (enabled && buildingLayer == null) {
            buildingLayer = BuildingLayer(map, base).also { map.layers().add(1, it) }
        } else if (!enabled && buildingLayer != null) {
            map.layers().remove(buildingLayer); buildingLayer = null
        }
        map.updateMap(true)
    }

    fun setTilt(deg: Float) {
        val p = map.mapPosition
        p.setTilt(deg)
        map.setMapPosition(p)
    }

    fun showRoute(points: List<LatLon>) {
        routeLayer.setPoints(points.map { GeoPoint(it.lat, it.lon) })
        map.updateMap(true)
    }

    fun clearRoute() { routeLayer.clearPath(); map.updateMap(true) }

    fun setFollow(enabled: Boolean) { followMode = enabled }

    /** Actualiza la posición. Con follow, la cámara sigue al piloto y gira con el rumbo. */
    fun updateLocation(p: LatLon, accuracyM: Float, bearing: Float?, speedKmh: Float) {
        locationLayer.setEnabled(true)
        locationLayer.setPosition(p.lat, p.lon, accuracyM)
        if (!followMode) { map.render(); return }
        val pos = map.mapPosition
        pos.setPosition(p.lat, p.lon)
        // Más rápido → más alejado (ver más adelante en carretera).
        pos.setZoomLevel(when { speedKmh > 90 -> 15; speedKmh > 50 -> 16; else -> 17 })
        if (bearing != null && speedKmh > 5) pos.setBearing(-bearing)
        map.animator().animateTo(400, pos)
    }

    fun centerOn(p: LatLon, zoom: Int = 15) {
        val pos = MapPosition()
        pos.setPosition(p.lat, p.lon); pos.setZoomLevel(zoom)
        map.setMapPosition(pos)
    }

    fun onResume() = mapView.onResume()
    fun onPause() = mapView.onPause()
    fun onDestroy() { mapView.onDestroy() }

    private companion object {
        const val TAG = "MapController"
        const val ROUTE_COLOR = 0xE600B4FF.toInt() // cian, alto contraste en tema oscuro
    }
}
