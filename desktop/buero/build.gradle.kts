import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

/**
 * App 1 "Büro" – own version counter (D-W5, D-W8): bump on every build handed over.
 * Builds are named CHC-KON-App-Windows-Buero-<yymmdd>-v<version>.zip. App 2 Verwaltung counts separately.
 */
val bueroVersion = "0.2.0"
version = bueroVersion

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")

    testImplementation(testFixtures(project(":core")))
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation(compose.desktop.uiTestJUnit4)
}

tasks.test {
    useJUnit()
    systemProperty("kontor.repoRoot", rootDir.resolve("..").canonicalPath)
    systemProperty("kontor.shotsDir", layout.buildDirectory.dir("shots").get().asFile.path)
    // Headless screenshot tests render through Skia offscreen; AWT must not need a display.
    systemProperty("java.awt.headless", "true")
}

compose.desktop {
    application {
        mainClass = "de.chc.kontor.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Kontor-Buero"
            packageVersion = bueroVersion.let { if (it.startsWith("0.")) "1.0.0" else it }
            description = "Kontor für Windows – Büro"
            vendor = "Coors Software"
            modules("java.sql", "java.naming", "jdk.crypto.ec", "java.desktop", "jdk.unsupported")
            windows {
                perUserInstall = true
                menuGroup = "Kontor"
                // Own upgrade id: App 2 Verwaltung gets a different one, so the two never replace each other.
                upgradeUuid = "6f3d1c2e-8a4b-4c5d-9e7f-0a1b2c3d4e5f"
            }
        }
    }
}

/** Version shown in the app ("Über Kontor") – generated, so it cannot drift from the build. */
val genVersion by tasks.registering {
    val out = layout.buildDirectory.dir("generated/version")
    outputs.dir(out)
    inputs.property("v", bueroVersion)
    doLast {
        val f = out.get().asFile.resolve("de/chc/kontor/desktop/BuildInfo.kt")
        f.parentFile.mkdirs()
        f.writeText("package de.chc.kontor.desktop\n\nobject BuildInfo { const val APP = \"Büro\"; const val VERSION = \"$bueroVersion\" }\n")
    }
}
sourceSets.main { kotlin.srcDir(layout.buildDirectory.dir("generated/version")) }
tasks.named("compileKotlin") { dependsOn(genVersion) }

/** Fonts and logos come from the repo itself (app fonts, website logos) – copied at build time, not duplicated. */
val syncBrandResources by tasks.registering(Sync::class) {
    from(rootDir.resolve("../app/src/main/res/font")) { include("dm_sans_*.ttf", "dm_mono_*.ttf", "atkinson_*.ttf"); into("fonts") }
    from(rootDir.resolve("../website/coors-software/src/assets/logos")) { include("kontor-*.svg", "module/*.svg"); into("logos") }
    into(layout.buildDirectory.dir("generated/brand"))
}
sourceSets.main { resources.srcDir(layout.buildDirectory.dir("generated/brand")) }
tasks.named("processResources") { dependsOn(syncBrandResources) }
