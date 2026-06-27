package com.saiboxian.notify

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class PaymentNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "listener connected")
        // 启动转发服务（保活 + 重试队列）
        if (Prefs.enabled(this)) {
            ForwardService.start(this)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Prefs.enabled(this)) return
        val pkg = sbn.packageName ?: return
        if (pkg !in ALIPAY_PACKAGES) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val full = listOf(title, text, bigText).filter { it.isNotBlank() }.joinToString(" | ")
        if (full.isBlank()) return

        // 只处理"收款"通知，过滤"付款成功"等转出场景
        val isIncoming = INCOMING_KEYWORDS.any { full.contains(it) }
        if (!isIncoming) {
            Log.d(TAG, "skip non-incoming: $full")
            return
        }

        val amount = extractAmount(full) ?: run {
            Log.d(TAG, "no amount: $full")
            return
        }

        // 去重 key：金额 + 接收分钟，同一笔短时间内的重复推送只入一次
        val minute = sbn.postTime / 60000
        val dedupeKey = "${amount}_$minute"

        val db = QueueDb(this)
        val id = db.enqueue(amount, full.take(500), sbn.postTime, dedupeKey)
        if (id < 0) {
            Log.i(TAG, "dedupe hit: $dedupeKey")
            return
        }
        Log.i(TAG, "enqueued #$id amount=$amount")

        // 触发一次立即发送
        ForwardService.flush(this)
    }

    companion object {
        private const val TAG = "PayListener"
        private val ALIPAY_PACKAGES = setOf(
            "com.eg.android.AlipayGphone",
            "hk.alipay.wallet"
        )
        private val INCOMING_KEYWORDS = listOf("收款", "到账", "成功收款")
        private val AMOUNT_PATTERNS = listOf(
            Regex("""收款\s*([0-9]+(?:\.[0-9]{1,2})?)\s*元"""),
            Regex("""到账\s*([0-9]+(?:\.[0-9]{1,2})?)\s*元"""),
            Regex("""([0-9]+(?:\.[0-9]{1,2})?)\s*元.{0,8}(?:收款|到账)"""),
            Regex("""¥\s*([0-9]+(?:\.[0-9]{1,2})?)"""),
        )

        fun extractAmount(text: String): Double? {
            for (p in AMOUNT_PATTERNS) {
                val m = p.find(text) ?: continue
                return m.groupValues[1].toDoubleOrNull() ?: continue
            }
            return null
        }
    }
}
