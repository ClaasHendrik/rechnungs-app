// Zeiten & Projekte as its own app (M #30/#32, design docs/planung/CHC-KON-App-Verbund-261218-v1.md, contract agreed
// with Z #38: verbund/…/KontorZeitenContract.kt).
//
// Same pattern as :belege (Z): the Zeiten code and the shared UI kit stay in :app and are copied at build time
// (syncKontorShared), so both apps build from one source. Kontor's data (customers, offers, orders, invoices, hourly
// products) is NOT copied: small stand-in classes with the same names (src/main/java/de/chc/rechnung/data/) are filled
// over the Verbund. Only the module's own tables (projects, time_entries) live in this app's database (zeiten.db).
// The R class keeps the namespace de.chc.rechnung; the app id is de.chc.zeiten.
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
            "de/chc/rechnung/zeiten/**",
            "de/chc/rechnung/ui/AppAccess.kt",
            "de/chc/rechnung/data/Enums.kt",
            // 773: the settings file with its checked second copy.
            "de/chc/rechnung/data/CheckedPreferences.kt",
            "de/chc/rechnung/data/InBlocks.kt",
            "de/chc/rechnung/domain/Amounts.kt",
            "de/chc/rechnung/domain/Address.kt",
        )
        // ZeitenModels comes in below without the Kontor foreign keys; the migration is Kontor's own (schema 34).
        exclude(
            "de/chc/rechnung/zeiten/ZeitenModels.kt",
            "de/chc/rechnung/zeiten/ZeitenMigration.kt",
            // Kontor only: offers becoming orders and cancelled orders are handled where those records live.
            "de/chc/rechnung/zeiten/OfferProjectToOrder.kt",
        )
    }
    // The same entities as in Kontor (same tables and columns, so the hand-over copies rows 1:1), but the foreign keys
    // to Kontor's tables are dropped: those rows live in Kontor, not in zeiten.db. projects ← time_entries stays.
    from(kontorMain.resolve("java")) {
        into("java")
        include("de/chc/rechnung/zeiten/ZeitenModels.kt")
        filter { line -> if (Regex("""ForeignKey\(entity = (Customer|Offer|Order|Product|Invoice)::class""").containsMatchIn(line)) "" else line }
    }
}

android {
    // Names and icons of the „Neu“ set (fresh installs, decisions log 27.12.2026).
    if (project.hasProperty("unterwegs")) sourceSets.getByName("release").res.srcDir("src/unterwegs/res")

    namespace = "de.chc.rechnung"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.chc.zeiten"
        minSdk = 26
        targetSdk = 36
        // Own numbering from 1 (M #32).
        versionCode = 9
        versionName = "0.1.2"
        manifestPlaceholders["verbundPermission"] = verbundPermission
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Same opt-in as Kontor (751): a separate test app next to the real one.
            if (project.hasProperty("unterwegs")) {
                applicationIdSuffix = ".unterwegs"
                versionNameSuffix = "-neu"
            }
        }
    }
    sourceSets.getByName("main") {
        java.srcDir(sharedDir.map { it.dir("java") })
        res.srcDir(sharedDir.map { it.dir("res") })
    }
    // Test helpers shared with Kontor (compose test rule, touch mode). Unit tests only, never in the app.
    sourceSets.getByName("test") {
        java.srcDir(rootProject.file("test-shared/java"))
        resources.srcDir(rootProject.file("test-shared/resources"))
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
    // 761 (M #43): the shared look comes from :ui-kit instead of copies of app/src/main.
    implementation(project(":ui-kit"))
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
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0") // Apache 2.0, test-only (protocol screenshots)
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.test.record", "true")
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
}
