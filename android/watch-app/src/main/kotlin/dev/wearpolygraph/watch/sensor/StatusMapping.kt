package dev.wearpolygraph.watch.sensor

import dev.wearpolygraph.core.model.QualityFlag

/**
 * Ánh xạ mã STATUS của Samsung Health Sensor SDK sang [QualityFlag], theo API reference
 * (12/2026). Nằm ở main (không phụ thuộc AAR) để unit test được.
 * Mã gốc luôn được lưu ở cột `raw_status`, nên có thể ánh xạ lại khi phân tích.
 */
object StatusMapping {
    /** EdaSet.STATUS: 0 bình thường, -5 tháo khỏi cổ tay, -10 tín hiệu kém. */
    fun eda(status: Int?): QualityFlag = when (status) {
        0 -> QualityFlag.VALID
        -5 -> QualityFlag.NO_CONTACT
        -10 -> QualityFlag.LOW_QUALITY
        null -> QualityFlag.UNKNOWN
        else -> QualityFlag.UNKNOWN
    }

    /**
     * HeartRateSet.HEART_RATE_STATUS: 1 thành công; 0 đang khởi tạo; -2 phát hiện cử động;
     * -3 tháo khỏi tay; -8 PPG yếu hoặc có cử động; -10 PPG quá yếu hoặc cử động nhiều;
     * -999 cảm biến ưu tiên cao hơn (ví dụ BIA) đang chạy.
     */
    fun heartRate(status: Int?): QualityFlag = when (status) {
        1 -> QualityFlag.VALID
        0 -> QualityFlag.LOW_QUALITY
        -2 -> QualityFlag.MOTION
        -3 -> QualityFlag.NO_CONTACT
        -8, -10 -> QualityFlag.LOW_QUALITY
        -999 -> QualityFlag.INVALID
        else -> QualityFlag.UNKNOWN
    }

    /** IBI_STATUS_LIST: 0 bình thường, -1 lỗi. IBI <= 0 cũng coi là không hợp lệ. */
    fun ibi(status: Int?, ibiMs: Int?): QualityFlag = when {
        ibiMs == null || ibiMs <= 0 -> QualityFlag.INVALID
        status == 0 -> QualityFlag.VALID
        status == -1 -> QualityFlag.INVALID
        else -> QualityFlag.UNKNOWN
    }

    /** PpgSet.*_STATUS (PPG_CONTINUOUS): 0 bình thường, -1 cảm biến ưu tiên cao hơn đang chạy. */
    fun ppg(worstStatus: Int?): QualityFlag = when (worstStatus) {
        0 -> QualityFlag.VALID
        -1 -> QualityFlag.INVALID
        null -> QualityFlag.UNKNOWN
        else -> QualityFlag.UNKNOWN
    }

    /** SkinTemperatureSet.STATUS: 0 bình thường, -1 lỗi. */
    fun skinTemperature(status: Int?): QualityFlag = when (status) {
        0 -> QualityFlag.VALID
        -1 -> QualityFlag.INVALID
        else -> QualityFlag.UNKNOWN
    }
}
