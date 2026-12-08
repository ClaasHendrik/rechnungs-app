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
 * App 2 "Verwaltung" (D-W16) – own version counter, separate from Büro: bump on every build handed over.
 * Builds are named CHC-KON-App-Linux-Verwaltung-<yymmdd>-v<version>.tar.gz/.deb/.pkg.tar.zst (Windows later).
 */
val appVersion = "0.1.0-pre1"
/** Numeric part only ("0.3.0-pre1" → "0.3.0"); MSI wants MAJOR+1 (D-W12). */
val numericVersion = appVersion.substringBefore('-')
val msiVersion = numericVersion.split('.').let { (ma, mi, pa) -> "${ma.toInt() + 1}.$mi.$pa" }
/** Debian: "~" sorts a pre-release before the release ("0.3.0~pre1" < "0.3.0"). */
val debVersion = appVersion.replace('-', '~')
version = appVersion

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":core"))
    implementation(project(":ui"))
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
        mainClass = "de.chc.kontor.verwaltung.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Kontor-Verwaltung"
            // MSI needs MAJOR > 0 (D-W12): the MSI version is always our version with MAJOR + 1
            // (0.2.4 -> 1.2.4, a later 1.0.0 -> 2.0.0), so every build is a higher MSI version and upgrades in place.
            packageVersion = msiVersion
            description = "Kontor Verwaltung – Kunden, Artikel und Einstellungen vom Tablet am Computer prüfen und pflegen"
            vendor = "Coors Software"
            modules("java.sql", "java.naming", "jdk.crypto.ec", "java.desktop", "jdk.unsupported")
            windows {
                perUserInstall = true
                menuGroup = "Kontor"
                // Own upgrade id (Büro has 6f3d1c2e-…): the two apps never replace each other.
                upgradeUuid = "2b7e4f90-3c1d-4a8e-b5f6-7d9e0c1a2b3c"
                msiPackageVersion = msiVersion
                menu = true
                shortcut = true
                iconFile.set(project.file("../buero/packaging/windows/kontor-buero.ico"))
            }
            // Linux (D-W9; Claas runs Manjaro KDE, also Ubuntu/Mint, Fedora lowest): .deb for Debian/Ubuntu/Mint,
            // the app folder as .tar.gz (task linuxTarGz) for every distro. .deb takes the real 0.x version.
            linux {
                debPackageVersion = debVersion
                menuGroup = "Office"
                appCategory = "Office"
                shortcut = true
                iconFile.set(project.file("packaging/linux/kontor-verwaltung.png"))
            }
        }
    }
}

/** Version shown in the app ("Über Kontor") – generated, so it cannot drift from the build. */
val genVersion by tasks.registering {
    val out = layout.buildDirectory.dir("generated/version")
    outputs.dir(out)
    inputs.property("v", appVersion)
    doLast {
        val f = out.get().asFile.resolve("de/chc/kontor/verwaltung/BuildInfo.kt")
        f.parentFile.mkdirs()
        f.writeText("package de.chc.kontor.verwaltung\n\nobject BuildInfo { const val APP = \"Verwaltung\"; const val VERSION = \"$appVersion\" }\n")
    }
}
sourceSets.main { kotlin.srcDir(layout.buildDirectory.dir("generated/version")) }
tasks.named("compileKotlin") { dependsOn(genVersion) }

// Fonts and logos: provided by :ui (shared with App 2).


/**
 * Linux .tar.gz (D-W9): the app folder (own Java runtime) plus a per-user install script (D-W10) and a German
 * read-me. Name: CHC-KON-App-Linux-Verwaltung-<yymmdd>-v<version>.tar.gz. Build on Linux: ./gradlew -p desktop :verwaltung:linuxTarGz
 */
val linuxTarGz by tasks.registering(Tar::class) {
    dependsOn("createDistributable")
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"))
    archiveFileName.set("CHC-KON-App-Linux-Verwaltung-$date-v$appVersion.tar.gz")
    destinationDirectory.set(layout.buildDirectory.dir("linux"))
    compression = Compression.GZIP
    into("Kontor-Verwaltung") {
        from(layout.buildDirectory.dir("compose/binaries/main/app/Kontor-Verwaltung"))
        from("packaging/linux") { include("kontor-installieren.sh", "LIESMICH.txt") }
    }
}
