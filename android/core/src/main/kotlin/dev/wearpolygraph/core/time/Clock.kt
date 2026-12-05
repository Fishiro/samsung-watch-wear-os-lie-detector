package dev.wearpolygraph.core.time

import java.time.Instant
import java.util.UUID

/**
 * Nguồn thời gian. Trên Android: wall = System.currentTimeMillis(),
 * elapsed = SystemClock.elapsedRealtimeNanos(). Tách interface để test được.
 */
interface Clock {
    fun wallMs(): Long
    fun elapsedNs(): Long
}

/** Clock dùng trên JVM (test, công cụ). Monotonic dựa trên System.nanoTime(). */
object SystemJvmClock : Clock {
    override fun wallMs(): Long = System.currentTimeMillis()
    override fun elapsedNs(): Long = System.nanoTime()
}

/** Clock điều khiển tay cho unit test. */
class ManualClock(var wall: Long = 1_700_000_000_000L, var elapsed: Long = 1_000_000_000L) : Clock {
    override fun wallMs(): Long = wall
    override fun elapsedNs(): Long = elapsed

    /** Tiến cả hai đồng hồ một khoảng [ms] mili giây. */
    fun advanceMs(ms: Long) {
        wall += ms
        elapsed += ms * 1_000_000L
    }
}

/** Định dạng epoch ms thành ISO-8601 UTC. */
fun isoUtc(wallMs: Long): String = Instant.ofEpochMilli(wallMs).toString()

/** Sinh ID; tách ra để test có thể thay bằng ID xác định. */
fun interface IdGenerator {
    fun next(): String

    companion object {
        val RANDOM = IdGenerator { UUID.randomUUID().toString() }
    }
}
