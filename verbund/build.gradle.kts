// Shared contract between the Kontor apps (main app, Scanner, Belege, …) – design: docs/planung/CHC-KON-App-Verbund-261218-v1.md.
// Constants, payload formats and small client helpers only; no UI, no database, no third-party dependency.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "de.chc.verbund"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // Change notifications as a Flow (already used by every app; Apache-2.0).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
}

tasks.withType<Test>().configureEach {
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
}

// The permission name is a placeholder each app fills in (see src/main/AndroidManifest.xml); a library value would be
// baked into the merged manifest, so only this library's own unit-test manifest gets one.
androidComponents {
    onVariants { v -> v.unitTest?.manifestPlaceholders?.put("verbundPermission", "de.chc.kontor.permission.VERBUND") }
}
