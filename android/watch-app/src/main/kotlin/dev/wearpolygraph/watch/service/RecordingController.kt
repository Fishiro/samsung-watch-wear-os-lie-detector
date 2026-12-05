package dev.wearpolygraph.watch.service

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import dev.wearpolygraph.core.model.EnvironmentInfo
import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.model.SessionMetadata
import dev.wearpolygraph.core.model.SystemCode
import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.core.sensor.SensorSource
import dev.wearpolygraph.core.session.RecordingSession
import dev.wearpolygraph.core.storage.SessionRepository
import dev.wearpolygraph.core.storage.SessionWriter
import dev.wearpolygraph.core.time.Clock
import dev.wearpolygraph.core.time.isoUtc
import dev.wearpolygraph.watch.BuildConfig
import dev.wearpolygraph.watch.data.DeviceInfoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Tham số tạo phiên nhập trên đồng hồ. */
data class NewSessionParams(
    val participantCode: String,
    val consent: Boolean,
    val sensors: Set<SensorType> = DEFAULT_SENSORS,
    val posture: String = "seated",
) {
    companion object {
        val DEFAULT_SENSORS = setOf(
            SensorType.EDA, SensorType.HEART_RATE, SensorType.PPG,
            SensorType.ACCELEROMETER, SensorType.SKIN_TEMPERATURE,
        )
    }
}

/**
 * Điều phối phiên ghi ở mức app: kết nối SDK, tạo [RecordingSession], bật foreground
 * service, flush định kỳ, ghi pin, tự kết nối lại khi mất kết nối.
 */
class RecordingController(
    private val context: Context,
    private val source: SensorSource,
    private val repository: SessionRepository,
    private val scope: CoroutineScope,
    private val clock: Clock,
) {
    private val mutex = Mutex()
    private val _session = MutableStateFlow<RecordingSession?>(null)
    val session: StateFlow<RecordingSession?> = _session

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    private var jobs = listOf<Job>()
    private var requested: Set<SensorType> = emptySet()

    val isActive: Boolean get() = _session.value?.state?.value?.isTerminal == false

    suspend fun start(params: NewSessionParams): Result<RecordingSession> = mutex.withLock {
        runCatching {
            check(!isActive) { "Đang có phiên ghi khác" }
            require(params.consent) { "Cần xác nhận đồng ý (consent) trước khi bắt đầu" }
            _lastError.value = null

            val conn = source.connectAndAwait()
            if (conn is ConnectionState.Failed) error("Không kết nối được cảm biến: ${conn.code} — ${conn.message}")
            conn as ConnectionState.Connected

            val id = UUID.randomUUID().toString()
            val wall = clock.wallMs()
            val metadata = SessionMetadata(
                sessionId = id,
                participantCode = params.participantCode,
                protocolVersion = BuildConfig.PROTOCOL_VERSION,
                consent = true,
                appVersion = BuildConfig.VERSION_NAME,
                device = DeviceInfoProvider.current(conn.serviceVersion),
                startTime = isoUtc(wall),
                startWallMs = wall,
                startElapsedNs = clock.elapsedNs(),
                sensorsRequested = params.sensors.sortedBy { it.ordinal },
                sensorsAvailable = conn.available.sortedBy { it.ordinal },
                environment = EnvironmentInfo(posture = params.posture),
            )
            val session = RecordingSession(metadata, SessionWriter(repository.sessionDir(id)), clock)
            session.start()
            requested = params.sensors
            _session.value = session

            RecordingService.start(context, params.participantCode)
            startTrackers(session)
            session.beginBaseline()
            jobs = launchBackgroundJobs(session)
            session
        }.onFailure {
            Log.e(TAG, "Không bắt đầu được phiên", it)
            _lastError.value = it.message
            _session.value?.let { s -> if (!s.state.value.isTerminal) s.stop("START_FAILED") }
            RecordingService.stop(context)
        }
    }

    fun endBaseline() = runCatching { _session.value?.endBaseline() }.onFailure { _lastError.value = it.message }

    fun mark(type: EventType, questionId: String? = null, category: QuestionCategory? = null, note: String = "") =
        runCatching { _session.value?.mark(type, questionId, category, note) }
            .onFailure { _lastError.value = it.message }
            .getOrNull()

    suspend fun stop(reason: String = "USER_STOP") = mutex.withLock {
        val session = _session.value ?: return@withLock
        if (session.state.value.isTerminal) return@withLock
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        session.stop(reason) {
            // Lấy nốt dữ liệu SDK đang gom lô trước khi đóng file.
            source.flush()
            Thread.sleep(FINAL_FLUSH_WAIT_MS)
            source.stop()
        }
        RecordingService.stop(context)
    }

    private fun startTrackers(session: RecordingSession) {
        val enabled = source.start(requested, session)
        session.systemEvent(
            SystemCode.SENSOR_STARTED,
            RecordingSession.detailOf("sensors" to enabled.sortedBy { it.ordinal }.joinToString(";")),
        )
        (requested - enabled).forEach {
            session.systemEvent(SystemCode.SENSOR_UNAVAILABLE, RecordingSession.detailOf("sensor" to it.name))
        }
    }

    private fun launchBackgroundJobs(session: RecordingSession): List<Job> = listOf(
        // Ghi buffer xuống đĩa thường xuyên để mất ít dữ liệu nhất nếu app bị kill.
        scope.launch {
            while (isActive) {
                delay(DISK_FLUSH_MS)
                runCatching { session.flushToDisk() }
            }
        },
        // Pin + yêu cầu SDK trả dữ liệu đang gom lô (khi màn hình tắt SDK gom ~10 phút/lô).
        scope.launch {
            while (isActive) {
                session.systemEvent(SystemCode.BATTERY, RecordingSession.detailOf("battery_pct" to batteryPercent()))
                delay(SDK_FLUSH_MS)
                source.flush()
            }
        },
        // Theo dõi kết nối; tự kết nối lại và bật lại tracker.
        scope.launch {
            source.connection.drop(1).collect { state ->
                when (state) {
                    is ConnectionState.Disconnected -> {
                        session.systemEvent(SystemCode.SENSOR_DISCONNECTED)
                        delay(RECONNECT_DELAY_MS)
                        source.connect()
                    }
                    is ConnectionState.Connected -> {
                        session.systemEvent(SystemCode.SENSOR_CONNECTED)
                        startTrackers(session)
                    }
                    is ConnectionState.Failed -> session.systemEvent(
                        SystemCode.SENSOR_ERROR,
                        RecordingSession.detailOf("code" to state.code, "message" to state.message),
                    )
                    ConnectionState.Connecting -> Unit
                }
            }
        },
    )

    private fun batteryPercent(): Int? = runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
    }.getOrNull()

    companion object {
        private const val TAG = "RecordingController"
        private const val DISK_FLUSH_MS = 5_000L
        private const val SDK_FLUSH_MS = 60_000L
        private const val RECONNECT_DELAY_MS = 3_000L
        private const val FINAL_FLUSH_WAIT_MS = 1_500L
    }
}

/** Intent mở lại app từ notification. */
internal fun launchIntent(context: Context): Intent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
