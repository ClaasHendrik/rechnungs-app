// Kontor for Windows – a standalone Gradle build on purpose (D-W6):
// it needs no Android Gradle plugin or SDK, neither in a cloud container nor on the
// Windows CI runner, and it never touches the Android build's root files.
// Build from the repo root with:  ./gradlew -p desktop <task>
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}
rootProject.name = "kontor-desktop"

// Two separate Windows apps / offerings (Claas 06.12.2026, D-W8): a shared core plus one module per app.
//   core  – Stand reader, tablet code reuse, logic, documents (no UI)
//   buero – App 1 "Büro" (owner: look up, print, send, small edits)
//   ui    – shared Compose theme, components, form fields (no app state)
//   verwaltung – App 2 "Verwaltung" (master data, checks, devices, settings)
include(":core", ":ui", ":buero", ":verwaltung")
