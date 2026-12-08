import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    `java-test-fixtures`
}

// Shared core of all Kontor Windows apps (D-W8): Stand file, tablet data, logic, documents, export log.
// No UI code here – an app module (buero, later verwaltung) brings its own screens and its own version.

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
    // Tablet 722/723 parity (D-W13): PLZ directory (Context stubbed, data via initFrom) and the e-invoice check.
    "de/chc/rechnung/domain/PostalDirectory.kt",
    "de/chc/rechnung/domain/CatalogGroups.kt",
)
// Shared with one mechanical rewrite (D-W13): the tablet's BusinessSettings needs DataStore; the desktop reads the same
// keys into DesktopSettings (same property names), so only the import is swapped. Everything else stays verbatim.
val sharedRewritten = mapOf(
    "de/chc/rechnung/einvoice/EInvoicePlausibility.kt" to listOf(
        "import de.chc.rechnung.data.BusinessSettings" to "import de.chc.kontor.desktop.data.DesktopSettings as BusinessSettings"
    ),
)
val appSrc = rootDir.resolve("../app/src/main/java")
val sharedDir = layout.buildDirectory.dir("generated/shared")

val syncShared by tasks.registering(Sync::class) {
    from(appSrc) { include(sharedFromApp) }
    for ((file, rewrites) in sharedRewritten) from(appSrc) {
        include(file)
        filter { line -> rewrites.fold(line) { l, (a, b) -> if (l.trim() == a) b else l } }
    }
    into(sharedDir)
    inputs.property("rewrites", sharedRewritten.toString())
    doFirst {
        val missing = (sharedFromApp + sharedRewritten.keys).filterNot { appSrc.resolve(it).exists() }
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
// The tablet's PLZ directory data (assets/plz/*.tsv) as classpath resources plz/DE.tsv … (D-W13).
tasks.named<ProcessResources>("processResources") {
    from(rootDir.resolve("../app/src/main/assets/plz")) { into("plz") }
    // DM Sans (OFL, as in the app) for PDFs the PC draws itself, e.g. the e-invoice "Lesefassung".
    from(rootDir.resolve("../app/src/main/res/font")) { include("dm_sans_regular.ttf", "dm_sans_bold.ttf"); into("fonts") }
    from(rootDir.resolve("../app/src/main/assets/licenses")) { include("OFL-DM-Sans.txt"); into("fonts") }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    api("org.jetbrains.kotlin:kotlin-reflect:2.0.21")
    // Flow types in the shared tablet model files
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    // Read-only access to the tablet database (SQLite) – Apache 2.0
    api("org.xerial:sqlite-jdbc:3.47.1.0")
    // org.json: same API the shared model files use on Android
    api("org.json:json:20240303")
    // Showing, printing and stamping the tablet's PDFs – Apache 2.0
    api("org.apache.pdfbox:pdfbox:3.0.3")
    // Simple MAPI ("Per E-Mail senden") on Windows – Apache 2.0 / LGPL dual
    api("net.java.dev.jna:jna-platform:5.15.0")

    // TestStand (the TEST fixture) is shared with the app modules' tests.
    testFixturesApi(kotlin("test"))
    testFixturesApi("org.apache.pdfbox:pdfbox:3.0.3")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
    systemProperty("kontor.repoRoot", rootDir.resolve("..").canonicalPath)
    systemProperty("java.awt.headless", "true")
    systemProperty("kontor.shotsDir", layout.buildDirectory.dir("shots").get().asFile.path)
}
