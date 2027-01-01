package com.xgimi.uirefreshratetest

/**
 * The projector-visible Home/launcher entry.
 *
 * XGIMI resolves ROLE_HOME and `cmd package set-home-activity .../.MainActivity` against a real
 * Activity in the installed package, not an activity-alias. The implementation stays in
 * app.orchard.tv.MainActivity so Aerial's own explicit intents and the upstream fork boundary are
 * unchanged; this thin subclass exists only to give the launcher that package-qualified name.
 */
class MainActivity : app.orchard.tv.MainActivity()

