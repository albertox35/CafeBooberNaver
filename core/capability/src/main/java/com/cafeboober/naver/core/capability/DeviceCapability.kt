package com.cafeboober.naver.core.capability

/** Foto del hardware al arrancar. Todo en unidades simples para que sea fácil de loguear/testear. */
data class DeviceCapability(
    val ramMb: Int,            // RAM total del equipo (define el "nivel")
    val availRamMb: Int,       // RAM disponible en este momento
    val memoryClassMb: Int,    // heap máximo que Android le da a esta app
    val cpuArch: String,       // "arm64" | "armv7" | "x86_64" | ...
    val gpuTier: Int,          // 1=básico, 2=medio, 3=alto
    val hasGps: Boolean,
    val hasWifi: Boolean,      // hay red con internet (WiFi o datos)
    val storageFreeMb: Long,
    val androidVersion: Int,
) {
    val isLowRam: Boolean get() = ramMb < 2048
}
