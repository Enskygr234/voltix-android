package com.voltix.app.domain

import com.voltix.app.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    private val s = Settings(chargeLimit = 80, tempLimit = 40, lowLimit = 15)

    @Test
    fun `charge limit fires once, not on every sample`() {
        val e = AlertEvaluator()
        assertTrue(e.evaluate(79, plugged = true, temperatureC = 30.0, s = s).isEmpty())
        assertEquals(listOf(AlertType.CHARGE_LIMIT), e.evaluate(80, true, 30.0, s))
        assertTrue(e.evaluate(81, true, 30.0, s).isEmpty())
    }

    @Test
    fun `charge limit fires again after unplug and replug`() {
        val e = AlertEvaluator()
        e.evaluate(80, true, 30.0, s)
        e.evaluate(80, false, 30.0, s)
        assertEquals(listOf(AlertType.CHARGE_LIMIT), e.evaluate(80, true, 30.0, s))
    }

    @Test
    fun `temperature has 2 degree hysteresis`() {
        val e = AlertEvaluator()
        assertEquals(listOf(AlertType.HIGH_TEMP), e.evaluate(50, false, 40.5, s))
        assertTrue(e.evaluate(50, false, 39.0, s).isEmpty()) // 39 > 38: not reset yet
        assertTrue(e.evaluate(50, false, 40.2, s).isEmpty())
        e.evaluate(50, false, 37.5, s) // reset
        assertEquals(listOf(AlertType.HIGH_TEMP), e.evaluate(50, false, 41.0, s))
    }

    @Test
    fun `low battery only fires while unplugged`() {
        val e = AlertEvaluator()
        assertTrue(e.evaluate(10, true, 30.0, s).isEmpty())
        assertEquals(listOf(AlertType.LOW_BATTERY), e.evaluate(10, false, 30.0, s))
    }

    @Test
    fun `disabled alerts never fire`() {
        val e = AlertEvaluator()
        val off = s.copy(chargeLimitEnabled = false, tempAlertEnabled = false, lowAlertEnabled = false)
        assertTrue(e.evaluate(85, true, 45.0, off).isEmpty())
        assertTrue(e.evaluate(5, false, 45.0, off).isEmpty())
    }
}
