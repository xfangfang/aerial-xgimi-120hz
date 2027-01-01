package app.orchard.tv.xgimi

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XgimiSupportTest {

    @Test
    fun explicit120RateQualifies() {
        assertTrue(XgimiSupport.supports120Rates(listOf(50f, 60f, 120f)))
    }

    @Test
    fun displayMeasuredAt120Point001Qualifies() {
        assertTrue(XgimiSupport.supports120Rates(listOf(60.000004f, 120.00001f)))
    }

    @Test
    fun sixtyAndOneHundredOnlyDoNotQualify() {
        assertFalse(XgimiSupport.supports120Rates(listOf(50f, 60f, 100f)))
        assertFalse(XgimiSupport.supports120Rates(emptyList()))
    }

    @Test
    fun onlyXgimiManufacturerOrBrandQualifies() {
        assertTrue(XgimiSupport.isXgimiBrand("XGIMI", "XGIMI"))
        assertTrue(XgimiSupport.isXgimiBrand("xgimi", "Other"))
        assertTrue(XgimiSupport.isXgimiBrand("Other", "XGIMI"))
        assertFalse(XgimiSupport.isXgimiBrand("Xiaomi", "Xiaomi"))
        assertFalse(XgimiSupport.isXgimiBrand("", ""))
    }
}

