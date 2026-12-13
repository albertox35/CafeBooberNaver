package com.cafeboober.naver.feature.render3d

import com.cafeboober.naver.core.maps.MapController

/**
 * Modo 3D (solo si RAM ≥ 4 GB y GPU tier ≥ 2): edificios extruidos de OSM + cámara inclinada.
 * Usa el BuildingLayer de VTM → mismo .map, sin datos extra.
 */
class Render3d(private val map: MapController) {
    var enabled = false
        private set

    fun enable() {
        map.setBuildings3d(true)
        map.setTilt(TILT)
        enabled = true
    }

    fun disable() {
        map.setBuildings3d(false)
        map.setTilt(0f)
        enabled = false
    }

    fun toggle() = if (enabled) disable() else enable()

    private companion object { const val TILT = 55f }
}
