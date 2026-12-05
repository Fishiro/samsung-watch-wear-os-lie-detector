package dev.wearpolygraph.core.sensor

import dev.wearpolygraph.core.model.SensorBackend
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import kotlinx.coroutines.flow.StateFlow

/** Trạng thái kết nối tới dịch vụ cảm biến. */
sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Connecting : ConnectionState
    data class Connected(val available: Set<SensorType>, val serviceVersion: String?) : ConnectionState

    /**
     * Kết nối thất bại. [resolvable] = true nghĩa là SDK có cách tự khắc phục
     * (ví dụ mở Store để cài/cập nhật Health Sensor Service) — cần Activity để gọi.
     */
    data class Failed(val code: String, val message: String, val resolvable: Boolean) : ConnectionState
}

/** Nhận dữ liệu và lỗi từ [SensorSource]. Có thể được gọi từ thread bất kỳ. */
interface SensorListener {
    fun onSamples(samples: List<SensorSample>)

    /** [type] = null khi lỗi không gắn với cảm biến cụ thể. [code] ví dụ `PERMISSION_ERROR`. */
    fun onSensorError(type: SensorType?, code: String, message: String)

    fun onFlushCompleted(type: SensorType) {}
}

/**
 * Trừu tượng hóa nguồn cảm biến để app không phụ thuộc trực tiếp vào Samsung SDK.
 * Hai hiện thực: `SamsungSensorSource` (watch-app, cần AAR) và [FakeSensorSource].
 *
 * Lưu ý: tracker HEART_RATE sinh cả mẫu [SensorType.HEART_RATE] lẫn [SensorType.IBI].
 */
interface SensorSource {
    val backend: SensorBackend
    val connection: StateFlow<ConnectionState>

    /** Bắt đầu kết nối (bất đồng bộ); theo dõi kết quả qua [connection]. */
    fun connect()

    /** Đăng ký các tracker trong [types] (bỏ qua loại không hỗ trợ). Trả về các loại đã bật. */
    fun start(types: Set<SensorType>, listener: SensorListener): Set<SensorType>

    /** Yêu cầu SDK trả ngay dữ liệu đang gom theo lô. */
    fun flush()

    /** Hủy đăng ký mọi tracker; vẫn giữ kết nối. */
    fun stop()

    fun disconnect()
}
