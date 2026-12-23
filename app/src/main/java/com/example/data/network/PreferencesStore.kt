package com.example.data.network

import android.content.Context

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("card108_prefs", Context.MODE_PRIVATE)

    var playerName: String
        get() = prefs.getString("player_name", "Игрок") ?: "Игрок"
        set(value) { prefs.edit().putString("player_name", value.trim().take(18)).apply() }

    var avatarIndex: Int
        get() = prefs.getInt("avatar_index", 0)
        set(value) { prefs.edit().putInt("avatar_index", value).apply() }

    var onlineServerUrl: String
        get() {
            val saved = prefs.getString("online_server_url", null)?.trim().orEmpty()
            return if (saved.isEmpty() || saved.contains("YOUR_VPS_DOMAIN")) {
                NetworkConstants.DEFAULT_ONLINE_SERVER_URL
            } else {
                saved
            }
        }
        set(value) {
            val cleaned = value.trim()
            prefs.edit().putString(
                "online_server_url",
                if (cleaned.isEmpty() || cleaned.contains("YOUR_VPS_DOMAIN")) {
                    NetworkConstants.DEFAULT_ONLINE_SERVER_URL
                } else {
                    cleaned
                },
            ).apply()
        }

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) { prefs.edit().putBoolean("sound_enabled", value).apply() }

    var lastRoomCode: String
        get() = prefs.getString("last_room_code", "") ?: ""
        set(value) { prefs.edit().putString("last_room_code", value).apply() }

    var lastReconnectToken: String
        get() = prefs.getString("last_reconnect_token", "") ?: ""
        set(value) { prefs.edit().putString("last_reconnect_token", value).apply() }
}
