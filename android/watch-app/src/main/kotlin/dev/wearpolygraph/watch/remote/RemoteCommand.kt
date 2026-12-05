package dev.wearpolygraph.watch.remote

import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory

/**
 * Lệnh từ app desktop (gửi qua ADB, xem docs/desktop-control.md).
 *
 * Mọi tham số được kiểm tra theo whitelist trước khi chạm vào dữ liệu phiên: lệnh lạ hoặc
 * tham số sai định dạng bị từ chối, không đoán. Kotlin thuần để unit test được.
 */
sealed interface RemoteCommand {
    data object Ping : RemoteCommand
    data class Start(val participantCode: String) : RemoteCommand
    data object EndBaseline : RemoteCommand
    data class Mark(val type: EventType, val questionId: String?, val category: QuestionCategory?, val note: String) : RemoteCommand
    data object Stop : RemoteCommand

    /** Hủy yêu cầu đồng ý đang chờ trên đồng hồ (người điều phối đổi ý trước khi người tham gia nhấn). */
    data object Cancel : RemoteCommand
    data class Delete(val sessionId: String) : RemoteCommand

    companion object {
        const val EXTRA_CMD = "cmd"
        const val EXTRA_PARTICIPANT = "participant"
        const val EXTRA_CONSENT = "consent"
        const val EXTRA_TYPE = "type"
        const val EXTRA_QUESTION = "question"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_NOTE = "note"
        const val EXTRA_SESSION = "session"

        const val MAX_NOTE = 200
        private val PARTICIPANT = Regex("^P\\d{3}$")
        private val QUESTION = Regex("^Q\\d{2,3}$")
        private val UUID = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

        /** Marker desktop được phép gửi; BASELINE_* và SYSTEM do hệ thống tự sinh. */
        val MARKABLE = setOf(
            EventType.QUESTION_START, EventType.ANSWER_START, EventType.ANSWER_END, EventType.FOLLOW_UP,
            EventType.DISTRACTION, EventType.MOVEMENT, EventType.SENSOR_ADJUSTMENT, EventType.NOTE,
        )

        /**
         * Phân tích tham số intent (đã đổi thành map chuỗi).
         * Trả về [Result.failure] kèm lý do tiếng Việt nếu lệnh không hợp lệ.
         */
        fun parse(extras: Map<String, String?>): Result<RemoteCommand> = runCatching {
            when (val cmd = extras[EXTRA_CMD]) {
                "ping" -> Ping
                "start" -> {
                    val code = extras[EXTRA_PARTICIPANT].orEmpty()
                    require(PARTICIPANT.matches(code)) { "Mã người tham gia phải dạng P001" }
                    require(extras[EXTRA_CONSENT] == "true") { "Thiếu xác nhận đồng ý (consent=true)" }
                    Start(code)
                }
                "end_baseline" -> EndBaseline
                "mark" -> {
                    val type = EventType.entries.firstOrNull { it.name == extras[EXTRA_TYPE] }
                    require(type != null && type in MARKABLE) { "Loại marker không hợp lệ: ${extras[EXTRA_TYPE]}" }
                    val q = extras[EXTRA_QUESTION]?.takeIf { it.isNotEmpty() }
                    require(q == null || QUESTION.matches(q)) { "Mã câu hỏi phải dạng Q01" }
                    val catName = extras[EXTRA_CATEGORY]?.takeIf { it.isNotEmpty() }
                    val cat = catName?.let { n -> QuestionCategory.entries.firstOrNull { it.name == n } }
                    require(catName == null || cat != null) { "Nhóm câu hỏi không hợp lệ: $catName" }
                    Mark(type, q, cat, sanitizeNote(extras[EXTRA_NOTE].orEmpty()))
                }
                "stop" -> Stop
                "cancel" -> Cancel
                "delete" -> {
                    val id = extras[EXTRA_SESSION].orEmpty()
                    require(UUID.matches(id)) { "session_id không hợp lệ" }
                    Delete(id)
                }
                else -> throw IllegalArgumentException("Lệnh không hỗ trợ: $cmd")
            }
        }

        /** Ghi chú: bỏ ký tự điều khiển, cắt độ dài. */
        fun sanitizeNote(note: String): String =
            note.filter { !it.isISOControl() }.trim().take(MAX_NOTE)
    }
}
