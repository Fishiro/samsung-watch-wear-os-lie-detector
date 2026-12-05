package dev.wearpolygraph.core.storage

import dev.wearpolygraph.core.model.SensorSample
import java.math.BigDecimal

/**
 * Định dạng CSV dùng chung: dấu phẩy, dấu chấm thập phân, ô rỗng = thiếu,
 * không dùng ký hiệu khoa học. Mọi giá trị là số hoặc enum nên không cần quote.
 */
object CsvFormat {
    fun headerLine(columns: List<String>): String = columns.joinToString(",")

    fun formatNumber(value: Double?, integer: Boolean): String = when {
        value == null || value.isNaN() || value.isInfinite() -> ""
        integer -> Math.round(value).toString()
        else -> BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
    }

    fun row(sample: SensorSample): String {
        val sb = StringBuilder(96)
        sb.append(sample.wallMs).append(',')
            .append(sample.elapsedNs).append(',')
            .append(sample.sensorTimestampMs ?: "").append(',')
            .append(sample.quality.name).append(',')
            .append(sample.rawStatus ?: "")
        sample.sensorType.valueColumns.forEachIndexed { i, col ->
            sb.append(',').append(formatNumber(sample.values[i], col.integer))
        }
        return sb.toString()
    }
}
