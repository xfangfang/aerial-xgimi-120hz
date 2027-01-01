package app.orchard.tv.xgimi

import android.content.Context
import android.content.pm.PackageManager
import app.orchard.tv.system.DiagLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps Aerial's high-refresh selection and BlackBox's virtual copies in step with the apps
 * installed on the projector.
 *
 * Updates are not done here: an app's virtual copy is refreshed on its next high-refresh launch.
 * This only cleans up an app that has disappeared from the host, including its virtual data.
 */
object XgimiRefreshSync {

    /** Remove virtual copies and selections whose source app is no longer installed. */
    suspend fun reconcile(context: Context) {
        val host = context.packageManager
        val enabled = withContext(Dispatchers.Main.immediate) {
            XgimiRefreshApps.enabledSnapshot(context)
        }
        for (packageName in enabled) {
            if (!host.isInstalled(packageName)) {
                // It is the selected high-refresh app, so a stale virtual-copy listing must not
                // leave it behind; remove the selection and the virtual copy directly.
                remove(context, packageName)
            }
        }
        val virtual = XgimiBlackBox.virtualPackageNames() ?: return
        DiagLog.i("sync: reconcile saw ${virtual.size} virtual apps")
        for (packageName in virtual) {
            if (!host.isInstalled(packageName)) remove(context, packageName)
        }
    }

    /** One source app was uninstalled; drop its selection and virtual copy, including its data. */
    suspend fun remove(context: Context, packageName: String) {
        if (packageName == context.packageName) return
        clearSelection(context, packageName)
        XgimiBlackBox.removeVirtualApp(packageName)
    }

    private suspend fun clearSelection(context: Context, packageName: String) {
        val cleared = withContext(Dispatchers.Main.immediate) {
            if (XgimiRefreshApps.isEnabled(context, packageName)) {
                XgimiRefreshApps.setEnabled(context, packageName, false)
                true
            } else {
                false
            }
        }
        if (cleared) DiagLog.i("sync: cleared high-refresh selection for $packageName")
    }

    private fun PackageManager.isInstalled(packageName: String): Boolean =
        runCatching { getApplicationInfo(packageName, 0) }.isSuccess
}
