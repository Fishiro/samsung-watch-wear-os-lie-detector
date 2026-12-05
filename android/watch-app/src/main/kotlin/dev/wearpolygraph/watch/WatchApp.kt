package dev.wearpolygraph.watch

import android.app.Application
import dev.wearpolygraph.core.storage.SessionRepository
import dev.wearpolygraph.watch.data.AndroidClock
import dev.wearpolygraph.watch.sensor.SensorSourceFactory
import dev.wearpolygraph.watch.sensor.VoiceLevelMeter
import dev.wearpolygraph.watch.service.DiagnosticsController
import dev.wearpolygraph.watch.service.RecordingController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Application: giữ các đối tượng dùng chung (một nguồn cảm biến duy nhất cho toàn app). */
class WatchApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        // Phiên bị gián đoạn lần trước (app bị kill) được đánh dấu, không xóa dữ liệu.
        graph.repository.recoverInterrupted(AndroidClock)
    }
}

class AppGraph(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val clock = AndroidClock
    val sensorSource = SensorSourceFactory.create(app, scope, clock)

    /** Dữ liệu phiên: /data/data/<pkg>/files/sessions/<session_id>/ (lấy bằng tools/pull_sessions.sh). */
    val repository = SessionRepository(File(app.filesDir, "sessions"))
    val diagnosticsDir = File(app.filesDir, "diagnostics").apply { mkdirs() }

    val recording = RecordingController(app, sensorSource, repository, scope, clock)

    /** Độ lớn giọng nói cho dải sóng trang trí (không ghi âm). */
    val voice = VoiceLevelMeter(scope)
    val diagnostics = DiagnosticsController(sensorSource, diagnosticsDir, scope, clock) { recording.isActive }
}
