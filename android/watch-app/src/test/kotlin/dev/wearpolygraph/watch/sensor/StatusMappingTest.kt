package dev.wearpolygraph.watch.sensor

import dev.wearpolygraph.core.model.QualityFlag
import org.junit.Assert.assertEquals
import org.junit.Test

/** Kiểm tra ánh xạ mã STATUS của Samsung SDK theo API reference. */
class StatusMappingTest {
    @Test
    fun eda() {
        assertEquals(QualityFlag.VALID, StatusMapping.eda(0))
        assertEquals(QualityFlag.NO_CONTACT, StatusMapping.eda(-5))
        assertEquals(QualityFlag.LOW_QUALITY, StatusMapping.eda(-10))
        assertEquals(QualityFlag.UNKNOWN, StatusMapping.eda(null))
    }

    @Test
    fun heartRate() {
        assertEquals(QualityFlag.VALID, StatusMapping.heartRate(1))
        assertEquals(QualityFlag.LOW_QUALITY, StatusMapping.heartRate(0))
        assertEquals(QualityFlag.MOTION, StatusMapping.heartRate(-2))
        assertEquals(QualityFlag.NO_CONTACT, StatusMapping.heartRate(-3))
        assertEquals(QualityFlag.INVALID, StatusMapping.heartRate(-999))
    }

    @Test
    fun ibi() {
        assertEquals(QualityFlag.VALID, StatusMapping.ibi(0, 820))
        assertEquals(QualityFlag.INVALID, StatusMapping.ibi(-1, 820))
        assertEquals(QualityFlag.INVALID, StatusMapping.ibi(0, 0))
    }

    @Test
    fun ppgVaNhietDo() {
        assertEquals(QualityFlag.VALID, StatusMapping.ppg(0))
        assertEquals(QualityFlag.INVALID, StatusMapping.ppg(-1))
        assertEquals(QualityFlag.VALID, StatusMapping.skinTemperature(0))
        assertEquals(QualityFlag.INVALID, StatusMapping.skinTemperature(-1))
    }
}
