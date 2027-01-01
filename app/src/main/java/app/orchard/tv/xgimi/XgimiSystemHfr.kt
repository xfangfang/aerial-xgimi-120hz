package app.orchard.tv.xgimi

import app.orchard.tv.system.DiagLog
import org.json.JSONObject
import java.io.File

/**
 * Apps the projector firmware itself runs at 120 Hz, from its vendor configuration.
 *
 * These are read-only for Aerial: the menu shows them as on while a tap explains that the system
 * fixed the mode. Their launches must stay on the normal system path, because the firmware
 * applies 120 Hz to them itself and they must not be installed into BlackBox.
 */
object XgimiSystemHfr {

    private const val CONFIG = "/vendor/etc/xgimisys/sys_pkg_hfr.json"

    private val packages: Set<String> by lazy {
        val loaded = runCatching { parse(File(CONFIG).readText()) }
        loaded.exceptionOrNull()?.let {
            DiagLog.i("system hfr: cannot read $CONFIG (${it.javaClass.simpleName})")
        }
        loaded.getOrDefault(emptySet()).also { DiagLog.i("system hfr: ${it.size} apps") }
    }

    fun isSystemDefault(packageName: String): Boolean = packageName in packages

    internal fun parse(json: String): Set<String> {
        val list = runCatching { JSONObject(json).optJSONArray("hfrList") }.getOrNull()
            ?: return emptySet()
        val apps = LinkedHashSet<String>()
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val pkg = item.optString("pkg").trim()
            if (pkg.isEmpty()) continue
            val rate = item.optString("hfr").trim()
                .lowercase()
                .removeSuffix("fps")
                .removeSuffix("hz")
                .trim()
                .toFloatOrNull()
            // Current firmware spells it "120fps"; accept "120" and "120Hz" too, but not 60/90.
            if (rate != null && rate >= 120f) apps += pkg
        }
        return apps
    }
}
