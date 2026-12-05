package dev.wearpolygraph.core.model

/**
 * Một mẫu cảm biến đã chuẩn hóa, độc lập với SDK.
 *
 * @property wallMs giờ lịch (epoch ms) lúc app nhận mẫu.
 * @property elapsedNs đồng hồ đơn điệu lúc app nhận mẫu.
 * @property sensorTimestampMs timestamp do SDK gắn (epoch ms), null nếu không có.
 * @property values giá trị theo đúng thứ tự [SensorType.valueColumns]; null = thiếu.
 */
data class SensorSample(
    val sensorType: SensorType,
    val wallMs: Long,
    val elapsedNs: Long,
    val sensorTimestampMs: Long?,
    val quality: QualityFlag,
    val rawStatus: Int?,
    val values: List<Double?>,
) {
    init {
        require(values.size == sensorType.valueColumns.size) {
            "Cảm biến $sensorType cần ${sensorType.valueColumns.size} giá trị, nhận ${values.size}"
        }
    }
}
