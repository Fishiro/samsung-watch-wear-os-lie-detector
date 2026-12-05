package dev.wearpolygraph.core.model

/**
 * Một cột giá trị riêng của cảm biến trong file CSV.
 * [integer] = true thì giá trị được ghi dạng số nguyên (không có phần thập phân).
 */
data class ValueColumn(val name: String, val integer: Boolean = false)

/**
 * Các loại cảm biến được ghi. Tên file và tên cột phải khớp với
 * `schemas/sample.schema.json` (`x-files`, `x-columns`) — có unit test kiểm tra điều này.
 *
 * [nominalHz] là tần số danh nghĩa Samsung công bố; null = theo sự kiện/theo nhịp.
 */
enum class SensorType(
    val fileName: String,
    val valueColumns: List<ValueColumn>,
    val nominalHz: Double?,
) {
    EDA("samples_eda.csv", listOf(ValueColumn("skin_conductance")), 1.0),
    HEART_RATE("samples_heart_rate.csv", listOf(ValueColumn("heart_rate_bpm", integer = true)), 1.0),
    IBI("samples_ibi.csv", listOf(ValueColumn("ibi_ms", integer = true), ValueColumn("ibi_status", integer = true)), null),
    PPG(
        "samples_ppg.csv",
        listOf(ValueColumn("ppg_green", true), ValueColumn("ppg_ir", true), ValueColumn("ppg_red", true)),
        25.0,
    ),
    ACCELEROMETER(
        "samples_accelerometer.csv",
        listOf(ValueColumn("acc_x", true), ValueColumn("acc_y", true), ValueColumn("acc_z", true)),
        25.0,
    ),
    SKIN_TEMPERATURE(
        "samples_skin_temperature.csv",
        listOf(ValueColumn("object_temperature_c"), ValueColumn("ambient_temperature_c")),
        null,
    ),
    ;

    companion object {
        /** Các cột chung đứng đầu mọi file mẫu. */
        val COMMON_COLUMNS = listOf(
            "timestamp_wall_ms",
            "timestamp_elapsed_ns",
            "sensor_timestamp_ms",
            "quality_flag",
            "raw_status",
        )
    }

    /** Header CSV đầy đủ của cảm biến này. */
    val csvHeader: List<String> get() = COMMON_COLUMNS + valueColumns.map { it.name }
}
