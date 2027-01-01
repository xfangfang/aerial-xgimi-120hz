package app.orchard.tv.xgimi

import android.app.Application
import android.content.Context
import android.content.pm.PackageInfo
import android.util.Log
import app.orchard.tv.system.DiagLog
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.niunaijun.blackbox.BlackBoxCore
import top.niunaijun.blackbox.app.configuration.ClientConfiguration
import top.niunaijun.blackbox.core.env.BEnvironment

/**
 * Minimal BlackBox host for launching selected apps in Aerial's single default virtual user.
 *
 * The fork deliberately leaves file-access permissions alone for now. In particular there is no
 * onStoragePermissionNeeded callback returning true: BlackBox logs the missing capability and
 * continues the launch instead of Aerial showing a permission prompt.
 */
object XgimiBlackBox {

    const val DEFAULT_USER_ID = 0
    private const val TAG = "AerialXgimiBlackBox"

    sealed interface State {
        data object Idle : State
        data object Initializing : State
        data object Ready : State
        data class Failed(val message: String) : State
    }

    sealed interface LaunchResult {
        data object Launched : LaunchResult
        data class NotReady(val reason: String?) : LaunchResult
        data class InstallFailed(val reason: String?) : LaunchResult
        data class UpdateFailed(val reason: String?) : LaunchResult
        data object LaunchFailed : LaunchResult
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    @Volatile
    private var attached = false

    @Volatile
    private var created = false

    @Volatile
    private var hostContext: Context? = null

    @Synchronized
    fun attach(application: Application, base: Context) {
        if (attached) return
        attached = true
        // getApplicationContext() can still be null this early in process start; the base context
        // is already a real host Context and lives for the process.
        hostContext = base.applicationContext ?: base
        try {
            val core = BlackBoxCore.get()
            core.closeCodeInit()
            core.onBeforeMainApplicationAttach(application, base)
            core.doAttachBaseContext(base, XgimiClientConfiguration(base))
            core.onAfterMainApplicationAttach(application, base)
            Log.i(TAG, "BlackBox host attached as ${base.packageName}")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to attach BlackBox host", t)
            _state.value = State.Failed(t.message ?: "BlackBox host attach failed")
        }
    }

    @Synchronized
    fun initialize() {
        if (created) return
        created = true
        _state.value = State.Initializing
        try {
            val core = BlackBoxCore.get()
            core.doCreate()
            core.addServiceAvailableCallback {
                if (_state.value !is State.Ready) {
                    Log.i(TAG, "BlackBox services are ready")
                    _state.value = State.Ready
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize BlackBox services", t)
            created = false
            _state.value = State.Failed(t.message ?: "BlackBox initialization failed")
        }
    }

    fun onBeforeMainActivityOnCreate(activity: android.app.Activity) {
        runCatching { BlackBoxCore.get().onBeforeMainActivityOnCreate(activity) }
            .onFailure { Log.w(TAG, "onBeforeMainActivityOnCreate failed", it) }
    }

    fun onAfterMainActivityOnCreate(activity: android.app.Activity) {
        runCatching { BlackBoxCore.get().onAfterMainActivityOnCreate(activity) }
            .onFailure { Log.w(TAG, "onAfterMainActivityOnCreate failed", it) }
    }

    /**
     * Launch [packageName] in the default virtual user.
     *
     * The source app is installed into virtual user 0 on first use. On later launches, its
     * versionCode is compared with the host app's versionCode; BlackBox is asked to install an
     * update only when they differ (which keeps user data). The comparison is the only extra work
     * on an up-to-date launch.
     *
     * Deliberately no file-access handling: the core may continue without all-files access.
     */
    suspend fun launchApp(
        packageName: String,
        onInstalling: () -> Unit = {},
        onUpdating: () -> Unit = {},
    ): LaunchResult {
        val ready = withTimeoutOrNull(READY_TIMEOUT_MS) {
            state.filter { it is State.Ready || it is State.Failed }.first()
        }
        if (ready !is State.Ready) {
            return LaunchResult.NotReady((ready as? State.Failed)?.message)
        }
        val context = hostContext ?: return LaunchResult.NotReady("host context unavailable")
        val core = BlackBoxCore.get()
        return try {
            val host = withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getPackageInfo(packageName, 0) }.getOrNull()
            }
            if (host == null) {
                DiagLog.i("sync: source app $packageName is not installed")
                return LaunchResult.LaunchFailed
            }
            val virtual = withContext(Dispatchers.IO) {
                virtualPackages(core).firstOrNull { it.packageName == packageName }
            }
            when (virtualRefreshAction(host.versionCode, virtual?.versionCode)) {
                VirtualRefreshAction.Install -> {
                    onInstalling()
                    val attempt = install(core, packageName)
                    val installed = attempt.success && installedVersion(core, packageName) != null
                    if (!installed) return LaunchResult.InstallFailed(attempt.error)
                }

                VirtualRefreshAction.Update -> {
                    onUpdating()
                    val attempt = install(core, packageName)
                    val updated = attempt.success &&
                        installedVersion(core, packageName) == host.versionCode
                    if (!updated) return LaunchResult.UpdateFailed(attempt.error)
                    DiagLog.i(
                        "sync: updated $packageName from version ${virtual?.versionCode} to ${host.versionCode}",
                    )
                }

                VirtualRefreshAction.None -> Unit
            }
            if (core.launchApk(packageName, DEFAULT_USER_ID)) {
                LaunchResult.Launched
            } else {
                LaunchResult.LaunchFailed
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to launch $packageName through BlackBox", t)
            LaunchResult.LaunchFailed
        }
    }

    /** Source versions of virtual apps currently installed in the default user. */
    private fun virtualPackages(core: BlackBoxCore): List<PackageInfo> {
        return core.getInstalledPackages(0, DEFAULT_USER_ID).orEmpty()
    }

    private suspend fun installedVersion(core: BlackBoxCore, packageName: String): Int? {
        return withContext(Dispatchers.IO) {
            virtualPackages(core).firstOrNull { it.packageName == packageName }?.versionCode
        }
    }

    private class InstallAttempt(val success: Boolean, val error: String?)

    private suspend fun install(core: BlackBoxCore, packageName: String): InstallAttempt {
        return withContext(Dispatchers.IO) {
            val result = runCatching { core.installPackageAsUser(packageName, DEFAULT_USER_ID) }
            InstallAttempt(
                success = result.isSuccess && result.getOrNull()?.success == true,
                error = result.exceptionOrNull()?.message ?: result.getOrNull()?.msg,
            )
        }
    }

    /** Virtual apps still present in the default user, or null while BlackBox is not ready. */
    suspend fun virtualPackageNames(): Set<String>? {
        if (!awaitReady()) return null
        val core = BlackBoxCore.get()
        return withContext(Dispatchers.IO) {
            virtualPackages(core).mapTo(LinkedHashSet()) { it.packageName }
        }
    }

    /** Remove a virtual copy, including its user data. */
    suspend fun removeVirtualApp(packageName: String): Boolean {
        if (!awaitReady()) return false
        val core = BlackBoxCore.get()
        val removed = withContext(Dispatchers.IO) {
            val present = virtualPackages(core).any { it.packageName == packageName }
            if (present) {
                runCatching { core.uninstallPackageAsUser(packageName, DEFAULT_USER_ID) }
            }
            // The current Bcore uninstall can leave data/user/0/<pkg> behind, which a later
            // install would silently reuse. Remove the virtual data explicitly.
            deleteVirtualData(packageName)
            virtualPackages(core).none { it.packageName == packageName }
        }
        DiagLog.i("sync: ${if (removed) "removed" else "could not remove"} virtual app $packageName")
        return removed
    }

    private fun deleteVirtualData(packageName: String) {
        if (packageName == hostContext?.packageName) return
        val dirs = listOfNotNull(
            runCatching { BEnvironment.getDataDir(packageName, DEFAULT_USER_ID) }.getOrNull(),
            runCatching { BEnvironment.getDeDataDir(packageName, DEFAULT_USER_ID) }.getOrNull(),
            runCatching { BEnvironment.getExternalDataDir(packageName, DEFAULT_USER_ID) }.getOrNull(),
            runCatching { BEnvironment.getExternalObbDir(packageName, DEFAULT_USER_ID) }.getOrNull(),
            runCatching { BEnvironment.getAppDir(packageName) }.getOrNull(),
        )
        for (dir in dirs) {
            if (!dir.exists()) continue
            val deleted = runCatching { dir.deleteRecursively() }.getOrDefault(false)
            if (!deleted) Log.w(TAG, "Could not delete virtual data ${dir.absolutePath}")
        }
    }

    private suspend fun awaitReady(): Boolean {
        val ready = withTimeoutOrNull(READY_TIMEOUT_MS) {
            state.filter { it is State.Ready || it is State.Failed }.first()
        }
        return ready is State.Ready
    }

    private class XgimiClientConfiguration(
        private val base: Context,
    ) : ClientConfiguration() {
        override fun getHostPackageName(): String = base.packageName

        override fun isEnableDaemonService(): Boolean = false

        // Aerial already reports the high-refresh launch in its own Toast. BlackBox's built-in
        // LauncherActivity is a full white splash with the app icon and label; skip it so the
        // virtual app starts directly instead of flashing that page on every launch.
        override fun isEnableLauncherActivity(): Boolean = false

        override fun isUseVpnNetwork(): Boolean = false

        override fun isDisableFlagSecure(): Boolean = false

        override fun requestInstallPackage(file: File?, userId: Int): Boolean = false
    }

    private const val READY_TIMEOUT_MS = 15_000L
}

internal enum class VirtualRefreshAction { Install, Update, None }

/** What the virtual copy needs when the host app is at [sourceVersion]. */
internal fun virtualRefreshAction(sourceVersion: Int, virtualVersion: Int?): VirtualRefreshAction = when {
    virtualVersion == null -> VirtualRefreshAction.Install
    virtualVersion != sourceVersion -> VirtualRefreshAction.Update
    else -> VirtualRefreshAction.None
}
