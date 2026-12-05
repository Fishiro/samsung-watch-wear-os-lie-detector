package dev.wearpolygraph.watch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.SensorType
import dev.wearpolygraph.core.session.SessionState
import java.util.Locale

/** Kiểu màu của ô bento. Chỉ một màu nhấn ([Primary]) và một màu cảnh báo ([Danger]). */
enum class TileStyle { Neutral, Primary, Danger, Selected }

private val TileShape = RoundedCornerShape(22.dp)
private val TileGap = 6.dp
val TileHeight = 64.dp
val WideTileHeight = 56.dp

/**
 * Ô bento: icon solid + nhãn ngắn. Chiều cao tối thiểu cố định để lưới đều; khi người dùng
 * phóng to chữ, ô cao lên thay vì cắt chữ. Rung nhẹ khi bấm để người điều phối biết đã ghi nhận.
 *
 * [wide] = ô ngang (icon bên trái, nhãn bên phải) cho hành động chính chiếm cả hàng.
 * Chỉ ô ngang hiện [secondary]; ô nhỏ chỉ có icon + nhãn.
 * [iconOnly] = chỉ hiện icon (ví dụ nút −/+), [label] vẫn dùng cho trình đọc màn hình.
 */
@Composable
fun BentoTile(
    label: String,
    icon: ImageVector,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    style: TileStyle = TileStyle.Neutral,
    enabled: Boolean = true,
    secondary: String? = null,
    wide: Boolean = false,
    iconOnly: Boolean = false,
    height: Dp = if (wide) WideTileHeight else TileHeight,
) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (style) {
        TileStyle.Neutral -> colors.surfaceContainer to colors.onSurface
        TileStyle.Primary -> colors.primary to colors.onPrimary
        TileStyle.Danger -> colors.error to colors.onError
        TileStyle.Selected -> colors.primary.copy(alpha = 0.25f) to colors.primary
    }
    val iconTint = if (style == TileStyle.Neutral) colors.primary else content
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = height)
            .clip(TileShape)
            .background(container)
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClickLabel = label) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                },
            )
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = if (wide) 12.dp else 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (iconOnly) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(30.dp))
        } else if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f, fill = false)) {
                    TileLabel(label, content, MaterialTheme.typography.titleSmall, TextAlign.Start, maxLines = 2)
                    secondary?.let { TileLabel(it, content.copy(alpha = 0.75f), MaterialTheme.typography.labelSmall, TextAlign.Start, maxLines = 2) }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(4.dp))
                // Ô nhỏ chỉ đủ icon + một dòng: bỏ qua [secondary] để không tràn khỏi ô.
                TileLabel(label, content, MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), TextAlign.Center, maxLines = 2)
            }
        }
    }
}

@Composable
private fun TileLabel(text: String, color: Color, style: TextStyle, align: TextAlign, maxLines: Int = 1) {
    Text(text, color = color, style = style, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Ô số liệu (không bấm được): tên, giá trị chính, dòng phụ tô màu theo [ok]. */
@Composable
fun StatTile(title: String, value: String, sub: String, ok: Boolean?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = TileHeight)
            .clip(TileShape)
            .background(colors.surfaceContainer)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TileLabel(title, colors.onSurfaceVariant, MaterialTheme.typography.labelSmall, TextAlign.Center, maxLines = 2)
        TileLabel(value, colors.onSurface, MaterialTheme.typography.titleSmall, TextAlign.Center)
        val subColor = when (ok) {
            true -> colors.primary
            false -> colors.error
            null -> colors.onSurfaceVariant
        }
        TileLabel(sub, subColor, MaterialTheme.typography.labelSmall, TextAlign.Center)
    }
}

/**
 * Màn ít nội dung: căn giữa theo chiều dọc (vùng rộng nhất của màn tròn).
 * Nội dung cao hơn màn hình (chữ phóng to, thêm ô) vẫn cuộn được thay vì bị cắt.
 */
@Composable
fun CenteredScreen(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    ScreenScaffold(scrollState = scroll) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(TileGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

/**
 * Một hàng của lưới bento; mỗi ô con nên dùng `Modifier.weight(1f)`.
 * Các ô trong hàng luôn cao bằng nhau (ô cao nhất quyết định) để lưới không lệch.
 */
@Composable
fun BentoRow(inset: Dp = 8.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        // Thu vào trong để góc ngoài của ô không bị viền màn hình tròn cắt.
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = inset),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Tiêu đề màn hình gọn: một dòng chính, tùy chọn một dòng phụ màu nhạt. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null, subtitleColor: Color = Color.Unspecified) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = if (subtitleColor == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun CenterText(text: String, color: Color = Color.Unspecified, small: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = if (color == Color.Unspecified && small) MaterialTheme.colorScheme.onSurfaceVariant else color,
        style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
    )
}

/** Nhãn tiếng Việt ngắn cho từng cảm biến. */
val SensorType.label: String
    get() = when (this) {
        SensorType.EDA -> "EDA"
        SensorType.HEART_RATE -> "Nhịp tim"
        SensorType.IBI -> "IBI"
        SensorType.PPG -> "PPG"
        SensorType.ACCELEROMETER -> "Gia tốc"
        SensorType.SKIN_TEMPERATURE -> "Nhiệt độ da"
    }

/** Tên trạng thái phiên bằng tiếng Việt, đủ ngắn cho dòng phụ của ô. */
val SessionState.label: String
    get() = when (this) {
        SessionState.IDLE -> "Chưa bắt đầu"
        SessionState.PREPARING -> "Đang chuẩn bị"
        SessionState.BASELINE -> "Baseline"
        SessionState.RUNNING -> "Hỏi đáp"
        SessionState.STOPPING -> "Đang lưu"
        else -> name
    }

/** Lý do kết thúc phiên dạng ngắn; null = kết thúc bình thường (USER_STOP). */
fun endReasonLabel(reason: String?): String? = when (reason) {
    null -> "đang ghi"
    "USER_STOP" -> null
    "APP_KILLED_RECOVERED" -> "bị ngắt"
    else -> reason.lowercase()
}

/** Nhãn ngắn cho ô bento (ô nhỏ chỉ đủ khoảng 8 ký tự). */
val SensorType.shortLabel: String
    get() = if (this == SensorType.SKIN_TEMPERATURE) "Nhiệt độ" else label

/** Một dòng tóm tắt: "EDA 1.0Hz 98% · 2.31". */
fun SensorStats.summary(): String {
    val hz = measuredHz?.let { String.format(Locale.US, "%.1fHz", it) } ?: "--Hz"
    val valid = validRatio?.let { "${(it * 100).toInt()}%" } ?: "--"
    val v = lastValues.firstOrNull()?.let { String.format(Locale.US, "%.2f", it) } ?: "-"
    return "${type.label} $hz $valid · $v"
}

fun formatDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
}

fun formatBytes(b: Long): String = when {
    b >= 1_048_576 -> String.format(Locale.US, "%.1f MB", b / 1_048_576.0)
    b >= 1024 -> String.format(Locale.US, "%.0f KB", b / 1024.0)
    else -> "$b B"
}
