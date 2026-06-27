package com.saiboxian.notify

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object Webhook {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    /**
     * Returns Pair(success, errorMessage).
     * 200 with matched:true/false both treated as "delivered" — server has accepted.
     */
    fun post(ctx: Context, amount: Double, rawText: String, receivedAt: Long): Pair<Boolean, String?> {
        val url = Prefs.webhook(ctx).trim()
        val token = Prefs.token(ctx).trim()
        if (url.isEmpty()) return false to "webhook 未配置"
        if (token.isEmpty()) return false to "token 未配置"

        val body = JSONObject().apply {
            put("amount", amount)
            put("rawText", rawText)
            put("receivedAt", java.time.Instant.ofEpochMilli(receivedAt).toString())
        }.toString().toRequestBody(JSON)

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .post(body)
            .build()

        return try {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) true to null
                else false to "HTTP ${resp.code}: ${resp.body?.string()?.take(200) ?: ""}"
            }
        } catch (e: Exception) {
            false to (e.message ?: e.javaClass.simpleName)
        }
    }
}
