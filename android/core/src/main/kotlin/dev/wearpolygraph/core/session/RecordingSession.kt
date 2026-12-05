package dev.wearpolygraph.core.session

import dev.wearpolygraph.core.diagnostics.RateMeter
import dev.wearpolygraph.core.model.EventMarker
import dev.wearpolygraph.core.model.EventSource
import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.model.SessionMetadata
import dev.wearpolygraph.core.model.SystemCode
import dev.wearpolygraph.core.sensor.SensorListener
import dev.wearpolygraph.core.storage.SessionWriter
import dev.wearpolygraph.core.time.Clock
import dev.wearpolygraph.core.time.IdGenerator
import dev.wearpolygraph.core.time.isoUtc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Điều phối một phiên ghi: state machine + ghi file + event marker.
 * Không phụ thuộc Android; `RecordingService` trên đồng hồ chỉ nối [SensorListener] vào đây.
 *
 * Luồng chuẩn: [start] → [beginBaseline] → [endBaseline] → (các [mark]) → [stop].
 * Mỗi lần đổi trạng thái sinh một event `SYSTEM/STATE_CHANGED`.
 */
class RecordingSession(
    initialMetadata: SessionMetadata,
    private val writer: SessionWriter,
    private val clock: Clock,
    private val ids: IdGenerator = IdGenerator.RANDOM,
    val rateMeter: RateMeter = RateMeter(),
) : SensorListener {
    private val machine = SessionStateMachine()
    private val _state = MutableStateFlow(SessionState.IDLE)
    val state: StateFlow<SessionState> = _state

    @Volatile
    var metadata: SessionMetadata = initialMetadata
        private set

    val sessionId: String get() = metadata.sessionId

    /** Số mẫu bị bỏ do đến ngoài lúc ghi (trước baseline hoặc sau khi dừng). */
    @Volatile
    var droppedSamples: Long = 0
        private set

    private val _events = MutableStateFlow<List<EventMarker>>(emptyList())

    /** Các event không phải SYSTEM gần nhất (cho UI hiển thị). */
    val recentEvents: StateFlow<List<EventMarker>> = _events

    init {
        require(initialMetadata.consent) { "Không thể tạo phiên khi chưa có đồng ý (consent)" }
        require(SessionMetadata.isValidParticipantCode(initialMetadata.participantCode)) {
            "participant_code không hợp lệ: chỉ dùng mã ẩn danh như P001"
        }
    }

    /** IDLE → PREPARING: ghi session.json lần đầu. */
    @Synchronized
    fun start() {
        transition(SessionState.PREPARING)
        writer.writeMetadata(metadata)
    }

    /** Cập nhật danh sách cảm biến khả dụng sau khi kết nối SDK (trước baseline). */
    @Synchronized
    fun updateSensors(requested: Set<SensorType>, available: Set<SensorType>, sdkVersion: String?) {
        metadata = metadata.copy(
            sensorsRequested = requested.sortedBy { it.ordinal },
            sensorsAvailable = available.sortedBy { it.ordinal },
            device = metadata.device.copy(sdkVersion = sdkVersion ?: metadata.device.sdkVersion),
        )
        writer.writeMetadata(metadata)
    }

    /** PREPARING → BASELINE: bắt đầu giai đoạn nghỉ lấy baseline. */
    @Synchronized
    fun beginBaseline() {
        transition(SessionState.BASELINE)
        appendEvent(newEvent(EventType.BASELINE_START, EventSource.WATCH))
    }

    /** BASELINE → RUNNING: kết thúc baseline, bắt đầu phần hỏi đáp. */
    @Synchronized
    fun endBaseline() {
        transition(SessionState.RUNNING)
        appendEvent(newEvent(EventType.BASELINE_END, EventSource.WATCH))
    }

    /**
     * Gắn một marker do người điều phối bấm. Chỉ hợp lệ khi đang ghi.
     * Không dùng cho SYSTEM/BASELINE_* (dùng hàm riêng).
     */
    @Synchronized
    fun mark(
        type: EventType,
        questionId: String? = null,
        category: QuestionCategory? = null,
        note: String = "",
        groundTruth: Boolean? = null,
        source: EventSource = EventSource.WATCH,
    ): EventMarker {
        require(type != EventType.SYSTEM && type != EventType.BASELINE_START && type != EventType.BASELINE_END) {
            "Loại event $type do hệ thống tự sinh"
        }
        check(machine.state.isRecording) { "Chỉ gắn marker khi phiên đang ghi (hiện: ${machine.state})" }
        val e = newEvent(type, source).copy(
            questionId = questionId,
            questionCategory = category,
            operatorNote = note,
            answerGroundTruth = groundTruth,
        )
        appendEvent(e)
        return e
    }

    /** Ghi một event SYSTEM (lỗi cảm biến, pin, flush...). Bỏ qua nếu phiên đã kết thúc. */
    @Synchronized
    fun systemEvent(code: String, detail: JsonObject? = null) {
        if (machine.state == SessionState.IDLE || machine.state.isTerminal) return
        appendEvent(newEvent(EventType.SYSTEM, EventSource.SYSTEM).copy(systemCode = code, detail = detail))
    }

    override fun onSamples(samples: List<SensorSample>) {
        rateMeter.record(samples)
        synchronized(this) {
            // Nhận cả lúc STOPPING để giữ dữ liệu từ flush() cuối cùng.
            if (machine.state.isRecording || machine.state == SessionState.STOPPING) {
                runCatching { writer.appendSamples(samples) }.onFailure {
                    systemEvent(SystemCode.WRITE_ERROR, detailOf("message" to (it.message ?: it.javaClass.name)))
                }
            } else {
                droppedSamples += samples.size
            }
        }
    }

    override fun onSensorError(type: SensorType?, code: String, message: String) {
        systemEvent(
            SystemCode.SENSOR_ERROR,
            detailOf("sensor" to (type?.name ?: ""), "code" to code, "message" to message),
        )
    }

    override fun onFlushCompleted(type: SensorType) {
        systemEvent(SystemCode.FLUSH, detailOf("sensor" to type.name))
    }

    /** Flush buffer ra đĩa; gọi định kỳ. */
    fun flushToDisk() = writer.flush()

    /** Chuyển sang ERROR (ví dụ mất kết nối SDK không phục hồi được). */
    @Synchronized
    fun fail(reason: String) {
        if (!machine.canTransition(SessionState.ERROR)) return
        transition(SessionState.ERROR, detailOf("reason" to reason))
        metadata = metadata.copy(endReason = reason)
    }

    /**
     * Dừng phiên: → STOPPING, chạy [beforeClose] (ví dụ flush SDK lần cuối),
     * ghi metadata kết thúc, → STOPPED, đóng file.
     */
    fun stop(reason: String = "USER_STOP", beforeClose: () -> Unit = {}) {
        synchronized(this) {
            if (machine.state.isTerminal) return
            if (machine.state != SessionState.STOPPING) transition(SessionState.STOPPING)
        }
        runCatching(beforeClose)
        synchronized(this) {
            val wall = clock.wallMs()
            metadata = metadata.copy(
                endTime = isoUtc(wall),
                endWallMs = wall,
                endElapsedNs = clock.elapsedNs(),
                endReason = metadata.endReason ?: reason,
            )
            transition(SessionState.STOPPED)
            writer.writeMetadata(metadata)
            writer.close()
        }
    }

    private fun transition(to: SessionState, extra: JsonObject? = null) {
        val from = machine.transition(to)
        _state.value = to
        val detail = buildJsonObject {
            put("from", from.name)
            put("to", to.name)
            extra?.forEach { (k, v) -> put(k, v) }
        }
        appendEvent(newEvent(EventType.SYSTEM, EventSource.SYSTEM).copy(systemCode = SystemCode.STATE_CHANGED, detail = detail))
    }

    private fun appendEvent(e: EventMarker) {
        writer.appendEvent(e)
        if (e.eventType != EventType.SYSTEM) _events.value = (_events.value + e).takeLast(RECENT_EVENTS)
    }

    private fun newEvent(type: EventType, source: EventSource) = EventMarker(
        eventId = ids.next(),
        sessionId = metadata.sessionId,
        eventType = type,
        wallMs = clock.wallMs(),
        elapsedNs = clock.elapsedNs(),
        source = source,
    )

    companion object {
        private const val RECENT_EVENTS = 20

        fun detailOf(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(
            pairs.associate { (k, v) ->
                k to when (v) {
                    null -> kotlinx.serialization.json.JsonNull
                    is Number -> JsonPrimitive(v)
                    is Boolean -> JsonPrimitive(v)
                    else -> JsonPrimitive(v.toString())
                }
            },
        )
    }
}
