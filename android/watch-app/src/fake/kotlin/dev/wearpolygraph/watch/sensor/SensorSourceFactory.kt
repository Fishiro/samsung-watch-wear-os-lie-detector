package dev.wearpolygraph.watch.sensor

import android.content.Context
import dev.wearpolygraph.core.sensor.FakeSensorSource
import dev.wearpolygraph.core.sensor.SensorSource
import dev.wearpolygraph.core.time.Clock
import kotlinx.coroutines.CoroutineScope

/**
 * Bản "fake": dùng khi không có Samsung Health Sensor SDK (CI, emulator).
 * Dữ liệu sinh ra là GIẢ — session.json ghi `sensor_backend = fake`.
 */
object SensorSourceFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(context: Context, scope: CoroutineScope, clock: Clock): SensorSource =
        FakeSensorSource(scope, clock)
}
