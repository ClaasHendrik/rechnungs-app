package de.chc.rechnung

/**
 * 741 (Z7): which modules show their entry points in the main app.
 *
 * Modules still in development stay in the code and the database (schema, backup, migrations are unaffected),
 * but every way into them from the main app is hidden while the switch is off. Testers then see the main app only.
 * The default comes from BuildConfig, so a build can turn a module on without code changes; tests that cover
 * a module's UI switch it on for themselves (GuideHarness resets it before every test).
 */
object Modules {
    @Volatile var zeiten: Boolean = BuildConfig.MODULE_ZEITEN
}
