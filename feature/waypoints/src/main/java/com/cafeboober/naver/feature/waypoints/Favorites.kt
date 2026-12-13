package com.cafeboober.naver.feature.waypoints

import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Waypoint(val name: String, val pos: LatLon, val createdAt: Long = System.currentTimeMillis())

/** Favoritos en un JSON chico (sin Room → menos APK y menos RAM). */
class FavoritesStore(private val file: File) {
    private val _items = MutableStateFlow(read())
    val items: StateFlow<List<Waypoint>> = _items.asStateFlow()

    fun add(w: Waypoint) = save(_items.value.filterNot { it.name == w.name } + w)
    fun remove(w: Waypoint) = save(_items.value - w)
    fun addAll(list: List<Waypoint>) = save((_items.value + list).distinctBy { it.name to it.pos })

    private fun save(list: List<Waypoint>) {
        _items.value = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("lat", it.pos.lat).put("lon", it.pos.lon).put("t", it.createdAt)) }
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp"); tmp.writeText(arr.toString()); tmp.renameTo(file)
    }

    private fun read(): List<Waypoint> = runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Waypoint(o.getString("name"), LatLon(o.getDouble("lat"), o.getDouble("lon")), o.optLong("t"))
        }
    }.getOrDefault(emptyList())
}
