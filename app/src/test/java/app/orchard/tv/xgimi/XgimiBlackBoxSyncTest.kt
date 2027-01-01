package app.orchard.tv.xgimi

import org.junit.Assert.assertEquals
import org.junit.Test

class XgimiBlackBoxSyncTest {

    @Test
    fun missingVirtualCopyNeedsInstall() {
        assertEquals(VirtualRefreshAction.Install, virtualRefreshAction(7, null))
    }

    @Test
    fun olderVirtualCopyNeedsUpdate() {
        assertEquals(VirtualRefreshAction.Update, virtualRefreshAction(7, 6))
    }

    @Test
    fun matchingVirtualVersionLaunchesDirectly() {
        assertEquals(VirtualRefreshAction.None, virtualRefreshAction(7, 7))
    }
}
