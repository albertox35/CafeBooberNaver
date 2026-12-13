package com.cafeboober.naver.core.capability

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectFeaturesTest {
    private fun dev(ram: Int, gpu: Int = 1, net: Boolean = false, free: Long = 4000) =
        DeviceCapability(ram, ram / 2, 128, "armv7", gpu, true, net, free, 26)

    private val base = setOf(
        FeatureFlag.TURN_BY_TURN, FeatureFlag.SEARCH_OFFLINE, FeatureFlag.SPEED_ALERTS,
        FeatureFlag.SPEED_CAMERAS, FeatureFlag.WAYPOINTS, FeatureFlag.MEDIA_PANEL, FeatureFlag.MULTI_PROFILE,
    )

    @Test fun oneGb_onlyMinimum() = assertEquals(base, detectFeatures(dev(980)))

    @Test fun twoGb_poiAndGpx() {
        val f = detectFeatures(dev(1870))
        assertTrue(FeatureFlag.OFFLINE_POI in f && FeatureFlag.GPX_EXPORT in f)
        assertFalse(FeatureFlag.ELEVATION in f || FeatureFlag.RENDER_3D in f)
    }

    @Test fun fourGb_3dNeedsGpu() {
        assertFalse(FeatureFlag.RENDER_3D in detectFeatures(dev(3800, gpu = 1)))
        val f = detectFeatures(dev(3800, gpu = 2))
        assertTrue(FeatureFlag.RENDER_3D in f && FeatureFlag.ELEVATION in f)
    }

    @Test fun trafficOnlyWithInternet() {
        assertFalse(FeatureFlag.TRAFFIC in detectFeatures(dev(6000, 3)))
        assertTrue(FeatureFlag.TRAFFIC in detectFeatures(dev(980, net = true)))
    }

    @Test fun gpxNeedsStorage() = assertFalse(FeatureFlag.GPX_EXPORT in detectFeatures(dev(4000, free = 300)))
}
