package dev.wearpolygraph.watch.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.wearpolygraph.core.model.EventSource
import dev.wearpolygraph.watch.WatchApp
import kotlinx.coroutines.launch

/**
 * Nhận lệnh từ app desktop: `adb shell am broadcast -n <pkg>/dev.wearpolygraph.watch.remote.ControlReceiver --es cmd ...`.
 *
 * Bảo mật: receiver khai báo `android:permission="android.permission.DUMP"` trong manifest.
 * Chỉ ADB shell (và hệ thống) có quyền này, app khác trên đồng hồ không gửi được lệnh.
 * Kết quả trả về qua `setResult`, `am broadcast` in ra `result=1` (OK) hoặc `result=2` (lỗi) kèm `data`.
 */
class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = (context.applicationContext as WatchApp).graph
        val extras = intent.extras?.keySet()?.associateWith { intent.extras?.getString(it) }.orEmpty()
        val cmd = RemoteCommand.parse(extras).getOrElse {
            reply(RESULT_ERROR, it.message ?: "Lệnh không hợp lệ")
            return
        }
        Log.i(TAG, "Lệnh desktop: $cmd")
        when (cmd) {
            RemoteCommand.Ping -> {
                graph.recording.markPing()
                graph.recording.writeLive()
                reply(RESULT_OK, "pong")
            }
            is RemoteCommand.Start -> reply(RESULT_ERROR, "Lệnh start gửi qua activity (am start), xem docs/desktop-control.md")
            RemoteCommand.EndBaseline -> graph.recording.endBaseline().fold(
                { reply(RESULT_OK, "ok") },
                { reply(RESULT_ERROR, it.message ?: "Lỗi") },
            )
            is RemoteCommand.Mark -> {
                val e = graph.recording.mark(cmd.type, cmd.questionId, cmd.category, cmd.note, EventSource.DESKTOP)
                if (e != null) reply(RESULT_OK, "${e.eventId} ${e.wallMs}") else reply(RESULT_ERROR, graph.recording.lastError.value ?: "Không có phiên đang ghi")
            }
            RemoteCommand.Stop -> {
                // Dừng cần chờ flush cuối; goAsync giữ broadcast mở tới khi xong (tối đa ~10 s).
                val pending = goAsync()
                graph.scope.launch {
                    val r = runCatching { graph.recording.stop() }
                    pending.setResult(if (r.isSuccess) RESULT_OK else RESULT_ERROR, r.exceptionOrNull()?.message ?: "ok", null)
                    pending.finish()
                }
            }
            RemoteCommand.Cancel -> {
                graph.recording.cancelConsent()
                reply(RESULT_OK, "ok")
            }
            is RemoteCommand.Delete -> graph.recording.delete(cmd.sessionId).fold(
                { reply(RESULT_OK, "ok") },
                { reply(RESULT_ERROR, it.message ?: "Lỗi") },
            )
        }
    }

    private fun reply(code: Int, data: String) {
        if (isOrderedBroadcast) setResult(code, data, null)
    }

    companion object {
        private const val TAG = "ControlReceiver"
        const val RESULT_OK = 1
        const val RESULT_ERROR = 2
    }
}
