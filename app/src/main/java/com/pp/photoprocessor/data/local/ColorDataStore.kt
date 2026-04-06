package com.pp.photoprocessor.data.local

import android.content.Context
import android.content.SharedPreferences

class ColorDataStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getColorHistory(): List<Int> {
        val hexList = prefs.getString(KEY_COLOR_HISTORY, "") ?: ""
        if (hexList.isEmpty()) return emptyList()

        return hexList.split(",").mapNotNull { hex ->
            try {
                android.graphics.Color.parseColor(hex.trim())
            } catch (e: Exception) {
                null
            }
        }
    }

    fun addColor(color: Int) {
        val currentList = getColorHistory().toMutableList()

        // Remove if already exists (to move to front)
        currentList.removeAll { it == color }

        // Add to front
        currentList.add(0, color)

        // Keep only max colors
        val trimmedList = currentList.take(MAX_COLORS)

        // Save
        val hexList = trimmedList.joinToString(",") { colorToHex(it) }
        prefs.edit().putString(KEY_COLOR_HISTORY, hexList).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_COLOR_HISTORY).apply()
    }

    private fun colorToHex(color: Int): String {
        return String.format("#%06X", 0xFFFFFF and color)
    }

    companion object {
        private const val PREFS_NAME = "color_picker_prefs"
        private const val KEY_COLOR_HISTORY = "color_history"
        private const val MAX_COLORS = 10
    }
}
