package dev.wearpolygraph.watch.service

import dev.wearpolygraph.core.diagnostics.RateMeter
import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.core.sensor.SensorListener
import dev.wearpolygraph.core.sensor.SensorSource
import dev.wearpolygraph.core.storage.SessionJson
import dev.wearpolygraph.core.time.Clock
import dev.wearpolygraph.core.time.isoUtc
import dev.wearpolygraph.watch.data.DeviceInfoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File

/** Trạng thái màn Diagnostics. */
data class DiagnosticsState(
    val running: Boolean = false,
    val connection: ConnectionState = ConnectionState.Disconnected,
    val enabled: Set<SensorType> = emptySet(),
    val stats: Map<SensorType, SensorStats> = emptyMap(),
    val errors: List<String> = emptyList(),
    val logFile: File? = null,
    val startedWallMs: Long? = null,
)

/**
 * M0 — kiểm tra khả năng SDK trên thiết bị thật: kết nối, capability, tốc độ callback
 * và tần số mẫu đo được. Mỗi giây ghi một dòng tóm tắt vào `diagnostics/diagnostics_<time>.jsonl`
 * để mang về so sánh (xem docs/device-validation-checklist.md).
 */
class DiagnosticsController(
    private val source: SensorSource,
    private val dir: File,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val isRecordingActive: () -> Boolean,
) {
    private val _state = MutableStateFlow(DiagnosticsState())
    val state: StateFlow<DiagnosticsState> = _state
    private var job: Job? = null
    private val meter = RateMeter(windowMs = 10_000)

    fun connect() {
        scope.launch { _state.value = _state.value.copy(connection = source.connectAndAwait()) }
    }

    fun start() {
        if (_state.value.running) return
        if (isRecordingActive()) {
            addError("Đang có phiên ghi — dừng phiên trước khi chạy Diagnostics")
            return
        }
        meter.reset()
        job = scope.launch {
            val conn = source.connectAndAwait()
            _state.value = _state.value.copy(connection = conn)
            if (conn !is ConnectionState.Connected) {
                addError("Kết nối thất bại: $conn")
                return@launch
            }
            val startWall = clock.wallMs()
            val logFile = File(dir, "diagnostics_${isoUtc(startWall).replace(':', '-')}.jsonl")
            val enabled = source.start(conn.available, object : SensorListener {
                override fun onSamples(samples: List<SensorSample>) = meter.record(samples)
                override fun onSensorError(type: SensorType?, code: String, message: String) =
                    addError("${type ?: "-"}: $code — $message")
            })
            _state.value = _state.value.copy(running = true, enabled = enabled, logFile = logFile, startedWallMs = startWall)
            logFile.appendText(headerLine(conn, enabled) + "\n")
            while (isActive) {
                delay(1_000)
                val stats = meter.snapshot()
                _state.value = _state.value.copy(stats = stats, connection = source.connection.value)
                runCatching { logFile.appendText(statsLine(stats) + "\n") }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        source.stop()
        _state.value = _state.value.copy(running = false)
    }

    private fun addError(msg: String) {
        _state.value = _state.value.copy(errors = (_state.value.errors + "${isoUtc(clock.wallMs())} $msg").takeLast(10))
    }

    private fun headerLine(conn: ConnectionState.Connected, enabled: Set<SensorType>): String {
        val device = DeviceInfoProvider.current(conn.serviceVersion)
        return SessionJson.encodeToString(
            kotlinx.serialization.json.JsonObject.serializer(),
            buildJsonObject {
                put("type", "header")
                put("wall_ms", clock.wallMs())
                put("model", device.model)
                put("os_version", device.osVersion)
                put("build_fingerprint", device.buildFingerprint)
                put("sdk_version", device.sdkVersion)
                put("sensor_backend", device.sensorBackend.name)
                put("available", JsonArray(conn.available.map { JsonPrimitive(it.name) }))
                put("enabled", JsonArray(enabled.map { JsonPrimitive(it.name) }))
            },
        )
    }

    private fun statsLine(stats: Map<SensorType, SensorStats>): String = SessionJson.encodeToString(
        kotlinx.serialization.json.JsonObject.serializer(),
        buildJsonObject {
            put("type", "stats")
            put("wall_ms", clock.wallMs())
            put("elapsed_ns", clock.elapsedNs())
            putJsonObject("sensors") {
                stats.forEach { (t, s) ->
                    putJsonObject(t.name) {
                        put("total", s.totalSamples)
                        put("callbacks", s.callbacks)
                        put("measured_hz", s.measuredHz)
                        put("valid_ratio", s.validRatio)
                        put("last_delay_ms", s.lastDelayMs)
                        put("last_quality", s.lastQuality?.name)
                        put("last_values", JsonArray(s.lastValues.map { v -> v?.let { JsonPrimitive(it) } ?: JsonNull }))
                    }
                }
            }
        },
    )
}
