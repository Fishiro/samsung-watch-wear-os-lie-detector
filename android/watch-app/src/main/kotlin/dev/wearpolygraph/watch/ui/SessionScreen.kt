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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.session.SessionState
import dev.wearpolygraph.watch.AppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** Nhóm câu hỏi người điều phối chọn trên đồng hồ (KNOWN_* chỉ dùng qua phone/kịch bản). */
private val CATEGORIES = listOf(QuestionCategory.NEUTRAL, QuestionCategory.COMPARISON, QuestionCategory.RELEVANT)

/** Các marker tạo nên chuỗi một câu hỏi; dùng để làm nổi bật bước kế tiếp. */
private val FLOW_EVENTS = setOf(EventType.QUESTION_START, EventType.ANSWER_START, EventType.ANSWER_END)

/** Tên nhóm câu hỏi ngắn để hiển thị; dữ liệu vẫn ghi mã gốc (NEUTRAL...). */
private val QuestionCategory.label: String
    get() = when (this) {
        QuestionCategory.NEUTRAL -> "Trung tính"
        QuestionCategory.COMPARISON -> "So sánh"
        QuestionCategory.RELEVANT -> "Liên quan"
        else -> name
    }

/**
 * Màn phiên đang ghi: baseline → hỏi đáp, các marker là ô bento lớn.
 * Không hiển thị bất kỳ "điểm nói dối" nào, chỉ trạng thái ghi và chất lượng tín hiệu.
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
    val lastFlow = events.lastOrNull { it.eventType in FLOW_EVENTS && it.questionId == qid }?.eventType
    val mark = { type: EventType, withCategory: Boolean ->
        graph.recording.mark(type, qid, if (withCategory) category else null)
    }

    KeepScreenOn(keepScreenOn && !state.isTerminal)
    LaunchedEffect(state) { if (state == SessionState.STOPPED) onFinished() }

    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { ScreenTitle("${s.metadata.participantCode} · ${formatDuration(now - s.metadata.startWallMs)}", subtitle = state.label) }

            when (state) {
                SessionState.BASELINE -> {
                    item { CenterText("Im lặng 3–5 phút", small = true) }
                    item {
                        BentoTile(
                            "Xong baseline", AppIcons.SkipNext, { graph.recording.endBaseline() },
                            Modifier.fillMaxWidth(), style = TileStyle.Primary, wide = true,
                            secondary = "Đã nghỉ ${formatDuration(now - (baselineStart ?: now))}",
                        )
                    }
                }
                SessionState.RUNNING -> {
                    item {
                        BentoTile(
                            "$qid · ${category.label}", AppIcons.Swap, { catIndex = (catIndex + 1) % CATEGORIES.size },
                            Modifier.fillMaxWidth(), style = TileStyle.Selected, wide = true,
                            secondary = "Chạm đổi nhóm",
                        )
                    }
                    item {
                        BentoRow {
                            BentoTile(
                                "Hỏi", AppIcons.Help, { mark(EventType.QUESTION_START, true) }, Modifier.weight(1f),
                                style = if (lastFlow == null || lastFlow == EventType.ANSWER_END) TileStyle.Primary else TileStyle.Neutral,
                            )
                            BentoTile(
                                "Trả lời", AppIcons.Mic, { mark(EventType.ANSWER_START, true) }, Modifier.weight(1f),
                                style = if (lastFlow == EventType.QUESTION_START) TileStyle.Primary else TileStyle.Neutral,
                            )
                        }
                    }
                    item {
                        BentoTile(
                            "Xong câu", AppIcons.CheckCircle,
                            {
                                mark(EventType.ANSWER_END, true)
                                qIndex++
                            },
                            Modifier.fillMaxWidth(), wide = true,
                            style = if (lastFlow == EventType.ANSWER_START) TileStyle.Primary else TileStyle.Neutral,
                            secondary = "Sang câu ${String.format(Locale.US, "Q%02d", qIndex + 1)}",
                        )
                    }
                    item {
                        BentoRow {
                            BentoTile("Cử động", AppIcons.Run, { mark(EventType.MOVEMENT, false) }, Modifier.weight(1f))
                            BentoTile("Ghi chú", AppIcons.Edit, { mark(EventType.NOTE, false) }, Modifier.weight(1f))
                        }
                    }
                    item {
                        BentoRow {
                            BentoTile("Hỏi thêm", AppIcons.Reply, { mark(EventType.FOLLOW_UP, true) }, Modifier.weight(1f))
                            BentoTile("Phân tâm", AppIcons.Warning, { mark(EventType.DISTRACTION, false) }, Modifier.weight(1f))
                        }
                    }
                    item {
                        BentoRow {
                            BentoTile("Đeo lại", AppIcons.Watch, { mark(EventType.SENSOR_ADJUSTMENT, false) }, Modifier.weight(1f))
                            // Chỉ đổi số câu, không ghi event.
                            BentoTile("Câu trước", AppIcons.Undo, { if (qIndex > 1) qIndex-- }, Modifier.weight(1f), enabled = qIndex > 1)
                        }
                    }
                }
                else -> Unit
            }

            events.lastOrNull()?.let { e ->
                item { CenterText("Mới nhất: ${e.eventType.name} ${e.questionId ?: ""}", small = true) }
            }
            sensorItems(stats)
            error?.let { item { CenterText(it, color = MaterialTheme.colorScheme.error, small = true) } }
            item {
                BentoRow {
                    BentoTile(
                        "Giữ sáng", AppIcons.Sun, { keepScreenOn = !keepScreenOn }, Modifier.weight(1f),
                        style = if (keepScreenOn) TileStyle.Selected else TileStyle.Neutral,
                    )
                    BentoTile(
                        "Dừng", AppIcons.Stop, onStop, Modifier.weight(1f), style = TileStyle.Danger,
                        enabled = !state.isTerminal && state != SessionState.STOPPING,
                    )
                }
            }
        }
    }
}

/** Tóm tắt chất lượng tín hiệu, mỗi cảm biến một dòng nhỏ. */
private fun ScalingLazyListScope.sensorItems(stats: Map<SensorType, SensorStats>) {
    if (stats.isEmpty()) {
        item { CenterText("Chưa có dữ liệu (tắt màn hình thì SDK gom lô)", small = true) }
    } else {
        stats.values.sortedBy { it.type.ordinal }.forEach { st -> item { CenterText(st.summary(), small = true) } }
    }
}

/** Xác nhận dừng phiên (tránh bấm nhầm). */
@Composable
fun StopConfirmScreen(graph: AppGraph, onCancel: () -> Unit, onStopped: () -> Unit) {
    val scope = rememberCoroutineScope()
    var stopping by rememberSaveable { mutableStateOf(false) }
    CenteredScreen {
        ScreenTitle("Dừng phiên?")
        CenterText("Dữ liệu được lưu, không thể tiếp tục phiên này.", small = true)
        BentoRow(inset = 0.dp) {
            BentoTile("Tiếp tục", AppIcons.Play, onCancel, Modifier.weight(1f), enabled = !stopping)
            BentoTile(
                if (stopping) "Đang lưu" else "Dừng", AppIcons.Stop,
                {
                    if (!stopping) {
                        stopping = true
                        scope.launch {
                            graph.recording.stop()
                            onStopped()
                        }
                    }
                },
                Modifier.weight(1f), style = TileStyle.Danger, enabled = !stopping,
            )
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
