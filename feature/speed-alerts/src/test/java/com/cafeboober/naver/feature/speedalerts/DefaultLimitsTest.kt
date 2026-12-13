package com.cafeboober.naver.feature.speedalerts

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultLimitsTest {
    @Test fun cdmxSigueElReglamentoLocal() {
        assertEquals(80, SpeedAlertEngine.defaultLimitCdmx("motorway"))
        assertEquals(40, SpeedAlertEngine.defaultLimitCdmx("motorway_link"))
        assertEquals(50, SpeedAlertEngine.defaultLimitCdmx("primary"))
        assertEquals(40, SpeedAlertEngine.defaultLimitCdmx("residential"))
    }

    @Test fun fueraDeCdmxUsaLimitesGenericos() {
        assertEquals(110, SpeedAlertEngine.defaultLimitMx("motorway"))
        assertEquals(80, SpeedAlertEngine.defaultLimitMx("primary"))
    }
}
