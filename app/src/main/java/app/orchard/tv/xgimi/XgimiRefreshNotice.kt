package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import app.orchard.tv.R

/**
 * One short, explicit reminder whenever the viewer switches an app between Normal and
 * 120 Hz mode. The two routes have separate storage, and only the Normal route is backed by
 * Aerial's own settings/data; the BlackBox copy is removed along with Aerial.
 */
object XgimiRefreshNotice {

    private var activeDialog: AlertDialog? = null

    fun show(context: Context) {
        if (activeDialog?.isShowing == true) return
        val activity = context.findActivity() ?: return
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.xgimi_120hz_notice_title)
            .setMessage(R.string.xgimi_120hz_notice_message)
            .setCancelable(true)
            .setPositiveButton(android.R.string.ok) { _, _ -> }
            .setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
            }
            .show()
        activeDialog = dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

