package dev.pixeldeck.client.data

import android.content.Context
import android.os.Build

class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("pixeldeck_auth_prefs", Context.MODE_PRIVATE)

    var authToken: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_TOKEN) else putString(KEY_TOKEN, value)
            }.apply()
        }

    var lastHost: String?
        get() = prefs.getString(KEY_LAST_HOST, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_HOST, value).apply()
        }

    var lastPort: Int
        get() = prefs.getInt(KEY_LAST_PORT, 8765)
        set(value) {
            prefs.edit().putInt(KEY_LAST_PORT, value).apply()
        }

    val deviceDisplayName: String
        get() {
            val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
            val model = Build.MODEL.orEmpty()
            return if (model.startsWith(manufacturer, ignoreCase = true)) {
                model
            } else {
                "$manufacturer $model".trim().ifEmpty { "Android Pixel" }
            }
        }

    companion object {
        private const val KEY_TOKEN = "persistent_auth_token"
        private const val KEY_LAST_HOST = "last_mac_host"
        private const val KEY_LAST_PORT = "last_mac_port"
    }
}
