# Dev environment setup for a fresh cloud session

> Not automated anywhere (`scripts/cloud-setup.sh`, referenced in old docs, doesn't exist in
> this repo). A fresh session has to redo this from scratch — this doc exists so "redo from
> scratch" means "run these commands," not "rediscover them by trial and error" the way it
> happened independently on at least two earlier sessions (04.11., 23.11.).

## Android SDK

Needed: whatever `compileSdk`/`targetSdk` currently says in `app/build.gradle.kts` (**36** as of
23.11. — check that file first, it changes; it was 34 before the 21.11. Play-policy bump, B2 in
the pre-launch-audit entries) plus matching build-tools.

```bash
mkdir -p /opt/android-sdk/cmdline-tools
cd /tmp
curl -sSL -o cmdline-tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q cmdline-tools.zip -d /opt/android-sdk/cmdline-tools
mv /opt/android-sdk/cmdline-tools/cmdline-tools /opt/android-sdk/cmdline-tools/latest

export ANDROID_HOME=/opt/android-sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin
yes | sdkmanager --sdk_root=$ANDROID_HOME "platform-tools" "platforms;android-36" "build-tools;36.0.0"

echo "sdk.dir=$ANDROID_HOME" > local.properties   # run from the repo root; this file is gitignored
```

The environment's network must allow **`dl.google.com`**, otherwise the very first download is refused (seen by EXM on 24.12.2026
in an environment with the default network setting). Gradle also fetches build-tools 35.0.0 by itself, next to 36.0.0.

## Maven Central 429s

A cold Gradle run in this kind of environment reliably hits `429 Too Many Requests` from
`repo.maven.apache.org` on ordinary dependency resolution — not a transient blip, happens release after release.
Fix: a Gradle init script that puts Google's Maven-Central mirror *ahead* of
`google()`/`mavenCentral()`, not just alongside them:

```bash
mkdir -p ~/.gradle/init.d
cat > ~/.gradle/init.d/mirror.gradle <<'EOF'
settingsEvaluated { settings ->
    settings.dependencyResolutionManagement {
        repositories.clear()
        repositories {
            maven { url 'https://maven-central.storage-download.googleapis.com/maven2/' }
            google()
            mavenCentral()
        }
    }
}
beforeSettings { settings ->
    settings.pluginManagement.repositories {
        maven { url 'https://maven-central.storage-download.googleapis.com/maven2/' }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
EOF
```

Has to be exactly this shape:
- `beforeSettings { pluginManagement … }` as well: Gradle plugins and their dependencies are downloaded through
  `pluginManagement`, which the `settingsEvaluated` block does not touch (seen 23.12.: „Could not find netty-codec…“).
- `settingsEvaluated` (not `allprojects`/`buildscript`) — this repo's `settings.gradle.kts` sets
  `repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)`, which rejects a project-level
  repository addition outright.
- `repositories.clear()` then re-add in mirror-first order — Gradle tries declared repositories
  in order and stops at the first one that resolves a given artifact; a 429 from `mavenCentral()`
  does **not** fall through to the next repo the way a 404 does, so the mirror has to be tried
  *before* `mavenCentral()`, not just exist somewhere in the list.

Also helps on the very first cold run: `--max-workers=2` (fewer simultaneous connections through
the proxy).

## No emulator / no KVM here

This kind of cloud container has no `/dev/kvm`. A real Android emulator would run fully
unaccelerated — likely 10+ minutes just to boot, if it works at all — and isn't worth attempting.

**Use the existing Robolectric/Roborazzi screenshot harness for visual verification instead**
(`app/src/test/java/de/chc/rechnung/guide/GuideHarness.kt` and its subclasses — `OrderUiTest.kt`,
`OfferUiTest.kt`, the `T0x`/`Feature07` tests, `MarketingShotsTest.kt`). It drives the real
Compose UI against a real (in-memory) Room DB and writes real rendered PNGs to
`build/guide-shots/`, which the `Read` tool can view directly. This is the project's established
way to visually verify a change here, not an ad hoc workaround — confirmed with Claas (23.11.) as
an acceptable substitute for "looked at on an actual device" in this environment specifically. A
real device/emulator pass is still worth doing before anything goes out more broadly (see the
21.11. pre-launch-audit entries on API 36 edge-to-edge/predictive-back, which nothing here can
actually exercise).

Two gotchas from building `OrderUiTest.kt` worth not re-learning the hard way:
- A `Modifier.verticalScroll` `Column` composes every child regardless of scroll position, but a
  node currently clipped outside the visible viewport reports `boundsInWindow` of **zero**, not
  "off-screen coordinates." `performClick()` on such a node doesn't throw — it can silently land
  at (0,0) and hit something else entirely (e.g. a back button). Always `scrollTo(...)` a node in
  the *same row* as whatever you're about to tap next, not just a nearby section heading.
- Prefer a keyboard shortcut (e.g. `shortcut(Shortcut.SAVE)`, Ctrl+S) over tapping a "Speichern"
  button when that button's own `onClick` also navigates away (`onDone()`). The shortcut handler
  in `OrderEditorScreen.kt` (and siblings) saves without closing, which is usually what a test
  actually wants when it needs to keep interacting with the same screen afterward.

## Gradle task names (flavor-qualified; only `general` since 13.12.2026)

The bare `compileDebugKotlin` / `testDebugUnitTest` task names no longer resolve — use the
flavor-qualified ones: `./gradlew compileGeneralDebugKotlin`, `./gradlew testGeneralDebugUnitTest`,
`./gradlew assembleGeneralDebug`. The `loechner` flavor (Steven's preloaded customer list) was removed on
13.12.2026; `general` is the only flavor.

## Building and handing over a full set (all six apps) – checklist for M (Z, 20.12.2026)

Modules: `:app` (Kontor, `de.chc.rechnung`), `:belege`, `:scanner`, `:zeiten`, `:einkauf`, `:termine` (packages
`de.chc.<name>`, final), plus the libraries `:verbund` (contracts) and `:ui-kit`. All app data lives in Kontor's database.

**1. Versions.** Kontor: `app/build.gradle.kts` `versionCode` +1 per handed-over build (= the build number, e.g. 768),
`versionName` +0.0.1. Extra apps: their own `build.gradle.kts`, `versionCode` +1 only when that app changed
(`git diff --name-only <last-build-commit> HEAD -- <module>`; changes in `:verbund`/`:ui-kit` count for every app).

**2. Tests.**
- Full Kontor suite: `tools/full-suite.sh 4` (about 35 minutes; reruns failed classes alone; exit 0 = green).
  Classes that pass alone are marked „known flaky“ or „NEW“ (`tools/known-flaky.txt`).
- Module tests, one run:
  `./gradlew --max-workers=1 -q --continue :belege:testDebugUnitTest :scanner:testDebugUnitTest :zeiten:testDebugUnitTest :einkauf:testDebugUnitTest :verbund:testDebugUnitTest :termine:testDebugUnitTest`
  Don't run them next to the full suite (`de.chc.zeiten.AllOrNothingTest` times out under load, passes alone).
- After a schema change, migration tests fail once with „Cannot find the schema file“: the new `schemas/…/<n>.json`
  is generated in the same build – run them a second time.

**3. Release builds (no `-Punterwegs`, no `-PverbundTag`).**
`./gradlew --max-workers=2 -q :app:assembleGeneralRelease` (often fails silently on the first try – retry up to 3 times),
then `:belege:assembleRelease :scanner:assembleRelease :zeiten:assembleRelease :einkauf:assembleRelease :termine:assembleRelease`
for the apps that changed. Outputs: `<module>/build/outputs/apk/…/release/*-unsigned.apk`.

**4. Checks per APK** (`BT=/opt/android-sdk/build-tools/36.0.0`):
`$BT/aapt dump badging <apk> | grep -o "name='[^']*' versionCode='[0-9]*' versionName='[^']*'"` (right package/version),
`$BT/aapt dump permissions <apk> | grep -c android.permission.INTERNET` must be **0**,
`$BT/aapt dump xmltree <apk> AndroidManifest.xml | grep allowBackup` must be **0x0**.

**5. Hand-over.** Copy unsigned to `out/CHC-KON-App-<General|Belege|Scanner|Zeiten|Einkauf|Termine>-<yymmdd>-v<version>-<code>-unsigniert.apk`
and send to Claas. Claas signs all six with the Kontor-Signierwerkzeug (`tools/apk-signer`, one key for all; the
accepted package list is in `KontorSigner.java`). Never commit keys, keystores, `Tester-Links.txt` or `kunden.csv`.
Tell Claas the install order: Kontor first, then the extra apps; no uninstall needed.

**6. Test site.** Edit `tools/testprotokoll/faelle-quelle.json` (set `build` and `app`; new cases with `since`; write it with
`json.dumps(d, ensure_ascii=False, indent=1)+'\n'`), then `python3 tools/testprotokoll/build.py <outdir>` – it packs only
files changed since the last upload (`hochgeladen.json`, commit it). Zip `Anleitung-Hochladen.txt Geaenderte-Dateien.txt testing`
as `out/CHC-KON-Testprotokoll-Web-Update-<yymmdd>-v<n>.zip` (last: **v36**). Screenshots: tablet `img/<name>.jpg` (≤ 1999 px wide),
phone `img/phone/<name>.jpg` (720 px), from `build/guide-shots/` (app) or `<module>/build/protocol-shots/<device>/`.
Info pages without a result box: `"kind": "info"`.

**7. Record.** README „Neu in …“, decisions log (append-only).
Claas's claude.ai artifacts: `docs/artefakte/README.md`.

## Lean source package for an external review (25.12.2026)

`python3 tools/review/make_review_package.py --name <yymmdd>-v<#> --notes <guide.md> --prompts <prompts.md> --roles <roles.txt>`
writes two ZIPs to `out/review/` in about ten seconds: the readable source tree (no pictures, fonts, OCR data, old schemas)
with a list of every shipped library and its licence, and the same main code as at most ten text files for Gemini. It reads
only files known to git and needs a filled Gradle cache. Guide, prompts and the name list stay outside the repository.
