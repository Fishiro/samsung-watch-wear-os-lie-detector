package dev.wearpolygraph.watch.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLevelMeterTest {
    @Test
    fun `im lang ve 0 noi to ve 1`() {
        assertEquals(0f, VoiceLevelMeter.normalize(0.0))
        assertEquals(0f, VoiceLevelMeter.normalize(30.0)) // ~30 dB
        assertEquals(1f, VoiceLevelMeter.normalize(20_000.0)) // ~86 dB
    }

    @Test
    fun `tang dan theo am luong`() {
        val a = VoiceLevelMeter.normalize(300.0)
        val b = VoiceLevelMeter.normalize(1_500.0)
        assertTrue(a in 0f..1f && b in 0f..1f && b > a)
    }
}
