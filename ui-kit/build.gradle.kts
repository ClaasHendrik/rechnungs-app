// 761 (M #43): the look shared by all Kontor apps – theme, styles, fonts and the common components. Before, Belege
// and Zeiten copied these files from app/src/main at build time (Sync); now every app depends on this library.
// Kotlin packages stay de.chc.rechnung.ui.theme / .ui.components, so no caller changes. App-specific settings come in
// through [de.chc.rechnung.ui.theme.UiChoiceSource], implemented by each app's Application class.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "de.chc.rechnung.uikit"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    api(project(":verbund")) // connection states for the shared Kontor notice (770)
    val composeBom = platform("androidx.compose:compose-bom:2024.09.02")
    api(composeBom)
    api("androidx.compose.ui:ui")
    api("androidx.compose.ui:ui-graphics")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")
    api("androidx.core:core-ktx:1.13.1")
    // Start screen like Kontor in every extra app (M #40); Apache 2.0, already in Kontor.
    api("androidx.core:core-splashscreen:1.0.1")
    api("androidx.activity:activity-compose:1.9.1")
    api("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
