package dev.wearpolygraph.core.sensor

import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.SensorBackend
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Nguồn cảm biến GIẢ để chạy app trên emulator/CI khi không có Samsung SDK hoặc đồng hồ.
 * Sinh tín hiệu tổng hợp đúng tần số danh nghĩa (EDA/HR 1 Hz, PPG/ACC 25 Hz, nhiệt độ 1/10 Hz),
 * gửi theo lô mỗi [batchMs] để mô phỏng callback của SDK.
 *
 * Dữ liệu này KHÔNG có giá trị nghiên cứu; session.json ghi `sensor_backend = fake`.
 */
class FakeSensorSource(
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val batchMs: Long = 1_000L,
    seed: Int = 42,
) : SensorSource {
    override val backend = SensorBackend.FAKE

    private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connection: StateFlow<ConnectionState> = _connection

    private val random = Random(seed)
    private var job: Job? = null
    private var listener: SensorListener? = null
    private var active: Set<SensorType> = emptySet()
    private var tickIndex = 0L

    override fun connect() {
        _connection.value = ConnectionState.Connected(SUPPORTED, serviceVersion = "fake-1.0")
    }

    override fun start(types: Set<SensorType>, listener: SensorListener): Set<SensorType> {
        stop()
        // IBI đi kèm HEART_RATE như trên SDK thật.
        val enabled = types.intersect(SUPPORTED).let { if (SensorType.HEART_RATE in it) it + SensorType.IBI else it }
        this.listener = listener
        active = enabled
        job = scope.launch {
            while (isActive) {
                delay(batchMs)
                emitBatch(batchMs)
            }
        }
        return enabled
    }

    override fun flush() {
        active.forEach { listener?.onFlushCompleted(it) }
    }

    override fun stop() {
        job?.cancel()
        job = null
        active = emptySet()
    }

    override fun disconnect() {
        stop()
        _connection.value = ConnectionState.Disconnected
    }

    /** Sinh dữ liệu cho một khoảng [spanMs] kết thúc tại thời điểm hiện tại. Public để test. */
    fun emitBatch(spanMs: Long) {
        val l = listener ?: return
        val endWall = clock.wallMs()
        val endElapsed = clock.elapsedNs()
        val out = ArrayList<SensorSample>(64)
        for (type in active) {
            if (type == SensorType.IBI) continue // sinh cùng HEART_RATE
            val hz = when (type) {
                SensorType.SKIN_TEMPERATURE -> 0.1
                else -> type.nominalHz ?: 1.0
            }
            val n = if (hz >= 1.0) {
                (spanMs * hz / 1000.0).roundToInt().coerceAtLeast(1)
            } else {
                // Tần số < 1 Hz: phát 1 mẫu mỗi khi qua đủ chu kỳ (ví dụ nhiệt độ da mỗi 10 s).
                val periodTicks = (1000.0 / hz / spanMs).roundToInt().coerceAtLeast(1)
                if (tickIndex % periodTicks == 0L) 1 else 0
            }
            for (i in 0 until n) {
                val offsetMs = ((n - 1 - i) * 1000.0 / hz).toLong()
                val sensorTs = endWall - offsetMs
                val t = sensorTs / 1000.0
                out += sample(type, endWall, endElapsed, sensorTs, t)
                if (type == SensorType.HEART_RATE) out += ibiSamples(endWall, endElapsed, sensorTs, out.last())
            }
        }
        tickIndex++
        if (out.isNotEmpty()) l.onSamples(out)
    }

    private fun sample(type: SensorType, wall: Long, elapsed: Long, sensorTs: Long, t: Double): SensorSample {
        val values: List<Double?> = when (type) {
            SensorType.EDA -> listOf(2.0 + 0.3 * sin(2 * PI * t / 60.0) + random.nextDouble(-0.02, 0.02))
            SensorType.HEART_RATE -> listOf((70 + 4 * sin(2 * PI * t / 30.0) + random.nextDouble(-1.0, 1.0)).roundToInt().toDouble())
            SensorType.PPG -> {
                val pulse = sin(2 * PI * t * 1.2)
                listOf(100_000 + 2_000 * pulse, 80_000 + 1_500 * pulse, 60_000 + 1_000 * pulse).map { it.roundToInt().toDouble() }
            }
            SensorType.ACCELEROMETER -> List(3) { random.nextInt(-40, 40).toDouble() }
            SensorType.SKIN_TEMPERATURE -> listOf(33.5 + random.nextDouble(-0.1, 0.1), 26.0 + random.nextDouble(-0.1, 0.1))
            SensorType.IBI -> error("IBI được sinh riêng")
        }
        val rawStatus = when (type) {
            SensorType.HEART_RATE -> 1
            SensorType.EDA, SensorType.PPG, SensorType.SKIN_TEMPERATURE -> 0
            else -> null
        }
        return SensorSample(type, wall, elapsed, sensorTs, QualityFlag.VALID, rawStatus, values)
    }

    private fun ibiSamples(wall: Long, elapsed: Long, sensorTs: Long, hr: SensorSample): List<SensorSample> {
        val bpm = hr.values[0] ?: return emptyList()
        val ibi = (60_000.0 / bpm).roundToInt().toDouble()
        return listOf(SensorSample(SensorType.IBI, wall, elapsed, sensorTs, QualityFlag.VALID, 0, listOf(ibi, 0.0)))
    }

    companion object {
        val SUPPORTED: Set<SensorType> = SensorType.entries.toSet()
    }
}
