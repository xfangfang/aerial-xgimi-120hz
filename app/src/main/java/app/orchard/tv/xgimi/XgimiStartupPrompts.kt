package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import app.orchard.tv.R

/**
 * Startup prompts for the fork. Called from the resumed Home screen (never from the locked-boot
 * placeholder), so the viewer always sees them over a real Home.
 *
 * The unsupported-device notice appears once per process (a cold start). The default-home
 * question appears once per install, and only after the notice has been dismissed on a device
 * where the 120 Hz feature is unavailable.
 */
object XgimiStartupPrompts {

    private const val PREFS = "xgimi_fork"
    private const val KEY_HOME_ASKED = "default_home_asked"

    private var activeDialog: AlertDialog? = null
    private var unsupportedNoticeShown = false

    fun onHomeShown(activity: Activity) {
        if (activeDialog != null) return
        val xgimi = XgimiSupport.isXgimi(activity)
        val highRefresh = XgimiSupport.supports120Hz(activity)
        val unsupportedMessage = unsupportedMessage(xgimi, highRefresh)
        if (unsupportedMessage != null && !unsupportedNoticeShown) {
            unsupportedNoticeShown = true
            showUnsupportedNotice(activity, unsupportedMessage)
            return
        }
        offerDefaultHome(activity)
    }

    private fun showUnsupportedNotice(activity: Activity, message: Int) {
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.xgimi_unsupported_title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton(android.R.string.ok) { _, _ -> }
            .setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
                offerDefaultHome(activity)
            }
            .show()
        activeDialog = dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    /**
     * Mark the question as asked even when Aerial is already default, and never ask again after
     * an explicit "later" choice. Clearing Aerial's data resets the prompt.
     */
    private fun offerDefaultHome(activity: Activity) {
        if (activeDialog != null) return
        if (!activity.shouldOfferDefaultHome()) return
        var requestDefaultHome = false
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.xgimi_first_home_title)
            .setMessage(R.string.xgimi_first_home_message)
            .setCancelable(false)
            .setPositiveButton(R.string.xgimi_set_default_home) { _, _ ->
                requestDefaultHome = true
            }
            .setNegativeButton(R.string.xgimi_home_later, null)
            .setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
                // The role/manual-fallback dialog must not stack underneath this one.
                if (requestDefaultHome) XgimiDefaultHome.request(activity)
            }
            .show()
        activeDialog = dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    private fun Activity.shouldOfferDefaultHome(): Boolean {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_HOME_ASKED, false)) return false
        prefs.edit().putBoolean(KEY_HOME_ASKED, true).apply()
        return !XgimiDefaultHome.isDefaultHome(this)
    }
}

internal fun unsupportedMessage(xgimi: Boolean, highRefresh: Boolean): Int? = when {
    xgimi && highRefresh -> null
    !xgimi && !highRefresh -> R.string.xgimi_unsupported_both
    !xgimi -> R.string.xgimi_unsupported_not_xgimi
    else -> R.string.xgimi_unsupported_no_120hz
}
