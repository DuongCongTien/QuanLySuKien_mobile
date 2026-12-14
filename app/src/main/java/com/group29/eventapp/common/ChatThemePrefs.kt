package com.group29.eventapp.common

import android.content.Context
import android.graphics.Color
import androidx.appcompat.app.AppCompatDelegate
import java.text.Normalizer

/**
 * Cài đặt giao diện chuẩn MultiChat:
 * - Chế độ Sáng / Tối / Theo hệ thống
 * - 6 màu nhấn (Ocean, Zalo, Purple, Emerald, Pink, Orange)
 * - Biểu cảm nhanh mặc định (Quick Reaction)
 * - Hàm chuẩn hóa Unicode NFD loại bỏ dấu tiếng Việt cho tìm kiếm tin nhắn
 */
object ChatThemePrefs {
    private const val PREF_NAME = "eventhub_ui_prefs"
    private const val KEY_THEME_MODE = "theme_mode" // SYSTEM | LIGHT | DARK
    private const val KEY_ACCENT_KEY = "accent_key"
    private const val KEY_QUICK_REACT = "quick_react"

    data class AccentOption(
        val key: String,
        val label: String,
        val hex: String
    ) {
        val colorInt: Int get() = Color.parseColor(hex)
    }

    val accentPalette = listOf(
        AccentOption("PURPLE", "Tím Indigo", "#6750E8"),
        AccentOption("ZALO", "Xanh Zalo", "#0068FF"),
        AccentOption("OCEAN", "Xanh Ocean", "#0284C7"),
        AccentOption("EMERALD", "Xanh Ngọc", "#0F9488"),
        AccentOption("PINK", "Hồng Pastel", "#EC4899"),
        AccentOption("ORANGE", "Cam Năng động", "#F97316")
    )

    fun getThemeMode(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, "LIGHT") ?: "LIGHT"
    }

    fun setThemeMode(context: Context, mode: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode)
            .apply()
        applyNightModeValue(mode)
    }

    fun applySavedNightMode(context: Context) {
        applyNightModeValue(getThemeMode(context))
    }

    private fun applyNightModeValue(mode: String) {
        val delegateMode = when (mode.uppercase()) {
            "DARK" -> AppCompatDelegate.MODE_NIGHT_YES
            "SYSTEM" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(delegateMode)
    }

    fun getAccentKey(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT_KEY, "PURPLE") ?: "PURPLE"
    }

    fun setAccentKey(context: Context, key: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT_KEY, key)
            .apply()
    }

    fun getAccentColor(context: Context): Int {
        val key = getAccentKey(context)
        return (accentPalette.firstOrNull { it.key == key } ?: accentPalette.first()).colorInt
    }

    fun getQuickReaction(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_QUICK_REACT, "👍") ?: "👍"
    }

    fun setQuickReaction(context: Context, emoji: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUICK_REACT, emoji)
            .apply()
    }

    fun stripAccents(input: String): String {
        if (input.isBlank()) return ""
        val normalized = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .trim()
    }
}
