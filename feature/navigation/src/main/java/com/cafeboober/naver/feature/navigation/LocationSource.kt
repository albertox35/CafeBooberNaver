package com.cafeboober.naver.feature.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.cafeboober.naver.core.capability.LatLon
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class Fix(val pos: LatLon, val accuracyM: Float, val speedKmh: Float, val bearing: Float?, val timeMs: Long)

/** GPS puro de Android (sin Google Play Services → funciona en tablets genéricas y offline). */
class LocationSource(context: Context) {
    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    fun fixes(intervalMs: Long = 1000): Flow<Fix> = callbackFlow {
        val l = object : LocationListener {
            override fun onLocationChanged(loc: Location) { trySend(loc.toFix()) }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { lm.isProviderEnabled(it) }
        providers.forEach { lm.requestLocationUpdates(it, intervalMs, 0f, l, Looper.getMainLooper()) }
        lastKnown()?.let { trySend(it) }
        awaitClose { lm.removeUpdates(l) }
    }

    @SuppressLint("MissingPermission")
    fun lastKnown(): Fix? = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }?.toFix()

    private fun Location.toFix() = Fix(
        LatLon(latitude, longitude), accuracy, speed * 3.6f,
        if (hasBearing()) bearing else null, time,
    )
}
