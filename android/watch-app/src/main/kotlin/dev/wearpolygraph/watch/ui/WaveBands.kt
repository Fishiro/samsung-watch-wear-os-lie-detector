package dev.wearpolygraph.watch.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

/** Màu hai dải sóng: xanh cho giọng nói, hồng cho nhịp tim (cùng token Figma). */
val VoiceColor = Color(0xFF9CC3F5)
val HeartColor = Color(0xFFF28B82)

/** Nhịp mặc định khi chưa đo được nhịp tim hợp lệ: sóng vẫn chạy chậm, không đứng yên. */
private const val IDLE_BPM = 60f

/**
 * Hai dải sóng sin trang trí trên màn đang đo (thiết kế Figma M3). Chỉ để trang trí:
 * không hiển thị số, không diễn giải.
 *
 * - Trên (giọng nói): sóng sin mềm luôn tự lên xuống. Có micro thì [voiceLevel] (0..1) làm biên độ
 *   lớn thêm; không có micro ([voiceLevel] = 0) vẫn chạy y như vậy, chỉ không bị tác động.
 * - Dưới (nhịp tim): sóng sin mềm, mỗi nhịp tim là một chu kỳ. Pha tăng theo [heartBpm] (đã làm
 *   mượt) nên tốc độ dao động bám theo số nhịp mà không giật; chưa có nhịp thì chạy ở [IDLE_BPM].
 *
 * [animate] = false: vẽ tĩnh một lần (màn chờ) để tiết kiệm pin.
 */
@Composable
fun WaveBands(
    voiceLevel: Float,
    heartBpm: Float?,
    animate: Boolean,
    modifier: Modifier = Modifier,
    voiceColor: Color = VoiceColor,
    heartColor: Color = HeartColor,
) {
    val level by animateFloatAsState(voiceLevel.coerceIn(0f, 1f), tween(220), label = "voice")
    val bpm by animateFloatAsState(heartBpm ?: IDLE_BPM, tween(1500), label = "bpm")
    val heartAmp by animateFloatAsState(if (heartBpm != null) 1f else 0.6f, tween(1200), label = "heartAmp")
    val time = remember { mutableFloatStateOf(0f) }
    val beats = remember { mutableFloatStateOf(0f) }
    if (animate) {
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
                        time.floatValue += dt
                        beats.floatValue += dt * bpm / 60f
                    }
                    last = now
                }
            }
        }
    }
    Canvas(modifier.fillMaxWidth().height(64.dp)) {
        val t = time.floatValue
        val wave = 103.dp.toPx() // bước sóng chung (khớp prototype Figma)
        val half = size.height / 2

        // Giọng nói: sin chính + họa âm nhẹ, trôi đều; biên độ "thở" chậm, cộng thêm theo micro.
        val vAmp = (5.dp.toPx() * (0.85f + 0.15f * sin(TAU * 0.25f * t))) + level * 9.dp.toPx()
        val vPhase = TAU * 0.55f * t
        drawSine(half / 2, voiceColor) { x ->
            val u = TAU * x / wave
            vAmp * (sin(u - vPhase) + 0.3f * sin(2 * u - 1.4f * vPhase + 1f)) / 1.3f
        }

        // Nhịp tim: một chu kỳ sin mỗi nhịp; pha = số nhịp đã qua.
        val hAmp = heartAmp * 9.dp.toPx()
        val hPhase = TAU * beats.floatValue
        drawSine(half + half / 2, heartColor) { x ->
            hAmp * sin(TAU * x / (wave / 2) - hPhase)
        }
    }
}

private inline fun DrawScope.drawSine(midY: Float, color: Color, y: (Float) -> Float) {
    val path = Path()
    val step = 1.5.dp.toPx()
    var x = 0f
    path.moveTo(0f, midY - y(0f))
    while (x < size.width) {
        x += step
        path.lineTo(x, midY - y(x))
    }
    // Gradient cố định theo khung (không trôi theo sóng): mờ dần ở hai rìa màn tròn.
    val fade = Brush.horizontalGradient(
        0f to color.copy(alpha = 0f), 0.3f to color, 0.7f to color, 1f to color.copy(alpha = 0f),
    )
    drawPath(path, fade, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
