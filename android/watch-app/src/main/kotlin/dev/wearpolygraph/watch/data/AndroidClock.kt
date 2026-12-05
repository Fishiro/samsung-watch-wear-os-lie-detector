package dev.wearpolygraph.watch.data

import android.os.SystemClock
import dev.wearpolygraph.core.time.Clock

/** Clock thật trên Android: giờ lịch + elapsedRealtimeNanos (đơn điệu, tính cả lúc ngủ). */
object AndroidClock : Clock {
    override fun wallMs(): Long = System.currentTimeMillis()
    override fun elapsedNs(): Long = SystemClock.elapsedRealtimeNanos()
}
