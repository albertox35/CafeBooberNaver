package com.cafeboober.naver.core.capability

import android.content.Context
import android.os.Build
import android.os.Environment
import java.io.File

/**
 * Estructura de datos en disco:
 *   /sdcard/CafeBooberNaver/maps/mexico.map
 *   /sdcard/CafeBooberNaver/maps/mexico.poi
 *   /sdcard/CafeBooberNaver/brouter/segments4/W100_N15.rd5 ...
 *   /sdcard/CafeBooberNaver/brouter/profiles2/motonav.brf + lookups.dat
 *   /sdcard/CafeBooberNaver/osm/speed_cameras.csv
 *   /sdcard/CafeBooberNaver/gpx/  (export/import)
 *
 * Si la app no tiene acceso a /sdcard (Android 11+ sin "acceso a todos los archivos"),
 * se usa el directorio externo propio de la app (no requiere permisos).
 */
object AppPaths {
    const val DIR_NAME = "CafeBooberNaver"

    fun root(context: Context): File {
        val shared = File(Environment.getExternalStorageDirectory(), DIR_NAME)
        val canUseShared = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        val dir = if (canUseShared) shared else File(context.getExternalFilesDir(null) ?: context.filesDir, DIR_NAME)
        dir.mkdirs()
        return dir
    }

    fun maps(c: Context) = File(root(c), "maps").apply { mkdirs() }
    fun mapFile(c: Context) = File(maps(c), "mexico.map")
    fun poiFile(c: Context) = File(maps(c), "mexico.poi")
    fun segments(c: Context) = File(root(c), "brouter/segments4").apply { mkdirs() }
    fun profiles(c: Context) = File(root(c), "brouter/profiles2").apply { mkdirs() }
    fun osm(c: Context) = File(root(c), "osm").apply { mkdirs() }
    fun gpx(c: Context) = File(root(c), "gpx").apply { mkdirs() }
    fun userData(c: Context) = File(c.filesDir, "user").apply { mkdirs() }
}
