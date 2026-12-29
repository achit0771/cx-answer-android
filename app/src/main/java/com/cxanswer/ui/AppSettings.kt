package com.cxanswer.ui

import android.content.Context
import com.cxanswer.model.Preview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A fresh session always starts offline. Do not put credentials in saved state or preferences. */
class Session(
    val bank: String = "",
    val apiKey: String = "",
    val model: String = "deepseek-flash",
    val enabled: Boolean = false,
    val auto: Boolean = false,
    val overlay: Boolean = true,
) {
    val online get() = bank.isNotEmpty() || apiKey.isNotEmpty()

    fun changed(
        bank: String = this.bank,
        apiKey: String = this.apiKey,
        model: String = this.model,
        enabled: Boolean = this.enabled,
        auto: Boolean = this.auto,
        overlay: Boolean = this.overlay,
    ) = Session(bank.trim(), apiKey.trim(), model, enabled, auto, overlay)
}

object AppSettings {
    private val mutableSession = MutableStateFlow(Session())
    val session = mutableSession.asStateFlow()
    val connected = MutableStateFlow(false)
    val preview = MutableStateFlow<Preview?>(null)

    fun start(context: Context) {
        // Purge the old preferences file on upgrade, including credentials and default-on clicking.
        context.deleteSharedPreferences("cx_settings")
        val prefs = context.getSharedPreferences("display", Context.MODE_PRIVATE)
        mutableSession.value = Session(overlay = prefs.getBoolean("overlay", true))
    }

    fun apply(session: Session) { mutableSession.value = session }

    fun overlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE)
            .edit().putBoolean("overlay", enabled).apply()
        apply(session.value.changed(overlay = enabled))
    }

    fun pause() {
        preview.value = null
        apply(Session(overlay = session.value.overlay))
    }
}
