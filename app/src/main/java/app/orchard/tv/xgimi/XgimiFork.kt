package app.orchard.tv.xgimi

/**
 * Fork-wide switches. Keeping them together makes the intentional differences from upstream
 * obvious when rebasing, and leaves the upstream implementations intact for reference.
 */
object XgimiFork {

    /** XGIMI projectors can own ROLE_HOME, so Aerial's accessibility-based takeover is unwanted. */
    const val HOME_GUARD_DISABLED = true

    /**
     * Upstream releases target app.orchard.tv and are signed with a different key. This fork is
     * com.xgimi.uirefreshratetest, so its owner must not be offered an update that cannot install.
     */
    const val UPSTREAM_UPDATES_DISABLED = true
}
