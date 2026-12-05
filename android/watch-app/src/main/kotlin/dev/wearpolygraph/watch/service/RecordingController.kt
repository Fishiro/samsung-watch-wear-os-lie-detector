package dev.wearpolygraph.watch.service

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import dev.wearpolygraph.core.model.EnvironmentInfo
import dev.wearpolygraph.core.model.EventSource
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
import dev.wearpolygraph.watch.remote.LiveSnapshot
import dev.wearpolygraph.watch.remote.LiveStatusWriter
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
import java.io.File
import java.util.UUID

/** Yêu cầu bắt đầu từ máy tính đang chờ đồng ý. */
data class PendingConsent(val participantCode: String, val requestedWallMs: Long)

/** Tham số tạo phiên. */
data class NewSessionParams(
    val participantCode: String,
    val consent: Boolean,
    val sensors: Set<SensorType> = DEFAULT_SENSORS,
    val posture: String = "seated",
    val termsVersion: String? = null,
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
    private val liveWriter = LiveStatusWriter(File(context.filesDir, "live.json"))

    val isActive: Boolean get() = _session.value?.state?.value?.isTerminal == false

    /** Yêu cầu bắt đầu từ máy tính đang chờ người tham gia nhấn Đồng ý trên đồng hồ. */
    private val _pendingConsent = MutableStateFlow<PendingConsent?>(null)
    val pendingConsent: StateFlow<PendingConsent?> = _pendingConsent

    /** Lần cuối máy tính gửi ping (null = chưa từng): dùng để báo mất kết nối. */
    private val _lastPingMs = MutableStateFlow<Long?>(null)
    val lastPingMs: StateFlow<Long?> = _lastPingMs

    /** Thời điểm phiên vừa kết thúc, để hiện màn "Đã lưu phiên" vài giây. */
    private val _finishedAtMs = MutableStateFlow<Long?>(null)
    val finishedAtMs: StateFlow<Long?> = _finishedAtMs

    /** Trạng thái tạm thời cho live.json sau khi người tham gia từ chối. */
    private var declinedAtMs: Long? = null

    /**
     * Máy tính yêu cầu bắt đầu: không ghi ngay, chỉ hiện màn đồng ý.
     * Phiên chỉ bắt đầu khi người tham gia nhấn [acceptConsent].
     */
    fun requestConsent(participantCode: String): Result<Unit> = runCatching {
        check(!isActive) { "Đang có phiên ghi khác" }
        _lastError.value = null
        _pendingConsent.value = PendingConsent(participantCode, clock.wallMs())
        writeLive()
    }

    suspend fun acceptConsent(): Result<RecordingSession> {
        val p = _pendingConsent.value ?: return Result.failure(IllegalStateException("Không có yêu cầu đồng ý"))
        val r = start(NewSessionParams(participantCode = p.participantCode, consent = true, termsVersion = TERMS_VERSION))
        _pendingConsent.value = null
        writeLive()
        return r
    }

    fun declineConsent() {
        _pendingConsent.value = null
        declinedAtMs = clock.wallMs()
        writeLive()
    }

    fun cancelConsent() {
        _pendingConsent.value = null
        writeLive()
    }

    fun markPing() {
        _lastPingMs.value = clock.wallMs()
    }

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
                consentTermsVersion = params.termsVersion,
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
            writeLive()
        }
    }

    fun endBaseline() = runCatching { _session.value?.endBaseline() }.onFailure { _lastError.value = it.message }

    fun mark(
        type: EventType,
        questionId: String? = null,
        category: QuestionCategory? = null,
        note: String = "",
        source: EventSource = EventSource.WATCH,
    ) =
        runCatching { _session.value?.mark(type, questionId, category, note, source = source) }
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
        _finishedAtMs.value = clock.wallMs()
        writeLive()
    }

    /** Báo lỗi từ lệnh desktop (hiện trên đồng hồ và trong live.json). */
    fun reportError(message: String) {
        _lastError.value = message
        writeLive()
    }

    /** Xóa một phiên đã lưu; không cho xóa phiên đang ghi. */
    fun delete(sessionId: String): Result<Unit> = runCatching {
        check(_session.value?.metadata?.sessionId != sessionId || !isActive) { "Không xóa được phiên đang ghi" }
        check(repository.sessionDir(sessionId).isDirectory) { "Không tìm thấy phiên $sessionId" }
        check(repository.delete(sessionId)) { "Xóa thất bại" }
    }

    /** Ghi trạng thái hiện tại ra live.json cho app desktop (gọi mỗi giây trong phiên, và khi ping). */
    fun writeLive() {
        val s = _session.value
        runCatching {
            liveWriter.write(
                LiveSnapshot(
                    wallMs = clock.wallMs(),
                    state = liveState(s),
                    sessionId = s?.metadata?.sessionId,
                    participantCode = s?.metadata?.participantCode,
                    startWallMs = s?.metadata?.startWallMs,
                    batteryPct = batteryPercent(),
                    lastEvent = s?.recentEvents?.value?.lastOrNull(),
                    stats = s?.rateMeter?.snapshot()?.values.orEmpty(),
                    error = _lastError.value,
                ),
            )
        }.onFailure { Log.w(TAG, "Không ghi được live.json", it) }
    }

    private fun liveState(s: RecordingSession?): String {
        val st = s?.state?.value
        return when {
            st != null && !st.isTerminal -> st.name
            _pendingConsent.value != null -> "AWAITING_CONSENT"
            declinedAtMs?.let { clock.wallMs() - it < DECLINED_VISIBLE_MS } == true -> "CONSENT_DECLINED"
            else -> "IDLE"
        }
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
        // Trạng thái trực tiếp cho app desktop.
        scope.launch {
            while (isActive) {
                writeLive()
                delay(LIVE_STATUS_MS)
            }
        },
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
        private const val LIVE_STATUS_MS = 1_000L
        private const val DECLINED_VISIBLE_MS = 30_000L

        /** Phiên bản điều khoản hiện trên đồng hồ và desktop (tăng khi đổi nội dung). */
        const val TERMS_VERSION = "v1"
    }
}

/** Intent mở lại app từ notification. */
internal fun launchIntent(context: Context): Intent? = context.packageManager.getLaunchIntentForPackage(context.packageName)
