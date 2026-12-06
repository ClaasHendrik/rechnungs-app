import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

/** Own version counter for Windows builds (D-W5): bump on every build handed over. */
val kontorDesktopVersion = "0.1.0"

group = "de.chc.kontor"
version = kontorDesktopVersion

// ---------------------------------------------------------------------------------------------
// Shared code (D-W2): these Android-free files are compiled from app/src/main/java as they are.
// They are copied unchanged into build/generated/shared before compiling – never edited.
// If the Android side changes one so that it no longer compiles on the JVM, this build fails:
// that is the intended early warning. Room annotations they use are stubbed in src/stubs.
// ---------------------------------------------------------------------------------------------
val sharedFromApp = listOf(
    "de/chc/rechnung/data/Enums.kt",
    "de/chc/rechnung/data/Entities.kt",
    "de/chc/rechnung/data/Converters.kt",
    "de/chc/rechnung/data/DatevSettings.kt",
    "de/chc/rechnung/data/AttributeModels.kt",
    "de/chc/rechnung/data/UnitModels.kt",
    "de/chc/rechnung/data/PriceMatrixGroupModels.kt",
    "de/chc/rechnung/data/ReminderModels.kt",
    "de/chc/rechnung/data/ReceivedInvoiceModels.kt",
    "de/chc/rechnung/belege/BelegeModels.kt",
    "de/chc/rechnung/domain/Address.kt",
    "de/chc/rechnung/domain/Validation.kt",
    "de/chc/rechnung/domain/backup/BackupArchive.kt",
    "de/chc/rechnung/domain/Amounts.kt",
    "de/chc/rechnung/domain/TaxCalculator.kt",
    "de/chc/rechnung/domain/PaymentEvaluator.kt",
    "de/chc/rechnung/domain/InvoiceListView.kt",
    "de/chc/rechnung/domain/InvoiceNumbers.kt",
    "de/chc/rechnung/domain/AttributeFormatter.kt",
    "de/chc/rechnung/domain/PriceHints.kt",
    "de/chc/rechnung/domain/DatevExport.kt",
)
val appSrc = rootDir.resolve("../app/src/main/java")
val sharedDir = layout.buildDirectory.dir("generated/shared")

val syncShared by tasks.registering(Sync::class) {
    from(appSrc) { include(sharedFromApp) }
    into(sharedDir)
    doFirst {
        val missing = sharedFromApp.filterNot { appSrc.resolve(it).exists() }
        check(missing.isEmpty()) { "Shared file(s) missing in app/src/main/java: $missing – update sharedFromApp." }
    }
}

sourceSets {
    main {
        kotlin.srcDir(sharedDir)
        kotlin.srcDir("src/stubs/kotlin")
    }
}
tasks.named("compileKotlin") { dependsOn(syncShared) }

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.0.21")
    // Read-only access to the tablet database (SQLite) – Apache 2.0
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    // org.json: same API the shared model files use on Android
    implementation("org.json:json:20240303")
    // Showing, printing and stamping the tablet's PDFs – Apache 2.0
    implementation("org.apache.pdfbox:pdfbox:3.0.3")
    // Simple MAPI ("Per E-Mail senden") on Windows – Apache 2.0 / LGPL dual
    implementation("net.java.dev.jna:jna-platform:5.15.0")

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
            packageName = "Kontor"
            packageVersion = kontorDesktopVersion.let { if (it.startsWith("0.")) "1.0.0" else it }
            description = "Kontor für Windows – Büro"
            vendor = "Coors Software"
            modules("java.sql", "java.naming", "jdk.crypto.ec", "java.desktop", "jdk.unsupported")
            windows {
                perUserInstall = true
                menuGroup = "Kontor"
                upgradeUuid = "6f3d1c2e-8a4b-4c5d-9e7f-0a1b2c3d4e5f"
            }
        }
    }
}

/** Version shown in the app ("Über Kontor") – generated, so it cannot drift from the build. */
val genVersion by tasks.registering {
    val out = layout.buildDirectory.dir("generated/version")
    outputs.dir(out)
    inputs.property("v", kontorDesktopVersion)
    doLast {
        val f = out.get().asFile.resolve("de/chc/kontor/desktop/BuildInfo.kt")
        f.parentFile.mkdirs()
        f.writeText("package de.chc.kontor.desktop\n\nobject BuildInfo { const val VERSION = \"$kontorDesktopVersion\" }\n")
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
