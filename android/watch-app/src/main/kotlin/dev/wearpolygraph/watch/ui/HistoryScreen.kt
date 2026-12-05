package dev.wearpolygraph.watch.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.storage.SessionSummary
import dev.wearpolygraph.watch.AppGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Danh sách phiên đã lưu. Lấy dữ liệu về máy tính bằng `tools/pull_sessions.sh`. */
@Composable
fun HistoryScreen(graph: AppGraph) {
    var sessions by remember { mutableStateOf<List<SessionSummary>?>(null) }
    LaunchedEffect(Unit) { sessions = withContext(Dispatchers.IO) { graph.repository.list() } }
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
    val listState = rememberScalingLazyListState()

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("Lịch sử") } }
            val list = sessions
            when {
                list == null -> item { CenterText("Đang tải...") }
                list.isEmpty() -> item { CenterText("Chưa có phiên nào") }
                else -> list.forEach { s ->
                    item {
                        val m = s.metadata
                        val dur = m.endWallMs?.let { formatDuration(it - m.startWallMs) } ?: "--:--"
                        val flag = when {
                            m.endReason == null -> " (đang ghi)"
                            m.endReason != "USER_STOP" -> " (${m.endReason})"
                            else -> ""
                        }
                        WideButton(
                            label = "${m.participantCode} · ${fmt.format(Date(m.startWallMs))}",
                            secondary = "$dur · ${formatBytes(s.sizeBytes)} · ${m.device.sensorBackend.name.lowercase()}$flag",
                            tonal = true,
                            onClick = {},
                        )
                    }
                }
            }
            item { CenterText("adb: tools/pull_sessions.sh", small = true) }
        }
    }
}
