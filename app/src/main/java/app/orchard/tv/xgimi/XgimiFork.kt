package app.orchard.tv.xgimi

/**
 * Fork-wide switches. Keeping them together makes the intentional differences from upstream
 * obvious when rebasing, and leaves the upstream implementations intact for reference.
 */
object XgimiFork {

    /** XGIMI projectors can own ROLE_HOME, so Aerial's accessibility-based takeover is unwanted. */
    const val HOME_GUARD_DISABLED = true
}

