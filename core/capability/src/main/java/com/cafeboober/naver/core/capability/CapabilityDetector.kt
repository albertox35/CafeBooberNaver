package com.cafeboober.naver.core.capability

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs

/** Detecta el hardware al arrancar. Barato (< 5 ms), sin crear contexto GL. */
class CapabilityDetector(private val context: Context) {

    fun detect(): DeviceCapability {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val ramMb = (mi.totalMem / MB).toInt()
        val arch = cpuArch()
        return DeviceCapability(
            ramMb = ramMb,
            availRamMb = (mi.availMem / MB).toInt(),
            memoryClassMb = am.memoryClass,
            cpuArch = arch,
            gpuTier = gpuTier(am, ramMb, arch),
            hasGps = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS),
            hasWifi = hasInternet(),
            storageFreeMb = freeStorageMb(),
            androidVersion = Build.VERSION.SDK_INT,
        )
    }

    fun hasInternet(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun cpuArch(): String {
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        return when {
            abi.startsWith("arm64") -> "arm64"
            abi.startsWith("armeabi") -> "armv7"
            else -> abi
        }
    }

    /**
     * Sin abrir un contexto GL no hay nombre de GPU, así que se estima:
     * GLES ≥ 3.2 + arm64 + ≥4 GB → 3; GLES ≥ 3.0 + ≥2 GB → 2; resto → 1.
     */
    private fun gpuTier(am: ActivityManager, ramMb: Int, arch: String): Int {
        val gles = am.deviceConfigurationInfo.reqGlEsVersion // 0x00030002 = 3.2
        return when {
            gles >= 0x30002 && arch == "arm64" && ramMb >= RAM_4GB -> 3
            gles >= 0x30000 && ramMb >= RAM_2GB -> 2
            else -> 1
        }
    }

    private fun freeStorageMb(): Long {
        val dir = AppPaths.root(context)
        return runCatching { StatFs(dir.absolutePath).availableBytes / MB }.getOrDefault(0L)
    }

    private companion object { const val MB = 1024L * 1024L }
}
