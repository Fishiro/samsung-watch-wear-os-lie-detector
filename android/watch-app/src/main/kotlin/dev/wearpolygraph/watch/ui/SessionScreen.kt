package dev.wearpolygraph.watch.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.session.SessionState
import dev.wearpolygraph.watch.AppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Nhóm câu hỏi người điều phối chọn trên đồng hồ (KNOWN_* chỉ dùng qua phone/kịch bản). */
private val CATEGORIES = listOf(QuestionCategory.NEUTRAL, QuestionCategory.COMPARISON, QuestionCategory.RELEVANT)

/**
 * Màn phiên đang ghi: baseline → hỏi đáp với các nút marker nhanh.
 * Không hiển thị bất kỳ "điểm nói dối" nào — chỉ trạng thái ghi và chất lượng tín hiệu.
 */
@Composable
fun SessionScreen(graph: AppGraph, onStop: () -> Unit, onFinished: () -> Unit) {
    val session by graph.recording.session.collectAsStateWithLifecycle()
    val s = session ?: run {
        LaunchedEffect(Unit) { onFinished() }
        return
    }
    val state by s.state.collectAsStateWithLifecycle()
    val events by s.recentEvents.collectAsStateWithLifecycle()
    val error by graph.recording.lastError.collectAsStateWithLifecycle()
    val now by produceState(graph.clock.wallMs()) {
        while (true) {
            delay(1000)
            value = graph.clock.wallMs()
        }
    }
    val stats = remember(now) { s.rateMeter.snapshot() }

    var qIndex by rememberSaveable { mutableIntStateOf(1) }
    var catIndex by rememberSaveable { mutableIntStateOf(0) }
    var keepScreenOn by rememberSaveable { mutableStateOf(false) }
    val qid = String.format(Locale.US, "Q%02d", qIndex)
    val category = CATEGORIES[catIndex]
    val baselineStart = events.firstOrNull { it.eventType == EventType.BASELINE_START }?.wallMs

    KeepScreenOn(keepScreenOn && !state.isTerminal)
    LaunchedEffect(state) { if (state == SessionState.STOPPED) onFinished() }

    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("${s.metadata.participantCode} · ${formatDuration(now - s.metadata.startWallMs)}") } }
            item { CenterText(state.name, small = true) }

            when (state) {
                SessionState.BASELINE -> {
                    item {
                        CenterText("Baseline ${formatDuration(now - (baselineStart ?: now))} — ngồi yên, không nói (khuyến nghị 3–5 phút)", small = true)
                    }
                    item { WideButton("Kết thúc baseline", { graph.recording.endBaseline() }) }
                }
                SessionState.RUNNING -> {
                    item {
                        WideButton(
                            label = "$qid · ${category.name}",
                            secondary = "Chạm để đổi nhóm câu hỏi",
                            tonal = true,
                            onClick = { catIndex = (catIndex + 1) % CATEGORIES.size },
                        )
                    }
                    item { WideButton("Bắt đầu câu hỏi", { graph.recording.mark(EventType.QUESTION_START, qid, category) }) }
                    item { WideButton("Bắt đầu trả lời", { graph.recording.mark(EventType.ANSWER_START, qid, category) }) }
                    item {
                        WideButton("Kết thúc trả lời", {
                            graph.recording.mark(EventType.ANSWER_END, qid, category)
                            qIndex++
                        }, secondary = "Chuyển sang câu tiếp")
                    }
                    item { WideButton("Cử động", { graph.recording.mark(EventType.MOVEMENT, qid) }, tonal = true) }
                    item { WideButton("Ghi chú", { graph.recording.mark(EventType.NOTE, qid) }, tonal = true) }
                    item { WideButton("Hỏi thêm", { graph.recording.mark(EventType.FOLLOW_UP, qid, category) }, tonal = true) }
                    item { WideButton("Gián đoạn", { graph.recording.mark(EventType.DISTRACTION, qid) }, tonal = true) }
                    item { WideButton("Chỉnh đồng hồ", { graph.recording.mark(EventType.SENSOR_ADJUSTMENT, qid) }, tonal = true) }
                    item {
                        WideButton("Câu trước", { if (qIndex > 1) qIndex-- }, tonal = true, secondary = "Chỉ đổi số câu, không ghi event")
                    }
                }
                else -> Unit
            }

            events.lastOrNull()?.let { e ->
                item { CenterText("Mới nhất: ${e.eventType.name} ${e.questionId ?: ""}", small = true) }
            }
            item { ListHeader { Text("Cảm biến") } }
            if (stats.isEmpty()) item { CenterText("Chưa có dữ liệu (SDK có thể gom lô khi tắt màn hình)", small = true) }
            stats.values.sortedBy { it.type.ordinal }.forEach { st -> item { CenterText(st.summary(), small = true) } }
            error?.let { item { CenterText(it, color = MaterialTheme.colorScheme.error, small = true) } }
            item {
                SwitchButton(
                    checked = keepScreenOn,
                    onCheckedChange = { keepScreenOn = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Giữ màn hình sáng") },
                )
            }
            if (!state.isTerminal && state != SessionState.STOPPING) item { DangerButton("Dừng phiên", onStop) }
        }
    }
}

/** Xác nhận dừng phiên (tránh bấm nhầm). */
@Composable
fun StopConfirmScreen(graph: AppGraph, onCancel: () -> Unit, onStopped: () -> Unit) {
    val scope = rememberCoroutineScope()
    var stopping by rememberSaveable { mutableStateOf(false) }
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ListHeader { Text("Dừng phiên?") } }
            item { CenterText("Dữ liệu được lưu lại; không thể tiếp tục phiên này.", small = true) }
            item {
                DangerButton(if (stopping) "Đang lưu..." else "Dừng và lưu") {
                    if (!stopping) {
                        stopping = true
                        scope.launch {
                            graph.recording.stop()
                            onStopped()
                        }
                    }
                }
            }
            item { WideButton("Tiếp tục ghi", onCancel, tonal = true) }
        }
    }
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(enabled) {
        if (enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
