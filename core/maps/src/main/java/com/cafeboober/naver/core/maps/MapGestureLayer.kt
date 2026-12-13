package com.cafeboober.naver.core.maps

import com.cafeboober.naver.core.capability.LatLon
import org.oscim.event.Gesture
import org.oscim.event.GestureListener
import org.oscim.event.MotionEvent
import org.oscim.layers.Layer
import org.oscim.map.Map

/** Long-press en el mapa → elegir destino. */
internal class MapGestureLayer(map: Map, private val onLongPress: (LatLon) -> Unit) : Layer(map), GestureListener {
    override fun onGesture(g: Gesture, e: MotionEvent): Boolean {
        if (g == Gesture.LONG_PRESS) {
            val p = mMap.viewport().fromScreenPoint(e.x, e.y)
            onLongPress(LatLon(p.latitude, p.longitude))
            return true
        }
        return false
    }
}
