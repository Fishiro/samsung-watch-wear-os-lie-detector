package dev.wearpolygraph.watch

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import dev.wearpolygraph.watch.remote.RemoteCommand
import dev.wearpolygraph.watch.sensor.SensorPermissions
import dev.wearpolygraph.watch.ui.WatchNav

class MainActivity : ComponentActivity() {
    /** Danh sách quyền còn thiếu, cập nhật sau mỗi lần xin quyền / quay lại app. */
    private val missingPermissions = mutableStateOf(emptyList<String>())

    /** Đang ở chế độ ambient (màn hình mờ): app vẫn ở trên cùng thay vì về mặt đồng hồ. */
    private val ambient = mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshPermissions()
    }

    private val ambientObserver = AmbientLifecycleObserver(
        this,
        object : AmbientLifecycleObserver.AmbientLifecycleCallback {
            override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                ambient.value = true
            }

            override fun onExitAmbient() {
                ambient.value = false
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(ambientObserver)
        val graph = (application as WatchApp).graph
        refreshPermissions()
        setContent {
            WatchNav(
                graph = graph,
                missingPermissions = missingPermissions.value,
                ambient = ambient.value,
                onRequestPermissions = { permissionLauncher.launch(SensorPermissions.requestable().toTypedArray()) },
            )
        }
        // Khi Activity dựng lại (xoay, đổi cấu hình) không chạy lại lệnh cũ.
        if (savedInstanceState == null) handleRemoteStart(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRemoteStart(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        missingPermissions.value = SensorPermissions.missing(this)
    }

    /**
     * Lệnh start từ app desktop. Chỉ nhận khi Activity được mở qua alias `RemoteStart`
     * (manifest yêu cầu quyền DUMP, chỉ ADB shell có); mở từ launcher thì bỏ qua mọi tham số.
     * Không ghi ngay: chỉ hiện màn đồng ý, phiên bắt đầu khi người tham gia nhấn Đồng ý.
     */
    private fun handleRemoteStart(intent: Intent?) {
        if (intent?.component?.className != REMOTE_ALIAS) return
        val graph = (application as WatchApp).graph
        val extras = intent.extras?.keySet()?.associateWith { intent.extras?.getString(it) }.orEmpty()
        val cmd = RemoteCommand.parse(extras).getOrElse {
            graph.recording.reportError(it.message ?: "Lệnh không hợp lệ")
            return
        }
        if (cmd !is RemoteCommand.Start) {
            graph.recording.reportError("Activity chỉ nhận lệnh start")
            return
        }
        refreshPermissions()
        if (missingPermissions.value.isNotEmpty()) {
            graph.recording.reportError("Thiếu quyền cảm biến: cấp quyền trên đồng hồ trước")
            return
        }
        Log.i(TAG, "Desktop yêu cầu bắt đầu: ${cmd.participantCode} (chờ người tham gia đồng ý)")
        graph.recording.requestConsent(cmd.participantCode)
        // Bật màn hình để người tham gia thấy màn đồng ý ngay.
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    }

    companion object {
        private const val TAG = "MainActivity"
        const val REMOTE_ALIAS = "dev.wearpolygraph.watch.RemoteStart"
    }
}
