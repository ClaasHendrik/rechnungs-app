# Dependency and licence list (B-4)

Date: 23.12.2026. Status: for M's review, no decisions taken here.
Basis: resolved Gradle runtime classpaths at commit 2a86a0b (origin/claude/eager-ride-0wcwep).
Method: `:app`, `:belege`, `:scanner`, `:zeiten`, `:einkauf`, `:termine`, `:ui-kit`, `:verbund` (release
classpaths), `:app` debug unit-test classpath, and the build-script classpath (`buildEnvironment`). Licences from the
POM files in the Gradle cache, newest stable versions from Maven metadata on the mirror. Items that a build tool cannot
show (vendored AAR, bundled fonts and data files) are listed by hand.

## Executive summary

- **Release libraries: 142 rows.** All Apache-2.0, MIT-type (Bouncy Castle) or BSD, except two artifacts with no licence
  in their POM (see below). No GPL, LGPL, MPL, EPL or CDDL in any release build.
- **Not in the in-app list (must be added or decided):**
  1. The scanner's vendored OCR stack: Tesseract4Android 4.9.0 (Apache-2.0), Tesseract 5 (Apache-2.0), Leptonica (BSD-2),
     libjpeg (IJG licence: **not on our allowed list, M to decide**), libpng (libpng licence, zlib-like, allowed).
  2. OCR language data `tessdata_fast` deu and eng (Apache-2.0 per our decision log; no NOTICE in the scanner assets).
  3. Two bundled files with no documented origin (proof status in section 7): `scanner/src/main/assets/tessdata/pdf.ttf`
     and `app/src/main/assets/icc/sRGB.icc`.
  4. Two fonts in `ui-kit` not named in the list: DM Mono (OFL 1.1) and Yellowtail (Apache-2.0 per the font itself, not OFL).
- **Names only at group level:** 41 release artifacts (mostly AndroidX libraries, e.g. CameraX, exifinterface,
  emoji2, appcompat, fragment) are covered only by the generic Apache sentence in the in-app list, not by name. 1
  artifacts have no named entry at all.
- **No licence in the POM** (Apache-2.0 projects, to verify on source): com.google.auto.value:auto-value-annotations, com.google.guava:listenablefuture.
- **Old pins in the Scanner:** appcompat 1.1.0 (newest 1.8.0), fragment 1.1.0 (newest 1.9.2), vectordrawable 1.1.0 and
  others come in transitively. Upgrade is M's decision; nothing changed here.
- **No network:** no INTERNET permission in any manifest, no Google Play services, no Firebase. Fonts, OCR data and
  PDF font are inside the APK.
- **Not shipped:** 83 test-only and 153 build-only artifacts. Some are non-permissive
  (e.g. juniversalchardet MPL 1.1, JNA LGPL 2.1, junit EPL 1.0, javax.annotation CDDL). They are never in a release APK,
  so the rule "test-only tools are fine if never distributed" applies. Listed in section 5.

## 1. Release libraries (Kontor, Belege, Scanner, Zeiten, Einkauf, Termine, ui-kit, verbund)

Columns: "In in-app list" = named in `LegalScreens.kt` (LIBRARIES list or licence text). "only generic Apache text" =
covered by the sentence "alle unter der Apache License, Version 2.0" but not named. "Released" = Last-Modified of the
newest stable version's POM on the Maven mirror; approximate, can reflect a later re-upload.

| Library | Version in use | Licence | In in-app list | Used in | Newest stable | Released (newest) |
|---|---|---|---|---|---|---|
| androidx.activity:activity | 1.9.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-18 |
| androidx.activity:activity-compose | 1.9.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-18 |
| androidx.activity:activity-ktx | 1.9.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-18 |
| androidx.annotation:annotation | 1.8.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.11.0 | 2026-09-23 |
| androidx.annotation:annotation-experimental | 1.4.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.6.0 | 2026-04-08 |
| androidx.annotation:annotation-jvm | 1.8.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.11.0 | 2026-09-23 |
| androidx.appcompat:appcompat | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.8.0 | 2026-08-12 |
| androidx.appcompat:appcompat-resources | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.8.0 | 2026-08-12 |
| androidx.arch.core:core-common | 2.2.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.2.0 | 2023-02-22 |
| androidx.arch.core:core-runtime | 2.2.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.2.0 | 2023-02-22 |
| androidx.autofill:autofill | 1.0.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.3.0 | 2025-06-04 |
| androidx.camera:camera-camera2 | 1.4.2 | Apache-2.0 | only generic Apache text | Scanner | 1.7.0 | 2026-11-18 |
| androidx.camera:camera-core | 1.4.2 | Apache-2.0 + BSD | only generic Apache text | Scanner | 1.7.0 | 2026-11-18 |
| androidx.camera:camera-lifecycle | 1.4.2 | Apache-2.0 | only generic Apache text | Scanner | 1.7.0 | 2026-11-18 |
| androidx.camera:camera-video | 1.4.2 | Apache-2.0 | only generic Apache text | Scanner | 1.7.0 | 2026-11-18 |
| androidx.camera:camera-view | 1.4.2 | Apache-2.0 | only generic Apache text | Scanner | 1.7.0 | 2026-11-18 |
| androidx.collection:collection | 1.4.4 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.0 | 2026-10-07 |
| androidx.collection:collection-jvm | 1.4.4 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.0 | 2026-10-07 |
| androidx.collection:collection-ktx | 1.4.4 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.0 | 2026-10-07 |
| androidx.compose:compose-bom | 2024.09.02 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2026.12.00 | 2026-12-02 |
| androidx.compose.animation:animation | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.animation:animation-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.animation:animation-core | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.animation:animation-core-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.foundation:foundation | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.foundation:foundation-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.foundation:foundation-layout | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.foundation:foundation-layout-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.material:material-icons-core | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.8 | 2025-02-12 |
| androidx.compose.material:material-icons-core-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.8 | 2025-02-12 |
| androidx.compose.material:material-icons-extended | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.8 | 2025-02-12 |
| androidx.compose.material:material-icons-extended-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.8 | 2025-02-12 |
| androidx.compose.material:material-ripple | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.material:material-ripple-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.material3:material3 | 1.3.0 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.5.0 | 2026-11-19 |
| androidx.compose.material3:material3-android | 1.3.0 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.5.0 | 2026-11-19 |
| androidx.compose.runtime:runtime | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.runtime:runtime-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.runtime:runtime-saveable | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.runtime:runtime-saveable-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-geometry | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-geometry-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-graphics | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-graphics-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-text | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-text-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-tooling-preview | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Kontor | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-tooling-preview-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Kontor | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-unit | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-unit-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-util | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.compose.ui:ui-util-android | 1.7.2 | Apache-2.0 | yes (Jetpack Compose) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.13.1 | 2026-12-02 |
| androidx.concurrent:concurrent-futures | 1.1.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.3.0 | 2025-07-16 |
| androidx.concurrent:concurrent-futures-ktx | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.3.0 | 2025-07-16 |
| androidx.core:core | 1.13.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.20.0 | 2026-12-16 |
| androidx.core:core-ktx | 1.13.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.20.0 | 2026-12-16 |
| androidx.core:core-splashscreen | 1.0.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.2.0 | 2025-11-05 |
| androidx.cursoradapter:cursoradapter | 1.0.0 | Apache-2.0 | only generic Apache text | Scanner | 1.0.0 | 2019-09-21 |
| androidx.customview:customview | 1.0.0 | Apache-2.0 | only generic Apache text | Scanner | 1.2.0 | 2025-04-23 |
| androidx.customview:customview-poolingcontainer | 1.0.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.1.0 | 2025-04-23 |
| androidx.datastore:datastore | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-android | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-core | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-core-android | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-core-okio | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-core-okio-jvm | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-preferences | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-preferences-android | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-preferences-core | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.datastore:datastore-preferences-core-jvm | 1.1.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 1.3.0 | 2026-10-21 |
| androidx.documentfile:documentfile | 1.0.1 | Apache-2.0 | yes (AndroidX, named) | Kontor | 1.1.0 | 2025-05-07 |
| androidx.drawerlayout:drawerlayout | 1.0.0 | Apache-2.0 | only generic Apache text | Scanner | 1.2.0 | 2023-03-22 |
| androidx.emoji2:emoji2 | 1.3.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.7.0 | 2026-09-23 |
| androidx.exifinterface:exifinterface | 1.3.7 | Apache-2.0 | only generic Apache text | Belege, Scanner | 1.4.2 | 2025-12-03 |
| androidx.fragment:fragment | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.9.2 | 2026-12-16 |
| androidx.graphics:graphics-path | 1.0.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.1.0 | 2026-05-06 |
| androidx.interpolator:interpolator | 1.0.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.0.0 | 2019-09-21 |
| androidx.lifecycle:lifecycle-common | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-common-java8 | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-common-jvm | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-livedata | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Kontor, Scanner | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-livedata-core | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-livedata-core-ktx | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Kontor, Scanner | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-process | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime-android | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime-compose | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime-compose-android | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime-ktx | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-runtime-ktx-android | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-service | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel-android | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel-compose | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel-compose-android | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel-ktx | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.lifecycle:lifecycle-viewmodel-savedstate | 2.8.4 | Apache-2.0 | yes (AndroidX, named) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.11.1 | 2026-11-19 |
| androidx.loader:loader | 1.0.0 | Apache-2.0 | only generic Apache text | Scanner | 1.2.0 | 2026-07-29 |
| androidx.navigation:navigation-common | 2.7.7 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.10.2 | 2026-09-23 |
| androidx.navigation:navigation-common-ktx | 2.7.7 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.10.2 | 2026-09-23 |
| androidx.navigation:navigation-compose | 2.7.7 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.10.2 | 2026-09-23 |
| androidx.navigation:navigation-runtime | 2.7.7 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.10.2 | 2026-09-23 |
| androidx.navigation:navigation-runtime-ktx | 2.7.7 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.10.2 | 2026-09-23 |
| androidx.profileinstaller:profileinstaller | 1.3.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.4.1 | 2024-10-02 |
| androidx.room:room-common | 2.6.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 2.8.5 | 2026-09-09 |
| androidx.room:room-ktx | 2.6.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 2.8.5 | 2026-09-09 |
| androidx.room:room-runtime | 2.6.1 | Apache-2.0 | yes (AndroidX, named) | Belege, Kontor, Zeiten | 2.8.5 | 2026-09-09 |
| androidx.savedstate:savedstate | 1.2.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.5.0 | 2026-05-19 |
| androidx.savedstate:savedstate-ktx | 1.2.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.5.0 | 2026-05-19 |
| androidx.sqlite:sqlite | 2.4.0 | Apache-2.0 | only generic Apache text | Belege, Kontor, Zeiten | 2.7.1 | 2026-09-09 |
| androidx.sqlite:sqlite-framework | 2.4.0 | Apache-2.0 | only generic Apache text | Belege, Kontor, Zeiten | 2.7.1 | 2026-09-09 |
| androidx.startup:startup-runtime | 1.1.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.2.0 | 2024-09-18 |
| androidx.tracing:tracing | 1.0.0 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Termine, Zeiten, ui-kit | 2.0.5 | 2026-10-21 |
| androidx.tracing:tracing | 1.2.0 | Apache-2.0 | only generic Apache text | Scanner | 2.0.5 | 2026-10-21 |
| androidx.tracing:tracing-ktx | 1.2.0 | Apache-2.0 | only generic Apache text | Scanner | 2.0.5 | 2026-10-21 |
| androidx.vectordrawable:vectordrawable | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.2.0 | 2024-05-01 |
| androidx.vectordrawable:vectordrawable-animated | 1.1.0 | Apache-2.0 | only generic Apache text | Scanner | 1.2.0 | 2024-05-01 |
| androidx.versionedparcelable:versionedparcelable | 1.1.1 | Apache-2.0 | only generic Apache text | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.2.1 | 2025-01-29 |
| androidx.viewpager:viewpager | 1.0.0 | Apache-2.0 | only generic Apache text | Scanner | 1.1.0 | 2024-12-11 |
| androidx.work:work-runtime | 2.9.1 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.12.0 | 2026-09-23 |
| androidx.work:work-runtime-ktx | 2.9.1 | Apache-2.0 | yes (AndroidX, named) | Kontor | 2.12.0 | 2026-09-23 |
| com.google.auto.value:auto-value-annotations | 1.6.3 | no licence in POM | NO | Scanner | 1.11.1 | 2025-11-11 |
| com.google.guava:listenablefuture | 1.0 | no licence in POM | yes (Guava ListenableFuture) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 1.0 | 2018-09-11 |
| com.squareup.okio:okio | 3.4.0 | Apache-2.0 | yes (Okio) | Belege, Kontor, Zeiten | 3.19.0 | 2026-12-23 |
| com.squareup.okio:okio-jvm | 3.4.0 | Apache-2.0 | yes (Okio) | Belege, Kontor, Zeiten | 3.19.0 | 2026-12-23 |
| com.tom-roush:pdfbox-android | 2.0.27.0 | Apache-2.0 | yes (PdfBox-Android) | Belege, Kontor | 2.0.27.0 | 2023-01-02 |
| org.bouncycastle:bcpkix-jdk15to18 | 1.72 | MIT-type (Bouncy Castle) | yes (MIT section) | Belege, Kontor | 1.87 | 2026-11-12 |
| org.bouncycastle:bcprov-jdk15to18 | 1.72 | MIT-type (Bouncy Castle) | yes (MIT section) | Belege, Kontor | 1.87 | 2026-11-12 |
| org.bouncycastle:bcutil-jdk15to18 | 1.72 | MIT-type (Bouncy Castle) | yes (MIT section) | Belege, Kontor | 1.87 | 2026-11-12 |
| org.jetbrains:annotations | 23.0.0 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 26.1.0 | 2026-02-18 |
| org.jetbrains.kotlin:kotlin-android-extensions-runtime | 1.9.22 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Kontor, Zeiten | 2.2.10 | 2025-08-13 |
| org.jetbrains.kotlin:kotlin-parcelize-runtime | 1.9.22 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Kontor, Zeiten | 2.5.0 | 2026-12-02 |
| org.jetbrains.kotlin:kotlin-stdlib | 2.0.21 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 2.5.0 | 2026-12-02 |
| org.jetbrains.kotlin:kotlin-stdlib-common | 2.0.21 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit | 2.5.0 | 2026-12-02 |
| org.jetbrains.kotlin:kotlin-stdlib-jdk7 | 1.8.22 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Kontor, Zeiten | 2.5.0 | 2026-12-02 |
| org.jetbrains.kotlin:kotlin-stdlib-jdk8 | 1.8.22 | Apache-2.0 | yes (Kotlin stdlib) | Belege, Kontor, Zeiten | 2.5.0 | 2026-12-02 |
| org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.8.1 | Apache-2.0 | yes (kotlinx.coroutines) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 1.11.0 | 2026-05-07 |
| org.jetbrains.kotlinx:kotlinx-coroutines-bom | 1.8.1 | Apache-2.0 | yes (kotlinx.coroutines) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 1.11.0 | 2026-05-07 |
| org.jetbrains.kotlinx:kotlinx-coroutines-core | 1.8.1 | Apache-2.0 | yes (kotlinx.coroutines) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 1.11.0 | 2026-05-07 |
| org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm | 1.8.1 | Apache-2.0 | yes (kotlinx.coroutines) | Belege, Einkauf, Kontor, Scanner, Termine, Zeiten, ui-kit, verbund | 1.11.0 | 2026-05-07 |

## 2. Vendored and hand-listed items (not visible to Gradle)

| Item | Version | Licence | In in-app list | Used in | Note |
|---|---|---|---|---|---|
| Tesseract4Android (wrapper, `scanner/libs/tesseract4android-4.9.0.aar`) | 4.9.0 | Apache-2.0 | NO | Scanner | AAR checksum checked at build |
| Tesseract OCR (native, inside the AAR) | 5.x | Apache-2.0 | NO | Scanner | |
| Leptonica (native) | per AAR | BSD-2-Clause | NO | Scanner | |
| libjpeg (native) | IJG, binary copyright 2024 | IJG licence | NO | Scanner | **Not on our allowed list. Claas to decide.** Acknowledgement needed, see section 7 |
| libpng (native) | per AAR | libpng licence (zlib-like) | NO | Scanner | Allowed |
| tessdata_fast deu, eng | per decision log | Apache-2.0 (repo LICENSE, section 7) | NO | Scanner (assets/tessdata) | Add an entry |
| pdf.ttf (`scanner/src/main/assets/tessdata/`) | unknown | unknown | NO | Scanner | Origin not provable, see section 7 |
| sRGB.icc (`app/src/main/assets/icc/`) | sRGB2014 | per Mustang (Apache-2.0), profile terms unchecked | NO | Kontor | Byte-identical to the copy in mustangproject 2.26.0, see section 7 |
| PLZ data DE, AT, CH (`*.tsv`) | per data source | ODbL 1.0 / CC BY 4.0 | yes (separate section) | Kontor (assets/plz) | Own file, own licence, kept out of code |

## 3. Fonts (ui-kit, 40 files, 22 families)

All OFL 1.1. In the in-app list (20 families, OFL texts in `app/src/main/assets/licenses`): Atkinson Hyperlegible,
Cinzel, Comic Neue, Cormorant, DM Sans, Exo 2, Fredoka, Jost, Monoton, Nunito, Passion One, Rajdhani, Roboto Condensed,
Roboto Mono, Saira, Saira Stencil One, Share Tech Mono, Teko, Titan One, Titillium Web.

**Missing from the list:** DM Mono (`dm_mono_*`, OFL 1.1) and Yellowtail (`yellowtail_regular`, Apache-2.0 per its own
name table, not OFL). See section 7 for the proven copyright lines. The `brand/` folder has more font files; those are design sources and are not in the APK.

## 4. Build tools (not shipped)

| Tool | Version | Licence |
|---|---|---|
| Gradle wrapper | 8.13 | Apache-2.0 |
| Android Gradle Plugin | 8.13.2 | Apache-2.0 |
| Kotlin Gradle plugin | 2.0.21 | Apache-2.0 |
| Java target | 17 | (JDK, not distributed) |
| Android SDK platform | 36 (compileSdk), minSdk 26 | Android SDK licence (not distributed) |

## 5. Test-only and build-only artifacts (not in any release APK)

Test (`app` debug unit tests): 83 artifacts. Build (`buildEnvironment`): 153 artifacts.
Non-permissive items, all in these two sets only:

- junit 4.13.2 (EPL 1.0), javax.annotation-api 1.3.2 (CDDL + GPLv2 with classpath exception),
  net.java.dev.jna 5.6.0 (LGPL 2.1 / Apache-2.0), jna-platform 5.6.0, trove4j (LGPL 2.1), stax-ex (EDL 1.0),
  juniversalchardet 1.0.3 (MPL 1.1), icu4j 75.1 (ICU licence; no POM licence in cache).

The full list is not committed. It can be regenerated from the Gradle commands in the method section.

## 6. Open points for M

1. Decide on libjpeg (IJG licence) under our licence rule.
2. Add the scanner's OCR stack, the OCR data and the two undocumented files to the in-app list once their origin is known.
3. Add DM Mono and Yellowtail to the font section of the in-app list.
4. Decide on upgrades of old transitive pins in the Scanner (appcompat, fragment, vectordrawable, customview).
5. Decide whether the generic Apache sentence is enough, or whether each library should be named.

## 7. B-6: origin and licence checks

Scope: only what the files themselves prove. Hashes are SHA-256.

### 7.1 `pdf.ttf` (scanner) – origin NOT provable

- 572 bytes, TrueType (`OS/2 cmap glyf head hhea hmtx loca maxp name post`). Name table holds only "Version 1.0"
  (nameID 5). No family, copyright or licence entry.
- SHA-256 `c7845420925a23d88ed830a63957b8af85a66a8daf8d9fc90e843673b2ef1a59`.
- No identical file in the Gradle cache (all `.jar`/`.aar`/`.zip` entries searched for `.ttf`), in the vendored AAR, or
  in any other repo path. First added in commit 4417403 (19.12.2026, merge of `claude/zeiten-projekte`).
- Decision log and Ocr.kt say it is for the PDF text layer. Its origin cannot be shown from the repo. Claas or whoever
  added it needs to say where it came from; until then it is not listed with a licence.

### 7.2 `sRGB.icc` (app) – copy of a file in an Apache-2.0 library

- SHA-256 `384b832de3412066743b52a75ee906b6fb9fb8d9e09e936fc2c43223815c6e0a`, 3024 bytes. Byte-identical to
  `app/src/test/resources/einvoice/sRGB.icc` and to the file inside `org.mustangproject:library:2.26.0` (found in the
  Gradle cache).
- ICC tags: profile description `sRGB2014`; copyright tag `Copyright International Color Consortium, 2015`; ICC v2.0.
- Mustang's POM declares Apache-2.0. Mustang is used only as the `eInvoiceValidator` tool (`app/build.gradle.kts:208`),
  not in the release APK. This shows where the file comes from, not the licence of the profile itself. The ICC profile
  terms were not checked in this pass. Open point for M.
- First added in commit 4417403 (19.12.2026), the same merge that added `pdf.ttf`. Who created the file there is not
  recorded.

### 7.3 Auto-value and listenablefuture – licences verified from parent POMs

- `com.google.auto.value:auto-value-annotations:1.6.3`: own POM has no licence entry; parent `auto-value-parent:1.6.3`
  has none; its parent `com.google.auto:auto-parent:7` declares **Apache 2.0**. Verified.
- `com.google.guava:listenablefuture:1.0`: own POM has no licence entry; parent `guava-parent:26.0-android` declares
  **The Apache Software License, Version 2.0**. Verified.

### 7.4 Tesseract4Android AAR – what it contains

- `scanner/libs/tesseract4android-4.9.0.aar`: 26 entries, no LICENSE or NOTICE file inside. The decision log
  statement about a LICENSE and NOTICE in the AAR is not borne out by the file. The Apache-2.0 for the wrapper is from
  the upstream repository (`adaptech-cz/Tesseract4Android`, LICENSE, SHA-256
  `c71d239df91726fc519c6eb72d318ec65820627232b2f796219e87dcf35d0ab4`).
- Native libraries (arm64-v8a, armeabi-v7a, x86, x86_64 in the AAR; the app packages only arm64-v8a and
  armeabi-v7a, `scanner/build.gradle.kts:31`):
  - `libtesseract.so`: version string `tesseract 5.5.1`. Upstream Tesseract LICENSE (Apache-2.0), SHA-256
    `cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30`.
  - `libleptonica.so`: "Leptonica" present, version not readable from the binary. Upstream licence
    (`leptonica-license.txt`, BSD-style): Copyright (C) 2001-2020 Leptonica, SHA-256
    `87829abb5bbb00b55a107365da89e9a33f86c4250169e5a1e5588505be7d5806`.
  - `libpngx.so`: `libpng version 1.6.48`, copyright lines match libpng 1.6.48 (2018-2025 Cosmin Truta, etc.). Upstream
    LICENSE at tag v1.6.48, SHA-256 `16d9daaafbf63a31a5bdc91d4600972548fef5aaa1244202393288dbd079c49a`.
  - `libjpeg.so`: copyright line `Copyright (C) 2024, Thomas G. Lane, Guido Vollbeding`. No libjpeg-turbo markers, so
    it is plain IJG libjpeg. Upstream IJG text (`README.ijg`, from the libjpeg-turbo repo; its IJG part is unchanged,
    SHA-256 `357a81da5557c265bee5306722ca22836ce79b1e0a6486c58023873fa6ce7233`): "This software is copyright (C)
    1991-2020, Thomas G. Lane, Guido Vollbeding."

### 7.5 libjpeg acknowledgement – the exact condition

The IJG README, section LEGAL ISSUES, plain-English point 3: "If you use it in a program, you must acknowledge somewhere
in your documentation that you've used the IJG code." The libjpeg-turbo summary of the same licence (clause 2.1) requires
the product documentation of a binary distribution to include: **"This software is based in part on the work of the
Independent JPEG Group."** So M's reading is right: the sentence is required, not optional, for an APK that contains
libjpeg. Whether IJG is acceptable under our licence rule is Claas's call (open point 1).

### 7.6 Fonts – DM Mono and Yellowtail (from the font's own name table)

- `dm_mono_regular.ttf`: nameID 0 "Copyright 2020 The DM Mono Project Authors (https://www.github.com/googlefonts/dm-mono)";
  nameID 14 "http://scripts.sil.org/OFL". **OFL 1.1.**
- `yellowtail_regular.ttf`: nameID 0 "Copyright (c) 2011 by Brian J. Bonislawsky DBA Astigmatic (AOETI). All rights
  reserved. Available under the Apache 2.0 licence." **Apache-2.0, not OFL.** The earlier wording in this file was wrong.

### 7.7 tessdata_fast deu, eng

Upstream `tessdata_fast` repository LICENSE: Apache License 2.0 (SHA-256 `cfc7749b...`, same text as Tesseract). The
licence applies to the repository; the individual model files carry no own licence text. Stated as such.

## 8. Draft entries for the in-app "Open-Source-Lizenzen" list (not applied, no app code changed)

Form follows the existing `LIBRARIES` list and the licence blocks in `LegalScreens.kt`. Nothing here is in the app yet.

### 8.1 LIBRARIES (names)

```
"Tesseract4Android 4.9.0 (Texterkennung, Anbindung) – adaptech",
"Tesseract OCR 5.5.1 (Texterkennung) – Tesseract-OCR-Mitwirkende",
"Leptonica (Bildverarbeitung für die Texterkennung) – Dan Bloomberg",
"libpng 1.6.48 (PNG-Bilder) – The PNG Reference Library Authors",
"libjpeg (JPEG-Bilder) – Independent JPEG Group",
"Tesseract-Sprachdaten deu, eng (tessdata_fast) – Tesseract-OCR-Mitwirkende",
"DM Mono (Schrift) – The DM Mono Project Authors",
"Yellowtail (Schrift) – Brian J. Bonislawsky, DBA Astigmatic (AOETI)"
```

Leptonica version: to be confirmed (not readable from the binary). Tesseract copyright holder: the upstream LICENSE names no
holder; the entry uses "Tesseract-OCR-Mitwirkende" (to confirm with M).

### 8.2 Licence blocks

- **Apache-2.0 group** (existing sentence "alle unter der Apache License, Version 2.0"): Tesseract4Android, Tesseract OCR,
  Tesseract-Sprachdaten and Yellowtail belong here. Yellowtail carries its copyright line:
  "Copyright (c) 2011 by Brian J. Bonislawsky DBA Astigmatic (AOETI). All rights reserved."
  Open: if any upstream project ships a NOTICE file, Apache-2.0 §4(d) requires it to be shown; none is inside the AAR.
- **BSD block (new)**, title "Leptonica (BSD-Lizenz, 2 Klauseln), Text unten:", text = upstream `leptonica-license.txt`
  (SHA-256 `87829abb…`), copyright line "Copyright (C) 2001-2020 Leptonica. All rights reserved."
- **libpng block (new)**, title "libpng (PNG Reference Library License), Text unten:", text = upstream LICENSE at tag
  v1.6.48 (SHA-256 `16d9daaa…`), copied verbatim.
- **IJG block (new)**, title "libjpeg (IJG-Lizenz), Text unten:", with the required sentence as the first line:
  "This software is based in part on the work of the Independent JPEG Group." Then the IJG text from `README.ijg`
  (SHA-256 `357a81da…`), copied verbatim, IJG section only.
- **OFL block (new)**: new asset `licenses/OFL-DM-Mono.txt` = the copyright line
  "Copyright 2020 The DM Mono Project Authors (https://www.github.com/googlefonts/dm-mono)" followed by the same OFL 1.1
  text as `licenses/OFL-DM-Sans.txt` (SIL OFL 1.1 body, which is identical across OFL families).

### 8.3 Assets and configuration to add (for M, when the app change is made)

- `app/src/main/assets/licenses/OFL-DM-Mono.txt` (new, as in 8.2), and a new Apache/BSD/IJG/libpng text file for the
  blocks above, or the same text inline as the existing BOUNCY_CASTLE_LICENSE constant.
- The in-app list does not cover the scanner module's text yet. Decide whether the licence list in Kontor should show
  the Scanner's libraries (it is shipped in the Scanner APK, which has its own NOTICE.txt pattern).

## 9. Open points for M and Claas (updated)

1. **libjpeg / IJG (Claas):** the IJG licence is permissive but has an acknowledgement requirement and is not on our
   allowed list. Accept it, or remove libjpeg and ask whether the OCR path can work without it (not checked here).
2. **pdf.ttf (Claas or whoever added it):** origin and licence cannot be proven from the repo. Needs a source.
3. **sRGB.icc:** the profile's own terms (ICC) are unchecked. Mustang's Apache-2.0 covers the Mustang code, not the profile.
4. **Yellowtail and DM Mono:** add to the font part of the in-app list (8.1, 8.2).
5. **Old transitive pins in the Scanner** (appcompat 1.1.0, fragment 1.1.0, vectordrawable 1.1.0, customview 1.0.0): upgrade
   is M's decision; nothing changed here.
6. **Generic Apache sentence:** decide whether each library should be named (41 release libraries currently covered by the
   generic sentence only).
