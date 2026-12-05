package dev.wearpolygraph.watch.data

import android.os.Build
import dev.wearpolygraph.core.model.DeviceInfo
import dev.wearpolygraph.core.model.SensorBackend
import dev.wearpolygraph.watch.BuildConfig

/** Thu thập thông tin thiết bị lúc runtime để ghi vào session.json. */
object DeviceInfoProvider {
    val backend: SensorBackend
        get() = if (BuildConfig.SENSOR_BACKEND == "samsung") SensorBackend.SAMSUNG else SensorBackend.FAKE

    fun current(serviceVersion: String?): DeviceInfo = DeviceInfo(
        model = Build.MODEL,
        manufacturer = Build.MANUFACTURER,
        osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        buildFingerprint = Build.FINGERPRINT,
        sdkVersion = listOfNotNull(
            BuildConfig.SAMSUNG_SDK_FILE.takeIf { it.isNotEmpty() }?.removeSuffix(".aar"),
            serviceVersion?.let { "service=$it" },
        ).joinToString("; ").ifEmpty { null },
        sensorBackend = backend,
    )
}
