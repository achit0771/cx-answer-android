package com.cxanswer.ui

import android.content.Context

/** 简单键值存储：API Key 与策略开关。第一版用 SharedPreferences。 */
object AppSettings {
    private const val PREFS = "cx_settings"
    private const val KEY_API = "api_key"
    private const val KEY_AUTO = "auto_answer"
    private const val KEY_SHOW_OVERLAY = "show_overlay"
    private const val KEY_TK_TOKEN = "tk_token"
    private const val KEY_TK_TOKEN_URL = "tk_token_url"

    fun getApiKey(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getString(KEY_API, "") ?: ""
    }

    fun setApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_API, key).apply()
    }

    fun getAutoAnswer(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getBoolean(KEY_AUTO, true)
    }

    fun setAutoAnswer(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO, value).apply()
    }

    fun getShowOverlay(context: Context): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getBoolean(KEY_SHOW_OVERLAY, true)
    }

    fun setShowOverlay(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_OVERLAY, value).apply()
    }

    fun getTkToken(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getString(KEY_TK_TOKEN, "") ?: ""
    }

    fun setTkToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TK_TOKEN, token).apply()
    }

    fun getTkTokenUrl(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return p.getString(KEY_TK_TOKEN_URL, "") ?: ""
    }

    fun setTkTokenUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TK_TOKEN_URL, url).apply()
    }
}
