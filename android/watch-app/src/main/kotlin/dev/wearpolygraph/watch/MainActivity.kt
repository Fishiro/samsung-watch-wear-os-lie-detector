package dev.wearpolygraph.watch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import dev.wearpolygraph.watch.sensor.SensorPermissions
import dev.wearpolygraph.watch.ui.WatchNav

class MainActivity : ComponentActivity() {
    /** Danh sách quyền còn thiếu, cập nhật sau mỗi lần xin quyền / quay lại app. */
    private val missingPermissions = mutableStateOf(emptyList<String>())

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as WatchApp).graph
        refreshPermissions()
        setContent {
            WatchNav(
                graph = graph,
                missingPermissions = missingPermissions.value,
                onRequestPermissions = { permissionLauncher.launch(SensorPermissions.required().toTypedArray()) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        missingPermissions.value = SensorPermissions.missing(this)
    }
}
