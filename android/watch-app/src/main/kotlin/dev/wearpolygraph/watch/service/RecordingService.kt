package dev.wearpolygraph.watch.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import dev.wearpolygraph.watch.R

/**
 * Foreground service loại `health`: giữ tiến trình sống và CPU thức (partial wake lock)
 * để tracker tiếp tục ghi khi màn hình tắt. Logic ghi nằm ở [RecordingController].
 */
class RecordingService : LifecycleService() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }
        val participant = intent?.getStringExtra(EXTRA_PARTICIPANT) ?: "?"
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(participant),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH,
        )
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "polygraph:recording").apply {
                setReferenceCounted(false)
                acquire(MAX_SESSION_MS)
            }
        }
        // Không tự khởi động lại: nếu hệ thống kill, phiên được đánh dấu gián đoạn ở lần mở app sau.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        super.onDestroy()
    }

    private fun stopSelfCleanly() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(participant: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val contentIntent = launchIntent(this)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_recording, participant))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(contentIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_PARTICIPANT = "participant"
        private const val ACTION_STOP = "dev.wearpolygraph.watch.STOP"

        /** Giới hạn an toàn cho wake lock: 3 giờ. */
        private const val MAX_SESSION_MS = 3 * 60 * 60 * 1000L

        fun start(context: Context, participant: String) {
            val intent = Intent(context, RecordingService::class.java).putExtra(EXTRA_PARTICIPANT, participant)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RecordingService::class.java))
        }
    }
}
