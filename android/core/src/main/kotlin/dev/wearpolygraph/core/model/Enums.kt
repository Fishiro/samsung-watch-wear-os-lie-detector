package dev.wearpolygraph.core.model

import kotlinx.serialization.Serializable

/**
 * Cờ chất lượng của một mẫu. Ánh xạ từ mã trạng thái SDK được thực hiện ở tầng
 * nguồn cảm biến; mã gốc vẫn được lưu ở cột `raw_status` để có thể ánh xạ lại.
 */
@Serializable
enum class QualityFlag { VALID, LOW_QUALITY, NO_CONTACT, MOTION, INVALID, UNKNOWN }

/** Loại event marker. Không có loại nào mang nghĩa "nói dối". */
@Serializable
enum class EventType {
    QUESTION_START,
    ANSWER_START,
    ANSWER_END,
    FOLLOW_UP,
    DISTRACTION,
    MOVEMENT,
    SENSOR_ADJUSTMENT,
    NOTE,
    BASELINE_START,
    BASELINE_END,
    SYSTEM,
}

/** Nhóm câu hỏi theo cấu trúc tham khảo CQT (xem docs/protocol.md). */
@Serializable
enum class QuestionCategory { NEUTRAL, COMPARISON, RELEVANT, KNOWN_TRUTH, KNOWN_FALSE }

/** Nơi phát sinh event. DESKTOP = lệnh từ app desktop qua ADB (xem docs/desktop-control.md). */
@Serializable
enum class EventSource { WATCH, PHONE, DESKTOP, SYSTEM }

/** Backend cảm biến đang dùng: thật (Samsung SDK) hay dữ liệu giả. */
@Serializable
enum class SensorBackend {
    @kotlinx.serialization.SerialName("samsung")
    SAMSUNG,

    @kotlinx.serialization.SerialName("fake")
    FAKE,
}

/** Mã con cho event SYSTEM. Dùng hằng chuỗi để dễ mở rộng mà không đổi schema. */
object SystemCode {
    const val STATE_CHANGED = "STATE_CHANGED"
    const val SENSOR_CONNECTED = "SENSOR_CONNECTED"
    const val SENSOR_DISCONNECTED = "SENSOR_DISCONNECTED"
    const val SENSOR_ERROR = "SENSOR_ERROR"
    const val SENSOR_STARTED = "SENSOR_STARTED"
    const val SENSOR_UNAVAILABLE = "SENSOR_UNAVAILABLE"
    const val FLUSH = "FLUSH"
    const val BATTERY = "BATTERY"
    const val WRITE_ERROR = "WRITE_ERROR"
}
