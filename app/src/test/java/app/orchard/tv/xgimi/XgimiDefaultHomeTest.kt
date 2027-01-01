package app.orchard.tv.xgimi

import android.app.Activity
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XgimiDefaultHomeTest {

    @Test
    fun disableActionOpensTheSystemHomeChooser() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        assertTrue(XgimiDefaultHome.openHomeSettings(activity))
        assertEquals(
            Settings.ACTION_HOME_SETTINGS,
            shadowOf(activity).nextStartedActivity?.action,
        )
    }
}
