package com.voltix.app.domain

import com.voltix.app.data.db.ChargeSession
import com.voltix.app.data.db.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTrackerTest {

    private val minute = 60_000L

    @Test
    fun `integrates mAh while plugged and ends on unplug`() {
        val t = SessionTracker()
        assertTrue(t.onSample(0, 40, plugged = true, currentMa = 2000.0, temperatureC = 30.0) is SessionTracker.Event.Started)
        // 2000 mA for 30 minutes = 1000 mAh
        for (i in 1..30) t.onSample(i * minute, 40 + i, true, 2000.0, 31.0 + i * 0.1)
        val end = t.onSample(31 * minute, 70, plugged = false, currentMa = -300.0, temperatureC = 33.0)
        end as SessionTracker.Event.Ended
        assertEquals(1000.0, end.session.mahAdded, 0.5)
        assertEquals(40, end.session.startLevel)
        assertEquals(70, end.session.lastLevel)
        assertEquals(34.0, end.session.maxTemperatureC, 0.01)
        assertNull(t.active)
    }

    @Test
    fun `large gaps are not integrated`() {
        val t = SessionTracker()
        t.onSample(0, 40, true, 2000.0, 30.0)
        val u = t.onSample(60 * minute, 80, true, 2000.0, 30.0) as SessionTracker.Event.Updated
        assertEquals(0.0, u.session.mahAdded, 0.001)
    }
}

class HealthEstimatorTest {

    private fun session(start: Int, end: Int, mah: Double, t: Long = 0) =
        ChargeSession(id = t, startTime = t, endTime = t + 1, lastUpdate = t + 1, startLevel = start, endLevel = end,
            mahAdded = mah, avgCurrentMa = 0.0, maxTemperatureC = 30.0)

    @Test
    fun `capacity from mAh added and level gained`() {
        // 2000 mAh for 50% → 4000 mAh
        val r = HealthEstimator.estimate(listOf(session(30, 80, 2000.0)))!!
        assertEquals(4000, r.estimatedCapacityMah)
        assertEquals(80, HealthEstimator.healthPercent(r.estimatedCapacityMah, 5000))
    }

    @Test
    fun `small sessions are ignored, median is used`() {
        val r = HealthEstimator.estimate(
            listOf(
                session(50, 55, 400.0, 1), // too small
                session(20, 70, 2200.0, 2), // 4400
                session(10, 60, 2300.0, 3), // 4600
                session(30, 80, 2400.0, 4), // 4800
            )
        )!!
        assertEquals(4600, r.estimatedCapacityMah)
        assertEquals(3, r.sessionsUsed)
    }

    @Test
    fun `no data returns null`() {
        assertNull(HealthEstimator.estimate(emptyList()))
    }
}

class DrainCalculatorTest {

    private val minute = 60_000L

    private fun r(t: Long, level: Int, screenOn: Boolean, plugged: Boolean = false, ma: Double? = -500.0) =
        Reading(time = t, level = level, currentMa = ma, voltageMv = 4000, temperatureC = 30.0,
            charging = plugged, plugged = plugged, screenOn = screenOn)

    @Test
    fun `separates screen on and off drain`() {
        val list = mutableListOf<Reading>()
        var t = 0L
        var level = 100
        // 60 minutes screen on: 12% drop
        for (i in 0 until 60) {
            list += r(t, level, true); t += minute; if (i % 5 == 4) level--
        }
        // 60 minutes screen off: 2% drop
        for (i in 0 until 60) {
            list += r(t, level, false, ma = -100.0); t += minute; if (i % 30 == 29) level--
        }
        list += r(t, level, false, ma = -100.0)
        val d = DrainCalculator.compute(list)
        assertEquals(12.0, d.screenOnPercentPerHour!!, 0.5)
        assertEquals(2.0, d.screenOffPercentPerHour!!, 0.5)
        assertEquals(500.0, d.screenOnAvgMa!!, 0.1)
        assertEquals(100.0, d.screenOffAvgMa!!, 0.1)
    }

    @Test
    fun `charging periods are excluded`() {
        val list = (0..60).map { r(it * minute, 50 + it / 2, screenOn = true, plugged = true) }
        val d = DrainCalculator.compute(list)
        assertNull(d.screenOnPercentPerHour)
        assertNull(d.screenOffPercentPerHour)
    }
}
