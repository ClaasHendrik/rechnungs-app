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
  3. Two bundled files whose origin and licence the repo does not document: `scanner` assets `pdf.ttf` and the
     `app` assets `icc/sRGB.icc`.
  4. Two OFL fonts in `ui-kit`: DM Mono and Yellowtail (the in-app list names 20 OFL families, neither of these).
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
| libjpeg (native) | per AAR | IJG licence | NO | Scanner | **Not on our allowed list. M to decide.** |
| libpng (native) | per AAR | libpng licence (zlib-like) | NO | Scanner | Allowed |
| tessdata_fast deu, eng | per decision log | Apache-2.0 | NO | Scanner (assets/tessdata) | Add a NOTICE entry |
| pdf.ttf | unknown | unknown | NO | Scanner (assets) | Origin and licence not documented. Check. |
| sRGB.icc | unknown | unknown | NO | Kontor (assets/icc) | Origin and licence not documented. Check. |
| PLZ data DE, AT, CH (`*.tsv`) | per data source | ODbL 1.0 / CC BY 4.0 | yes (separate section) | Kontor (assets/plz) | Own file, own licence, kept out of code |

## 3. Fonts (ui-kit, 40 files, 22 families)

All OFL 1.1. In the in-app list (20 families, OFL texts in `app/src/main/assets/licenses`): Atkinson Hyperlegible,
Cinzel, Comic Neue, Cormorant, DM Sans, Exo 2, Fredoka, Jost, Monoton, Nunito, Passion One, Rajdhani, Roboto Condensed,
Roboto Mono, Saira, Saira Stencil One, Share Tech Mono, Teko, Titan One, Titillium Web.

**Missing from the list:** DM Mono (`dm_mono_*`, OFL) and Yellowtail (`yellowtail_regular`, OFL). Both need their
name and an OFL text. The `brand/` folder has more font files; those are design sources and are not in the APK.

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
