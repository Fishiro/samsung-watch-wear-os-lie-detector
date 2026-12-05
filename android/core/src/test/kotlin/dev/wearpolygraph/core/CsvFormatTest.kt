package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.storage.CsvFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CsvFormatTest {
    @Test
    fun `so thuc khong dung ky hieu khoa hoc va bo so 0 thua`() {
        assertEquals("0.0001", CsvFormat.formatNumber(1e-4, integer = false))
        assertEquals("2.5", CsvFormat.formatNumber(2.50, integer = false))
        assertEquals("12345678", CsvFormat.formatNumber(1.2345678e7, integer = false))
        assertEquals("", CsvFormat.formatNumber(null, integer = false))
        assertEquals("", CsvFormat.formatNumber(Double.NaN, integer = false))
        assertEquals("72", CsvFormat.formatNumber(72.4, integer = true))
    }

    @Test
    fun `dong EDA dung thu tu cot, o thieu de rong`() {
        val s = SensorSample(SensorType.EDA, 1000, 2000, null, QualityFlag.NO_CONTACT, -5, listOf(null))
        assertEquals("1000,2000,,NO_CONTACT,-5,", CsvFormat.row(s))
    }

    @Test
    fun `dong PPG ghi so nguyen`() {
        val s = SensorSample(SensorType.PPG, 1, 2, 3, QualityFlag.VALID, 0, listOf(100.0, 200.0, 300.0))
        assertEquals("1,2,3,VALID,0,100,200,300", CsvFormat.row(s))
    }

    @Test
    fun `so gia tri phai khop so cot`() {
        assertThrows(IllegalArgumentException::class.java) {
            SensorSample(SensorType.ACCELEROMETER, 1, 2, 3, QualityFlag.VALID, null, listOf(1.0))
        }
    }
}
