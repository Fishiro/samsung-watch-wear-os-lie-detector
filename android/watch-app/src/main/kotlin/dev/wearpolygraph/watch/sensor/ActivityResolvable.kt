package dev.wearpolygraph.watch.sensor

import android.app.Activity

/**
 * Nguồn cảm biến có lỗi kết nối tự khắc phục được (ví dụ Samsung SDK mở Store để
 * cài/cập nhật Health Sensor Service). Cần Activity nên tách khỏi interface ở core.
 */
interface ActivityResolvable {
    fun canResolve(): Boolean
    fun resolve(activity: Activity)
}
