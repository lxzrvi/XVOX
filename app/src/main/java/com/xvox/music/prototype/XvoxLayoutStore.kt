package com.xvox.music.prototype

import android.content.Context

internal class XvoxLayoutStore(context: Context) {
    private val prefs = context.getSharedPreferences("xvox_layout", Context.MODE_PRIVATE)

    fun load(key: String, defaults: List<String>): List<String> {
        val saved = prefs.getString(key, null)?.split(",").orEmpty()
            .filter { it in defaults }
            .distinct()
        return saved + defaults.filterNot { it in saved }
    }

    fun save(key: String, order: List<String>) {
        prefs.edit().putString(key, order.joinToString(",")).apply()
    }
}
