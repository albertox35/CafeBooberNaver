package com.cafeboober.naver.core.capability

enum class FeatureFlag {
    // Siempre activos (mínimo: navegación + voz + mapa 2D + media panel)
    TURN_BY_TURN,
    SEARCH_OFFLINE,
    SPEED_ALERTS,
    SPEED_CAMERAS,
    WAYPOINTS,
    MEDIA_PANEL,
    MULTI_PROFILE,

    // Dependen del hardware / conectividad
    OFFLINE_POI,   // ≥ 2 GB
    GPX_EXPORT,    // ≥ 2 GB y ≥ 500 MB libres
    ELEVATION,     // ≥ 3 GB
    RENDER_3D,     // ≥ 4 GB y GPU tier ≥ 2
    TRAFFIC,       // solo con internet
}

/**
 * Regla única de activación de features. Función pura → testeable en JVM.
 * Ver tabla en README ("qué se activa por nivel de hardware").
 */
fun detectFeatures(c: DeviceCapability): Set<FeatureFlag> {
    val flags = mutableSetOf(
        FeatureFlag.TURN_BY_TURN,
        FeatureFlag.SEARCH_OFFLINE,
        FeatureFlag.SPEED_ALERTS,
        FeatureFlag.SPEED_CAMERAS,
        FeatureFlag.WAYPOINTS,
        FeatureFlag.MEDIA_PANEL,
        FeatureFlag.MULTI_PROFILE,
    )
    if (c.ramMb >= RAM_2GB) flags += FeatureFlag.OFFLINE_POI
    if (c.ramMb >= RAM_2GB && c.storageFreeMb >= 500) flags += FeatureFlag.GPX_EXPORT
    if (c.ramMb >= RAM_3GB) flags += FeatureFlag.ELEVATION
    if (c.ramMb >= RAM_4GB && c.gpuTier >= 2) flags += FeatureFlag.RENDER_3D
    if (c.hasWifi) flags += FeatureFlag.TRAFFIC
    return flags
}

// Los equipos reportan un poco menos que el valor nominal (kernel/GPU reservan RAM),
// por eso los umbrales llevan ~12% de tolerancia: un equipo "de 2 GB" reporta ~1.8 GB.
internal const val RAM_2GB = 1800
internal const val RAM_3GB = 2700
internal const val RAM_4GB = 3600
