package app.orchard.tv.xgimi

import org.junit.Assert.assertEquals
import org.junit.Test

class XgimiRefreshAppsTest {

    @Test
    fun enablingAddsOnlyTheSelectedPackage() {
        assertEquals(
            setOf("com.example.tv"),
            updatedEnabledPackages(emptySet(), "com.example.tv", true),
        )
    }

    @Test
    fun disablingRemovesOnlyTheSelectedPackage() {
        assertEquals(
            setOf("com.example.other"),
            updatedEnabledPackages(
                setOf("com.example.tv", "com.example.other"),
                "com.example.tv",
                false,
            ),
        )
    }

    @Test
    fun blankPackageIsIgnored() {
        assertEquals(setOf("com.example.tv"), updatedEnabledPackages(setOf("com.example.tv"), "", true))
    }
}

