package app.orchard.tv.xgimi

import app.orchard.tv.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XgimiStartupPromptsTest {

    @Test
    fun supportedDeviceShowsNoUnsupportedNotice() {
        assertNull(unsupportedMessage(xgimi = true, highRefresh = true))
    }

    @Test
    fun nonXgimiDeviceExplainsBrandLimit() {
        assertEquals(
            R.string.xgimi_unsupported_not_xgimi,
            unsupportedMessage(xgimi = false, highRefresh = true),
        )
    }

    @Test
    fun deviceWithout120HzExplainsDisplayLimit() {
        assertEquals(
            R.string.xgimi_unsupported_no_120hz,
            unsupportedMessage(xgimi = true, highRefresh = false),
        )
    }

    @Test
    fun deviceFailingBothChecksMentionsBoth() {
        assertEquals(
            R.string.xgimi_unsupported_both,
            unsupportedMessage(xgimi = false, highRefresh = false),
        )
    }
}
