package dev.wearpolygraph.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Thông tin thiết bị ghi lúc runtime. */
@Serializable
data class DeviceInfo(
    val model: String,
    val manufacturer: String,
    @SerialName("os_version") val osVersion: String,
    @SerialName("build_fingerprint") val buildFingerprint: String,
    @SerialName("sdk_version") val sdkVersion: String?,
    @SerialName("sensor_backend") val sensorBackend: SensorBackend,
)

@Serializable
data class EnvironmentInfo(
    @SerialName("room_temperature_c") val roomTemperatureC: Double? = null,
    val posture: String? = "seated",
    val notes: String = "",
)

/** Các yếu tố gây nhiễu khai báo trước phiên (null = không hỏi/không rõ). */
@Serializable
data class Confounders(
    val caffeine: Boolean? = null,
    val nicotine: Boolean? = null,
    @SerialName("recent_exercise") val recentExercise: Boolean? = null,
    val medication: Boolean? = null,
    @SerialName("poor_sleep") val poorSleep: Boolean? = null,
    val notes: String = "",
)

/** Nội dung `session.json`. Xem `schemas/session.schema.json`. */
@Serializable
data class SessionMetadata(
    @SerialName("schema_version") val schemaVersion: String = SCHEMA_VERSION,
    @SerialName("session_id") val sessionId: String,
    @SerialName("participant_code") val participantCode: String,
    @SerialName("protocol_version") val protocolVersion: String,
    val consent: Boolean,
    /** Phiên bản điều khoản người tham gia đã xem và nhấn Đồng ý trên đồng hồ (ví dụ "v1"). */
    @SerialName("consent_terms_version") val consentTermsVersion: String? = null,
    @SerialName("app_version") val appVersion: String,
    val device: DeviceInfo,
    @SerialName("start_time") val startTime: String,
    @SerialName("start_wall_ms") val startWallMs: Long,
    @SerialName("start_elapsed_ns") val startElapsedNs: Long,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("end_wall_ms") val endWallMs: Long? = null,
    @SerialName("end_elapsed_ns") val endElapsedNs: Long? = null,
    @SerialName("sensors_requested") val sensorsRequested: List<SensorType>,
    @SerialName("sensors_available") val sensorsAvailable: List<SensorType>,
    val environment: EnvironmentInfo = EnvironmentInfo(),
    val confounders: Confounders = Confounders(),
    @SerialName("end_reason") val endReason: String? = null,
) {
    companion object {
        const val SCHEMA_VERSION = "1.0"
        private val PARTICIPANT_CODE = Regex("^[A-Za-z0-9_-]{1,32}$")

        /** Mã người tham gia hợp lệ: chữ/số/gạch, tối đa 32 ký tự — không phải tên thật. */
        fun isValidParticipantCode(code: String): Boolean = PARTICIPANT_CODE.matches(code)
    }
}

/** Một dòng của `events.jsonl`. Xem `schemas/event.schema.json`. */
@Serializable
data class EventMarker(
    @SerialName("event_id") val eventId: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("event_type") val eventType: EventType,
    @SerialName("timestamp_wall_ms") val wallMs: Long,
    @SerialName("timestamp_elapsed_ns") val elapsedNs: Long,
    val source: EventSource,
    @SerialName("question_id") val questionId: String? = null,
    @SerialName("question_category") val questionCategory: QuestionCategory? = null,
    @SerialName("answer_ground_truth") val answerGroundTruth: Boolean? = null,
    @SerialName("operator_note") val operatorNote: String = "",
    @SerialName("system_code") val systemCode: String? = null,
    val detail: JsonObject? = null,
)
