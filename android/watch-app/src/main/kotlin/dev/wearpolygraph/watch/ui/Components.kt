package dev.wearpolygraph.watch.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import dev.wearpolygraph.core.diagnostics.SensorStats
import dev.wearpolygraph.core.model.SensorType
import java.util.Locale

/** Nút chiếm hết chiều ngang, rung nhẹ khi bấm để người điều phối biết đã ghi nhận. */
@Composable
fun WideButton(label: String, onClick: () -> Unit, enabled: Boolean = true, secondary: String? = null, tonal: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val click = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    if (tonal) {
        FilledTonalButton(
            onClick = click,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            secondaryLabel = secondary?.let { { Text(it) } },
        )
    } else {
        Button(
            onClick = click,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            secondaryLabel = secondary?.let { { Text(it) } },
        )
    }
}

@Composable
fun DangerButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        label = { Text(label, color = MaterialTheme.colorScheme.onError) },
    )
}

@Composable
fun CenterText(text: String, color: Color = Color.Unspecified, small: Boolean = false) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = color,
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
