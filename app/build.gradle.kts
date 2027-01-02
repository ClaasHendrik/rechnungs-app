import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Release signing: keystore.properties in the project root (never part of the source ZIP).
// Format: storeFile=/path/to/chc-release.p12, storePassword=…, keyAlias=chc-release, keyPassword=…
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply { if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) } }

// App-Verbund permission name (see verbund/src/main/AndroidManifest.xml): the real name for release-key builds; a
// test build signed with another key (`-Punterwegs`) gets its own name unless `-PverbundTag=<tag>` says otherwise.
val verbundPermission = when {
    project.hasProperty("verbundTag") -> "de.chc.kontor.permission.VERBUND_" + project.property("verbundTag")
    project.hasProperty("unterwegs") -> "de.chc.kontor.permission.VERBUND_TEST_" + project.name.uppercase()
    else -> "de.chc.kontor.permission.VERBUND"
}

// Trial (02.01.2027): `-Pbilling` adds Google's Play Billing Library. Off by default: a normal build contains nothing of it.
val withBilling = project.hasProperty("billing")

android {
    namespace = "de.chc.rechnung"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.chc.rechnung"
        minSdk = 26
        targetSdk = 36
        // versionCode: +1 for every build handed over (the old MAJOR*10000 formula was dropped), +1 per build
        // within a round (every build gets its own number - see CLAUDE.md).
        versionCode = 772
        manifestPlaceholders["verbundPermission"] = verbundPermission
        versionName = "0.9.56"
        // 741 (Z7): module "Zeiten & Projekte" hidden in the main app until it is released to testers.
        buildConfigField("boolean", "MODULE_ZEITEN", "false")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // One flavor only since 13.12.2026: the "loechner" flavor (preloaded customer list for the pilot user) was
    // removed - everyone, the pilot user included, gets the same "general" build. The flavor itself is kept so
    // task names (assembleGeneralRelease etc.) and APK names stay unchanged.
    flavorDimensions += "data"
    productFlavors {
        create("general") {
            dimension = "data"
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (keystorePropsFile.exists()) signingConfig = signingConfigs.getByName("release")
            // 751 (Claas 18.12., M #27): `-Punterwegs` builds a separate app (since 27.12. „Kontor Neu“, id
            // de.chc.rechnung.unterwegs) for fresh installs, signed with a throwaway key – it installs next to the normal app and
            // never touches its data. Normal builds (no property) are unchanged.
            if (project.hasProperty("unterwegs")) {
                applicationIdSuffix = ".unterwegs"
                versionNameSuffix = "-neu"
            }
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    // Names and icons of the „Neu“ set (fresh installs, decisions log 27.12.2026), only with -Punterwegs.
    if (project.hasProperty("unterwegs")) sourceSets.getByName("release").res.srcDir("src/unterwegs/res")

    // Takes the INTERNET permission of the library's log upload out again (see the file).
    if (withBilling) sourceSets.getByName("general").apply {
        manifest.srcFile("src/billing/AndroidManifest.xml")
        assets.srcDir("src/billing/assets")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "3g"
                it.systemProperty("roborazzi.test.record", "true")
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Room schema snapshots are also test assets, so migrations can be checked with MigrationTestHelper.
// (Robolectric reads the merged debug assets, hence the debug source set; release builds do not contain them.)
android.sourceSets.getByName("debug").assets.srcDir("$projectDir/schemas")

// Cross-app end-to-end tests (S, M #34): the Einkauf & Lager app's real client class is compiled into Kontor's unit
// tests, so it talks to Kontor's real provider over the ContentResolver. Test-only – nothing of it ships in Kontor.
val e2eClientsDir = layout.buildDirectory.dir("generated/e2eClients")
val syncE2eClients by tasks.registering(Sync::class) {
    into(e2eClientsDir)
    from(rootProject.file("einkauf/src/main/java")) { include("de/chc/einkauf/EinkaufSource.kt") }
    from(rootProject.file("termine/src/main/java")) { include("de/chc/termine/TermineSource.kt") }
}
android.sourceSets.getByName("test").java.srcDir(e2eClientsDir)
if (withBilling) android.sourceSets.getByName("test").java.srcDir("src/billingTest/java")
// Test helpers shared with the extra apps (compose test rule, touch mode). Unit tests only, never in an app.
android.sourceSets.getByName("test").java.srcDir(rootProject.file("test-shared/java"))
android.sourceSets.getByName("test").resources.srcDir(rootProject.file("test-shared/resources"))
tasks.matching { it.name.contains("UnitTest") && (it.name.startsWith("compile") || it.name.startsWith("ksp") || it.name.startsWith("kapt")) }
    .configureEach { dependsOn(syncE2eClients) }

// Room writes a JSON snapshot of every database version here. Keep the folder
// in the project: it documents each schema and lets migrations be tested.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // App-Verbund contract shared with the Scanner / Belege apps (S, 18.12.2026).
    implementation(project(":verbund"))
    // 761 (M #43): theme, styles, fonts and shared components (also used by Belege and Zeiten).
    implementation(project(":ui-kit"))
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Room (local SQLite persistence)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // DataStore for business/app settings
    implementation("androidx.datastore:datastore-preferences:1.1.7")

    // Daily automatic backup in the background
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    // Writing backups into a folder the user picked (Storage Access Framework)
    implementation("androidx.documentfile:documentfile:1.0.1")
    // ZUGFeRD / Factur-X (0.9.0): PDF/A-3 with embedded XML. Apache License 2.0.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // Trial, only with -Pbilling. Google's own licence; the one exception to the licence rule (Claas, 23.12.2026).
    if (withBilling) implementation("com.android.billingclient:billing:9.2.1")

    // Kotlin coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Unit + screenshot tests (Robolectric/Roborazzi). Run: ./gradlew testDebugUnitTest
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("androidx.room:room-testing:2.6.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.26.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}

// Robolectric downloads its Android runtime jars itself; use the Google mirror of Maven Central.
// Screenshots for the Kurzanleitung/Handbuch land in build/guide-shots (see GuideScreenshotsTest).
tasks.withType<Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
    systemProperty("shots.dir", rootProject.file("build/guide-shots").absolutePath)
    forkEvery = 1
    // 761 (M #43): the test classes ran one JVM at a time (52 min). Up to 3 in parallel on a 4-core machine, one core
    // left for Gradle; each fork has a 3 GB heap. Gradle also caps this at --max-workers, so run the suite with
    // --max-workers=4 to use it.
    maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3)
}

// E-invoice validator (Mustang, Apache 2.0, includes veraPDF) — deliberately NOT on the unit-test
// classpath: its print/graphics stack (FOP, Batik, Saxon) breaks Robolectric's font loading. ZugferdTest
// loads it in an isolated class loader from this configuration instead (system property below).
val eInvoiceValidator by configurations.creating
dependencies { eInvoiceValidator("org.mustangproject:validator:2.26.0") }
tasks.withType<Test>().configureEach {
    val cp = eInvoiceValidator
    inputs.files(cp)
    doFirst { systemProperty("einvoice.validator.classpath", cp.files.joinToString(System.getProperty("path.separator"))) }
}
