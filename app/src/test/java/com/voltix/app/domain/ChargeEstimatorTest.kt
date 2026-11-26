package com.voltix.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChargeEstimatorTest {

    private val minute = 60_000L

    @Test
    fun `returns null with insufficient data instead of a fake value`() {
        val e = ChargeEstimator()
        e.add(ChargeEstimator.Sample(0, 41.0))
        e.add(ChargeEstimator.Sample(minute, 41.0))
        assertNull(e.minutesRemaining(41.0, charging = true))
    }

    @Test
    fun `30 percent per hour charging from 40 percent fills in 2 hours`() {
        val e = ChargeEstimator()
        // 1% every 2 minutes = 30%/hour
        for (i in 0..10) e.add(ChargeEstimator.Sample(i * 2 * minute, 40.0 + i))
        assertEquals(30.0, e.ratePercentPerHour()!!, 0.01)
        assertEquals(100L, e.minutesRemaining(50.0, charging = true)) // 50% / 30 = 1h40m
    }

    @Test
    fun `a flat level gives no estimate`() {
        val e = ChargeEstimator()
        for (i in 0..10) e.add(ChargeEstimator.Sample(i * minute, 41.0))
        assertNull(e.minutesRemaining(41.0, charging = true))
    }

    @Test
    fun `current-based estimate`() {
        // 4750 mAh, at 41%, charging at 2000 mA: 2802.5 mAh / 2000 = 1.40h = 84 min
        assertEquals(84L, ChargeEstimator.fromCurrent(41.0, 4750, 2000.0))
        // Very low current: no estimate
        assertNull(ChargeEstimator.fromCurrent(41.0, 4750, 2.0))
    }
}
