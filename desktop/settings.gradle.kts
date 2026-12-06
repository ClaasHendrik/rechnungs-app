// Kontor for Windows ("Büro", App 1) – a standalone Gradle build on purpose (D-W6):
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
