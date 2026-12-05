package dev.wearpolygraph.watch.service

import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.core.sensor.SensorSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Kết nối (nếu cần) và chờ kết quả. Trả về trạng thái cuối, hoặc Failed khi quá thời gian. */
suspend fun SensorSource.connectAndAwait(timeoutMs: Long = 15_000): ConnectionState {
    (connection.value as? ConnectionState.Connected)?.let { return it }
    connect()
    return withTimeoutOrNull(timeoutMs) {
        connection.first { it is ConnectionState.Connected || it is ConnectionState.Failed }
    } ?: ConnectionState.Failed("TIMEOUT", "Không kết nối được Health Sensor Service sau ${timeoutMs / 1000}s", false)
}
