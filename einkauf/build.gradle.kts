// Einkauf & Lager (Claas 19.12.: name now; Lager is stage 2) – separate app of the Kontor family (M #35/#47, stage 1 = handover parts C + E; Lager not built).
// Its data lives in Kontor's database: every read and write goes through the Verbund contract (KontorEinkaufContract,
// Kontor side by Z). No own database, no INTERNET permission.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// App-Verbund permission name, as in :scanner/:zeiten.
val verbundPermission = when {
    project.hasProperty("verbundTag") -> "de.chc.kontor.permission.VERBUND_" + project.property("verbundTag")
    project.hasProperty("unterwegs") -> "de.chc.kontor.permission.VERBUND_TEST_" + project.name.uppercase()
    else -> "de.chc.kontor.permission.VERBUND"
}

android {
    // Names and icons of the „Neu“ set (fresh installs, decisions log 27.12.2026).
    if (project.hasProperty("unterwegs")) sourceSets.getByName("release").res.srcDir("src/unterwegs/res")

    namespace = "de.chc.einkauf"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.chc.einkauf" // final (Claas 20.12.)
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.1.1"
        manifestPlaceholders["verbundPermission"] = verbundPermission
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Test builds: separate id + this machine's debug key (Z signs handed-over builds with the test key).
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
        resValues = true
    }
    // Test helpers shared with Kontor (compose test rule, touch mode). Unit tests only, never in the app.
    sourceSets.getByName("test") {
        java.srcDir(rootProject.file("test-shared/java"))
        resources.srcDir(rootProject.file("test-shared/resources"))
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(project(":ui-kit"))
    implementation(project(":verbund"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    testImplementation(composeBom)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0") // Apache 2.0, test-only (protocol screenshots)
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

tasks.withType<Test>().configureEach {
    systemProperty("roborazzi.test.record", "true")
    systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
}
