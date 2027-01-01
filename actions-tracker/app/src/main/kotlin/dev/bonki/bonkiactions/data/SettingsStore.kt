package dev.bonki.bonkiactions.data

import android.content.Context

/** Last username, optional token and theme choice. Everything stays on this device. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("bonki_actions", Context.MODE_PRIVATE)

    var username: String
        get() = prefs.getString("username", "") ?: ""
        set(value) {
            prefs.edit().putString("username", value).apply()
        }

    var token: String
        get() = prefs.getString("token", "") ?: ""
        set(value) {
            prefs.edit().putString("token", value).apply()
        }

    /** 0 = System, 1 = Light, 2 = Dark. */
    var themeMode: Int
        get() = prefs.getInt("theme_mode", 0)
        set(value) {
            prefs.edit().putInt("theme_mode", value).apply()
        }
}
