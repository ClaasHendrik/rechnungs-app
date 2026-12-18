// Belege & Ausgaben as its own app (M #32, design docs/planung/CHC-KON-App-Verbund-261218-v1.md).
//
// Step 1 ("smallest working app"): the Belege code and the shared UI kit are NOT moved out of :app. They are copied
// from app/src/main at build time (task syncKontorShared, list below), so M's files stay where they are and both apps
// always build from the same source. The few host parts Belege needs from Kontor are replaced by small files in
// src/main/java/de/chc/rechnung/ (same names: RechnungApp, BelegeHost, OpenInvoiceList, PaymentBooking).
// The R class keeps the namespace de.chc.rechnung, so the copied code compiles unchanged; the app id is de.chc.belege.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// App-Verbund permission name, same rule as app/build.gradle.kts (S, 67c0b92).
val verbundPermission = when {
    project.hasProperty("verbundTag") -> "de.chc.kontor.permission.VERBUND_" + project.property("verbundTag")
    project.hasProperty("unterwegs") -> "de.chc.kontor.permission.VERBUND_TEST_" + project.name.uppercase()
    else -> "de.chc.kontor.permission.VERBUND"
}

val kontorMain = rootProject.file("app/src/main")
val sharedDir = layout.buildDirectory.dir("generated/kontorShared")

/** The shared part of Kontor's sources. Keep this list short: every entry is code both apps ship. */
val syncKontorShared by tasks.registering(Sync::class) {
    into(sharedDir)
    from(kontorMain.resolve("java")) {
        into("java")
        include(
            "de/chc/rechnung/belege/**",
            "de/chc/rechnung/ui/components/**",
            "de/chc/rechnung/ui/theme/**",
            "de/chc/rechnung/ui/AppAccess.kt",
            "de/chc/rechnung/ui/input/Keyboard.kt",
            "de/chc/rechnung/data/Enums.kt",
            "de/chc/rechnung/data/ChangeStampsCore.kt",
            "de/chc/rechnung/data/GobdGuards.kt",
            "de/chc/rechnung/domain/Amounts.kt",
            "de/chc/rechnung/eingang/Eingang.kt",
            "de/chc/rechnung/einvoice/EInvoiceReader.kt",
            "de/chc/rechnung/print/VordruckBackgroundImport.kt",
        )
        // Replaced in this app (src/main/java/de/chc/rechnung/…) or not needed by Belege (Kontor-only cards).
        exclude(
            "de/chc/rechnung/belege/BelegeHost.kt",
            "de/chc/rechnung/ui/components/KleinunternehmerLimitCard.kt",
            "de/chc/rechnung/ui/components/AttributeValuesEditor.kt",
            "de/chc/rechnung/ui/components/PhoneContactPicker.kt",
            "de/chc/rechnung/ui/components/PostalCheck.kt",
            "de/chc/rechnung/ui/components/AppScaffold.kt",
        )
    }
    from(kontorMain.resolve("res/font")) { into("res/font") }
}

android {
    namespace = "de.chc.rechnung"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.chc.belege"
        minSdk = 26
        targetSdk = 36
        // Own numbering from 1 (M #32).
        versionCode = 3
        versionName = "0.1.2"
        manifestPlaceholders["verbundPermission"] = verbundPermission
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Same opt-in as Kontor (751): a separate test app next to the real one.
            if (project.hasProperty("unterwegs")) {
                applicationIdSuffix = ".unterwegs"
                versionNameSuffix = "-unterwegs"
            }
        }
    }
    sourceSets.getByName("main") {
        java.srcDir(sharedDir.map { it.dir("java") })
        res.srcDir(sharedDir.map { it.dir("res") })
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

tasks.named("preBuild") { dependsOn(syncKontorShared) }
tasks.matching { it.name.startsWith("ksp") }.configureEach { dependsOn(syncKontorShared) }

ksp { arg("room.generateKotlin", "false") }

dependencies {
    implementation(project(":verbund"))
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Reading PDFs (e-invoices attached as receipts, text suggestions). Apache License 2.0, same as in Kontor.
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.withType<Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
}
