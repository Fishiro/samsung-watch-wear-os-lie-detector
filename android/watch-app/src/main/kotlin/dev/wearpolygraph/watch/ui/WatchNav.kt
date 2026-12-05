package dev.wearpolygraph.watch.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AppScaffold
import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.session.SessionState
import dev.wearpolygraph.watch.AppGraph
import dev.wearpolygraph.watch.sensor.SensorPermissions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val COMPUTER_SEEN_MS = 30_000L
private const val COMPUTER_LOST_MS = 20_000L
private const val SAVED_VISIBLE_MS = 4_000L

/**
 * Gốc giao diện đồng hồ (thiết kế Figma M0–M9). Đồng hồ chỉ là máy đo: mọi thao tác đến từ
 * máy tính đã ghép; màn hình chọn theo trạng thái, không có điều hướng tự do.
 *
 * Thứ tự ưu tiên: ambient → chờ đồng ý → đang đo (hoặc xác nhận dừng) → vừa lưu → chờ máy tính.
 */
@Composable
fun WatchNav(graph: AppGraph, missingPermissions: List<String>, ambient: Boolean, onRequestPermissions: () -> Unit) {
    val context = LocalContext.current
    val rec = graph.recording
    val session by rec.session.collectAsStateWithLifecycle()
    val state = session?.state?.collectAsStateWithLifecycle()?.value
    val active = state != null && !state.isTerminal
    val events = session?.recentEvents?.collectAsStateWithLifecycle()?.value.orEmpty()
    val pending by rec.pendingConsent.collectAsStateWithLifecycle()
    val lastPing by rec.lastPingMs.collectAsStateWithLifecycle()
    val finishedAt by rec.finishedAtMs.collectAsStateWithLifecycle()
    val error by rec.lastError.collectAsStateWithLifecycle()
    val voice by graph.voice.level.collectAsStateWithLifecycle()
    val now by produceState(graph.clock.wallMs()) {
        while (true) {
            value = graph.clock.wallMs()
            delay(1000)
        }
    }
    val scope = rememberCoroutineScope()
    var showTerms by rememberSaveable { mutableStateOf(false) }
    var stopConfirm by rememberSaveable { mutableStateOf(false) }
    var accepting by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf(false) }

    LaunchedEffect(active) { if (!active) stopConfirm = false }
    LaunchedEffect(pending) { if (pending == null) showTerms = false }

    // Micro chỉ chạy khi màn đang đo thực sự hiện trên màn hình (không ở ambient, không ở xác nhận dừng).
    val measuringVisible = active && !ambient && !stopConfirm
    DisposableEffect(measuringVisible) {
        if (measuringVisible && SensorPermissions.hasMicrophone(context)) graph.voice.start()
        onDispose { graph.voice.stop() }
    }

    // Giữ màn hình sáng suốt lúc đang đo để hai dải sóng luôn hiện (nền đen AMOLED nên tốn ít pin).
    val activity = context as? Activity
    DisposableEffect(active, activity) {
        if (active) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val elapsed = session?.let { formatDuration(now - it.metadata.startWallMs) }

    AppTheme {
        if (ambient) {
            AmbientScreen(if (active) session?.metadata?.participantCode else null, if (active) elapsed else null)
            return@AppTheme
        }
        AppScaffold {
            val p = pending
            when {
                p != null && !active && showTerms -> TermsScreen(
                    onAccept = {
                        accepting = true
                        scope.launch { rec.acceptConsent(); accepting = false }
                    },
                    onBack = { showTerms = false },
                )
                p != null && !active -> ConsentScreen(
                    participant = p.participantCode,
                    busy = accepting,
                    onAccept = {
                        accepting = true
                        scope.launch { rec.acceptConsent(); accepting = false }
                    },
                    onTerms = { showTerms = true },
                    onDecline = { rec.declineConsent() },
                )
                active && stopConfirm -> StopConfirmScreen(
                    stopping = stopping,
                    onContinue = { stopConfirm = false },
                    onStop = {
                        stopping = true
                        scope.launch { rec.stop(); stopping = false }
                    },
                )
                active -> {
                    val s = session ?: return@AppScaffold
                    val stats = remember(now) { s.rateMeter.snapshot() }
                    val hr = stats[SensorType.HEART_RATE]
                    val bpm = hr?.takeIf { it.lastQuality == QualityFlag.VALID }?.lastValues?.firstOrNull()?.toFloat()?.takeIf { it > 20f }
                    val noContact = listOf(SensorType.EDA, SensorType.HEART_RATE).any { stats[it]?.lastQuality == QualityFlag.NO_CONTACT }
                    val lastQ = events.lastOrNull { it.questionId != null }
                    val subtitle = when {
                        state == SessionState.BASELINE -> "Baseline · im lặng"
                        lastQ != null -> listOfNotNull(lastQ.questionId, lastQ.questionCategory?.label).joinToString(" · ")
                        else -> "Hỏi đáp"
                    }
                    MeasuringScreen(
                        ui = MeasureUi(
                            participant = s.metadata.participantCode,
                            elapsed = elapsed.orEmpty(),
                            subtitle = subtitle,
                            heartBpm = bpm,
                            noContact = noContact,
                            computerLost = lastPing?.let { now - it > COMPUTER_LOST_MS } == true,
                        ),
                        voiceLevel = voice,
                        onSwipeUp = { stopConfirm = true },
                    )
                }
                finishedAt?.let { now - it < SAVED_VISIBLE_MS } == true -> SavedScreen()
                else -> {
                    val pager = rememberPagerState { 2 }
                    HorizontalPager(state = pager) { page ->
                        if (page == 0) {
                            IdleScreen(
                                computerSeen = lastPing?.let { now - it < COMPUTER_SEEN_MS } == true,
                                missingPermissions = missingPermissions.size,
                                error = error,
                                onRequestPermissions = onRequestPermissions,
                            )
                        } else {
                            TermsScreen(onAccept = null, onBack = null)
                        }
                    }
                }
            }
        }
    }
}
