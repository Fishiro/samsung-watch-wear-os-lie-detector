package dev.wearpolygraph.core.session

/**
 * Trạng thái của một phiên ghi.
 *
 * ```
 * IDLE → PREPARING → BASELINE → RUNNING → STOPPING → STOPPED
 *            │           │          │          ▲
 *            └───────────┴──────────┴→ ERROR ──┘
 * ```
 * BASELINE → STOPPING được phép (dừng sớm khi người tham gia muốn ngừng).
 */
enum class SessionState {
    IDLE,
    PREPARING,
    BASELINE,
    RUNNING,
    STOPPING,
    STOPPED,
    ERROR,
    ;

    /** Phiên đang ghi dữ liệu cảm biến. */
    val isRecording: Boolean get() = this == BASELINE || this == RUNNING

    val isTerminal: Boolean get() = this == STOPPED
}

class IllegalSessionTransition(from: SessionState, to: SessionState) :
    IllegalStateException("Không thể chuyển trạng thái phiên từ $from sang $to")

/**
 * State machine thuần, không phụ thuộc Android. Không thread-safe —
 * người gọi ([RecordingSession]) chịu trách nhiệm đồng bộ hóa.
 */
class SessionStateMachine(initial: SessionState = SessionState.IDLE) {
    var state: SessionState = initial
        private set

    fun canTransition(to: SessionState): Boolean = to in ALLOWED.getValue(state)

    /** Chuyển trạng thái; ném [IllegalSessionTransition] nếu không hợp lệ. Trả về trạng thái cũ. */
    fun transition(to: SessionState): SessionState {
        if (!canTransition(to)) throw IllegalSessionTransition(state, to)
        val from = state
        state = to
        return from
    }

    companion object {
        private val ALLOWED: Map<SessionState, Set<SessionState>> = mapOf(
            SessionState.IDLE to setOf(SessionState.PREPARING),
            SessionState.PREPARING to setOf(SessionState.BASELINE, SessionState.ERROR, SessionState.STOPPING),
            SessionState.BASELINE to setOf(SessionState.RUNNING, SessionState.STOPPING, SessionState.ERROR),
            SessionState.RUNNING to setOf(SessionState.STOPPING, SessionState.ERROR),
            SessionState.STOPPING to setOf(SessionState.STOPPED, SessionState.ERROR),
            SessionState.ERROR to setOf(SessionState.STOPPING, SessionState.STOPPED),
            SessionState.STOPPED to emptySet(),
        )
    }
}
