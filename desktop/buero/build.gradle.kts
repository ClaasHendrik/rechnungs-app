import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

/**
 * App 1 "Büro" – own version counter (D-W5, D-W8): bump on every build handed over.
 * Builds are named CHC-KON-App-Windows-Buero-<yymmdd>-v<version>.zip and CHC-KON-App-Linux-Buero-<yymmdd>-v<version>.tar.gz/.deb
 * – one counter for both systems, the same code state has the same number (D-W9). App 2 Verwaltung counts separately.
 */
val bueroVersion = "0.3.0-pre2"
/** Numeric part only ("0.3.0-pre1" → "0.3.0"); MSI wants MAJOR+1 (D-W12). */
val numericVersion = bueroVersion.substringBefore('-')
val msiVersion = numericVersion.split('.').let { (ma, mi, pa) -> "${ma.toInt() + 1}.$mi.$pa" }
/** Debian: "~" sorts a pre-release before the release ("0.3.0~pre1" < "0.3.0"). */
val debVersion = bueroVersion.replace('-', '~')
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
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Kontor-Buero"
            // MSI needs MAJOR > 0 (D-W12): the MSI version is always our version with MAJOR + 1
            // (0.2.4 -> 1.2.4, a later 1.0.0 -> 2.0.0), so every build is a higher MSI version and upgrades in place.
            packageVersion = msiVersion
            description = "Kontor Büro – Rechnungen, Kunden und Belege vom Tablet am Computer"
            vendor = "Coors Software"
            modules("java.sql", "java.naming", "jdk.crypto.ec", "java.desktop", "jdk.unsupported")
            windows {
                perUserInstall = true
                menuGroup = "Kontor"
                // Own upgrade id: App 2 Verwaltung gets a different one, so the two never replace each other.
                upgradeUuid = "6f3d1c2e-8a4b-4c5d-9e7f-0a1b2c3d4e5f"
                msiPackageVersion = msiVersion
                menu = true
                shortcut = true
                iconFile.set(project.file("packaging/windows/kontor-buero.ico"))
            }
            // Linux (D-W9; Claas runs Manjaro KDE, also Ubuntu/Mint, Fedora lowest): .deb for Debian/Ubuntu/Mint,
            // the app folder as .tar.gz (task linuxTarGz) for every distro. .deb takes the real 0.x version.
            linux {
                debPackageVersion = debVersion
                menuGroup = "Office"
                appCategory = "Office"
                shortcut = true
                iconFile.set(project.file("packaging/linux/kontor-buero.png"))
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

/**
 * Linux .tar.gz (D-W9): the app folder (own Java runtime) plus a per-user install script (D-W10) and a German
 * read-me. Name: CHC-KON-App-Linux-Buero-<yymmdd>-v<version>.tar.gz. Build on Linux: ./gradlew -p desktop :buero:linuxTarGz
 */
val linuxTarGz by tasks.registering(Tar::class) {
    dependsOn("createDistributable")
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
    archiveFileName.set("CHC-KON-App-Linux-Buero-$date-v$bueroVersion.tar.gz")
    destinationDirectory.set(layout.buildDirectory.dir("linux"))
    compression = Compression.GZIP
    into("Kontor-Buero") {
        from(layout.buildDirectory.dir("compose/binaries/main/app/Kontor-Buero"))
        from("packaging/linux") { include("kontor-installieren.sh", "LIESMICH.txt") }
    }
}
