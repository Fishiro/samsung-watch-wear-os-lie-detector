package dev.wearpolygraph.watch.ui

import android.app.Activity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.SensorType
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

    val conn = st.connection
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item {
                ScreenTitle(
                    "Kiểm tra",
                    subtitle = connectionShort(conn),
                    subtitleColor = if (conn is ConnectionState.Failed) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
            if (conn is ConnectionState.Failed) {
                item { CenterText("${conn.code}: ${conn.message}", color = MaterialTheme.colorScheme.error, small = true) }
                if (conn.resolvable && activity != null) {
                    item {
                        BentoTile(
                            "Cài service", AppIcons.Build, { (graph.sensorSource as? ActivityResolvable)?.resolve(activity) },
                            Modifier.fillMaxWidth(), wide = true, secondary = "Health Sensor Service",
                        )
                    }
                }
            }
            item {
                if (st.running) {
                    BentoTile(
                        "Dừng kiểm tra", AppIcons.Stop, { graph.diagnostics.stop() },
                        Modifier.fillMaxWidth(), wide = true,
                        secondary = st.startedWallMs?.let { "Đã chạy ${formatDuration(System.currentTimeMillis() - it)}" },
                    )
                } else {
                    BentoTile(
                        "Chạy kiểm tra", AppIcons.Play, { graph.diagnostics.start() },
                        Modifier.fillMaxWidth(), style = TileStyle.Primary, wide = true,
                        secondary = "Bật mọi cảm biến hỗ trợ",
                    )
                }
            }
            st.stats.values.sortedBy { it.type.ordinal }.chunked(2).forEach { pair ->
                item {
                    BentoRow {
                        pair.forEach { s -> SensorStatTile(s, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (st.errors.isNotEmpty()) {
                item { CenterText("Thông báo") }
                st.errors.reversed().forEach { e ->
                    // PPG_SKIPPED_* là thông tin (đã chủ động bỏ PPG), không phải lỗi.
                    val info = "SKIPPED" in e
                    item { CenterText(e, color = if (info) Color.Unspecified else MaterialTheme.colorScheme.error, small = true) }
                }
            }
            if (conn is ConnectionState.Connected) {
                item { CenterText("Service ${conn.serviceVersion ?: "?"} · hỗ trợ: " + conn.available.sortedBy { it.ordinal }.joinToString { it.label }, small = true) }
            }
            item { CenterText("backend=${BuildConfig.SENSOR_BACKEND} ${BuildConfig.SAMSUNG_SDK_FILE}", small = true) }
            st.logFile?.let { item { CenterText("Log: ${it.name}", small = true) } }
        }
    }
}

@Composable
private fun SensorStatTile(s: SensorStats, modifier: Modifier) {
    // Nhiệt độ da về theo lô khoảng 1 phút nên không đo được Hz; hiện giá trị mới nhất.
    val value = when {
        s.type == SensorType.SKIN_TEMPERATURE -> s.lastValues.firstOrNull()?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--"
        else -> s.measuredHz?.let { String.format(Locale.US, "%.1f Hz", it) } ?: "-- Hz"
    }
    val valid = s.validRatio?.let { "${(it * 100).toInt()}%" } ?: "--"
    // Ô nhỏ chỉ đủ khoảng 7 ký tự; độ trễ lô có trong file log jsonl.
    StatTile(s.type.shortLabel, value, valid, ok = s.validRatio?.let { it >= 0.8 }, modifier = modifier)
}

private fun connectionShort(c: ConnectionState): String = when (c) {
    ConnectionState.Disconnected -> "Chưa kết nối"
    ConnectionState.Connecting -> "Đang kết nối..."
    is ConnectionState.Connected -> "Đã kết nối"
    is ConnectionState.Failed -> "Lỗi kết nối"
}
