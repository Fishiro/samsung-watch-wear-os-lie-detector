package dev.wearpolygraph.watch.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import dev.wearpolygraph.watch.R

/**
 * Foreground service loại `health`: giữ tiến trình sống và CPU thức (partial wake lock)
 * để tracker tiếp tục ghi khi màn hình tắt. Logic ghi nằm ở [RecordingController].
 */
class RecordingService : LifecycleService() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null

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
        keepWifi()
        // Không tự khởi động lại: nếu hệ thống kill, phiên được đánh dấu gián đoạn ở lần mở app sau.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        wifiCallback?.let { runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) } }
        wifiCallback = null
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        super.onDestroy()
    }

    /**
     * Wear OS tắt Wi-Fi khi màn hình tắt để tiết kiệm pin, làm ADB (kênh điều khiển của app desktop)
     * rớt giữa phiên. Yêu cầu mạng Wi-Fi trong lúc ghi để giữ kết nối; hủy khi dừng.
     */
    private fun keepWifi() {
        if (wifiCallback != null) return
        val cm = getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {}
        val req = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching { cm.requestNetwork(req, cb) }.onSuccess { wifiCallback = cb }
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
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_recording, participant))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(contentIntent)
        // Ongoing Activity: hệ thống coi đây là hoạt động đang chạy (icon trên mặt đồng hồ,
        // chạm để quay lại app) thay vì một notification thường.
        contentIntent?.let {
            OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, builder)
                .setStaticIcon(R.drawable.ic_launcher_foreground)
                .setTouchIntent(it)
                .setStatus(Status.Builder().addTemplate(getString(R.string.notif_recording, participant)).build())
                .build()
                .apply(applicationContext)
        }
        return builder.build()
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
