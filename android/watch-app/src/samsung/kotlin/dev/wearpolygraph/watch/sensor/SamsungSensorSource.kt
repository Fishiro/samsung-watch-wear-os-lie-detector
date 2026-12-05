package dev.wearpolygraph.watch.sensor

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.samsung.android.service.health.tracking.ConnectionListener
import com.samsung.android.service.health.tracking.HealthTracker
import com.samsung.android.service.health.tracking.HealthTrackerException
import com.samsung.android.service.health.tracking.HealthTrackingService
import com.samsung.android.service.health.tracking.data.DataPoint
import com.samsung.android.service.health.tracking.data.HealthTrackerType
import com.samsung.android.service.health.tracking.data.PpgType
import com.samsung.android.service.health.tracking.data.ValueKey
import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.SensorBackend
import dev.wearpolygraph.core.model.SensorSample
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.core.sensor.SensorListener
import dev.wearpolygraph.core.sensor.SensorSource
import dev.wearpolygraph.core.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/**
 * Nguồn cảm biến thật dùng Samsung Health Sensor SDK (đối chiếu API với AAR v1.4.1).
 *
 * - Callback của SDK được chuyển sang một thread nền duy nhất để chuyển đổi + ghi file,
 *   giữ đúng thứ tự mẫu.
 * - Mã STATUS của SDK được ánh xạ sang [QualityFlag]; mã gốc vẫn lưu ở `raw_status`.
 */
class SamsungSensorSource(
    context: Context,
    private val clock: Clock,
) : SensorSource, ActivityResolvable {
    override val backend = SensorBackend.SAMSUNG

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "samsung-sensor").apply { isDaemon = true } }

    private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connection: StateFlow<ConnectionState> = _connection

    private var service: HealthTrackingService? = null
    private var lastException: HealthTrackerException? = null
    private val trackers = mutableMapOf<SensorType, HealthTracker>()

    private val connectionListener = object : ConnectionListener {
        override fun onConnectionSuccess() {
            val svc = service ?: return
            val capability = runCatching { svc.trackingCapability }.getOrNull()
            val supported = capability?.supportHealthTrackerTypes.orEmpty()
                .mapNotNull { TYPE_MAP.entries.firstOrNull { e -> e.value == it }?.key }
                .toMutableSet()
            if (SensorType.HEART_RATE in supported) supported += SensorType.IBI
            Log.i(TAG, "Kết nối thành công; hỗ trợ: $supported; version=${capability?.version}")
            _connection.value = ConnectionState.Connected(supported, capability?.version)
        }

        override fun onConnectionEnded() {
            Log.w(TAG, "Kết nối Health Sensor Service đã kết thúc")
            trackers.clear()
            _connection.value = ConnectionState.Disconnected
        }

        override fun onConnectionFailed(e: HealthTrackerException) {
            lastException = e
            val code = when (e.errorCode) {
                HealthTrackerException.PACKAGE_NOT_INSTALLED -> "PACKAGE_NOT_INSTALLED"
                HealthTrackerException.OLD_PLATFORM_VERSION -> "OLD_PLATFORM_VERSION"
                else -> "ERROR_${e.errorCode}"
            }
            Log.e(TAG, "Kết nối thất bại: $code ${e.message}")
            _connection.value = ConnectionState.Failed(code, e.message ?: code, e.hasResolution())
        }
    }

    override fun connect() {
        main.post {
            if (_connection.value is ConnectionState.Connected || _connection.value == ConnectionState.Connecting) return@post
            _connection.value = ConnectionState.Connecting
            val svc = service ?: HealthTrackingService(connectionListener, appContext).also { service = it }
            runCatching { svc.connectService() }.onFailure {
                _connection.value = ConnectionState.Failed("CONNECT_EXCEPTION", it.message ?: it.javaClass.name, false)
            }
        }
    }

    override fun start(types: Set<SensorType>, listener: SensorListener): Set<SensorType> {
        val svc = service
        val connected = _connection.value as? ConnectionState.Connected
        if (svc == null || connected == null) {
            listener.onSensorError(null, "NOT_CONNECTED", "Chưa kết nối Health Sensor Service")
            return emptySet()
        }
        stop()
        val started = mutableSetOf<SensorType>()
        // IBI không có tracker riêng — đi kèm HEART_RATE.
        var wanted = types.filter { it != SensorType.IBI && it in connected.available }
        // Đo trên SM-L500 (fw L500XXU2BZJ7, service 1.4.01.00): bật PPG_CONTINUOUS với bất kỳ
        // kênh nào thì HR luôn trả -10 (hr=0, IBI status -1). HR/IBI là tín hiệu chính nên bỏ PPG.
        if (SensorType.HEART_RATE in wanted && SensorType.PPG in wanted) {
            wanted = wanted - SensorType.PPG
            listener.onSensorError(
                SensorType.PPG, "PPG_SKIPPED_HR_CONFLICT",
                "Bỏ PPG vì chạy cùng nhịp tim làm HR/IBI không hợp lệ trên thiết bị này",
            )
        }
        for (type in wanted) {
            val sdkType = TYPE_MAP.getValue(type)
            val tracker = runCatching {
                if (type == SensorType.PPG) {
                    svc.getHealthTracker(sdkType, setOf(PpgType.GREEN, PpgType.IR, PpgType.RED))
                } else {
                    svc.getHealthTracker(sdkType)
                }
            }.getOrElse {
                listener.onSensorError(type, "GET_TRACKER_FAILED", it.message ?: it.javaClass.name)
                null
            } ?: continue
            trackers[type] = tracker
            main.post { tracker.setEventListener(eventListener(type, listener)) }
            started += type
            if (type == SensorType.HEART_RATE) started += SensorType.IBI
        }
        return started
    }

    override fun flush() {
        trackers.values.forEach { t -> main.post { runCatching { t.flush() } } }
    }

    override fun stop() {
        val old = trackers.values.toList()
        trackers.clear()
        main.post { old.forEach { runCatching { it.unsetEventListener() } } }
    }

    override fun disconnect() {
        stop()
        main.post {
            runCatching { service?.disconnectService() }
            service = null
            _connection.value = ConnectionState.Disconnected
        }
    }

    override fun canResolve(): Boolean = lastException?.hasResolution() == true

    override fun resolve(activity: Activity) {
        lastException?.takeIf { it.hasResolution() }?.resolve(activity)
    }

    private fun eventListener(type: SensorType, listener: SensorListener) = object : HealthTracker.TrackerEventListener {
        override fun onDataReceived(list: MutableList<DataPoint>) {
            val wall = clock.wallMs()
            val elapsed = clock.elapsedNs()
            val snapshot = list.toList()
            worker.execute {
                val samples = ArrayList<SensorSample>(snapshot.size + 4)
                for (dp in snapshot) {
                    runCatching { convert(type, dp, wall, elapsed, samples) }
                        .onFailure { Log.w(TAG, "Không chuyển đổi được DataPoint $type", it) }
                }
                if (samples.isNotEmpty()) listener.onSamples(samples)
            }
        }

        override fun onFlushCompleted() {
            worker.execute { listener.onFlushCompleted(type) }
        }

        override fun onError(error: HealthTracker.TrackerError) {
            val msg = when (error) {
                HealthTracker.TrackerError.PERMISSION_ERROR -> "Thiếu quyền đọc cảm biến"
                HealthTracker.TrackerError.SDK_POLICY_ERROR ->
                    "SDK policy: chưa bật Developer Mode của Health Sensor Service hoặc app chưa được Samsung phê duyệt"
            }
            Log.e(TAG, "Lỗi tracker $type: $error")
            worker.execute { listener.onSensorError(type, error.name, msg) }
        }
    }

    companion object {
        private const val TAG = "SamsungSensorSource"

        val TYPE_MAP: Map<SensorType, HealthTrackerType> = mapOf(
            SensorType.EDA to HealthTrackerType.EDA_CONTINUOUS,
            SensorType.HEART_RATE to HealthTrackerType.HEART_RATE_CONTINUOUS,
            SensorType.PPG to HealthTrackerType.PPG_CONTINUOUS,
            SensorType.ACCELEROMETER to HealthTrackerType.ACCELEROMETER_CONTINUOUS,
            SensorType.SKIN_TEMPERATURE to HealthTrackerType.SKIN_TEMPERATURE_CONTINUOUS,
        )

        /** Chuyển một DataPoint của SDK thành 1..n [SensorSample] và thêm vào [out]. */
        internal fun convert(type: SensorType, dp: DataPoint, wall: Long, elapsed: Long, out: MutableList<SensorSample>) {
            val ts = dp.timestamp.takeIf { it > 0 }
            when (type) {
                SensorType.EDA -> {
                    val status = dp.getValue(ValueKey.EdaSet.STATUS)
                    val sc = dp.getValue(ValueKey.EdaSet.SKIN_CONDUCTANCE)
                    out += SensorSample(type, wall, elapsed, ts, StatusMapping.eda(status), status, listOf(sc?.toDouble()))
                }
                SensorType.HEART_RATE -> {
                    val status = dp.getValue(ValueKey.HeartRateSet.HEART_RATE_STATUS)
                    val hr = dp.getValue(ValueKey.HeartRateSet.HEART_RATE)
                    out += SensorSample(type, wall, elapsed, ts, StatusMapping.heartRate(status), status, listOf(hr?.toDouble()))
                    // IBI của cả lô nằm trong data point đầu tiên; các điểm sau là null.
                    val ibis = dp.getValue(ValueKey.HeartRateSet.IBI_LIST).orEmpty()
                    val ibiStatus = dp.getValue(ValueKey.HeartRateSet.IBI_STATUS_LIST).orEmpty()
                    ibis.forEachIndexed { i, ibi ->
                        val st = ibiStatus.getOrNull(i)
                        out += SensorSample(
                            SensorType.IBI, wall, elapsed, ts, StatusMapping.ibi(st, ibi), st,
                            listOf(ibi?.toDouble(), st?.toDouble()),
                        )
                    }
                }
                SensorType.PPG -> {
                    val g = dp.getValue(ValueKey.PpgSet.GREEN_STATUS)
                    val ir = dp.getValue(ValueKey.PpgSet.IR_STATUS)
                    val r = dp.getValue(ValueKey.PpgSet.RED_STATUS)
                    val worst = listOfNotNull(g, ir, r).minOrNull()
                    out += SensorSample(
                        type, wall, elapsed, ts, StatusMapping.ppg(worst), worst,
                        listOf(
                            dp.getValue(ValueKey.PpgSet.PPG_GREEN)?.toDouble(),
                            dp.getValue(ValueKey.PpgSet.PPG_IR)?.toDouble(),
                            dp.getValue(ValueKey.PpgSet.PPG_RED)?.toDouble(),
                        ),
                    )
                }
                SensorType.ACCELEROMETER -> {
                    // SDK không có trường status cho accelerometer.
                    out += SensorSample(
                        type, wall, elapsed, ts, QualityFlag.VALID, null,
                        listOf(
                            dp.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_X)?.toDouble(),
                            dp.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Y)?.toDouble(),
                            dp.getValue(ValueKey.AccelerometerSet.ACCELEROMETER_Z)?.toDouble(),
                        ),
                    )
                }
                SensorType.SKIN_TEMPERATURE -> {
                    val status = dp.getValue(ValueKey.SkinTemperatureSet.STATUS)
                    out += SensorSample(
                        type, wall, elapsed, ts, StatusMapping.skinTemperature(status), status,
                        listOf(
                            dp.getValue(ValueKey.SkinTemperatureSet.OBJECT_TEMPERATURE)?.toDouble(),
                            dp.getValue(ValueKey.SkinTemperatureSet.AMBIENT_TEMPERATURE)?.toDouble(),
                        ),
                    )
                }
                SensorType.IBI -> Unit
            }
        }
    }
}
