package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import app.orchard.tv.R

/**
 * Sets the projector's default Home from inside the app.
 *
 * A normal app cannot run `cmd package set-home-activity`; the supported equivalent on Android
 * 10+ is the system HOME role dialog. Some OEM builds (including XGIMI's custom settings) do not
 * provide that dialog or the Home settings page, so the fallback shows the exact ADB command the
 * user validated on this projector.
 */
object XgimiDefaultHome {

    private const val REQUEST_ROLE_HOME = 0x5847

    fun isDefaultHome(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName
        return resolved == context.packageName
    }

    fun request(activity: Activity): Boolean {
        if (isDefaultHome(activity)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = activity.getSystemService(RoleManager::class.java)
            // Calling createRequestRoleIntent when we already hold HOME can be a no-op on
            // XGIMI after clearing app data (the role stays but the preferred entry is reset).
            // That state needs the manual fallback instead of a dialog that cannot change it.
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roles.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                val roleRequest = runCatching {
                    roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
                }.getOrNull()
                if (roleRequest != null) {
                    val started = runCatching {
                        activity.startActivityForResult(roleRequest, REQUEST_ROLE_HOME)
                        true
                    }.getOrDefault(false)
                    if (started) return true
                }
            }
        }
        showManualFallback(activity)
        return false
    }

    private fun showManualFallback(activity: Activity) {
        val command = "adb shell cmd package set-home-activity --user 0 ${activity.packageName}/.MainActivity"
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS).takeIf { intent ->
            runCatching { intent.resolveActivity(activity.packageManager) != null }.getOrDefault(false)
        }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val builder = AlertDialog.Builder(activity)
            .setTitle(R.string.xgimi_default_home_manual_title)
            .setMessage(activity.getString(R.string.xgimi_default_home_manual_message, command))
            .setPositiveButton(android.R.string.ok, null)
        if (homeSettings != null) {
            builder.setNeutralButton(R.string.xgimi_open_home_settings) { _, _ ->
                runCatching { activity.startActivity(homeSettings) }
            }
        }
        builder.show()
    }
}
