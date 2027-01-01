package app.orchard.tv.xgimi

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XgimiSystemHfrTest {

    @Test
    fun readsThePackagesTheFirmwareRunsAt120Fps() {
        val json = """
            {"hfrList":[
              {"pkg":"com.xgimi.home","hfr":"120fps"},
              {"pkg":"com.example.video","hfr":"120fps"}
            ]}
        """.trimIndent()
        assertEquals(setOf("com.xgimi.home", "com.example.video"), XgimiSystemHfr.parse(json))
    }

    @Test
    fun ignoresAppsNotAt120HzAndBlankPackages() {
        val json = """
            {"hfrList":[
              {"pkg":"com.example.sixty","hfr":"60fps"},
              {"pkg":"com.example.ninety","hfr":"90fps"},
              {"pkg":"","hfr":"120fps"},
              {"pkg":"com.example.missing"}
            ]}
        """.trimIndent()
        assertEquals(emptySet<String>(), XgimiSystemHfr.parse(json))
    }

    @Test
    fun acceptsCommon120Spellings() {
        val json = """
            {"hfrList":[
              {"pkg":"com.example.hz","hfr":"120Hz"},
              {"pkg":"com.example.plain","hfr":"120"}
            ]}
        """.trimIndent()
        assertEquals(setOf("com.example.hz", "com.example.plain"), XgimiSystemHfr.parse(json))
    }

    @Test
    fun malformedConfigurationHasNoSystemApps() {
        assertEquals(emptySet<String>(), XgimiSystemHfr.parse("not json"))
        assertEquals(emptySet<String>(), XgimiSystemHfr.parse("{}"))
    }
}
