// Kontor for Windows – root of the standalone desktop build. Plugin versions are declared once here;
// the modules are core (shared, no UI) and buero (App 1). See settings.gradle.kts.
plugins {
    kotlin("jvm") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("org.jetbrains.compose") version "1.7.3" apply false
}

group = "de.chc.kontor"
