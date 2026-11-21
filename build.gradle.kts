// Top-level build file. Individual module build files apply the plugins they need.
//
// Version notes (as of writing): Kotlin 2.0.21 uses the new standalone Compose
// Compiler Gradle plugin (org.jetbrains.kotlin.plugin.compose) instead of the
// old `composeOptions { kotlinCompilerExtensionVersion = ... }` mechanism.
// If Android Studio offers to upgrade AGP/Kotlin/KSP when you first open this
// project, it is safe to accept — these versions were current and mutually
// compatible at the time this project was generated, but newer patch
// releases appear constantly.
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.27" apply false
}
