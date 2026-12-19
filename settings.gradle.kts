pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RechnungsApp"
include(":app")
include(":verbund")
include(":scanner")
include(":belege")
include(":zeiten")
include(":ui-kit")
include(":einkauf")
include(":termine")
