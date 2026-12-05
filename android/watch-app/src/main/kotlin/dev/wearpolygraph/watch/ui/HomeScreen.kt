package dev.wearpolygraph.watch.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.watch.AppGraph
import dev.wearpolygraph.watch.BuildConfig

@Composable
fun HomeScreen(
    graph: AppGraph,
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit,
    navigate: (String) -> Unit,
) {
    val listState = rememberScalingLazyListState()
    val session by graph.recording.session.collectAsStateWithLifecycle()
    val sessionState = session?.state?.collectAsStateWithLifecycle()?.value
    val active = sessionState != null && !sessionState.isTerminal

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("Polygraph Recorder") } }
            if (BuildConfig.SENSOR_BACKEND != "samsung") {
                item { CenterText("⚠ Dữ liệu GIẢ (backend fake)", color = MaterialTheme.colorScheme.error, small = true) }
            }
            if (missingPermissions.isNotEmpty()) {
                item { WideButton("Cấp quyền cảm biến", onRequestPermissions, secondary = "Thiếu ${missingPermissions.size} quyền") }
            }
            if (active) {
                item { WideButton("Phiên đang ghi", { navigate(Routes.SESSION) }, secondary = sessionState?.name) }
            } else {
                item { WideButton("Phiên mới", { navigate(Routes.NEW_SESSION) }, enabled = missingPermissions.isEmpty()) }
            }
            item { WideButton("Diagnostics (M0)", { navigate(Routes.DIAGNOSTICS) }, tonal = true) }
            item { WideButton("Lịch sử", { navigate(Routes.HISTORY) }, tonal = true) }
            item { CenterText("Chỉ báo phản ứng sinh lý so với baseline — không phải máy phát hiện nói dối.", small = true) }
        }
    }
}
