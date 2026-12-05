package dev.wearpolygraph.core.diagnostics

import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType

/** Thống kê sống của một cảm biến (cho màn Diagnostics/Session). */
data class SensorStats(
    val type: SensorType,
    val totalSamples: Long,
    val callbacks: Long,
    /** Tần số ước lượng theo timestamp SDK trong cửa sổ gần nhất (Hz); null nếu chưa đủ dữ liệu. */
    val measuredHz: Double?,
    /** Tỷ lệ mẫu VALID trong cửa sổ gần nhất (0..1). */
    val validRatio: Double?,
    val lastReceivedElapsedNs: Long?,
    /** Độ trễ giữa timestamp SDK và thời điểm nhận của mẫu mới nhất (ms) — lớn khi SDK gom lô. */
    val lastDelayMs: Long?,
    val lastValues: List<Double?>,
    val lastQuality: QualityFlag?,
)

/**
 * Đo tốc độ callback và tần số mẫu thực tế. Dùng cho M0 để xác minh các con số
 * Samsung công bố trên chính Watch8 Classic. Thread-safe.
 */
class RateMeter(private val windowMs: Long = 10_000L) {
    private class Acc {
        var total = 0L
        var callbacks = 0L
        val window = ArrayDeque<Pair<Long, Boolean>>() // (sensor/receipt ms, valid)
        var lastElapsed: Long? = null
        var lastDelay: Long? = null
        var lastValues: List<Double?> = emptyList()
        var lastQuality: QualityFlag? = null
    }

    private val acc = mutableMapOf<SensorType, Acc>()

    @Synchronized
    fun record(samples: List<SensorSample>) {
        val touched = mutableSetOf<SensorType>()
        for (s in samples) {
            val a = acc.getOrPut(s.sensorType) { Acc() }
            a.total++
            touched += s.sensorType
            val ts = s.sensorTimestampMs ?: s.wallMs
            a.window.addLast(ts to (s.quality == QualityFlag.VALID))
            while (a.window.isNotEmpty() && ts - a.window.first().first > windowMs) a.window.removeFirst()
            a.lastElapsed = s.elapsedNs
            a.lastDelay = s.sensorTimestampMs?.let { s.wallMs - it }
            a.lastValues = s.values
            a.lastQuality = s.quality
        }
        touched.forEach { acc.getValue(it).callbacks++ }
    }

    @Synchronized
    fun snapshot(): Map<SensorType, SensorStats> = acc.mapValues { (type, a) ->
        val w = a.window
        val hz = if (w.size >= 2) {
            val span = w.last().first - w.first().first
            if (span > 0) (w.size - 1) * 1000.0 / span else null
        } else {
            null
        }
        SensorStats(
            type = type,
            totalSamples = a.total,
            callbacks = a.callbacks,
            measuredHz = hz,
            validRatio = if (w.isEmpty()) null else w.count { it.second }.toDouble() / w.size,
            lastReceivedElapsedNs = a.lastElapsed,
            lastDelayMs = a.lastDelay,
            lastValues = a.lastValues,
            lastQuality = a.lastQuality,
        )
    }

    @Synchronized
    fun reset() = acc.clear()
}
