import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

/** Shared desktop UI (theme, components, form fields, brand resources) for App 1 Büro and App 2 Verwaltung – no app state. */
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

dependencies {
    api(project(":core"))
    api(compose.desktop.common)
    api(compose.material3)
    api(compose.materialIconsExtended)
}

/** Fonts and logos come from the repo itself (app fonts, website logos) – copied at build time, not duplicated. */
val syncBrandResources by tasks.registering(Sync::class) {
    from(rootDir.resolve("../app/src/main/res/font")) { include("dm_sans_*.ttf", "dm_mono_*.ttf", "atkinson_*.ttf"); into("fonts") }
    from(rootDir.resolve("../website/coors-software/src/assets/logos")) { include("kontor-*.svg", "module/*.svg"); into("logos") }
    into(layout.buildDirectory.dir("generated/brand"))
}
sourceSets.main { resources.srcDir(layout.buildDirectory.dir("generated/brand")) }
tasks.named("processResources") { dependsOn(syncBrandResources) }
