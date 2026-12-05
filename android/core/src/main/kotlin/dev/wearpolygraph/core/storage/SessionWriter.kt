package dev.wearpolygraph.core.storage

import dev.wearpolygraph.core.model.EventMarker
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.model.SessionMetadata
import kotlinx.serialization.json.Json
import java.io.BufferedWriter
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter

/** Cấu hình JSON dùng chung: ghi đủ mọi trường (kể cả null) để khớp schema. */
val SessionJson: Json = Json {
    encodeDefaults = true
    explicitNulls = true
    ignoreUnknownKeys = true
}

private val PrettyJson: Json = Json(SessionJson) { prettyPrint = true }

/**
 * Ghi một phiên ra thư mục [dir] theo định dạng ở docs/data-dictionary.md.
 *
 * - `session.json` ghi nguyên tử (file tạm + rename).
 * - `events.jsonl` flush ngay sau mỗi event (ít, nhưng quan trọng).
 * - `samples_*.csv` append có buffer; gọi [flush] định kỳ. Nếu app bị kill, dữ liệu
 *   mất tối đa một chu kỳ flush, phần đã ghi vẫn đọc được.
 *
 * Thread-safe: mọi phương thức public được đồng bộ trên chính đối tượng.
 */
class SessionWriter(val dir: File) : Closeable {
    private val sampleWriters = mutableMapOf<SensorType, BufferedWriter>()
    private var eventsWriter: BufferedWriter? = null
    private var closed = false

    /** Số mẫu đã ghi theo từng cảm biến (dùng cho UI/diagnostics). */
    private val counts = mutableMapOf<SensorType, Long>()

    init {
        require(dir.isDirectory || dir.mkdirs()) { "Không tạo được thư mục phiên: $dir" }
    }

    @Synchronized
    fun writeMetadata(metadata: SessionMetadata) {
        val tmp = File(dir, "$SESSION_FILE.tmp")
        tmp.writeText(PrettyJson.encodeToString(SessionMetadata.serializer(), metadata) + "\n")
        val target = File(dir, SESSION_FILE)
        if (!tmp.renameTo(target)) {
            // Một số filesystem không cho rename đè; fallback xóa rồi rename.
            target.delete()
            check(tmp.renameTo(target)) { "Không ghi được $target" }
        }
    }

    @Synchronized
    fun appendEvent(event: EventMarker) {
        checkOpen()
        val w = eventsWriter ?: openAppend(File(dir, EVENTS_FILE)).also { eventsWriter = it }
        w.write(SessionJson.encodeToString(EventMarker.serializer(), event))
        w.write("\n")
        w.flush()
    }

    @Synchronized
    fun appendSamples(samples: Collection<SensorSample>) {
        checkOpen()
        for (s in samples) {
            val w = sampleWriters.getOrPut(s.sensorType) { openSampleFile(s.sensorType) }
            w.write(CsvFormat.row(s))
            w.write("\n")
            counts[s.sensorType] = (counts[s.sensorType] ?: 0L) + 1
        }
    }

    @Synchronized
    fun sampleCounts(): Map<SensorType, Long> = counts.toMap()

    @Synchronized
    fun flush() {
        if (closed) return
        sampleWriters.values.forEach { it.flush() }
        eventsWriter?.flush()
    }

    @Synchronized
    override fun close() {
        if (closed) return
        flush()
        sampleWriters.values.forEach { it.close() }
        eventsWriter?.close()
        sampleWriters.clear()
        eventsWriter = null
        closed = true
    }

    private fun openSampleFile(type: SensorType): BufferedWriter {
        val file = File(dir, type.fileName)
        val isNew = !file.exists() || file.length() == 0L
        val w = openAppend(file)
        if (isNew) {
            w.write(CsvFormat.headerLine(type.csvHeader))
            w.write("\n")
        }
        return w
    }

    private fun openAppend(file: File): BufferedWriter =
        BufferedWriter(OutputStreamWriter(FileOutputStream(file, true), Charsets.UTF_8), 64 * 1024)

    private fun checkOpen() = check(!closed) { "SessionWriter đã đóng" }

    companion object {
        const val SESSION_FILE = "session.json"
        const val EVENTS_FILE = "events.jsonl"

        fun readMetadata(dir: File): SessionMetadata? {
            val f = File(dir, SESSION_FILE)
            if (!f.isFile) return null
            return runCatching { SessionJson.decodeFromString(SessionMetadata.serializer(), f.readText()) }.getOrNull()
        }
    }
}
