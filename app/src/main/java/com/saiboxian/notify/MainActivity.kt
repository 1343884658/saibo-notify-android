package com.saiboxian.notify

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.saiboxian.notify.databinding.ActivityMainBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val adapter = LogAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.editWebhook.setText(Prefs.webhook(this))
        b.editToken.setText(Prefs.token(this))
        b.switchEnabled.isChecked = Prefs.enabled(this)

        b.recyclerLogs.layoutManager = LinearLayoutManager(this)
        b.recyclerLogs.adapter = adapter

        b.btnSave.setOnClickListener { save() }
        b.btnGrantNotification.setOnClickListener {
            startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        }
        b.btnBattery.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, "请在系统设置里关闭对本应用的电池优化", Toast.LENGTH_LONG).show()
            }
        }
        b.btnTest.setOnClickListener { sendTest() }
        b.btnRefresh.setOnClickListener { refresh() }

        refresh()
    }

    override fun onResume() {
        super.onResume()
        b.textPermission.text = if (isListenerEnabled()) "通知使用权：已授予" else "通知使用权：未授予 ⚠"
        refresh()
    }

    private fun save() {
        val url = b.editWebhook.text.toString().trim()
        val token = b.editToken.text.toString().trim()
        val enabled = b.switchEnabled.isChecked
        Prefs.save(this, url, token, enabled)
        if (enabled) ForwardService.start(this) else ForwardService.stop(this)
        Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show()
    }

    private fun sendTest() {
        save()
        CoroutineScope(Dispatchers.IO).launch {
            val now = System.currentTimeMillis()
            val rawText = "测试通知：成功收款 0.01 元 来自 测***用户"
            val (ok, err) = Webhook.post(this@MainActivity, 0.01, rawText, now)
            withContext(Dispatchers.Main) {
                val msg = if (ok) "测试成功，服务器已接收" else "失败：${err ?: "未知"}"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                refresh()
            }
        }
    }

    private fun refresh() {
        val items = QueueDb(this).recent(50)
        adapter.submit(items)
    }

    private fun isListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val cn = ComponentName(this, PaymentNotificationListener::class.java).flattenToString()
        return flat.split(":").any { it == cn }
    }

    class LogAdapter : RecyclerView.Adapter<LogAdapter.VH>() {
        private val data = mutableListOf<QueueItem>()
        fun submit(items: List<QueueItem>) {
            data.clear(); data.addAll(items); notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_log, parent, false)
            return VH(v)
        }

        override fun getItemCount() = data.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val it = data[position]
            val time = DateFormat.format("MM-dd HH:mm:ss", Date(it.receivedAt))
            holder.title.text = "¥${it.amount}  [${it.status}]  尝试${it.attempts}"
            holder.subtitle.text = "$time  ${it.rawText}"
            if (!it.lastError.isNullOrBlank()) {
                holder.subtitle.append("\n错误：${it.lastError}")
            }
        }

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val title: TextView = v.findViewById(R.id.text_title)
            val subtitle: TextView = v.findViewById(R.id.text_subtitle)
        }
    }
}
