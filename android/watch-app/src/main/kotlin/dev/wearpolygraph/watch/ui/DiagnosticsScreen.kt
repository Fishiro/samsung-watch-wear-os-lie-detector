package dev.wearpolygraph.watch.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.sensor.ConnectionState
import dev.wearpolygraph.watch.AppGraph
import dev.wearpolygraph.watch.BuildConfig
import dev.wearpolygraph.watch.sensor.ActivityResolvable
import java.util.Locale

/**
 * M0: kiểm tra SDK trên thiết bị thật. Hiển thị capability, tần số đo được, tỷ lệ mẫu hợp lệ,
 * độ trễ batch và lỗi. Log chi tiết ghi ra file jsonl (đường dẫn hiện ở cuối màn hình).
 */
@Composable
fun DiagnosticsScreen(graph: AppGraph) {
    val st by graph.diagnostics.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current as? Activity
    val listState = rememberScalingLazyListState()

    // Dừng tracker khi rời màn hình để không tốn pin.
    DisposableEffect(Unit) { onDispose { graph.diagnostics.stop() } }

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("Diagnostics") } }
            item { CenterText("backend=${BuildConfig.SENSOR_BACKEND} ${BuildConfig.SAMSUNG_SDK_FILE}", small = true) }
            item { CenterText(connectionText(st.connection), small = true) }
            val conn = st.connection
            if (conn is ConnectionState.Failed && conn.resolvable && activity != null) {
                item {
                    WideButton("Cài/cập nhật Health Sensor Service", {
                        (graph.sensorSource as? ActivityResolvable)?.resolve(activity)
                    })
                }
            }
            if (conn is ConnectionState.Connected) {
                item { CenterText("Hỗ trợ: " + conn.available.sortedBy { it.ordinal }.joinToString { it.label }, small = true) }
            }
            item {
                if (st.running) {
                    WideButton("Dừng kiểm tra", { graph.diagnostics.stop() }, tonal = true)
                } else {
                    WideButton("Chạy kiểm tra", { graph.diagnostics.start() }, secondary = "Bật mọi tracker được hỗ trợ")
                }
            }
            st.stats.values.sortedBy { it.type.ordinal }.forEach { s ->
                item {
                    val delay = s.lastDelayMs?.let { " trễ ${it}ms" } ?: ""
                    CenterText("${s.summary()}\nn=${s.totalSamples} cb=${s.callbacks}$delay ${s.lastQuality ?: ""}", small = true)
                }
            }
            if (st.errors.isNotEmpty()) {
                item { ListHeader { Text("Lỗi") } }
                st.errors.reversed().forEach { e -> item { CenterText(e, color = MaterialTheme.colorScheme.error, small = true) } }
            }
            st.logFile?.let { item { CenterText("Log: ${it.absolutePath}", small = true) } }
            st.startedWallMs?.let {
                item { CenterText(String.format(Locale.US, "Đã chạy %s", formatDuration(System.currentTimeMillis() - it)), small = true) }
            }
        }
    }
}

private fun connectionText(c: ConnectionState): String = when (c) {
    ConnectionState.Disconnected -> "Chưa kết nối"
    ConnectionState.Connecting -> "Đang kết nối..."
    is ConnectionState.Connected -> "Đã kết nối (service ${c.serviceVersion ?: "?"})"
    is ConnectionState.Failed -> "Lỗi: ${c.code} — ${c.message}"
}
