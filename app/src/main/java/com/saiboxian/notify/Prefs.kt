package com.saiboxian.notify

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object Prefs {
    private const val FILE = "saibo_notify"
    const val KEY_WEBHOOK = "webhook_url"
    const val KEY_TOKEN = "webhook_token"
    const val KEY_ENABLED = "enabled"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun webhook(ctx: Context): String =
        sp(ctx).getString(KEY_WEBHOOK, "https://api.saiboxian.com/api/payment-webhook") ?: ""

    fun token(ctx: Context): String = sp(ctx).getString(KEY_TOKEN, "") ?: ""

    fun enabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_ENABLED, false)

    fun save(ctx: Context, webhook: String, token: String, enabled: Boolean) {
        sp(ctx).edit {
            putString(KEY_WEBHOOK, webhook)
            putString(KEY_TOKEN, token)
            putBoolean(KEY_ENABLED, enabled)
        }
    }
}
