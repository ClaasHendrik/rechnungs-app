import java.security.MessageDigest

// Scanner (OCR) – separate app of the Kontor family (Claas 18.12.2026, M #28). Design: docs/planung/scanner-spike.md,
// docs/planung/CHC-KON-App-Verbund-261218-v1.md. No INTERNET permission. Shares only the `:verbund` contract with Kontor.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// App-Verbund permission name (see verbund/src/main/AndroidManifest.xml): the real name for release-key builds; a
// test build signed with another key (`-Punterwegs`) gets its own name unless `-PverbundTag=<tag>` says otherwise.
val verbundPermission = when {
    project.hasProperty("verbundTag") -> "de.chc.kontor.permission.VERBUND_" + project.property("verbundTag")
    project.hasProperty("unterwegs") -> "de.chc.kontor.permission.VERBUND_TEST_" + project.name.uppercase()
    else -> "de.chc.kontor.permission.VERBUND"
}

android {
    // Names and icons of the „Neu“ set (fresh installs, decisions log 27.12.2026).
    if (project.hasProperty("unterwegs")) sourceSets.getByName("release").res.srcDir("src/unterwegs/res")

    namespace = "de.chc.scanner"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.chc.scanner" // final (Claas 20.12.)
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        manifestPlaceholders["verbundPermission"] = verbundPermission
        versionName = "0.1.1"
        // Phones only (Tesseract native libs); x86 emulators are not a target.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // v1 placeholder for Play Billing (M #28 point 7): test builds are unlocked.
        buildConfigField("boolean", "TEST_UNLOCKED", "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Test builds for Claas's phone: `-Punterwegs` = separate id + this machine's debug key (never the real id
            // with another key – same rule as Kontor's „unterwegs“ test app, 18.12.2026).
            if (project.hasProperty("unterwegs")) {
                applicationIdSuffix = ".unterwegs"
                versionNameSuffix = "-neu"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    androidResources { noCompress += listOf("traineddata", "ttf") }
    // Test helpers shared with Kontor (compose test rule, touch mode). Unit tests only, never in the app.
    sourceSets.getByName("test") {
        java.srcDir(rootProject.file("test-shared/java"))
        resources.srcDir(rootProject.file("test-shared/resources"))
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

// Vendored Tesseract4Android 4.9.0 (M #19: no JitPack at build time). The build refuses a changed file.
val tessAar = file("libs/tesseract4android-4.9.0.aar")
val verifyTessAar by tasks.registering {
    inputs.file(tessAar)
    doLast {
        val sha = MessageDigest.getInstance("SHA-256").digest(tessAar.readBytes()).joinToString("") { "%02x".format(it) }
        check(sha == "bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a") { "tesseract4android AAR checksum mismatch: $sha" }
    }
}
tasks.named("preBuild") { dependsOn(verifyTessAar) }

dependencies {
    implementation(project(":verbund"))
    // M #34 (Z OK 19.12.): shared theme, fonts and components instead of the Scanner's own theme.
    implementation(project(":ui-kit"))
    implementation(files("libs/tesseract4android-4.9.0.aar"))

    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val camerax = "1.4.2"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.26.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.withType<Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
    systemProperty("shots.dir", rootProject.file("build/scanner-shots").absolutePath)
    systemProperty("roborazzi.test.record", "true")
    maxHeapSize = "3g"
}
