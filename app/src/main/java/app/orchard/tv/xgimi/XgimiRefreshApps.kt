package app.orchard.tv.xgimi

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/**
 * Per-app opt-in for the XGIMI 120 Hz BlackBox launch route.
 *
 * Stored separately from Aerial's upstream settings so the fork does not change the format or
 * defaults of the owner's existing preferences. Every app starts disabled.
 */
object XgimiRefreshApps {

    private const val PREFS = "xgimi_120hz"
    private const val KEY_ENABLED = "enabled_packages"

    private lateinit var prefs: SharedPreferences
    private var started = false

    private var enabledPackages by mutableStateOf<Set<String>>(emptySet())

    @Synchronized
    fun init(context: Context) {
        if (started) return
        started = true
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabledPackages = prefs.getStringSet(KEY_ENABLED, emptySet())
            ?.toSet()
            .orEmpty()
    }

    fun isEnabled(context: Context, packageName: String): Boolean {
        if (!started) init(context)
        return packageName in enabledPackages
    }

    fun enabledSnapshot(context: Context): Set<String> {
        if (!started) init(context)
        return enabledPackages
    }

    fun setEnabled(context: Context, packageName: String, enabled: Boolean) {
        if (!started) init(context)
        val next = updatedEnabledPackages(enabledPackages, packageName, enabled)
        if (next == enabledPackages) return
        enabledPackages = next
        prefs.edit { putStringSet(KEY_ENABLED, next) }
    }
}

internal fun updatedEnabledPackages(
    current: Set<String>,
    packageName: String,
    enabled: Boolean,
): Set<String> {
    if (packageName.isBlank()) return current
    return if (enabled) current + packageName else current - packageName
}
