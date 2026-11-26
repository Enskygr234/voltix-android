package com.voltix.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CurrentNormalizerTest {

    @Test
    fun `microamp device that follows the spec`() {
        val n = CurrentNormalizer()
        var result: Double? = null
        repeat(5) { result = n.normalize(1_500_000, isCharging = true) }
        assertEquals(CurrentNormalizer.CurrentUnit.MICRO_AMP, n.detectedUnit)
        assertEquals(1500.0, result!!, 0.01)
    }

    @Test
    fun `device reporting milliamps (Samsung style)`() {
        val n = CurrentNormalizer()
        var result: Double? = null
        repeat(5) { result = n.normalize(1_800, isCharging = true) }
        assertEquals(CurrentNormalizer.CurrentUnit.MILLI_AMP, n.detectedUnit)
        assertEquals(1800.0, result!!, 0.01)
    }

    @Test
    fun `device that reports a negative value while charging gets its sign fixed`() {
        val n = CurrentNormalizer()
        var result: Double? = null
        repeat(5) { result = n.normalize(-2_000_000, isCharging = true) }
        assertEquals(-1, n.signFactor)
        assertEquals(2000.0, result!!, 0.01)

        // After unplugging, discharge should appear negative.
        repeat(10) { result = n.normalize(400_000, isCharging = false) }
        assertEquals(-400.0, result!!, 0.01)
    }

    @Test
    fun `unsupported value returns null`() {
        val n = CurrentNormalizer()
        assertEquals(null, n.normalize(Long.MIN_VALUE, isCharging = false))
    }
}
