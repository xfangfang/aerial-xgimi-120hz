package app.orchard.tv.xgimi

import android.app.Application
import android.content.Context

/**
 * Host Application for the XGIMI 120 Hz fork.
 *
 * BlackBox needs its attach hooks before any Activity or ContentProvider is created, so this
 * class intentionally stays small: Aerial's own state lives in its singletons as before.
 */
class XgimiApplication : Application() {

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        if (base != null) {
            XgimiBlackBox.attach(this, base)
        }
    }

    override fun onCreate() {
        super.onCreate()
        // BlackBox starts its :black process with a foreground service. Aerial targets SDK 34,
        // where that start is refused during Application.onCreate (the app is not foreground
        // yet); MainActivity calls initialize() from onResume once Home owns the screen.
    }
}
