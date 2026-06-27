package com.saiboxian.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlin.math.min

class ForwardService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val noti = buildNotification("赛博仙通知监听运行中", "等待支付宝到账通知")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTI_ID, noti, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTI_ID, noti)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) {
            running = true
            scope.launch { loop() }
        }
        if (intent?.getBooleanExtra(EXTRA_FLUSH, false) == true) {
            scope.launch { drain(immediate = true) }
        }
        return START_STICKY
    }

    private suspend fun loop() {
        while (running) {
            drain(immediate = false)
            delay(15_000) // 每 15 秒巡检一次队列
        }
    }

    private suspend fun drain(immediate: Boolean) {
        val db = QueueDb(this)
        val items = db.pendingItems(limit = 20)
        if (items.isEmpty()) return
        for (item in items) {
            // 指数退避：失败次数越多等越久
            if (!immediate && item.attempts > 0) {
                val waitMs = backoff(item.attempts)
                val elapsed = System.currentTimeMillis() - item.receivedAt
                if (elapsed < waitMs) continue
            }
            val (ok, err) = Webhook.post(this, item.amount, item.rawText, item.receivedAt)
            if (ok) {
                db.markSent(item.id)
                updateNotification("最近转发成功 ¥${item.amount}")
            } else {
                if (item.attempts + 1 >= 12) {
                    db.markFailed(item.id, err ?: "未知错误")
                } else {
                    db.bumpAttempt(item.id, err ?: "未知错误")
                }
                updateNotification("转发失败重试中：${err?.take(40) ?: ""}")
            }
        }
    }

    private fun backoff(attempts: Int): Long {
        // 30s, 1m, 2m, 5m, 10m, 30m, 1h ... 上限 1h
        val table = longArrayOf(30, 60, 120, 300, 600, 1800, 3600).map { it * 1000L }
        return table[min(attempts - 1, table.size - 1)]
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "监听服务", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "支付宝到账通知转发服务"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(pi)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTI_ID, buildNotification("赛博仙通知监听运行中", text))
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "saibo_forward"
        private const val NOTI_ID = 1001
        private const val EXTRA_FLUSH = "flush"

        fun start(ctx: Context) {
            val i = Intent(ctx, ForwardService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, ForwardService::class.java))
        }

        fun flush(ctx: Context) {
            val i = Intent(ctx, ForwardService::class.java).putExtra(EXTRA_FLUSH, true)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }
    }
}
