package dev.wearpolygraph.core.storage

import dev.wearpolygraph.core.model.SessionMetadata
import dev.wearpolygraph.core.time.Clock
import dev.wearpolygraph.core.time.isoUtc
import java.io.File

/** Tóm tắt một phiên đã lưu để hiển thị ở màn History. */
data class SessionSummary(
    val dir: File,
    val metadata: SessionMetadata,
    val sizeBytes: Long,
) {
    val isComplete: Boolean get() = metadata.endTime != null
}

/**
 * Quản lý thư mục gốc chứa các phiên (`<root>/<session_id>/`).
 */
class SessionRepository(val root: File) {
    init {
        root.mkdirs()
    }

    fun sessionDir(sessionId: String): File = File(root, sessionId)

    /** Danh sách phiên, mới nhất trước. Thư mục không đọc được metadata sẽ bị bỏ qua. */
    fun list(): List<SessionSummary> =
        (root.listFiles { f -> f.isDirectory } ?: emptyArray())
            .mapNotNull { dir ->
                SessionWriter.readMetadata(dir)?.let { SessionSummary(dir, it, dirSize(dir)) }
            }
            .sortedByDescending { it.metadata.startWallMs }

    /**
     * Đánh dấu các phiên bị gián đoạn (app bị kill khi đang ghi): `end_time` còn null.
     * Không xóa dữ liệu, chỉ điền `end_reason` để phân tích biết phiên không trọn vẹn.
     * [activeSessionId] là phiên đang chạy thật (nếu có) — bỏ qua.
     */
    fun recoverInterrupted(clock: Clock, activeSessionId: String? = null): List<String> {
        val recovered = mutableListOf<String>()
        for (s in list()) {
            if (s.isComplete || s.metadata.sessionId == activeSessionId) continue
            val lastModified = s.dir.listFiles()?.maxOfOrNull { it.lastModified() } ?: clock.wallMs()
            val fixed = s.metadata.copy(
                endTime = isoUtc(lastModified),
                endWallMs = lastModified,
                endElapsedNs = null,
                endReason = END_REASON_RECOVERED,
            )
            SessionWriter(s.dir).use { it.writeMetadata(fixed) }
            recovered += s.metadata.sessionId
        }
        return recovered
    }

    fun delete(sessionId: String): Boolean = sessionDir(sessionId).deleteRecursively()

    private fun dirSize(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    companion object {
        const val END_REASON_RECOVERED = "APP_KILLED_RECOVERED"
    }
}
