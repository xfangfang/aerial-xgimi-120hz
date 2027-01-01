package app.orchard.tv.xgimi

import android.content.Context
import android.os.Build
import android.view.Display
import android.hardware.display.DisplayManager

/**
 * Device checks for the fork's 120 Hz launcher route.
 *
 * The XGIMI package-name policy is only known to work on XGIMI projectors, and the display must
 * actually advertise a 120 Hz mode. Both facts are checked, rather than assuming every install is
 * a supported target.
 */
object XgimiSupport {

    private val XGIMI_PACKAGES = listOf("com.xgimi.home", "com.android.newsettings")

    fun isXgimi(context: Context): Boolean {
        if (isXgimiBrand(Build.MANUFACTURER, Build.BRAND)) return true
        val pm = context.packageManager
        return XGIMI_PACKAGES.any { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    fun supports120Hz(context: Context): Boolean {
        val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            ?: return false
        val display = manager.getDisplay(Display.DEFAULT_DISPLAY) ?: return false
        val rates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                display.supportedModes.forEach { mode ->
                    add(mode.refreshRate)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        addAll(mode.alternativeRefreshRates.toList())
                    }
                }
            } else {
                add(display.refreshRate)
            }
        }
        return supports120Rates(rates)
    }

    /** The fork's feature is usable only when both the vendor and the panel qualify. */
    fun isSupportedDevice(context: Context): Boolean {
        return isXgimi(context) && supports120Hz(context)
    }

    internal fun isXgimiBrand(manufacturer: String, brand: String): Boolean {
        return manufacturer.trim().equals("XGIMI", ignoreCase = true) ||
            brand.trim().equals("XGIMI", ignoreCase = true)
    }

    internal fun supports120Rates(rates: List<Float>): Boolean {
        return rates.any { it >= MIN_120HZ_RATE }
    }

    private const val MIN_120HZ_RATE = 119.5f
}
