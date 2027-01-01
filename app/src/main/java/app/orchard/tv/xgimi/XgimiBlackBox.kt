package app.orchard.tv.xgimi

import android.app.Application
import android.content.Context
import android.util.Log
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    private class XgimiClientConfiguration(
        private val base: Context,
    ) : ClientConfiguration() {
        override fun getHostPackageName(): String = base.packageName

        override fun isEnableDaemonService(): Boolean = false

        override fun isUseVpnNetwork(): Boolean = false

        override fun isDisableFlagSecure(): Boolean = false

        override fun requestInstallPackage(file: File?, userId: Int): Boolean = false
    }
}

