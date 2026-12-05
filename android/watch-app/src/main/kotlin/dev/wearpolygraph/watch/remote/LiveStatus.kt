package dev.wearpolygraph.watch.remote

import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.EventMarker
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File

/** Ảnh chụp trạng thái để app desktop hiển thị (đọc `files/live.json` qua ADB). */
data class LiveSnapshot(
    val wallMs: Long,
    val state: String,
    val sessionId: String?,
    val participantCode: String?,
    val startWallMs: Long?,
    val batteryPct: Int?,
    val lastEvent: EventMarker?,
    val stats: Collection<SensorStats>,
    val error: String?,
)

/**
 * Ghi `live.json` mỗi giây trong phiên. Ghi ra file tạm rồi đổi tên để desktop không bao giờ
 * đọc phải file ghi dở. Chỉ nằm trong thư mục riêng của app (không ai khác đọc được).
 */
class LiveStatusWriter(private val file: File) {
    fun write(s: LiveSnapshot) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(toJson(s).toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    companion object {
        const val VERSION = 1

        fun toJson(s: LiveSnapshot): JsonObject = buildJsonObject {
            put("v", VERSION)
            put("updated_wall_ms", s.wallMs)
            put("state", s.state)
            put("session_id", s.sessionId)
            put("participant_code", s.participantCode)
            put("start_wall_ms", s.startWallMs)
            put("battery_pct", s.batteryPct)
            put("error", s.error)
            put(
                "last_event",
                s.lastEvent?.let { e ->
                    buildJsonObject {
                        put("event_type", e.eventType.name)
                        put("question_id", e.questionId)
                        put("question_category", e.questionCategory?.name)
                        put("source", e.source.name)
                        put("timestamp_wall_ms", e.wallMs)
                    }
                } ?: JsonNull,
            )
            putJsonObject("sensors") {
                s.stats.sortedBy { it.type.ordinal }.forEach { st ->
                    putJsonObject(st.type.name) {
                        put("hz", st.measuredHz)
                        put("valid_ratio", st.validRatio)
                        put("delay_ms", st.lastDelayMs)
                        put("total", st.totalSamples)
                        put("last", buildJsonArray { st.lastValues.forEach { add(it?.let(::JsonPrimitive) ?: JsonNull) } })
                    }
                }
            }
        }
    }
}
