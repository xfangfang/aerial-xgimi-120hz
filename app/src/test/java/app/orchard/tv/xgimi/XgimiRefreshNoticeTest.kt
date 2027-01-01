package app.orchard.tv.xgimi

import android.app.Activity
import android.app.AlertDialog
import android.os.Looper
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XgimiRefreshNoticeTest {

    @Test
    fun confirmingTheHighRefreshNoticeClosesTheMenu() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var closed = false

        XgimiRefreshNotice.show(activity) { closed = true }
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dialog)

        dialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(closed)
        dialog.dismiss()
    }
}
