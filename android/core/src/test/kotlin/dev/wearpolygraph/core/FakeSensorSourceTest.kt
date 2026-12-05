package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.core.sensor.FakeSensorSource
import dev.wearpolygraph.core.sensor.SensorListener
import dev.wearpolygraph.core.diagnostics.RateMeter
import dev.wearpolygraph.core.time.ManualClock
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeSensorSourceTest {
    @Test
    fun `sinh du lieu dung tan so danh nghia`() {
        val clock = ManualClock()
        val src = FakeSensorSource(TestScope(), clock)
        src.connect()
        assertTrue(src.connection.value is ConnectionState.Connected)

        val received = mutableListOf<SensorSample>()
        val meter = RateMeter()
        val enabled = src.start(setOf(SensorType.EDA, SensorType.HEART_RATE, SensorType.PPG), object : SensorListener {
            override fun onSamples(samples: List<SensorSample>) { received += samples; meter.record(samples) }
            override fun onSensorError(type: SensorType?, code: String, message: String) {}
        })
        assertTrue(SensorType.IBI in enabled)

        repeat(10) { clock.advanceMs(1000); src.emitBatch(1000) }
        val byType = received.groupBy { it.sensorType }.mapValues { it.value.size }
        assertEquals(10, byType[SensorType.EDA])
        assertEquals(10, byType[SensorType.HEART_RATE])
        assertEquals(250, byType[SensorType.PPG])
        val ppgHz = meter.snapshot().getValue(SensorType.PPG).measuredHz!!
        assertEquals(25.0, ppgHz, 0.5)
    }
}
