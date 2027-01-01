package dev.bonki.bonkiactions.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Accounts, theme and notification settings. Everything stays on this device.
 * No GitHub login, token or account is stored: the app reads only public data.
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("bonki_actions", Context.MODE_PRIVATE)

    /** The tracked GitHub usernames, in the order they were added. */
    var accounts: List<String>
        get() {
            val raw = prefs.getString("accounts", "[]") ?: "[]"
            return try {
                val array = JSONArray(raw)
                (0 until array.length()).mapNotNull { i -> array.optString(i).takeIf { it.isNotBlank() } }
            } catch (e: Exception) {
                emptyList()
            }
        }
        set(value) {
            prefs.edit().putString("accounts", JSONArray(value).toString()).apply()
        }

    var lastUsername: String
        get() = prefs.getString("username", "") ?: ""
        set(value) {
            prefs.edit().putString("username", value).apply()
        }

    /** Color palette id: a named palette, "dynamic" for wallpaper colors or "custom" for a hex color. */
    var paletteId: String
        get() = prefs.getString("palette_id", "default") ?: "default"
        set(value) {
            prefs.edit().putString("palette_id", value).apply()
        }

    /** Custom hex color used when paletteId is "custom". */
    var customHex: String
        get() = prefs.getString("custom_hex", "#2563EB") ?: "#2563EB"
        set(value) {
            prefs.edit().putString("custom_hex", value).apply()
        }

    /** 0 = System, 1 = Light, 2 = Dark, 3 = Pitch black. */
    var themeMode: Int
        get() = prefs.getInt("theme_mode", 0)
        set(value) {
            prefs.edit().putInt("theme_mode", value).apply()
        }

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications", false)
        set(value) {
            prefs.edit().putBoolean("notifications", value).apply()
        }

    /** True after the first-run setup screen is finished. */
    var setupDone: Boolean
        get() = prefs.getBoolean("setup_done", false)
        set(value) {
            prefs.edit().putBoolean("setup_done", value).apply()
        }

    /** Optional GitHub session cookies, captured from the in-app GitHub sign-in page. */
    var sessionCookie: String
        get() = prefs.getString("session_cookie", "") ?: ""
        set(value) {
            prefs.edit().putString("session_cookie", value).apply()
        }

    /** The GitHub login name shown for the saved session; empty when signed out. */
    var sessionLogin: String
        get() = prefs.getString("session_login", "") ?: ""
        set(value) {
            prefs.edit().putString("session_login", value).apply()
        }

    /** Removes the saved GitHub session. */
    fun clearSession() {
        prefs.edit().remove("session_cookie").remove("session_login").apply()
    }

    /** Last seen run id per "owner/repo", so the worker alerts only on new finished runs. */
    var seenRuns: Map<String, Long>
        get() {
            val raw = prefs.getString("seen_runs", "{}") ?: "{}"
            return try {
                val o = JSONObject(raw)
                o.keys().asSequence().associateWith { key -> o.optLong(key) }
            } catch (e: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val o = JSONObject()
            value.forEach { (key, id) -> o.put(key, id) }
            prefs.edit().putString("seen_runs", o.toString()).apply()
        }

    fun addAccount(login: String) {
        val clean = login.trim().removePrefix("@")
        if (clean.isEmpty()) return
        val current = accounts
        if (current.none { it.equals(clean, ignoreCase = true) }) accounts = current + clean
        lastUsername = clean
    }

    fun removeAccount(login: String) {
        accounts = accounts.filterNot { it.equals(login, ignoreCase = true) }
        if (lastUsername.equals(login, ignoreCase = true)) lastUsername = accounts.firstOrNull() ?: ""
    }
}
