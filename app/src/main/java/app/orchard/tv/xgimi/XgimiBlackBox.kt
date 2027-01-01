package app.orchard.tv.xgimi

import android.app.Application
import android.content.Context
import android.util.Log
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
        data object LaunchFailed : LaunchResult
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    @Volatile
    private var attached = false

    @Volatile
    private var created = false

    @Synchronized
    fun attach(application: Application, base: Context) {
        if (attached) return
        attached = true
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
     * Launch [packageName] in the default virtual user. The first call adds the installed app to
     * BlackBox and verifies that it is really present before asking BlackBox to start it.
     *
     * Deliberately no file-access handling: the core may continue without all-files access.
     */
    suspend fun launchApp(
        packageName: String,
        onInstalling: () -> Unit = {},
    ): LaunchResult {
        val ready = withTimeoutOrNull(READY_TIMEOUT_MS) {
            state.filter { it is State.Ready || it is State.Failed }.first()
        }
        if (ready !is State.Ready) {
            return LaunchResult.NotReady((ready as? State.Failed)?.message)
        }
        val core = BlackBoxCore.get()
        return try {
            val alreadyInstalled = withContext(Dispatchers.IO) {
                isPresentInVirtualUser(core, packageName)
            }
            if (!alreadyInstalled) {
                onInstalling()
                val attempt = withContext(Dispatchers.IO) {
                    runCatching {
                        core.installPackageAsUser(packageName, DEFAULT_USER_ID)
                    }
                }
                val installed = withContext(Dispatchers.IO) {
                    isPresentInVirtualUser(core, packageName)
                }
                if (!installed) {
                    return LaunchResult.InstallFailed(
                        attempt.exceptionOrNull()?.message ?: attempt.getOrNull()?.msg,
                    )
                }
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

    /**
     * isInstalled() has a host-PackageManager fallback that can claim a source app is present
     * before the virtual package service is connected. The virtual user's actual list is the
     * authoritative answer for deciding whether a first install is still needed.
     */
    private fun isPresentInVirtualUser(core: BlackBoxCore, packageName: String): Boolean {
        return core.getInstalledApplications(0, DEFAULT_USER_ID)
            .orEmpty()
            .any { it.packageName == packageName }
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
