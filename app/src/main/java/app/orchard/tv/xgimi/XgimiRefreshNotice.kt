package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.ContextWrapper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.widget.TextView
import app.orchard.tv.R

/**
 * One short, explicit reminder whenever the viewer switches an app between Normal and
 * 120 Hz mode. The two routes have separate storage, and only the Normal route is backed by
 * Aerial's own settings/data; the BlackBox copy is removed along with Aerial.
 */
object XgimiRefreshNotice {

    private const val TITLE_SCALE = 1.2f
    private const val MESSAGE_TEXT_SIZE_SP = 20f
    private const val MESSAGE_LINE_SPACING = 1.5f

    private var activeDialog: AlertDialog? = null

    fun show(context: Context) {
        if (activeDialog?.isShowing == true) return
        val activity = context.findActivity() ?: return
        lateinit var dialog: AlertDialog
        dialog = AlertDialog.Builder(activity)
            .setTitle(title(activity))
            .setCancelable(true)
            .setPositiveButton(android.R.string.ok) { _, _ -> }
            .setOnDismissListener {
                if (activeDialog === dialog) activeDialog = null
            }
            .create()
        // The platform's dialog message is 16sp, which is hard to read from across the room.
        // Build the message with the dialog's own theme, larger type and 1.5 line spacing.
        dialog.setView(messageView(dialog.context))
        dialog.show()
        activeDialog = dialog
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.requestFocus()
    }

    private fun title(context: Context): CharSequence {
        val title = context.getString(R.string.xgimi_120hz_notice_title)
        return SpannableString(title).apply {
            setSpan(RelativeSizeSpan(TITLE_SCALE), 0, title.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun messageView(context: Context): TextView {
        val horizontal = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 24f, context.resources.displayMetrics,
        ).toInt()
        val top = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 8f, context.resources.displayMetrics,
        ).toInt()
        return TextView(context).apply {
            setText(R.string.xgimi_120hz_notice_message)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, MESSAGE_TEXT_SIZE_SP)
            setLineSpacing(0f, MESSAGE_LINE_SPACING)
            setPadding(horizontal, top, horizontal, 0)
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
