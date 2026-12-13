package com.cafeboober.naver.core.routing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingTilesTest {
    @Test fun cdmx() = assertEquals("W100_N15.rd5", RoutingTiles.tileName(19.43, -99.13))
    @Test fun tijuana() = assertEquals("W120_N30.rd5", RoutingTiles.tileName(32.5, -117.03))
    @Test fun cancun() = assertEquals("W90_N20.rd5", RoutingTiles.tileName(21.16, -86.85))
    @Test fun tapachula() = assertEquals("W95_N10.rd5", RoutingTiles.tileName(14.9, -92.26))

    @Test fun mexicoTiles() {
        val t = RoutingTiles.mexicoTiles()
        assertTrue("W120_N30.rd5" in t && "W95_N10.rd5" in t && "W90_N20.rd5" in t)
        assertTrue(t.none { it.startsWith("W85") })
    }

    @Test fun stateWithMargin() {
        val t = RoutingTiles.tilesFor(RoutingTiles.STATES.getValue("Jalisco").expand(2.0))
        assertTrue(t.size in 2..6)
    }

    @Test fun maxspeed() {
        assertEquals(60, BRouterEngine.parseMaxSpeed("highway=primary maxspeed=60"))
        assertEquals(null, BRouterEngine.parseMaxSpeed("highway=primary"))
    }
}
