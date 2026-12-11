package com.xvox.music.core.ui.effects

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf

/**
 * Storage for the switches, pickers and sliders that the Settings hub shows but that no existing
 * feature has a home for yet. Everything goes through one small key/value store, so a row that is
 * new today still remembers its value after a restart, and the hub has exactly one place to read
 * from instead of a preference per widget.
 *
 * Values are kept in a snapshot map as well, so a control repaints the moment it is used.
 */
object XvoxSettingsExtras {

    private const val FILE = "xvox_settings_extras"

    private var store: android.content.SharedPreferences? = null
    private val live = mutableStateMapOf<String, String>()

    fun attach(context: Context) {
        if (store == null) {
            store = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        }
    }

    private fun raw(key: String, fallback: String): String =
        live[key] ?: store?.getString(key, fallback) ?: fallback

    fun bool(key: String, fallback: Boolean = false): Boolean =
        when (raw(key, fallback.toString())) {
            "true" -> true
            "false" -> false
            else -> fallback
        }

    fun number(key: String, fallback: Float): Float =
        raw(key, fallback.toString()).toFloatOrNull() ?: fallback

    fun text(key: String, fallback: String): String = raw(key, fallback)

    fun set(key: String, value: String) {
        live[key] = value
        store?.edit()?.putString(key, value)?.apply()
    }

    fun set(key: String, value: Boolean) = set(key, value.toString())

    fun set(key: String, value: Float) = set(key, (value * 1000).toInt().let { it / 1000f }.toString())
}
