package dev.wearpolygraph.watch.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Danh sách quyền runtime cần xin, theo phiên bản Android (xem docs/samsung-sdk.md mục 5).
 */
object SensorPermissions {
    const val READ_ADDITIONAL_HEALTH_DATA = "com.samsung.android.hardware.sensormanager.permission.READ_ADDITIONAL_HEALTH_DATA"
    const val READ_HEART_RATE = "android.permission.health.READ_HEART_RATE"
    const val READ_SKIN_TEMPERATURE = "android.permission.health.READ_SKIN_TEMPERATURE"

    fun required(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 36) {
            add(READ_ADDITIONAL_HEALTH_DATA) // EDA, PPG
            add(READ_HEART_RATE)
            add(READ_SKIN_TEMPERATURE)
        } else {
            add(Manifest.permission.BODY_SENSORS)
        }
        add(Manifest.permission.ACTIVITY_RECOGNITION) // accelerometer
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    /**
     * Quyền xin cùng lúc ở lần cài đặt: thêm micro (không bắt buộc). Micro chỉ đo độ lớn âm thanh
     * trong bộ nhớ để vẽ sóng trang trí, không ghi âm (docs/ethics-privacy.md).
     */
    fun requestable(): List<String> = required() + Manifest.permission.RECORD_AUDIO

    fun hasMicrophone(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun missing(context: Context): List<String> = required().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
}
