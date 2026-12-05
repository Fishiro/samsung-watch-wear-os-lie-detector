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
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

private const val TAU = 2 * PI

/** Màu hai dải sóng: xanh cho giọng nói, hồng cho nhịp tim (cùng token Figma). */
val VoiceColor = Color(0xFF9CC3F5)
val HeartColor = Color(0xFFF28B82)

/**
 * Hai dải sóng trang trí trên màn đang đo (thiết kế Figma M3).
 *
 * - Trên: giọng nói. Biên độ theo [voiceLevel] (0..1, đã làm mượt); im lặng thì gần phẳng.
 * - Dưới: nhịp tim. Mỗi nhịp là một gợn nhô mượt; pha tăng theo [heartBpm] nên đổi nhịp không giật.
 *   [heartBpm] null (chưa có nhịp hợp lệ) thì dải lặng dần thành đường phẳng.
 *
 * [animate] = false: vẽ tĩnh một lần (màn chờ, ambient) để tiết kiệm pin.
 * Chỉ để trang trí: không hiển thị số, không diễn giải.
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
    val level by animateFloatAsState(voiceLevel.coerceIn(0f, 1f), tween(140), label = "voice")
    val heartAmp by animateFloatAsState(if (heartBpm != null) 1f else 0.08f, tween(900), label = "heartAmp")
    val bpm by animateFloatAsState(heartBpm ?: 60f, tween(1200), label = "bpm")
    val clock = remember { mutableFloatStateOf(0f) }
    val beat = remember { mutableFloatStateOf(0f) }
    if (animate) {
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last != 0L) {
                        val dt = (now - last) / 1e9f
                        clock.floatValue += dt
                        beat.floatValue += dt * bpm / 60f
                    }
                    last = now
                }
            }
        }
    }
    Canvas(modifier.fillMaxWidth().height(64.dp)) {
        val t = clock.floatValue
        val period = 103.dp.toPx()
        val bandH = size.height / 2
        // Giọng nói: tổng các sin, bao biên độ tuần hoàn; trôi sang trái 40 dp/s.
        val vAmp = 1.dp.toPx() + level * 13.dp.toPx()
        val shift = t * 40.dp.toPx()
        drawBand(bandH / 2, voiceColor) { x ->
            val u = x + shift
            val env = 0.55 + 0.45 * sin(TAU * u / period)
            (vAmp * env * (0.6 * sin(TAU * u * 5 / period) + 0.3 * sin(TAU * u * 9 / period + 1) + 0.15 * sin(TAU * u * 14 / period + 2))).toFloat()
        }
        // Nhịp tim: mỗi nhịp cách nhau nửa chu kỳ; pha nhịp [beat] tăng theo bpm.
        val hAmp = heartAmp * 12.dp.toPx()
        val spacing = period / 2
        val b = beat.floatValue
        drawBand(bandH + bandH / 2, heartColor) { x ->
            val v = b + x / spacing
            val ph = v - floor(v)
            val bump = exp(-((ph - 0.3) / 0.09).let { it * it }) - 0.35 * exp(-((ph - 0.48) / 0.08).let { it * it })
            (hAmp * (bump * 1.1 + 0.12 * sin(TAU * ph))).toFloat()
        }
    }
}

private inline fun DrawScope.drawBand(midY: Float, color: Color, y: (Float) -> Float) {
    val path = Path()
    val step = 2.dp.toPx()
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
    drawPath(path, fade, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}
