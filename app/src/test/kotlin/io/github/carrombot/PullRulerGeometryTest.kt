package io.github.carrombot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullRulerGeometryTest {
    @Test
    fun `measured fill tip maps to the labelled screen bands`() {
        assertEquals(listOf(1487, 1447, 1416, 1386), PullRulerGeometry.targets.map(PullRulerGeometry::tipRow))
        assertEquals(1382..1390, PullRulerGeometry.targetRows(164))
        assertFalse(PullRulerGeometry.tipRow(156) in PullRulerGeometry.targetRows(164))
        assertTrue(PullRulerGeometry.tipRow(160) in PullRulerGeometry.targetRows(164))
        assertTrue(PullRulerGeometry.tipRow(168) in PullRulerGeometry.targetRows(164))
    }

    @Test
    fun `changed dimensions or rotation disable the absolute pixel ruler`() {
        assertTrue(PullRulerGeometry.supports(1084, 2412, 0))
        assertFalse(PullRulerGeometry.supports(1080, 2412, 0))
        assertFalse(PullRulerGeometry.supports(1084, 2411, 0))
        assertFalse(PullRulerGeometry.supports(1084, 2412, 2))
    }
}
