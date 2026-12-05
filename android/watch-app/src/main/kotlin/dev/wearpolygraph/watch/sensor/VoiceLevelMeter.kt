package dev.wearpolygraph.watch.sensor

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Độ lớn giọng nói (0..1) để vẽ dải sóng trang trí trên màn đang đo.
 *
 * Quyền riêng tư: chỉ đọc PCM vào bộ đệm tạm trong RAM, tính RMS rồi ghi đè ngay ở lần đọc sau.
 * Không ghi file, không gửi đi, không đưa vào dữ liệu phiên. Chỉ chạy khi màn đang đo hiện
 * trên màn hình (không chạy ở ambient), xem docs/ethics-privacy.md.
 */
class VoiceLevelMeter(private val scope: CoroutineScope) {
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level
    private var job: Job? = null

    @SuppressLint("MissingPermission") // người gọi kiểm tra quyền micro trước (SensorPermissions.hasMicrophone)
    fun start() {
        if (job != null) return
        job = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minBuf <= 0) return@launch
            val rec = runCatching {
                AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 2)
            }.getOrNull() ?: return@launch
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return@launch
            }
            val buf = ShortArray(SAMPLE_RATE / 20) // 50 ms
            try {
                rec.startRecording()
                while (isActive) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    var sum = 0.0
                    for (i in 0 until n) sum += buf[i].toDouble() * buf[i]
                    _level.value = normalize(sqrt(sum / n))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Không đọc được micro", e)
            } finally {
                runCatching { rec.stop() }
                rec.release()
                buf.fill(0)
                _level.value = 0f
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    companion object {
        private const val TAG = "VoiceLevelMeter"
        private const val SAMPLE_RATE = 16_000

        /** RMS 16-bit → 0..1 theo thang dB: dưới ~35 dB coi là im lặng, ~75 dB là nói to. */
        internal fun normalize(rms: Double): Float {
            if (rms <= 1.0) return 0f
            val db = 20 * log10(rms)
            return ((db - 35) / 40).toFloat().coerceIn(0f, 1f)
        }
    }
}
