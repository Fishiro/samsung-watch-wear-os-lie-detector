package dev.wearpolygraph.watch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.model.QuestionCategory

private val Dim = Color(0xFFA6A6A6)
private val Warn = Color(0xFFFDD663)

/** Tên nhóm câu hỏi ngắn để hiển thị; dữ liệu vẫn ghi mã gốc (NEUTRAL...). */
val QuestionCategory.label: String
    get() = when (this) {
        QuestionCategory.NEUTRAL -> "Trung tính"
        QuestionCategory.COMPARISON -> "So sánh"
        QuestionCategory.RELEVANT -> "Liên quan"
        QuestionCategory.KNOWN_TRUTH -> "Đã biết (thật)"
        QuestionCategory.KNOWN_FALSE -> "Đã biết (giả)"
    }

@Composable
private fun IconLabel(icon: ImageVector, text: String, color: Color, size: Int = 13, iconSize: Int = 16) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(iconSize.dp))
        Text(text, color = if (color == Dim) MaterialTheme.colorScheme.onSurface else color, fontSize = size.sp, fontWeight = FontWeight.Medium)
    }
}

/** Khối đặt theo tọa độ thiết kế 206dp (vị trí y tính từ mép trên màn tròn). */
@Composable
private fun At(y: Int, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().offset(y = y.dp), contentAlignment = Alignment.TopCenter) { content() }
}

/** M0 · Chờ máy tính: không có nút; đồng hồ chỉ nhận lệnh từ máy tính đã ghép. */
@Composable
fun IdleScreen(computerSeen: Boolean, missingPermissions: Int, error: String?, onRequestPermissions: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        At(58) { IconLabel(AppIcons.Computer, if (computerSeen) "Máy tính đã kết nối" else "Chờ máy tính", Dim, 14) }
        At(71) { WaveBands(voiceLevel = 0f, heartBpm = null, animate = false, voiceColor = Dim.copy(alpha = 0.5f), heartColor = Color.Transparent) }
        At(132) {
            if (missingPermissions > 0) {
                BentoTile("Cấp quyền cảm biến", AppIcons.Lock, onRequestPermissions, Modifier.width(162.dp), style = TileStyle.Danger, wide = true, secondary = "Một lần khi cài đặt")
            } else {
                Text(
                    error ?: if (computerSeen) "Chờ lệnh bắt đầu từ máy tính" else "Mở Polygraph trên máy tính đã ghép để bắt đầu đo",
                    color = if (error != null) MaterialTheme.colorScheme.error else Dim, fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.width(140.dp),
                )
            }
        }
        if (missingPermissions == 0) At(172) { Text("‹ Vuốt: Điều khoản", color = Dim.copy(alpha = 0.7f), fontSize = 10.sp) }
    }
}

/** M1 · Đồng ý toàn màn hình: phiên chỉ bắt đầu khi người tham gia nhấn. */
@Composable
fun ConsentScreen(participant: String, busy: Boolean, onAccept: () -> Unit, onTerms: () -> Unit, onDecline: () -> Unit) {
    CenteredScreen {
        Text("Đồng ý tham gia?", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            "Đo nhịp tim, EDA, chuyển động cho $participant. Không ghi âm. Dừng bất kỳ lúc nào.",
            color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(150.dp),
        )
        BentoTile(
            if (busy) "Đang bắt đầu" else "Đồng ý", AppIcons.CheckCircle, onAccept, Modifier.width(162.dp),
            style = TileStyle.Primary, wide = true, enabled = !busy, secondary = "Bắt đầu đo",
        )
        BentoRow(inset = 0.dp) {
            BentoTile("Điều khoản", AppIcons.Description, onTerms, Modifier.weight(1f), height = 40.dp, enabled = !busy)
            BentoTile("Từ chối", AppIcons.Stop, onDecline, Modifier.weight(1f), height = 40.dp, style = TileStyle.Danger, enabled = !busy)
        }
    }
}

/** M2 · Tab Điều khoản: cuộn được; ở chế độ đồng ý có nút Đồng ý / Quay lại ở cuối. */
@Composable
fun TermsScreen(onAccept: (() -> Unit)?, onBack: (() -> Unit)?) {
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(state = listState) {
            item { IconLabel(AppIcons.Shield, "Điều khoản · ${Terms.VERSION}", MaterialTheme.colorScheme.primary) }
            Terms.items.forEach { (h, b) ->
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                        Text(h, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(b, fontSize = 11.sp, color = Dim)
                    }
                }
            }
            if (onAccept != null && onBack != null) {
                item {
                    BentoRow {
                        BentoTile("Quay lại", AppIcons.Play, onBack, Modifier.weight(1f))
                        BentoTile("Đồng ý", AppIcons.CheckCircle, onAccept, Modifier.weight(1f), style = TileStyle.Primary)
                    }
                }
            }
        }
    }
}

/** Trạng thái hiển thị của màn đang đo, lấy từ phiên và cảm biến. */
data class MeasureUi(
    val participant: String,
    val elapsed: String,
    val subtitle: String,
    val heartBpm: Float?,
    val noContact: Boolean,
    val computerLost: Boolean,
)

/** M3 · Đang đo: hai dải sóng (giọng nói, nhịp tim). Vuốt lên để mở xác nhận dừng. */
@Composable
fun MeasuringScreen(ui: MeasureUi, voiceLevel: Float, onSwipeUp: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total < -40f) onSwipeUp() }) { _, dy -> total += dy }
        },
    ) {
        At(38) {
            when {
                ui.noContact -> IconLabel(AppIcons.Warning, "Không tiếp xúc da", Warn, 11, 14)
                ui.computerLost -> IconLabel(AppIcons.Wifi, "Mất máy tính · vẫn đo", Warn, 11, 14)
                else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                    Text("Đang đo · ${ui.participant}", color = Dim, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        At(58) {
            WaveBands(
                voiceLevel = if (ui.noContact) 0f else voiceLevel,
                heartBpm = if (ui.noContact) null else ui.heartBpm,
                animate = true,
                heartColor = if (ui.noContact) Warn else HeartColor,
            )
        }
        At(120) { Text(ui.elapsed, fontSize = 30.sp, fontWeight = FontWeight.Light) }
        At(158) {
            Text(
                if (ui.noContact) "Đeo chặt đồng hồ, áp sát cổ tay" else ui.subtitle,
                color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(150.dp),
            )
        }
        At(182) { Text("⌃ Vuốt lên để dừng", color = Dim.copy(alpha = 0.55f), fontSize = 9.sp) }
    }
}

/** M5 · Dừng phiên? Quyền của người tham gia: dừng bất kỳ lúc nào. */
@Composable
fun StopConfirmScreen(stopping: Boolean, onContinue: () -> Unit, onStop: () -> Unit) {
    CenteredScreen {
        Text("Dừng phiên?", style = MaterialTheme.typography.titleMedium)
        BentoRow(inset = 0.dp) {
            BentoTile("Tiếp tục", AppIcons.Play, onContinue, Modifier.weight(1f), enabled = !stopping)
            BentoTile(if (stopping) "Đang lưu" else "Dừng", AppIcons.Stop, onStop, Modifier.weight(1f), style = TileStyle.Danger, enabled = !stopping)
        }
    }
}

/** M8 · Đã lưu phiên (vài giây sau khi dừng). */
@Composable
fun SavedScreen() {
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(AppIcons.CheckCircle, contentDescription = null, tint = Color(0xFF81C995), modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(6.dp))
        Text("Đã lưu phiên", style = MaterialTheme.typography.titleMedium)
        Text("Máy tính đang nhận dữ liệu", color = Dim, fontSize = 11.sp)
    }
}

/** M4 · Ambient: hai dải sóng tĩnh màu xám mảnh, chữ xám, gần như toàn đen (không hoạt ảnh). */
@Composable
fun AmbientScreen(participant: String?, elapsed: String?) {
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (participant != null && elapsed != null) {
            Text("Đang đo · $participant", color = Dim, fontSize = 12.sp)
            WaveBands(voiceLevel = 0f, heartBpm = null, animate = false, voiceColor = Dim.copy(alpha = 0.6f), heartColor = Dim.copy(alpha = 0.6f))
            Text(elapsed, color = Dim, fontSize = 30.sp, fontWeight = FontWeight.Light)
        } else {
            Text("Polygraph", color = Dim, fontSize = 13.sp)
        }
    }
}
