package dev.wearpolygraph.watch.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ScreenScaffold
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
    val dayFmt = remember { SimpleDateFormat("dd/MM", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val today = remember { dayFmt.format(Date()) }
    val listState = rememberScalingLazyListState()

    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            val list = sessions
            item { ScreenTitle("Lịch sử", subtitle = list?.let { "${it.size} phiên" }) }
            when {
                list == null -> item { CenterText("Đang tải...") }
                list.isEmpty() -> item { CenterText("Chưa có phiên nào") }
                else -> list.forEach { s ->
                    item {
                        val m = s.metadata
                        val dur = m.endWallMs?.let { formatDuration(it - m.startWallMs) } ?: "--:--"
                        val flag = endReasonLabel(m.endReason)?.let { " · $it" } ?: ""

                        val fake = m.device.sensorBackend.name.lowercase() == "fake"
                        // Ô ngang chỉ đủ khoảng 14 ký tự: phiên hôm nay hiện giờ, phiên cũ hiện ngày.
                        val day = dayFmt.format(Date(m.startWallMs))
                        val whenText = if (day == today) timeFmt.format(Date(m.startWallMs)) else day
                        BentoTile(
                            "${m.participantCode} · $whenText",
                            if (fake) AppIcons.Warning else AppIcons.Heart,
                            onClick = null,
                            modifier = Modifier.fillMaxWidth(),
                            wide = true,
                            secondary = "$dur · ${formatBytes(s.sizeBytes)}$flag",
                        )
                    }
                }
            }
            item { CenterText("Lấy dữ liệu: tools/pull_sessions", small = true) }
        }
    }
}
