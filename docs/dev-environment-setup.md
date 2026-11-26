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
EOF
```

Has to be exactly this shape:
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

## Gradle task names (flavor-aware since the 21.11. `general`/`loechner` split, B1)

The bare `compileDebugKotlin` / `testDebugUnitTest` task names no longer resolve — use the
flavor-qualified ones: `./gradlew compileGeneralDebugKotlin`, `./gradlew testGeneralDebugUnitTest`,
`./gradlew assembleGeneralDebug`. (`assembleDebug` alone still works as an aggregate lifecycle
task across all flavors.) `general` is the flavor to build/test against unless the task is
specifically about the `loechner` (Steven-only, real customer data) variant.
