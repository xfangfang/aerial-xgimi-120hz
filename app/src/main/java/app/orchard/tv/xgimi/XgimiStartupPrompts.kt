package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import app.orchard.tv.R

/**
 * One-time startup prompts for the fork. Called from the resumed Home screen (never from the
 * locked-boot placeholder), so the viewer always sees them over a real Home.
 */
object XgimiStartupPrompts {

    private const val PREFS = "xgimi_fork"
    private const val KEY_HOME_ASKED = "default_home_asked"

    private var homeDialogShowing = false

    /** First unlock/launch: offer to make Aerial the projector's default Home. */
    fun onHomeShown(activity: Activity) {
        if (homeDialogShowing) return
        if (!activity.shouldOfferDefaultHome()) return

        homeDialogShowing = true
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.xgimi_first_home_title)
            .setMessage(R.string.xgimi_first_home_message)
            .setCancelable(false)
            .setPositiveButton(R.string.xgimi_set_default_home) { _, _ ->
                XgimiDefaultHome.request(activity)
            }
            .setNegativeButton(R.string.xgimi_home_later, null)
            .setOnDismissListener { homeDialogShowing = false }
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    /**
     * Mark the question as asked even when Aerial is already default, and never ask again after
     * an explicit "later" choice. Clearing Aerial's data resets the prompt.
     */
    private fun Activity.shouldOfferDefaultHome(): Boolean {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_HOME_ASKED, false)) return false
        prefs.edit().putBoolean(KEY_HOME_ASKED, true).apply()
        return !XgimiDefaultHome.isDefaultHome(this)
    }
}

