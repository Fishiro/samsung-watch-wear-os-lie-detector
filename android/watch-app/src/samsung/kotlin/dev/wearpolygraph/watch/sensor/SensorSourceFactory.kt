package dev.wearpolygraph.watch.sensor

import android.content.Context
import dev.wearpolygraph.core.sensor.SensorSource
import dev.wearpolygraph.core.time.Clock
import kotlinx.coroutines.CoroutineScope

/** Bản "samsung": tạo nguồn cảm biến thật. Bản "fake" nằm ở src/fake với cùng chữ ký. */
object SensorSourceFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context, scope: CoroutineScope, clock: Clock): SensorSource =
        SamsungSensorSource(context, clock)
}
